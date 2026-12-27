package com.photoeditor.app

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.photoeditor.app.data.EditHistoryStore
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * `용량 조절`(업로드용 앨범)의 압축 엔진.
 *
 * 두 가지를 한 파일에 둔다.
 * 1. 화면과 무관한 순수 계산 — 목표 용량 배분, 품질 이진 탐색, 해상도 축소 단계, 폴더 이름 정하기.
 *    단위 테스트는 이 부분만 확인한다.
 * 2. 실제 사진 파일을 읽어 JPEG로 다시 인코딩하고 MediaStore에서 제자리 교체하는 Android 코드.
 *
 * 제자리 교체는 재편집 저장([saveReeditedCopy])과 같은 방식이다. 같은 앨범에 임시 이름의 새 파일을
 * 끝까지 쓴 뒤에야 기존 파일을 지우므로, 인코딩이 중간에 실패해도 원본이 깨지지 않는다.
 */

// ---------------------------------------------------------------------------
// 상수
// ---------------------------------------------------------------------------

/** 목표 용량 기준. */
internal enum class ResizeBasis(val label: String) {
    /** 선택한 앨범 사진 전체 합계가 목표 이하가 되도록 나눠 압축한다. */
    TOTAL("전체 합계"),

    /** 사진 한 장마다 목표 이하가 되도록 압축한다. */
    PER_PHOTO("장당")
}

/** 전체 합계 기준 프리셋(MB). */
internal val TOTAL_TARGET_PRESETS_MB: List<Int> = listOf(10, 20, 50)

/** 장당 기준 프리셋(MB). */
internal val PER_PHOTO_TARGET_PRESETS_MB: List<Int> = listOf(1, 2, 5)

/** JPEG 품질 탐색 범위. 이 범위 안에서 목표를 맞추는 가장 높은 품질을 고른다. */
internal const val JPEG_QUALITY_MAX = 92
internal const val JPEG_QUALITY_MIN = 40

/** 해상도를 줄일 때 남기는 최소 장변(px). 이보다 작게는 줄이지 않는다. */
internal const val COMPRESS_MIN_LONG_EDGE = 640

/** 해상도를 줄이는 단계(장변 기준 배율). 큰 쪽부터 차례로 시도한다. */
internal val RESIZE_SCALE_STEPS: List<Float> = listOf(0.85f, 0.72f, 0.6f, 0.5f, 0.42f, 0.34f, 0.28f)

/** 디코딩할 때 허용하는 최대 장변(px). 이보다 큰 사진은 inSampleSize로 줄여 읽어 메모리를 아낀다. */
internal const val DECODE_MAX_LONG_EDGE = 2560

/** 사진 한 장에 배정할 수 있는 최소 목표 바이트. 목표가 이보다 작으면 이 값으로 올린다. */
internal const val MIN_PHOTO_TARGET_BYTES = 20_000L

internal fun megabytesToBytes(megabytes: Double): Long =
    (megabytes * 1024.0 * 1024.0).roundToLong()

// ---------------------------------------------------------------------------
// 순수 계산 — 목표 용량 배분
// ---------------------------------------------------------------------------

/**
 * [allocateTotalTargets]의 결과.
 *
 * @property targets 사진별 목표 바이트(현재 크기를 넘지 않는다).
 * @property floorApplied 목표 합계가 너무 작아 사진마다 최소 목표([MIN_PHOTO_TARGET_BYTES])로
 *   내려간 경우 true. 이때는 targets 합계가 목표를 넘을 수 있다(지킬 수 없는 목표).
 */
internal data class TotalTargetAllocation(
    val targets: List<Long>,
    val floorApplied: Boolean
)

