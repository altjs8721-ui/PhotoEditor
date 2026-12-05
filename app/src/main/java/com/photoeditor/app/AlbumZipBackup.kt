package com.photoeditor.app

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns
import android.util.Log
import com.photoeditor.app.data.BackupHistoryEntity
import com.photoeditor.app.data.EditHistoryStore
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class BackupAlbum(val name: String, val path: String, val photoUris: List<Uri>) {
    val zipName: String get() = albumZipFileName(name)
}

internal data class BackupPhoto(val uri: Uri, val name: String, val bytes: Long, val modified: Long)

internal data class BackupPlan(val album: BackupAlbum, val photos: List<BackupPhoto>, val signature: String) {
    val totalBytes: Long get() = photos.sumOf { it.bytes }
}

internal data class BackupResult(val historySaved: Boolean, val previousCopyRemoved: Boolean)

internal object AlbumZipBackup {
    private const val TAG = "AlbumZipBackup"
    private const val ZIP_MIME = "application/zip"
    private val directory = "${Environment.DIRECTORY_DOWNLOADS}/PhotoEditor/Backups/"
    private val downloads = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    suspend fun plan(context: Context, album: BackupAlbum): BackupPlan = withContext(Dispatchers.IO) {
        val photos = album.photoUris.distinct().map { uri ->
            currentCoroutineContext().ensureActive()
            readPhoto(context.contentResolver, album, uri)
        }
        if (photos.isEmpty()) throw IOException("백업할 사진이 없습니다.")
        val digest = MessageDigest.getInstance("SHA-256")
        for (photo in photos.sortedBy { it.uri.toString() }) {
            for (value in listOf(photo.uri.toString(), photo.name, photo.bytes.toString(), photo.modified.toString())) {
                digest.update(value.toByteArray(Charsets.UTF_8))
                digest.update(0.toByte())
            }
        }
        BackupPlan(album, photos, digest.digest().joinToString("") { "%02x".format(it) })
    }

