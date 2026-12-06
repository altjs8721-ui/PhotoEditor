package com.photoeditor.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.photoeditor.app.data.BackupHistoryEntity
import com.photoeditor.app.data.EditHistoryStore
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class HistoryItem(val entry: BackupHistoryEntity, val uri: Uri?)
private data class Replacement(val name: String, val answer: CompletableDeferred<Boolean>)
private data class BackupProgress(val album: Int, val albums: Int, val photos: Int, val totalPhotos: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupScreen(
    albums: List<BackupAlbum>,
    initialPaths: Set<String>,
    startsOnHistory: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var historyTab by remember { mutableStateOf(startsOnHistory) }
    var selected by remember { mutableStateOf(initialPaths) }
    var history by remember { mutableStateOf<List<HistoryItem>?>(null) }
    var historyError by remember { mutableStateOf(false) }
    var reloadHistory by remember { mutableStateOf(0) }
    var plans by remember { mutableStateOf<Map<String, BackupPlan>>(emptyMap()) }
    var job by remember { mutableStateOf<Job?>(null) }
    var working by remember { mutableStateOf(false) }
    var replacement by remember { mutableStateOf<Replacement?>(null) }
    var progress by remember { mutableStateOf<BackupProgress?>(null) }
    var messages by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(historyTab, reloadHistory) {
        historyError = false
        try {
            val entries = withContext(Dispatchers.IO) { EditHistoryStore.readBackupHistory(context) }
            history = entries.map { HistoryItem(it, AlbumZipBackup.historyUri(context, it)) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("BackupScreen", "백업 이력을 읽지 못했습니다.", error)
            historyError = true
        }
    }

    LaunchedEffect(albums, selected) {
        val requested = albums.filter { it.path in selected }
        for (album in requested) {
            if (plans[album.path]?.album == album) continue
            try {
                plans = plans + (album.path to AlbumZipBackup.plan(context, album))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("BackupScreen", "백업할 앨범 정보를 읽지 못했습니다.", error)
                plans = plans - album.path
            }
        }
    }

    fun start() {
        val targets = albums.filter { it.path in selected }
        if (working || targets.isEmpty()) return
        if (targets.map { it.zipName.lowercase(java.util.Locale.ROOT) }.distinct().size != targets.size) {
            messages = listOf("같은 ZIP 이름이 되는 앨범이 있습니다. 해당 앨범은 하나씩 선택해 주세요.")
            return
        }

        working = true
        messages = emptyList()
        job = scope.launch {
            val results = mutableListOf<String>()
            // 실제로 ZIP 저장에 성공한 앨범들의 ZIP 이름. 끝난 뒤 토스트로 요약한다.
            val savedZips = mutableListOf<String>()
            try {
                for ((index, album) in targets.withIndex()) {
                    progress = BackupProgress(index + 1, targets.size, 0, album.photoUris.size)
                    try {
                        val plan = AlbumZipBackup.plan(context, album)
                        val existing = AlbumZipBackup.existing(context, album.zipName)
                        if (existing != null) {
                            val answer = CompletableDeferred<Boolean>()
                            replacement = Replacement(album.zipName, answer)
                            val confirmed = try { answer.await() } finally { replacement = null }
                            if (!confirmed) {
                                results.add("${album.name}: 건너뜀")
                                continue
                            }
                        }
                        val result = AlbumZipBackup.save(context, plan, existing) { count ->
                            progress = BackupProgress(index + 1, targets.size, count, plan.photos.size)
                        }
                        val details = buildList {
                            if (!result.historySaved) add("이력 기록 실패")
                            if (!result.previousCopyRemoved) add("이전 ZIP 사본 유지됨")
                        }
                        val note = if (details.isEmpty()) "" else " (${details.joinToString()})"
                        results.add("${album.zipName}: 저장 완료$note")
                        savedZips += album.zipName
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Log.w("BackupScreen", "ZIP 백업에 실패했습니다.", error)
                        results.add("${album.name}: 백업에 실패했습니다.")
                    }
                }
            } catch (cancelled: CancellationException) {
                results.add("남은 백업을 취소했습니다.")
                throw cancelled
            } finally {
                progress = null
                working = false
                job = null
                messages = results.toList()
                reloadHistory++
                if (savedZips.isNotEmpty()) {
                    val text = if (savedZips.size == 1) {
                        "백업 완료: ${savedZips.first()}"
                    } else "${savedZips.size}개 앨범 백업 저장 완료"
                    android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    BackHandler(enabled = working) {
        messages = listOf("작업을 멈추려면 백업 취소를 눌러 주세요.")
    }

    replacement?.let { request ->
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { request.answer.complete(false) },
            title = { Text("기존 ZIP을 교체할까요?") },
            text = { Text("${request.name}이 이미 있습니다. 새 ZIP이 완성되면 교체합니다.") },
            confirmButton = { TextButton(onClick = { request.answer.complete(true) }) { Text("교체") } },
            dismissButton = { TextButton(onClick = { request.answer.complete(false) }) { Text("취소") } }
        )
    }

    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = if (historyTab) 1 else 0) {
            Tab(selected = !historyTab, onClick = { historyTab = false }, text = { Text("백업 만들기") })
            Tab(selected = historyTab, onClick = { historyTab = true }, enabled = !working,
                text = { Text("백업 이력") })
        }
        if (historyTab) {
            BackupHistoryList(
                history = history,
                historyError = historyError,
                retry = { reloadHistory++ },
                open = { item, share ->
                    val uri = item.uri
                    if (uri != null && !launchZip(context, uri, share)) {
                        messages = listOf("ZIP을 열거나 공유할 앱을 찾을 수 없습니다.")
                    }
                },
                messages = messages
            )
        } else {
            val selectedCount = albums.count { it.path in selected }
            val albumListState = rememberLazyListState()
            FastScrollFrame(
                target = rememberFastScrollTarget(albumListState),
                modifier = Modifier.weight(1f)
            ) {
                LazyColumn(
                    state = albumListState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (albums.isEmpty()) {
                        item { Text("백업할 편집 앨범이 없습니다.", Modifier.padding(16.dp)) }
                    }
                    items(albums, key = { it.path }) { album ->
                        val checked = album.path in selected
                        val plan = plans[album.path]?.takeIf { it.album == album }
                        val latest = history?.firstOrNull { it.entry.albumRelativePath == album.path }
                        Row(
                            Modifier.fillMaxWidth().toggleable(
                                value = checked, enabled = !working, role = Role.Checkbox
                            ) { selected = if (it) selected + album.path else selected - album.path }
                                .padding(horizontal = CARD_PADDING_DP.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null, enabled = !working)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                // 앨범 제목은 카드·목록 제목 스펙(나눔바른고딕 13sp SemiBold)을 쓴다.
                                Text(album.name, color = Ink, style = SectionTitleStyle)
                                val bytes = plan?.let { " · ${formatBytes(it.totalBytes)}" }.orEmpty()
                                // .zip · N장 부제는 작고 연하게 줄이고, 줄 말 앞에 작은 folder-archive 아이콘을 붙인다.
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    LucideIcon("folder-archive", Modifier.size(14.dp), color = Muted)
                                    Text(
                                        "${album.zipName} · ${album.photoUris.size}장$bytes",
                                        color = Muted, fontSize = 12.sp
                                    )
                                }
                                if (latest != null) {
                                    val unchanged = latest.uri != null && plan?.signature == latest.entry.contentSignature
                                    val suffix = when {
                                        latest.uri == null -> " · 파일 없음"
                                        unchanged -> " · 변경 없음"
                                        else -> ""
                                    }
                                    Text(
                                        "마지막 백업 ${formatDate(latest.entry.backedUpAt)}$suffix",
                                        color = Muted, fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                    items(messages) { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                }
            }
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                progress?.let { value ->
                    Text("앨범 ${value.album}/${value.albums} · 사진 ${value.photos}/${value.totalPhotos}장")
                    LinearProgressIndicator(
                        progress = { value.photos.toFloat() / value.totalPhotos.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (working) {
                    TextButton(onClick = { job?.cancel() }, modifier = Modifier.align(Alignment.End)) {
                        Text("백업 취소")
                    }
                } else {
                    Button(onClick = ::start, enabled = selectedCount > 0, modifier = Modifier.align(Alignment.End)) {
                        Text(if (selectedCount > 0) "${selectedCount}개 앨범 백업" else "백업 시작")
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupHistoryList(
    history: List<HistoryItem>?,
    historyError: Boolean,
    retry: () -> Unit,
    open: (HistoryItem, Boolean) -> Unit,
    messages: List<String>
) {
    val listState = rememberLazyListState()
    FastScrollFrame(
        target = rememberFastScrollTarget(listState),
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                historyError -> item {
                    TextButton(onClick = retry) { Text("백업 이력을 읽지 못했습니다. 다시 확인") }
                }
                history == null -> item { Text("백업 이력을 불러오는 중입니다.", Modifier.padding(16.dp)) }
                history.isEmpty() -> item { Text("백업 이력이 없습니다.", Modifier.padding(16.dp)) }
                else -> items(history, key = { it.entry.id }) { item ->
                    val entry = item.entry
                    val hasFile = item.uri != null
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = CARD_PADDING_DP.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 왼쪽 옆: 백업 만들기 탭의 체크박스 자리(48dp 슬롭)와 가로 위치를 맞추고,
                        // 18.dp~20.dp 상태 아이콘을 세로 가운데에 둔다.
                        //  ZIP 남아 있음 = archive(올리브 Accent), ZIP 손실 = archive-x(회색 Muted).
                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            LucideIcon(
                                backupHistoryStatusIcon(hasFile),
                                Modifier.size(20.dp),
                                color = if (hasFile) Accent else Muted
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(entry.zipFileName, color = Ink, style = SectionTitleStyle)
                            Text(
                                "${formatDate(entry.backedUpAt)} · ${entry.photoCount}장 · ${formatBytes(entry.totalSizeBytes)}",
                                color = Muted, fontSize = 12.sp
                            )
                            if (hasFile) {
                                Row {
                                    TextButton(onClick = { open(item, false) }) { Text("열기") }
                                    TextButton(onClick = { open(item, true) }) { Text("공유") }
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
            items(messages) { Text(it, Modifier.padding(16.dp)) }
        }
    }
}

private fun formatDate(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

/**
 * 백업 이력 항목 왼쪽의 상태 아이콘.
 * ZIP 파일이 남아 있으면 `archive`, 파일이 없어졌으면 `archive-x`.
 */
internal fun backupHistoryStatusIcon(hasFile: Boolean): String = if (hasFile) "archive" else "archive-x"

/** 백업 ZIP이 저장되는 폴더(기본 저장소 Download/PhotoEditor/Backups)의 문서 ID. */
internal const val BACKUP_FOLDER_DOCUMENT_ID = "primary:Download/PhotoEditor/Backups"

/** 기기 파일 앱에서 폴더를 열 때 쓰는 document 디렉터리 MIME 타입. */
internal const val BACKUP_FOLDER_MIME = "vnd.android.document/directory"

/** 외부 저장소 문서 제공자(기기 파일 앱)의 authority. */
internal const val BACKUP_FOLDER_AUTHORITY = "com.android.externalstorage.documents"

/**
 * Download/PhotoEditor/Backups 폴더를 기기 파일 앱에서 열도록 시도한다.
 *
 * 1) 외부 저장소 문서 제공자의 디렉터리 URI(primary:Download/PhotoEditor/Backups)로 연다.
 * 2) 그 URI를 처리할 앱이 없으면 다운로드 목록(DownloadManager.ACTION_VIEW_DOWNLOADS)을 연다.
 * 3) 둘 다 실패하면 false를 돌려주고, 화면에서 안내 토스트를 띄운다.
 */
internal fun openBackupFolder(context: Context): Boolean {
    val folder = Intent(Intent.ACTION_VIEW)
        .setDataAndType(
            DocumentsContract.buildDocumentUri(BACKUP_FOLDER_AUTHORITY, BACKUP_FOLDER_DOCUMENT_ID),
            BACKUP_FOLDER_MIME
        )
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (runCatching { context.startActivity(folder) }.isSuccess) return true

    val downloads = Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(downloads) }.isSuccess
}

private fun launchZip(context: Context, uri: Uri, share: Boolean): Boolean {
    val intent = if (share) {
        Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
        }
    } else {
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/zip")
    }.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return runCatching { context.startActivity(Intent.createChooser(intent, null)) }.isSuccess
}