/**
 * 전체 합계 기준 배분.
 *
 * 1. 이미 "비례 배분 몫"보다 작은 사진은 건드리지 않고 그 크기를 그대로 둔다(작은 사진의 화질을 지킨다).
 * 2. 남은 예산을 남은 사진들에게 현재 크기 비율로 나눠 준다.
 * 3. 남는 바이트(정수 내림)는 큰 사진부터 조금씩 더 얹어 목표까지 최대한 쓴다.
 *
 * 결과의 각 값은 그 사진의 현재 크기를 넘지 않으므로, 작은 사진은 "유지"로 남는다.
 */
internal fun allocateTotalTargets(
    sizes: List<Long>,
    totalTargetBytes: Long,
    minTargetBytes: Long = MIN_PHOTO_TARGET_BYTES
): TotalTargetAllocation {
    if (sizes.isEmpty()) return TotalTargetAllocation(emptyList(), false)
    val current = sizes.map { it.coerceAtLeast(0L) }
    val total = current.sum()
    // 이미 목표 이하이거나 목표가 현재 합계 이상이면 아무것도 줄이지 않는다.
    if (totalTargetBytes >= total) return TotalTargetAllocation(current, false)
    if (totalTargetBytes <= 0L) {
        return TotalTargetAllocation(current.map { minOf(it, minTargetBytes) }, true)
    }

    val targets = LongArray(current.size) { -1L }
    var remainingBudget = totalTargetBytes
    var pool = current.indices.toList()

    // 1) 비례 배분 몫보다 이미 작은 사진은 그대로 둔다.
    while (pool.isNotEmpty()) {
        val poolBytes = pool.sumOf { current[it] }
        if (poolBytes <= 0L) {
            pool.forEach { targets[it] = 0L }
            pool = emptyList()
            break
        }
        val keep = pool.filter { index ->
            val share = remainingBudget.toDouble() * current[index] / poolBytes
            current[index] <= share
        }
        if (keep.isEmpty()) break
        val keepSet = keep.toSet()
        keep.forEach { index ->
            targets[index] = current[index]
            remainingBudget -= current[index]
        }
        pool = pool.filterNot { it in keepSet }
        if (remainingBudget <= 0L) break
    }

    // 2) 남은 예산을 남은 사진들에게 크기 비율로 나눈다.
    if (pool.isNotEmpty()) {
        val poolBytes = pool.sumOf { current[it] }
        val quotas = LongArray(current.size) { 0L }
        var assigned = 0L
        for (index in pool) {
            val share = if (poolBytes > 0L) remainingBudget.toDouble() * current[index] / poolBytes else 0.0
            // 아주 작은 목표라도 사진 한 장을 이보다 낮추지 않는다(그 아래는 볼 수 없는 화질이다).
            val quota = maxOf(share.toLong(), minTargetBytes).coerceAtMost(current[index])
            quotas[index] = quota
            assigned += quota
        }
        // 최소 목표 때문에 예산을 넘겼다면, 여유가 있는 큰 사진에서 그만큼 덜어 합계를 지킨다.
        var excess = assigned - remainingBudget
        if (excess > 0L) {
            for (index in pool.sortedByDescending { quotas[it] }) {
                if (excess <= 0L) break
                val room = quotas[index] - minTargetBytes
                if (room <= 0L) continue
                val cut = minOf(room, excess)
                quotas[index] -= cut
                excess -= cut
            }
        }
        // 3) 정수 내림으로 남은 바이트는 큰 사진부터 채운다(품질을 조금이라도 살린다).
        var leftover = remainingBudget - assigned
        if (leftover > 0L) {
            for (index in pool.sortedByDescending { current[it] }) {
                if (leftover <= 0L) break
                val room = current[index] - quotas[index]
                if (room <= 0L) continue
                val add = minOf(room, leftover)
                quotas[index] += add
                leftover -= add
            }
        }
        pool.forEach { targets[it] = quotas[it] }
    }

    val resolved = targets.mapIndexed { index, value ->
        if (value >= 0L) value else minOf(current[index], minTargetBytes)
    }
    return TotalTargetAllocation(
        targets = resolved,
        floorApplied = resolved.sum() > totalTargetBytes
    )
}