    private fun readPhoto(resolver: ContentResolver, album: BackupAlbum, uri: Uri): BackupPhoto {
        val columns = arrayOf(MediaColumns.DISPLAY_NAME, MediaColumns.SIZE, MediaColumns.DATE_MODIFIED,
            MediaColumns.RELATIVE_PATH, MediaColumns.IS_TRASHED)
        // IS_TRASHED was added in API 30. On API 29 the query has no trash column.
        val projection = if (android.os.Build.VERSION.SDK_INT >= 30) columns else columns.copyOfRange(0, 4)
        return resolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst() || cursor.getString(3) != album.path ||
                (projection.size == 5 && cursor.getInt(4) != 0)
            ) throw IOException("앨범에서 사진을 찾을 수 없습니다.")
            BackupPhoto(uri, cursor.getString(0), cursor.getLong(1), cursor.getLong(2))
        } ?: throw IOException("사진 정보를 읽지 못했습니다.")
    }

    suspend fun existing(context: Context, name: String): Uri? = withContext(Dispatchers.IO) {
        existingFile(context.contentResolver, name)
    }

    private fun existingFile(resolver: ContentResolver, name: String): Uri? =
        resolver.query(
            downloads, arrayOf(MediaColumns._ID, MediaColumns.DISPLAY_NAME),
            "${MediaColumns.RELATIVE_PATH} = ? AND ${MediaColumns.IS_PENDING} = 0",
            arrayOf(directory), null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (name.equals(cursor.getString(1), ignoreCase = true)) {
                    return@use ContentUris.withAppendedId(downloads, cursor.getLong(0))
                }
            }
            null
        }

    suspend fun historyUri(context: Context, entry: BackupHistoryEntity): Uri? = withContext(Dispatchers.IO) {
        val uri = entry.zipUri?.let(Uri::parse) ?: return@withContext null
        runCatching {
            uri.takeIf {
                fileName(context.contentResolver, it) == entry.zipFileName
            }
        }.getOrNull()
    }

    suspend fun save(
        context: Context,
        plan: BackupPlan,
        replace: Uri?,
        onPhotoWritten: (Int) -> Unit
    ): BackupResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val zipName = plan.album.zipName
        if (existingFile(resolver, zipName) != replace) throw IOException("대상 파일이 바뀌었습니다. 다시 시도해 주세요.")
        val token = UUID.randomUUID().toString()
        val pending = resolver.insert(downloads, ContentValues().apply {
            put(MediaColumns.DISPLAY_NAME, "PhotoEditor-pending-$token.zip")
            put(MediaColumns.MIME_TYPE, ZIP_MIME)
            put(MediaColumns.RELATIVE_PATH, directory)
            put(MediaColumns.IS_PENDING, 1)
        }) ?: throw IOException("다운로드 폴더에 ZIP을 만들 수 없습니다.")

        var published = false
        try {
            writeZip(resolver, pending, plan, onPhotoWritten)
            if (this@AlbumZipBackup.plan(context, plan.album).signature != plan.signature) {
                throw IOException("백업 중 사진이 변경됐습니다. 다시 시도해 주세요.")
            }
            currentCoroutineContext().ensureActive()

            withContext(NonCancellable) {
                if (existingFile(resolver, zipName) != replace) {
                    throw IOException("대상 파일이 바뀌었습니다. 다시 시도해 주세요.")
                }
                val previousName = replace?.let { fileName(resolver, it) }
                var previousMoved = false
                try {
                    if (replace != null) {
                        if (previousName == null) throw IOException("기존 ZIP을 찾을 수 없습니다.")
                        previousMoved = true
                        rename(resolver, replace, "PhotoEditor-previous-$token.zip")
                    }
                    rename(resolver, pending, zipName)
                    val archiveBytes = size(resolver, pending)
                    if (archiveBytes <= 0L) throw IOException("ZIP 파일 크기를 확인할 수 없습니다.")
                    val updated = resolver.update(pending, ContentValues().apply {
                        put(MediaColumns.IS_PENDING, 0)
                    }, null, null)
                    if (updated != 1) throw IOException("ZIP 저장을 완료하지 못했습니다.")
                    published = true
                    val historySaved = EditHistoryStore.recordBackup(context, BackupHistoryEntity(
                        albumRelativePath = plan.album.path,
                        albumName = plan.album.name,
                        zipFileName = zipName,
                        photoCount = plan.photos.size,
                        totalSizeBytes = archiveBytes,
                        contentSignature = plan.signature,
                        backedUpAt = System.currentTimeMillis(),
                        zipUri = pending.toString()
                    ))
                    BackupResult(historySaved, replace == null || remove(resolver, replace))
                } catch (error: Exception) {
                    if (!published) {
                        remove(resolver, pending)
                        if (previousMoved && replace != null && previousName != null) {
                            runCatching { rename(resolver, replace, previousName) }
                                .onFailure { Log.w(TAG, "기존 ZIP의 이름을 되돌리지 못했습니다.", it) }
                        }
                    }
                    throw error
                }
            }
        } finally {
            if (!published) remove(resolver, pending)
        }
    }

    private suspend fun writeZip(
        resolver: ContentResolver,
        target: Uri,
        plan: BackupPlan,
        onPhotoWritten: (Int) -> Unit
    ) {
        val names = mutableSetOf<String>()
        val buffer = ByteArray(64 * 1024)
        val output = resolver.openOutputStream(target) ?: throw IOException("ZIP에 쓸 수 없습니다.")
        ZipOutputStream(output.buffered()).use { zip ->
            zip.setLevel(Deflater.BEST_SPEED)
            plan.photos.forEachIndexed { index, photo ->
                currentCoroutineContext().ensureActive()
                val entry = ZipEntry(uniqueZipEntryName(photo.name, names))
                if (photo.modified > 0L) entry.time = photo.modified * 1000L
                zip.putNextEntry(entry)
                val input = resolver.openInputStream(photo.uri) ?: throw IOException("사진 파일을 읽을 수 없습니다.")
                input.use {
                    var copied = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = it.read(buffer)
                        if (count < 0) break
                        zip.write(buffer, 0, count)
                        copied += count
                    }
                    if (photo.bytes > 0L && copied != photo.bytes) {
                        throw IOException("백업 중 사진 용량이 변경됐습니다.")
                    }
                }
                zip.closeEntry()
                onPhotoWritten(index + 1)
            }
        }
    }

    private fun fileName(resolver: ContentResolver, uri: Uri): String? =
        resolver.query(uri, arrayOf(MediaColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }

    private fun size(resolver: ContentResolver, uri: Uri): Long =
        resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L

    private fun rename(resolver: ContentResolver, uri: Uri, name: String) {
        val updated = resolver.update(uri, ContentValues().apply {
            put(MediaColumns.DISPLAY_NAME, name)
        }, null, null)
        if (updated != 1 || fileName(resolver, uri) != name) {
            throw IOException("ZIP 파일 이름을 지정할 수 없습니다.")
        }
    }

    private fun remove(resolver: ContentResolver, uri: Uri): Boolean =
        runCatching { resolver.delete(uri, null, null) == 1 }
            .onFailure { Log.w(TAG, "임시 ZIP을 정리하지 못했습니다.", it) }
            .getOrDefault(false)
}