// ---------------------------------------------------------------------------
// 순수 계산 — 압축 탐색
// ---------------------------------------------------------------------------

/** 목표에 맞춘 인코딩 한 건. */
internal data class EncodedImage(val quality: Int, val longEdge: Int, val bytes: ByteArray) {
    // data class + ByteArray: 내용 비교 대신 참조 비교로 둔다(테스트에서 크기만 본다).
    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = bytes.contentHashCode()
}

/**
 * 해상도를 줄여 가며 품질을 이진 탐색해, 목표 바이트 이하가 되는 가장 좋은 인코딩을 찾는다.
 *
 * [scaleStepsFor]의 단계(큰 해상도부터)마다 품질 [JPEG_QUALITY_MAX]→[JPEG_QUALITY_MIN]을
 * 이진 탐색하고, 그 해상도에서 목표를 맞추면 곧바로 돌려준다. 끝까지 못 맞추면 null.
 *
 * @param encode (quality, longEdge)로 인코딩해 바이트를 돌려준다. 인코딩 자체가 실패하면 null을
 *   돌려주고, 그때는 탐색을 포기한다.
 */
internal fun fitWithinTarget(
    targetBytes: Long,
    sourceWidth: Int,
    sourceHeight: Int,
    encode: (quality: Int, longEdge: Int) -> EncodedImage?
): EncodedImage? {
    if (targetBytes <= 0L) return null
    for (longEdge in scaleStepsFor(sourceWidth, sourceHeight)) {
        var low = JPEG_QUALITY_MIN
        var high = JPEG_QUALITY_MAX
        var best: EncodedImage? = null
        while (low <= high) {
            val quality = (low + high) / 2
            val candidate = encode(quality, longEdge) ?: return null
            if (candidate.bytes.size <= targetBytes) {
                best = candidate
                low = quality + 1
            } else {
                high = quality - 1
            }
        }
        if (best != null) return best
    }
    return null
}

/**
 * 시도할 장변(px) 목록. 큰 쪽부터, 최소 [COMPRESS_MIN_LONG_EDGE]까지만.
 *
 * 예) 4000×3000 → [2560, 2176, 1843, ...] / 800×600 → [800, 680]
 */
internal fun scaleStepsFor(width: Int, height: Int): List<Int> {
    val longEdge = max(width, height)
    if (longEdge <= 0) return emptyList()
    val minimum = minOf(COMPRESS_MIN_LONG_EDGE, longEdge)
    val steps = LinkedHashSet<Int>()
    steps += minOf(longEdge, DECODE_MAX_LONG_EDGE)
    for (scale in RESIZE_SCALE_STEPS) {
        val edge = (longEdge * scale).roundToInt()
        if (edge < minimum) continue
        if (edge > DECODE_MAX_LONG_EDGE) continue
        steps += edge
    }
    return steps.toList()
}

/**
 * 사진을 읽을 때 쓸 inSampleSize(2의 거듭제곱). 디코딩 장변이 [DECODE_MAX_LONG_EDGE] 이하가 되게 한다.
 *
 * 예) 4000×3000 → 2 (2000×1500), 8000×6000 → 4 (2000×1500), 1200×900 → 1
 */
internal fun sampleSizeFor(width: Int, height: Int): Int {
    val longEdge = max(width, height)
    if (longEdge <= 0) return 1
    var sample = 1
    while (longEdge / sample > DECODE_MAX_LONG_EDGE) sample *= 2
    return sample
}

/**
 * 복사할 업로드 앨범 폴더 이름을 정한다.
 *
 * 같은 이름의 폴더가 이미 있으면 `이름_2`, `이름_3`처럼 뒤에 번호를 붙인다(기존 사진을 덮지 않는다).
 */
internal fun uniqueAlbumCopyName(desired: String, takenNames: Set<String>): String {
    val base = sanitizeAlbumFolderName(desired).ifBlank { "용량 조절" }
    if (base !in takenNames) return base
    var suffix = 2
    while ("${base}_$suffix" in takenNames) suffix++
    return "${base}_$suffix"
}

/**
 * 편집 앨범에서 복사한 `용량 조절` 폴더 이름에 붙이는 접미사.
 *
 * 삼성 갤러리는 경로가 다른 같은 이름 폴더(`Pictures/PhotoEditor/<이름>` vs
 * `Pictures/PhotoEditor/Upload/<이름>`)를 하나로 합쳐 보여 주므로, 복사본 폴더는
 * `<앨범명>_용량조절`로 만들어 이름이 겹치지 않게 한다.
 */
internal const val RESIZE_ALBUM_FOLDER_SUFFIX = "_용량조절"

/** `용량 조절` 폴더 이름의 기준값: `<앨범명>_용량조절`(이미 붙어 있으면 그대로, 빈 이름은 `용량 조절`). */
internal fun resizeAlbumFolderBase(albumName: String): String {
    val safe = sanitizeAlbumFolderName(albumName)
    if (safe.isBlank()) return "용량 조절"
    return if (safe.endsWith(RESIZE_ALBUM_FOLDER_SUFFIX)) safe else "$safe$RESIZE_ALBUM_FOLDER_SUFFIX"
}

/**
 * 용량 조절 앨범으로 복사할 대상 폴더 경로(`Pictures/PhotoEditor/Upload/<앨범명>_용량조절/`)를 정한다.
 *
 * 같은 이름의 폴더가 이미 있으면 `_2`, `_3` 규칙을 쓰고, 정한 이름을 [takenNames]에 넣어
 * 같은 묶음에서 다음 앨범이 같은 폴더를 다시 고르지 않게 한다.
 */
internal fun nextResizeTargetPath(albumName: String, takenNames: MutableSet<String>): String {
    val folderName = uniqueAlbumCopyName(resizeAlbumFolderBase(albumName), takenNames)
    takenNames += folderName
    return "$PHOTO_EDITOR_UPLOAD_FOLDER/$folderName/"
}

// ---------------------------------------------------------------------------
// 파일 복사 (편집 앨범 → 용량 조절 앨범)
// ---------------------------------------------------------------------------

internal data class AlbumCopyOutcome(val copied: Int, val failed: Int, val error: String?)

/** 지금 기기에 있는 `Pictures/PhotoEditor/Upload/` 바로 아래 폴더 이름들. */
internal fun queryUploadFolderNames(context: Context): Set<String> {
    val names = mutableSetOf<String>()
    runCatching {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media.RELATIVE_PATH),
            "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?",
            arrayOf("$PHOTO_EDITOR_UPLOAD_FOLDER/%"),
            null
        )?.use { cursor ->
            val index = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            if (index < 0) return@use
            while (cursor.moveToNext()) {
                if (cursor.isNull(index)) continue
                val path = cursor.getString(index).orEmpty().trimEnd('/')
                val name = path.substringAfterLast('/')
                if (name.isNotBlank()) names += name
            }
        }
    }
    return names
}

/**
 * 사진들을 [targetPath] 폴더로 **그대로 복사**한다(원본 유지).
 *
 * 바이트를 그대로 흘려보내므로 EXIF·화질·회전 정보가 손실되지 않는다.
 * 한 장이 실패해도 나머지는 계속 복사하고, 실패 수와 첫 오류 문구를 돌려준다.
 */
internal fun copyPhotosToFolder(
    context: Context,
    entries: List<PhotoEntry>,
    targetPath: String
): AlbumCopyOutcome {
    if (entries.isEmpty()) return AlbumCopyOutcome(0, 0, null)
    val resolver = context.contentResolver
    var copied = 0
    var failed = 0
    var firstError: String? = null
    // 같은 폴더로 복사하는 사진끼리 이름이 겹치면 뒤에 번호를 붙인다(앨범 안 이름은 이미 겹치지 않는다).
    val occupied = mutableSetOf<String>()
    for (entry in entries) {
        try {
            val mime = resolver.getType(entry.uri) ?: "image/jpeg"
            val name = uniqueMediaFileName(entry.name.ifBlank { "photo.jpg" }, occupied)
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, targetPath)
                val taken = if (entry.dateTaken > 0L) entry.dateTaken else entry.date
                if (taken > 0L) put(MediaStore.Images.Media.DATE_TAKEN, taken)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val destination = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("복사할 위치를 만들지 못했습니다.")
            try {
                val input = resolver.openInputStream(entry.uri) ?: error("원본 파일을 읽지 못했습니다.")
                input.use { source ->
                    val output = resolver.openOutputStream(destination) ?: error("복사할 파일을 열지 못했습니다.")
                    output.use { source.copyTo(it) }
                }
                resolver.update(
                    destination,
                    ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                    null,
                    null
                )
                occupied += name
                copied++
            } catch (e: java.util.concurrent.CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { resolver.delete(destination, null, null) }
                throw e
            }
        } catch (e: java.util.concurrent.CancellationException) {
            // 작업이 취소되면 실패로 세지 않고 그대로 멈춘다.
            throw e
        } catch (e: Exception) {
            failed++
            if (firstError == null) firstError = e.message ?: "알 수 없는 오류"
        }
    }
    return AlbumCopyOutcome(copied, failed, firstError)
}

// ---------------------------------------------------------------------------
// 제자리 압축
// ---------------------------------------------------------------------------

internal data class PhotoCompressionResult(
    val uri: Uri,
    val beforeBytes: Long,
    val afterBytes: Long,
    val skipped: Boolean = false,
    val error: String? = null
) {
    val changed: Boolean get() = error == null && beforeBytes > afterBytes
}

/**
 * 사진 한 장을 [targetBytes] 이하로 압축해 같은 앨범에서 제자리 교체한다.
 *
 * - 이미 목표 이하이면 파일을 건드리지 않는다(skipped).
 * - EXIF 회전을 반영해 픽셀을 바로 세운 뒤 JPEG로 다시 인코딩한다.
 *   알파(투명)가 있는 사진은 흰 배경 위에 눌러 담는다(업로드용 사진에는 투명이 쓰이지 않는다).
 * - 촬영일시·GPS 등 메타데이터는 기존 파일에서 새 파일로 옮긴다(방향 태그는 제외 — 픽셀이 이미 바로 서 있다).
 *
 * IO 스레드에서 부른다(파일 읽기·쓰기와 MediaStore 갱신, DB 이력 갱신).
 */
internal suspend fun compressPhotoInPlace(
    context: Context,
    photo: PhotoEntry,
    targetBytes: Long,
    knownBytes: Long = 0L
): PhotoCompressionResult {
    val resolver = context.contentResolver
    val beforeBytes = if (knownBytes > 0L) knownBytes else queryPhotoSizeBytes(context, photo.uri)
    if (targetBytes <= 0L) {
        return PhotoCompressionResult(photo.uri, beforeBytes, beforeBytes, error = "목표 용량이 올바르지 않습니다.")
    }
    if (beforeBytes in 1..targetBytes) {
        return PhotoCompressionResult(photo.uri, beforeBytes, beforeBytes, skipped = true)
    }
    return runCatching {
        val bounds = readBitmapBounds(resolver, photo.uri) ?: error("사진 크기를 읽지 못했습니다.")
        val sample = sampleSizeFor(bounds.first, bounds.second)
        val decoded = decodeSampledBitmap(resolver, photo.uri, sample) ?: error("사진을 불러오지 못했습니다.")
        var upright = applyExifOrientation(decoded, readExifOrientation(resolver, photo.uri))
        if (upright.hasAlpha()) upright = flattenOnWhite(upright)
        val encoder = JpegEncoder(upright)
        try {
            val fitted = fitWithinTarget(targetBytes, upright.width, upright.height, encoder::encode)
                ?: error("목표 용량까지 줄이지 못했습니다.")
            val replaced = replacePhotoBytes(context, photo, fitted.bytes)
            PhotoCompressionResult(replaced, beforeBytes, fitted.bytes.size.toLong())
        } finally {
            encoder.release()
            if (!upright.isRecycled) upright.recycle()
        }
    }.getOrElse { error ->
        // 취소는 실패가 아니므로 그대로 던져 작업을 멈춘다.
        if (error is java.util.concurrent.CancellationException) throw error
        PhotoCompressionResult(photo.uri, beforeBytes, beforeBytes, error = error.message ?: "압축하지 못했습니다.")
    }
}

/** 한 해상도 안에서 품질만 바꿔 가며 인코딩하고, 확대·축소한 비트맵은 한 장만 들고 있는다. */
private class JpegEncoder(private val source: Bitmap) {
    private var cachedEdge = -1
    private var cached: Bitmap? = null

    fun encode(quality: Int, longEdge: Int): EncodedImage? {
        if (longEdge != cachedEdge) {
            release()
            cached = scaleToLongEdge(source, longEdge)
            cachedEdge = longEdge
        }
        val bitmap = cached ?: return null
        val bytes = ByteArrayOutputStream()
        return runCatching {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, bytes)) return null
            EncodedImage(quality, longEdge, bytes.toByteArray())
        }.getOrNull()
    }

    fun release() {
        cached?.let { if (it !== source && !it.isRecycled) it.recycle() }
        cached = null
        cachedEdge = -1
    }
}

private fun readBitmapBounds(resolver: ContentResolver, uri: Uri): Pair<Int, Int>? = runCatching {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    if (options.outWidth > 0 && options.outHeight > 0) options.outWidth to options.outHeight else null
}.getOrNull()

private fun decodeSampledBitmap(resolver: ContentResolver, uri: Uri, sampleSize: Int): Bitmap? = runCatching {
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}.getOrNull()

private fun readExifOrientation(resolver: ContentResolver, uri: Uri): Int = runCatching {
    resolver.openInputStream(uri)?.use { input -> ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        ?: ExifInterface.ORIENTATION_NORMAL
}.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

/** EXIF 방향을 픽셀에 반영한다(회전·뒤집기). 바뀐 비트맵을 돌려주고, 원본은 필요 없으면 정리한다. */
private fun applyExifOrientation(source: Bitmap, orientation: Int): Bitmap {
    val matrix = when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Matrix().apply { postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_180 -> Matrix().apply { postRotate(180f) }
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> Matrix().apply { postScale(1f, -1f) }
        ExifInterface.ORIENTATION_TRANSPOSE -> Matrix().apply { postRotate(90f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_90 -> Matrix().apply { postRotate(90f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> Matrix().apply { postRotate(-90f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_270 -> Matrix().apply { postRotate(-90f) }
        else -> return source
    }
    val rotated = runCatching {
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }.getOrNull() ?: return source
    if (rotated !== source && !source.isRecycled) source.recycle()
    return rotated
}

/** 투명 픽셀을 흰색으로 눌러 담는다(JPEG는 알파를 저장하지 않는다). */
private fun flattenOnWhite(source: Bitmap): Bitmap {
    val flattened = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(flattened)
    canvas.drawColor(android.graphics.Color.WHITE)
    canvas.drawBitmap(source, 0f, 0f, null)
    if (!source.isRecycled) source.recycle()
    return flattened
}

/** 긴 변이 [longEdge]가 되도록 줄인 비트맵(이미 작거나 같으면 원본 그대로). */
private fun scaleToLongEdge(source: Bitmap, longEdge: Int): Bitmap {
    val sourceLongEdge = max(source.width, source.height)
    if (longEdge <= 0 || sourceLongEdge <= longEdge) return source
    val ratio = longEdge.toFloat() / sourceLongEdge
    val width = (source.width * ratio).roundToInt().coerceAtLeast(1)
    val height = (source.height * ratio).roundToInt().coerceAtLeast(1)
    return runCatching { Bitmap.createScaledBitmap(source, width, height, true) }.getOrDefault(source)
}

/**
 * 압축 결과 바이트를 같은 앨범에 새 파일로 끝까지 쓴 뒤 기존 파일을 지워 제자리 교체한다.
 *
 * 재편집 저장과 같은 순서다: 새 파일 완성 → EXIF 옮김 → IS_PENDING 해제 → 기존 파일 삭제 → 이름 맞춤.
 * 기존 파일 삭제에 실패하면 새 파일도 지워 원래 상태로 되돌린다.
 */
private suspend fun replacePhotoBytes(
    context: Context,
    photo: PhotoEntry,
    bytes: ByteArray
): Uri {
    val resolver = context.contentResolver
    val oldName = photo.name.ifBlank { "photo.jpg" }
    val stem = oldName.substringBeforeLast('.', oldName)
    val isJpegName = oldName.endsWith(".jpg", true) || oldName.endsWith(".jpeg", true)
    val finalName = if (isJpegName) oldName else "$stem.jpg"
    val tempName = "${stem}_resize.jpg"
    val albumPath = photo.relativePath.ifBlank { PHOTO_EDITOR_UPLOAD_FOLDER }

    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, tempName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, albumPath)
        val taken = if (photo.dateTaken > 0L) photo.dateTaken else photo.date
        if (taken > 0L) put(MediaStore.Images.Media.DATE_TAKEN, taken)
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val output = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("압축한 사진을 저장할 위치를 만들지 못했습니다.")
    try {
        resolver.openOutputStream(output)?.use { stream -> stream.write(bytes) }
            ?: error("압축한 사진 파일을 열지 못했습니다.")
        // 촬영일시·기기·GPS는 기존 파일에서 옮긴다(방향·해상도 태그는 제외 — 픽셀이 이미 바로 서 있다).
        copyExifMetadata(resolver, photo.uri, output)
        // IS_PENDING을 풀면 MediaProvider가 파일을 다시 훑어 SIZE·WIDTH·HEIGHT를 새 값으로 채운다.
        resolver.update(
            output,
            ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
            null,
            null
        )
    } catch (e: Exception) {
        runCatching { resolver.delete(output, null, null) }
        throw e
    }

    // 새 파일이 완성된 뒤에만 기존 사진을 지운다. 지우지 못하면 새 파일도 지워 원래대로 돌린다.
    val deleted = runCatching { resolver.delete(photo.uri, null, null) }.getOrDefault(0)
    if (deleted <= 0) {
        runCatching { resolver.delete(output, null, null) }
        error("기존 사진을 교체하지 못했습니다.")
    }

    if (tempName != finalName) {
        runCatching {
            resolver.update(
                output,
                ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, finalName) },
                null,
                null
            )
        }
    }

    // 같은 URI의 내용이 바뀌었거나 URI가 바뀌었으니 목록 썸네일 캐시를 비운다.
    runCatching { ThumbnailLoader.invalidate(photo.uri) }
    runCatching { ThumbnailLoader.invalidate(output) }

    // 압축한 사진이 편집본이었다면 이력 행의 URI를 새 파일로 옮겨 재편집 연결을 유지한다.
    runCatching {
        val history = EditHistoryStore.findEditedPhoto(context, photo.uri.toString())
        if (history != null) {
            EditHistoryStore.replaceEditedCopy(
                context = context,
                oldEditedUri = photo.uri.toString(),
                newEditedUri = output.toString(),
                newDisplayName = finalName,
                newRelativePath = albumPath,
                editRecipeJson = history.editRecipeJson
            )
        }
    }

    return output
}
