package com.photoeditor.app

import android.Manifest
import android.location.Geocoder
import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.content.ContentUris
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.provider.OpenableColumns
import com.photoeditor.app.data.EditHistoryStore
import com.photoeditor.app.data.EditRecipeJson
import com.photoeditor.app.data.EditedPhotoEntity
import com.photoeditor.app.data.ORIGINAL_CLEANUP_EMPTY_MESSAGE
import com.photoeditor.app.data.PhotoStatus
import com.photoeditor.app.data.ReeditLoadPlan
import com.photoeditor.app.data.deleteEmptyAlbumFolders
import com.photoeditor.app.data.editFileExtension
import com.photoeditor.app.data.nextReeditAlbumName
import com.photoeditor.app.data.originalCleanupAlbumLabel
import com.photoeditor.app.data.originalCleanupSuccessMessage
import com.photoeditor.app.data.planCleanupCandidates
import com.photoeditor.app.data.planReeditLoad
import com.photoeditor.app.data.reeditOutputMime
import com.photoeditor.app.data.resolveCleanupPlan
import com.photoeditor.app.data.sweepEmptyAlbumFolders
import androidx.activity.ComponentActivity
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.photoeditor.app.ui.theme.PhotoEditorTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.exifinterface.media.ExifInterface

// 앱 전체 팔레트는 AppColors.kt(Ink·Muted·Accent·CanvasColor·SurfaceWarm·LineWarm…)에 있다.

internal data class PhotoEntry(
    val uri: Uri,
    val name: String,
    val date: Long,
    val relativePath: String = "",
    val dateTaken: Long = 0L,
    // 벤토 그리드가 사진의 실제 비율로 칸 높이를 정할 때 쓴다. MediaStore WIDTH/HEIGHT(값이 없으면 0).
    val width: Int = 0,
    val height: Int = 0,
    // 용량 조절 화면이 앨범 합계를 바로 보여 줄 수 있게 MediaStore SIZE를 들고 다닌다(모르면 0).
    val sizeBytes: Long = 0L
)

internal data class GalleryDateFilter(
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val months: Set<YearMonth> = emptySet(),
    val years: Set<Int> = emptySet()
) {
    fun matches(timestamp: Long): Boolean {
        if (timestamp <= 0L) return false
        val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        if (years.isNotEmpty()) return date.year in years
        if (months.isNotEmpty()) return YearMonth.from(date) in months
        val start = startDate ?: return true
        val end = endDate ?: start
        return !date.isBefore(start) && !date.isAfter(end)
    }

    fun description(): String = when {
        years.isNotEmpty() -> years.sorted().joinToString(", ") { "${it}년" }
        months.isNotEmpty() -> months.sorted().joinToString(", ") { "${it.year}년 ${it.monthValue}월" }
        startDate != null && endDate != null -> "$startDate ~ $endDate"
        startDate != null -> startDate.toString()
        else -> "전체 사진"
    }
}
private data class PhotoAlbum(val name: String, val relativePath: String, val photos: List<PhotoEntry>)
private data class TrashPhotoEntry(
    val uri: Uri,
    val name: String,
    val date: Long,
    val relativePath: String,
    val sizeBytes: Long,
    val expiresAt: Long
)
private data class TrashAlbum(
    val name: String,
    val relativePath: String,
    val photos: List<TrashPhotoEntry>
) {
    val sizeBytes: Long get() = photos.sumOf { it.sizeBytes }
    val earliestExpiry: Long get() = photos.map { it.expiresAt }.filter { it > 0L }.minOrNull() ?: 0L
}

// 복원 직후 목록. fromAlbum은 휴지통에서 앨범 묶음째 복원된 항목인지(앨범 탭),
// 낱장으로 복원된 항목인지(사진 탭)를 복원 시점 기준으로 기억한다.
private data class RestoredPhoto(val entry: TrashPhotoEntry, val fromAlbum: Boolean)

private data class RestoredLocation(
    val relativePath: String,
    val name: String,
    val photos: List<RestoredPhoto>
) {
    val fromAlbum: Boolean get() = photos.isNotEmpty() && photos.all { it.fromAlbum }
    val isGallery: Boolean get() = restoredLocationKind(relativePath) == "camera"
}

private data class RestoreOutcome(val count: Int, val photos: List<RestoredPhoto>)

private fun restoredLocationName(relativePath: String): String {
    val folder = relativePath.trimEnd('/').substringAfterLast('/')
    return if (relativePath.isBlank() || folder.isBlank()) "갤러리" else folder
}

private fun restoredLocationKind(relativePath: String): String = trashPhotoTypeIcon(relativePath)

private fun buildRestoredLocations(photos: List<RestoredPhoto>): List<RestoredLocation> {
    val order = mapOf("crop" to 0, "expand" to 1, "camera" to 2)
    return photos
        .groupBy { it.entry.relativePath }
        .map { (path, items) ->
            RestoredLocation(
                relativePath = path,
                name = restoredLocationName(path),
                photos = items.sortedByDescending { it.entry.date }
            )
        }
        .sortedWith(compareBy({ order[restoredLocationKind(it.relativePath)] ?: 3 }, { it.name }))
}

internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(Locale.getDefault(), "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

// ---------------------------------------------------------------------------
// 크게 보기 뷰어 보조 함수
// ---------------------------------------------------------------------------

/** 사진 파일의 해상도와 용량. 확인하지 못한 값은 0으로 둔다. */
private data class PhotoFileInfo(val width: Int, val height: Int, val sizeBytes: Long)

/**
 * 뷰어 상단 정보 줄. 예) "4000 × 3000 · 3.4 MB"
 * 확인할 수 없는 값은 임의의 수치 대신 안내 문구로 대신한다.
 */
internal fun photoInfoLabel(width: Int, height: Int, sizeBytes: Long): String {
    val resolution = if (width > 0 && height > 0) "$width × $height" else "해상도 확인 불가"
    val size = if (sizeBytes > 0L) formatBytes(sizeBytes) else "용량 확인 불가"
    return "$resolution · $size"
}

/**
 * MediaStore 항목에서 표시용 해상도와 파일 용량을 읽는다.
 * BitmapFactory가 읽지 못하는 포맷(HEIC/HEIF 등)은 ImageDecoder의 이미지 정보로 크기를 확인한다.
 */
private suspend fun readPhotoFileInfo(context: android.content.Context, uri: Uri): PhotoFileInfo =
    withContext(Dispatchers.IO) {
        var sizeBytes = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) sizeBytes = cursor.getLong(0)
            }
        }
        if (sizeBytes <= 0L) {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
                    sizeBytes = descriptor.length
                }
            }
        }
        var width = 0
        var height = 0
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeStream(input, null, options)
                width = options.outWidth
                height = options.outHeight
            }
        }
        if (width <= 0 || height <= 0) {
            runCatching {
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                    width = info.size.width
                    height = info.size.height
                    // 크기만 필요하므로 디코딩은 1px로 끝낸다.
                    decoder.setTargetSize(1, 1)
                }
            }
        }
        PhotoFileInfo(width, height, sizeBytes)
    }

private fun trashPhotoTypeIcon(relativePath: String): String {
    val path = relativePath.trim('/')
    return when {
        path.startsWith("Pictures/PhotoEditor/Upload/") || path == "Pictures/PhotoEditor/Upload" -> "expand"
        path == "Pictures/PhotoEditor" || path.startsWith("Pictures/PhotoEditor/") -> "crop"
        else -> "camera"
    }
}

private fun trashTypeLabel(relativePath: String): String = when (trashPhotoTypeIcon(relativePath)) {
    "expand" -> "용량"
    "crop" -> "편집"
    else -> "원본"
}

// 휴지통 필터 키(TRASH_FILTER_*)와 휴지통 탭 헤더는 TrashTabs.kt에 있다.

// 앨범 위치(최빈 도시) 계산 시 역지오코딩할 좌표 버킷의 최대 개수.
// 여행 사진이 수백 장이어도 Geocoder 호출은 이 값 이상 늘리지 않는다.
private const val MAX_ALBUM_LOCATION_BUCKETS = 8

// 앨범 병합 팝업은 최빈 도시 하나가 아니라 감지된 모든 도시를 칩으로 보여 준다.
// 그래도 Geocoder 호출이 무한정 늘지 않도록 상위 좌표 버킷 수를 12개로 제한한다.
private const val MAX_MERGE_LOCATION_BUCKETS = 12

private fun trashFilterMatches(relativePath: String, subFilter: String): Boolean = when (subFilter) {
    TRASH_FILTER_ORIGINAL -> trashPhotoTypeIcon(relativePath) == "camera"
    TRASH_FILTER_EDITED -> trashPhotoTypeIcon(relativePath) == "crop"
    TRASH_FILTER_COMPRESSED -> trashPhotoTypeIcon(relativePath) == "expand"
    else -> true
}

private fun trashExpiryLabel(expiresAt: Long): String {
    if (expiresAt <= 0L) return "만료일 미상"
    val remaining = expiresAt - System.currentTimeMillis()
    val days = ceil(remaining.coerceAtLeast(0L) / 86_400_000.0).toInt()
    return if (days <= 0) "오늘 만료" else "D-$days"
}

internal data class EditState(val rotation: Int = 0, val flipX: Boolean = false, val flipY: Boolean = false, val tiltDegrees: Float = 0f, val cropRatio: String? = null, val cropCircle: Boolean = false, val cropX: Float = 0f, val cropY: Float = 0f, val cropScale: Float = 1f, val cropContentScale: Float = 1f, val cropRect: CropRect? = null, val photoScale: Float = 1f, val photoX: Float = 0f, val photoY: Float = 0f) {
    val changed: Boolean get() = rotation != 0 || flipX || flipY || kotlin.math.abs(tiltDegrees) > 0.01f || cropRatio != null || cropCircle || cropRect != null || kotlin.math.abs(photoScale - 1f) > 0.0005f || kotlin.math.abs(photoX) > 0.0005f || kotlin.math.abs(photoY) > 0.0005f
}

/**
 * 자르기 화면에 넘길 '기준 사진'을 만들 때 쓰는 상태.
 *
 * 저장(applyTransforms)과 같은 함수로 회전·반전·기울기를 미리 구워 두되, 자르기 프레임·이동·확대
 * (cropCircle/cropX/cropY/cropScale/cropContentScale)는 CropEditor가 직접 다루므로 여기서는 비운다.
 *
 * cropRatio도 비운다. 기준 사진은 기울기가 있으면 '원본 비율(90° 회전 반영)의 기울기 최대 내접
 * 직사각형', 없으면 사진 전체로 한 번만 만들고, 자르기 화면에서 비율(1:1, 4:3, 16:9, 원형 등)을
 * 바꿔도 그 크기·가로세로가 변하지 않아야 한다. 비율을 기준 사진에 미리 구워 버리면 비율을 고를 때마다
 * 사진 자체가 그 비율로 다시 잘려 크기와 가로세로가 함께 늘었다 줄었다 한다.
 * (자르기 프레임 모양과 그 안에서 움직일 수 있는 영역만 CropEditor가 비율에 맞춰 바꾼다.)
 */
internal fun cropBaseStateForCrop(state: EditState): EditState = state.copy(
    cropRatio = null,
    cropCircle = false,
    cropX = 0f,
    cropY = 0f,
    cropScale = 1f,
    cropContentScale = 1f,
    cropRect = null
)

/** 편집 화면에서 시스템 뒤로가기를 눌렀을 때 할 일. */
internal enum class EditorExitAction {
    /** 현재 사진에 변경 사항이 없어 확인 없이 바로 편집을 끝낸다. */
    EXIT,
    /** 현재 사진의 변경 사항을 버릴지 물어본다. */
    CONFIRM,
    /** 저장 중에는 편집본이 깨지지 않도록 종료를 잠시 막는다. */
    BLOCK_WHILE_SAVING
}

internal fun editorExitAction(dirty: Boolean, saving: Boolean): EditorExitAction = when {
    saving -> EditorExitAction.BLOCK_WHILE_SAVING
    dirty -> EditorExitAction.CONFIRM
    else -> EditorExitAction.EXIT
}

/**
 * 한 번의 제스처(기울기 드래그·탭, 자르기 드래그)를 Undo 히스토리에 반영한 결과.
 *
 * 제스처 중에는 history[historyIndex]를 새 값으로 덮어쓰기만 하므로, 손을 떼는 시점에는
 * 제스처 직전 상태(start)를 히스토리에 다시 세워 두고 그 뒤에 마지막 값(finish)을 쌓아야
 * Undo가 정확히 한 단계만 되돌린다.
 *
 * @return (새 히스토리, 새 인덱스). 값이 바뀌지 않은 터치라면 null(히스토리 변화 없음).
 */
internal fun historyAfterGesture(
    history: List<EditState>,
    historyIndex: Int,
    start: EditState,
    finish: EditState
): Pair<List<EditState>, Int>? {
    if (historyIndex !in history.indices) return null
    if (finish == start) return null
    val next = history.take(historyIndex) + start + finish
    return next to next.lastIndex
}

/**
 * 탭 한 번처럼 새 상태를 히스토리 끝에 더하는 편집(대표적으로 기울기 초기화)을 반영한 결과.
 * 현재 상태와 같으면 아무것도 하지 않는다(Undo 스텝을 만들지 않는다).
 */
internal fun historyAfterEdit(
    history: List<EditState>,
    historyIndex: Int,
    next: EditState
): Pair<List<EditState>, Int>? {
    if (historyIndex !in history.indices) return null
    if (next == history[historyIndex]) return null
    val updated = history.take(historyIndex + 1) + next
    return updated to updated.lastIndex
}

/**
 * 반전 아이콘 좌우 도형의 수평 반전 배율(0.0 → 1.0 진행률).
 * 0에서 시작해 0.5에서 -1(좌우 도형이 자리를 바꿈), 1에서 다시 1로 돌아온다.
 */
internal fun flipMirrorScale(progress: Float): Float =
    kotlin.math.cos(progress.coerceIn(0f, 1f) * (2.0 * Math.PI)).toFloat()

private fun galleryReadPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun hasGalleryReadAccess(context: android.content.Context): Boolean {
    val permissions = galleryReadPermissions()
    return permissions.any {
        context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }
}

private fun hasFullGalleryReadAccess(context: android.content.Context): Boolean =
    if (Build.VERSION.SDK_INT >= 33) {
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
    } else {
        context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

/**
 * 모든 파일 접근 권한이 있을 때, 시스템 확인창 없이 MediaStore 행을 직접 휴지통으로 표시한다.
 *
 * MediaProvider(Android 11+)는 외부 앱이 넣은 DATE_EXPIRES를 지우고 IS_TRASHED 값만 보고
 * 만료 시각(기본 30일)을 스스로 계산한다(`FileUtils.computeDateExpires`). 그래서 DATE_EXPIRES는
 * 넣지 않고 IS_TRASHED = 1만 넣는다. 예외가 나거나 반영된 행이 0이면 그 항목만 실패로 돌려
 * 기존 시스템 확인창(createTrashRequest) 경로로 넘긴다.
 */
private suspend fun attemptTrashDirectly(
    context: android.content.Context,
    uris: List<Uri>
): List<DirectTrashAttempt<Uri>> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    // 모든 항목이 같은 값을 쓰므로 ContentValues는 한 번만 만든다(update는 값을 복사해 간다).
    val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_TRASHED, 1) }
    uris.map { uri ->
        try {
            DirectTrashAttempt(uri, updatedRows = resolver.update(uri, values, null, null))
        } catch (e: java.util.concurrent.CancellationException) {
            throw e
        } catch (e: Exception) {
            // SecurityException(정책상 거부), IllegalArgumentException(잘못된 열) 등은 실패로 모은다.
            DirectTrashAttempt(uri, updatedRows = 0, error = e)
        }
    }
}

private suspend fun queryDevicePhotos(context: android.content.Context): List<PhotoEntry> =
    withContext(Dispatchers.IO) {
        val result = mutableListOf<PhotoEntry>()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media.RELATIVE_PATH,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                MediaStore.MediaColumns.SIZE
            )
        } else {
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                MediaStore.MediaColumns.SIZE
            )
        }
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val takenColumn = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
            val pathColumn = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            val widthColumn = cursor.getColumnIndex(MediaStore.Images.Media.WIDTH)
            val heightColumn = cursor.getColumnIndex(MediaStore.Images.Media.HEIGHT)
            val sizeColumn = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn) ?: "사진"
                val addedDate = cursor.getLong(dateColumn) * 1000L
                val dateTaken = if (takenColumn >= 0 && !cursor.isNull(takenColumn)) cursor.getLong(takenColumn) else 0L
                val date = dateTaken.takeIf { it > 0L } ?: addedDate
                val width = if (widthColumn >= 0 && !cursor.isNull(widthColumn)) cursor.getInt(widthColumn) else 0
                val height = if (heightColumn >= 0 && !cursor.isNull(heightColumn)) cursor.getInt(heightColumn) else 0
                val sizeBytes = if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) cursor.getLong(sizeColumn) else 0L
                val uri = ContentUris.withAppendedId(collection, id)
                val relativePath = if (pathColumn >= 0 && !cursor.isNull(pathColumn)) cursor.getString(pathColumn).orEmpty() else ""
                // 편집 앨범 목록에서도 사용해야 하므로 앱 전용 사진도 조회 결과에 포함한다.
                // 일반 갤러리 화면에서만 별도로 제외한다.
                result.add(PhotoEntry(uri, name, date, relativePath, dateTaken, width, height, sizeBytes))
            }
        }
        result
    }

private suspend fun queryTrashedPhotos(context: android.content.Context): List<TrashPhotoEntry> =
    withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@withContext emptyList()
        val result = mutableListOf<TrashPhotoEntry>()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.RELATIVE_PATH,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_EXPIRES,
            MediaStore.MediaColumns.IS_TRASHED
        )
        val queryArgs = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }
        context.contentResolver.query(collection, projection, queryArgs, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val addedIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val takenIndex = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
            val pathIndex = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            val sizeIndex = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val expiresIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES)
            val trashedIndex = cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
            while (cursor.moveToNext()) {
                if (trashedIndex >= 0 && cursor.getInt(trashedIndex) != 1) continue
                val id = cursor.getLong(idIndex)
                val added = cursor.getLong(addedIndex) * 1000L
                val taken = if (takenIndex >= 0 && !cursor.isNull(takenIndex)) cursor.getLong(takenIndex) else 0L
                val expires = if (expiresIndex >= 0 && !cursor.isNull(expiresIndex)) cursor.getLong(expiresIndex) * 1000L else 0L
                result.add(
                    TrashPhotoEntry(
                        uri = ContentUris.withAppendedId(collection, id),
                        name = cursor.getString(nameIndex) ?: "사진",
                        date = taken.takeIf { it > 0L } ?: added,
                        relativePath = if (pathIndex >= 0 && !cursor.isNull(pathIndex)) cursor.getString(pathIndex).orEmpty() else "",
                        sizeBytes = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else 0L,
                        expiresAt = expires
                    )
                )
            }
        } ?: error("휴지통 조회 결과를 읽을 수 없습니다.")
        result.sortedByDescending { it.expiresAt }
    }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhotoEditorTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize()) {
                    PhotoEditorApp()
                    BackDiagOverlay()
                }
            }
        }
    }

    // 임시 진단(pe diag1): 관찰만 하고 소비는 하지 않는다. 반환값은 원래 그대로 super.
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            when (event.action) {
                android.view.KeyEvent.ACTION_DOWN -> BackDiagLog.add("KEY:BACK_DOWN")
                android.view.KeyEvent.ACTION_UP -> BackDiagLog.add("KEY:BACK_UP")
            }
        }
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        BackDiagLog.add("ON_BACK_PRESSED")
        super.onBackPressed()
    }
}

private const val PHOTO_EDITOR_FOLDER = "Pictures/PhotoEditor"
internal const val PHOTO_EDITOR_UPLOAD_FOLDER = "Pictures/PhotoEditor/Upload"

// 앱이 만드는 편집본·업로드본 폴더는 갤러리와 폴더 선택 목록에서 항상 제외한다.
private fun isPhotoEditorFolderPath(path: String): Boolean {
    val normalized = path.trim('/')
    return normalized == PHOTO_EDITOR_FOLDER || normalized.startsWith("$PHOTO_EDITOR_FOLDER/")
}

/**
 * 편집본을 담는 편집 앨범(업로드용 앨범 제외)인지.
 * 이 폴더의 사진은 앱이 만든 편집본이라, 편집 화면에 다시 올리면 재편집(제자리 수정)이다.
 */
private fun isReeditAlbumPath(relativePath: String?): Boolean {
    val normalized = relativePath?.trim('/') ?: return false
    return normalized.startsWith("$PHOTO_EDITOR_FOLDER/") &&
            normalized != PHOTO_EDITOR_UPLOAD_FOLDER &&
            !normalized.startsWith("$PHOTO_EDITOR_UPLOAD_FOLDER/")
}

private fun galleryFolderPath(relativePath: String): String = relativePath.trim('/')

// 표시할 폴더(화이트리스트) 방식: 선택된 폴더의 사진만 갤러리에 보인다.
private fun isGalleryVisiblePath(relativePath: String, visibleFolders: Set<String>): Boolean {
    val path = galleryFolderPath(relativePath)
    if (path.isEmpty() || isPhotoEditorFolderPath(path)) return false
    return path in visibleFolders
}

// ---------------------------------------------------------------------------
// 앨범 병합 보조 함수
// ---------------------------------------------------------------------------

/** RELATIVE_PATH에서 마지막 폴더 이름만 꺼낸다. */
internal fun albumFolderNameOf(relativePath: String): String =
    relativePath.trimEnd('/').substringAfterLast('/').ifBlank { "앨범" }

/**
 * 폴더명으로 쓸 이름을 정리한다.
 * 콤마(,), 물결(~), 공백, 괄호는 날짜 범위 표기에 필요하므로 그대로 두고,
 * 파일시스템이 금지하는 문자(/ \ : * ? " < > |)만 제거한다.
 */
internal fun sanitizeAlbumFolderName(name: String): String =
    name.trim().replace(Regex("[\\\\/:*?\"<>|]"), "").trim()

// 앨범 이름 안의 날짜 구간 표기("20261120-1124" / "2026-11-20").
private val ALBUM_DATE_RANGE_IN_NAME = Regex("[0-9]{4,8}-[0-9]{4,8}")

/**
 * 앨범명 필드에서 [token]을 지울 구간을 찾는다(없으면 null).
 * 날짜 구간("20261120-1124")의 한쪽 날짜만 눌렀을 때는 지우고 남은 반쪽이 날짜로 읽히지 않으므로
 * ("-1124") 구간 전체를 지운다.
 */
internal fun albumNameTokenRemovalRange(text: String, token: String): IntRange? {
    val index = text.indexOf(token)
    if (index < 0) return null
    val tokenEnd = index + token.length
    val range = ALBUM_DATE_RANGE_IN_NAME.findAll(text).firstOrNull { match ->
        match.range.first < tokenEnd && index <= match.range.last
    }
    return if (range != null && (range.range.first < index || tokenEnd <= range.range.last)) {
        range.range
    } else {
        index until tokenEnd
    }
}

// 앨범 이름(폴더명)에 쓰는 날짜 표기. 화면용 표기(yyyy.MM.dd 부제 등)와는 별개로,
// 폴더명은 "20261121" / "20261121-1122" / "20261231-20270102"처럼 하이픈을 뺀 숫자로 쓴다.
private val ALBUM_NAME_DAY_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)
private val ALBUM_NAME_MONTH_DAY_FORMATTER = DateTimeFormatter.ofPattern("MMdd", Locale.US)

/**
 * 앨범 이름에 넣는 하루짜리 날짜 표기. 예) 2026-11-24 → "20261124"
 */
internal fun albumDateName(date: LocalDate): String = ALBUM_NAME_DAY_FORMATTER.format(date)

/**
 * 앨범 이름에 넣는 날짜 범위 표기.
 * - 하루: "20261124"
 * - 시작·끝의 해가 같음: "20261121-1122" (끝 날짜는 월·일만)
 * - 해가 다름: "20261231-20270102" (끝 날짜도 연도까지)
 */
internal fun albumDateRangeName(dates: List<LocalDate>): String {
    val sorted = dates.distinct().sorted()
    if (sorted.isEmpty()) return ""
    val first = sorted.first()
    val last = sorted.last()
    if (first == last) return albumDateName(first)
    return if (first.year == last.year) {
        "${albumDateName(first)}-${ALBUM_NAME_MONTH_DAY_FORMATTER.format(last)}"
    } else {
        "${albumDateName(first)}-${albumDateName(last)}"
    }
}

/**
 * 고유 날짜를 오름차순으로 요약한다.
 * 연속된 날짜(하루 간격)는 한 구간으로 묶고, 떨어진 구간은 ", "로 잇는다.
 * 구간 표기는 [albumDateRangeName]과 같은 규칙(같은 해는 끝을 월·일로, 해가 다르면 연도까지)을 쓴다.
 * 예) [12-01, 12-02, 12-03] → "20261201-1203"
 *     [11-10, 12-03]         → "20261110, 20261203"
 *     [11-10, 12-01, 12-02]  → "20261110, 20261201-1202"
 *     [2026-12-31, 2027-01-01] → "20261231-20270102"
 */
internal fun summarizeAlbumDates(dates: List<LocalDate>): String {
    val sorted = dates.distinct().sorted()
    if (sorted.isEmpty()) return ""
    val parts = mutableListOf<String>()
    var rangeStart = sorted.first()
    var previous = rangeStart
    for (day in sorted.drop(1)) {
        if (day == previous.plusDays(1)) {
            previous = day
            continue
        }
        parts += albumDateRangeName(listOf(rangeStart, previous))
        rangeStart = day
        previous = day
    }
    parts += albumDateRangeName(listOf(rangeStart, previous))
    return parts.joinToString(", ")
}

/**
 * 병합 목표 폴더명을 정한다.
 * - 목표 이름이 이번 병합 대상 앨범 중 하나의 이름과 같으면 접미사 없이 그 폴더로 합친다.
 * - 병합 대상이 아닌 다른 앨범 이름과 겹칠 때만 " (2)", " (3)"을 붙인다.
 */
internal fun mergedAlbumFolderName(
    desired: String,
    selectedNames: Set<String>,
    otherNames: Set<String>
): String {
    val base = sanitizeAlbumFolderName(desired)
    if (base.isBlank()) return ""
    if (base in selectedNames) return base
    if (base !in otherNames) return base
    var suffix = 2
    while ("$base ($suffix)" in otherNames) suffix++
    return "$base ($suffix)"
}

/**
 * 같은 폴더로 사진을 옮길 때 파일명이 겹치면 확장자 앞에 _1, _2를 붙인다.
 * 예) IMG_0001.jpg → IMG_0001_1.jpg
 */
internal fun uniqueMediaFileName(name: String, occupied: Set<String>): String {
    if (name !in occupied) return name
    val dot = name.lastIndexOf('.')
    val stem = if (dot > 0) name.substring(0, dot) else name
    val extension = if (dot > 0) name.substring(dot) else ""
    var index = 1
    while ("${stem}_$index$extension" in occupied) index++
    return "${stem}_$index$extension"
}

private data class AlbumMergeOutcome(val moved: Int, val failed: Int, val error: String?)

/**
 * MediaStore의 RELATIVE_PATH를 바꿔 사진을 목표 앨범 폴더로 실제 이동한다.
 * 앱이 만든 사진은 추가 권한 없이 이동되지만, 다른 앱이 만든 사진은 시스템 확인이
 * 필요해 SecurityException이 날 수 있으므로 실패로 세고 안내 문구를 돌려준다.
 */
private fun movePhotosToAlbum(
    resolver: android.content.ContentResolver,
    moves: List<Pair<Uri, String>>,
    targetPath: String,
    occupiedNames: MutableSet<String>
): AlbumMergeOutcome {
    if (moves.isEmpty()) return AlbumMergeOutcome(0, 0, null)
    var moved = 0
    var failed = 0
    var firstError: String? = null
    for ((uri, currentName) in moves) {
        val finalName = uniqueMediaFileName(currentName, occupiedNames)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.RELATIVE_PATH, targetPath)
            if (finalName != currentName) put(MediaStore.Images.Media.DISPLAY_NAME, finalName)
        }
        try {
            val rows = resolver.update(uri, values, null, null)
            if (rows > 0) {
                moved++
                occupiedNames += finalName
            } else {
                failed++
                if (firstError == null) firstError = "사진 항목을 찾지 못했습니다."
            }
        } catch (e: SecurityException) {
            failed++
            if (firstError == null) firstError = "다른 앱이 만든 사진은 이 앱에서 옮길 수 없습니다."
        } catch (e: Exception) {
            failed++
            if (firstError == null) firstError = e.message ?: "알 수 없는 오류"
        }
    }
    return AlbumMergeOutcome(moved, failed, firstError)
}

/**
 * 사진들의 촬영일(ms)을 모은다. 우선순위: MediaStore DATE_TAKEN → EXIF 촬영일시.
 * DATE_ADDED는 파일이 기기에 추가된 날짜이므로 촬영일로 쓰지 않는다.
 */
private fun captureDateMillis(
    resolver: android.content.ContentResolver,
    entries: List<PhotoEntry>
): List<Long> {
    val dates = mutableListOf<Long>()
    for (entry in entries) {
        if (entry.dateTaken > 0L) {
            dates += entry.dateTaken
            continue
        }
        runCatching {
            resolver.openInputStream(entry.uri)?.use { input ->
                val exif = ExifInterface(input)
                val rawDate = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                if (rawDate.isNullOrBlank()) null
                else SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
                    .parse(rawDate)?.time
            }
        }.getOrNull()?.let { if (it > 0L) dates += it }
    }
    return dates
}

/**
 * 역지오코딩 결과에서 앨범 추천 칩에 쓰는 값만 골라 담는다(단위 테스트용).
 */
internal data class AlbumPlace(
    val countryCode: String?,
    val countryName: String?,
    val adminArea: String?,
    val subAdminArea: String?,
    val locality: String?
)

/** 앨범 추천 위치 칩 하나. isCountry가 true면 해외 사진의 국가명 칩이다. */
internal data class AlbumLocationLabel(val name: String, val isCountry: Boolean = false)

/** 국가 코드가 KR이거나 없을 때 국내 사진으로 본다(기존 동작 유지). */
internal fun isDomesticAlbumPlace(place: AlbumPlace): Boolean =
    place.countryCode.isNullOrBlank() || place.countryCode.equals("KR", ignoreCase = true)

/**
 * 한 좌표에서 앨범 추천 칩에 올릴 지명.
 * - 국내: 시/구/군 하나(locality → subAdminArea → adminArea → countryName).
 * - 해외: 국가명과 시/도(adminArea, 비어 있으면 subAdminArea)를 함께 쓴다.
 *   마을·면·동네 단위(locality)는 넣지 않는다(해외에서 자잘한 동네 칩이 잔뜩 뜨던 원인).
 */
internal fun albumLocationLabels(place: AlbumPlace): List<AlbumLocationLabel> {
    fun clean(value: String?): String? = value?.trim()?.takeIf { it.isNotEmpty() }
    if (isDomesticAlbumPlace(place)) {
        val local = clean(place.locality)
            ?: clean(place.subAdminArea)
            ?: clean(place.adminArea)
            ?: clean(place.countryName)
        return listOfNotNull(local).map { AlbumLocationLabel(it) }
    }
    val country = clean(place.countryName)
    val region = clean(place.adminArea) ?: clean(place.subAdminArea)
    return buildList {
        if (country != null) add(AlbumLocationLabel(country, isCountry = true))
        if (region != null && region != country) add(AlbumLocationLabel(region))
    }
}

/**
 * 좌표 구간별 (추천 칩, 사진 수)를 합쳐 최종 칩 목록을 만든다.
 * 해외 국가명은 항상 맨 앞에 두고, 그 뒤에 사진이 많은 시/도 순으로 잇는다(같으면 먼저 나온 순).
 * 예) [(대만, 40), (화롄현, 25), (이란현, 15)] → [대만, 화롄현, 이란현]
 */
internal fun aggregateAlbumLocationChips(buckets: List<Pair<List<AlbumLocationLabel>, Int>>): List<String> {
    val counts = LinkedHashMap<String, Int>()
    val countryNames = HashSet<String>()
    for ((labels, count) in buckets) {
        for (label in labels) {
            if (label.name.isBlank()) continue
            counts[label.name] = (counts[label.name] ?: 0) + count
            if (label.isCountry) countryNames += label.name
        }
    }
    return counts.entries
        .sortedWith(
            compareByDescending<Map.Entry<String, Int>> { it.key in countryNames }
                .thenByDescending { it.value }
        )
        .map { it.key }
}

/**
 * 사진들의 EXIF GPS를 약 1km 버킷으로 묶어 사진 수를 세고, 사진이 많은 상위 버킷만
 * 역지오코딩해 위치 칩 후보를 사진 수 많은 순으로 돌려준다.
 * 한국어 지명으로 조회하고, 국내는 시/구/군 하나, 해외는 국가명과 시/도 단위로 추린다.
 * Geocoder는 네트워크/시스템 호출이라 버킷 수(limit) 이상 부르지 않는다.
 */
private fun detectAlbumCities(
    context: android.content.Context,
    entries: List<PhotoEntry>,
    limit: Int
): List<String> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
    if (!Geocoder.isPresent()) return emptyList()
    val resolver = context.contentResolver
    val bucketCounts = HashMap<Pair<Int, Int>, Int>()
    for (entry in entries) {
        val coordinate: FloatArray = runCatching {
            val originalUri = MediaStore.setRequireOriginal(entry.uri)
            resolver.openInputStream(originalUri)?.use { input ->
                val exif = ExifInterface(input)
                val latLong = FloatArray(2)
                if (exif.getLatLong(latLong)) latLong else null
            }
        }.getOrNull() ?: continue
        val key = (coordinate[0].toDouble() * 100).roundToInt() to
                (coordinate[1].toDouble() * 100).roundToInt()
        bucketCounts[key] = (bucketCounts[key] ?: 0) + 1
    }
    if (bucketCounts.isEmpty()) return emptyList()

    val topBuckets = bucketCounts.entries
        .sortedWith(
            compareByDescending<Map.Entry<Pair<Int, Int>, Int>> { it.value }
                .thenBy { it.key.first }
                .thenBy { it.key.second }
        )
        .take(limit)

    // 대만·일본·중국 지명도 한국어로 돌려주므로 한국어를 먼저 쓴다.
    // 기기 기본 로케일이 한국어가 아니면, 한국어 결과가 비었을 때를 위해 한 번 더 시도한다.
    val locales = if (Locale.getDefault().language == Locale.KOREA.language) {
        listOf(Locale.KOREA)
    } else {
        listOf(Locale.KOREA, Locale.getDefault())
    }
    val geocoders = locales.mapNotNull { locale ->
        runCatching { Geocoder(context, locale) }.getOrNull()
    }
    if (geocoders.isEmpty()) return emptyList()
    val buckets = ArrayList<Pair<List<AlbumLocationLabel>, Int>>()
    for ((bucket, count) in topBuckets) {
        val place = geocodeAlbumPlace(geocoders, bucket.first / 100.0, bucket.second / 100.0) ?: continue
        val labels = albumLocationLabels(place)
        if (labels.isNotEmpty()) buckets += labels to count
    }
    return aggregateAlbumLocationChips(buckets)
}

/** 한국어 지명으로 역지오코딩하고, 결과가 비면 다음 로케일로 한 번 더 본다. */
private fun geocodeAlbumPlace(geocoders: List<Geocoder>, latitude: Double, longitude: Double): AlbumPlace? {
    for (geocoder in geocoders) {
        val place = runCatching {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
        }.getOrNull() ?: continue
        val albumPlace = AlbumPlace(
            countryCode = place.countryCode,
            countryName = place.countryName,
            adminArea = place.adminArea,
            subAdminArea = place.subAdminArea,
            locality = place.locality
        )
        if (albumLocationLabels(albumPlace).isNotEmpty()) return albumPlace
    }
    return null
}

@Composable
private fun PhotoEditorApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photos = remember { mutableStateListOf<PhotoEntry>() }
    val selected = remember { mutableStateListOf<Uri>() }
    val galleryPrefs = remember(context) { context.getSharedPreferences("gallery_visibility", android.content.Context.MODE_PRIVATE) }
    // 사진 즐겨찾기(하트). 앱을 껐다 켜도 유지되게 SharedPreferences에 바로 남긴다.
    val favoriteStore = remember(context) {
        FavoritePhotoStore(
            SharedPrefsFavoriteStorage(
                context.getSharedPreferences(FAVORITES_PREFS_NAME, android.content.Context.MODE_PRIVATE)
            )
        )
    }
    var favoriteUris by remember { mutableStateOf(favoriteStore.uris()) }
    fun updateFavorites(next: Set<String>) {
        if (next == favoriteUris) return
        favoriteUris = next
        favoriteStore.save(next)
    }
    fun toggleFavoritePhotos(uris: List<Uri>) {
        updateFavorites(toggleFavorites(favoriteUris, uris.map { it.toString() }))
    }
    fun toggleSingleFavorite(photo: PhotoEntry) {
        updateFavorites(toggleFavorites(favoriteUris, listOf(photo.uri.toString())))
    }
    var visibleFolders by remember { mutableStateOf(galleryPrefs.getStringSet("visible_folders", emptySet()).orEmpty().toSet()) }
    var visibleFoldersInitialized by remember { mutableStateOf(galleryPrefs.getBoolean("visible_folders_initialized", false)) }
    fun toggleVisibleFolder(path: String) {
        val normalized = galleryFolderPath(path)
        if (normalized.isEmpty() || isPhotoEditorFolderPath(normalized)) return
        val next = if (normalized in visibleFolders) visibleFolders - normalized else visibleFolders + normalized
        visibleFolders = next
        visibleFoldersInitialized = true
        galleryPrefs.edit()
            .putStringSet("visible_folders", next)
            .putBoolean("visible_folders_initialized", true)
            .apply()
        // 표시 대상에서 빠진 폴더의 사진은 선택 상태에서도 제거한다.
        selected.removeAll { uri -> photos.any { it.uri == uri && !isGalleryVisiblePath(it.relativePath, next) } }
    }
    var screen by remember { mutableStateOf("home") } // home, gallery, editAlbums, uploadAlbums, albumPhotos, backup, trash, trashAlbumPhotos, restoredPreview
    // Track the previous screen so leaving either album list always clears its management selection.
    var previousScreen by remember { mutableStateOf(screen) }
    var activeAlbum by remember { mutableStateOf<PhotoAlbum?>(null) }
    var activeTrashAlbumPath by remember { mutableStateOf<String?>(null) }
    val trashedPhotos = remember { mutableStateListOf<TrashPhotoEntry>() }
    val trashPrefs = remember(context) { context.getSharedPreferences("trash_management", android.content.Context.MODE_PRIVATE) }
    var deletedAlbumPaths by remember { mutableStateOf(trashPrefs.getStringSet("deleted_album_paths", emptySet()).orEmpty().toSet()) }
    fun persistDeletedAlbumPaths(paths: Set<String>) {
        if (paths == deletedAlbumPaths) return
        deletedAlbumPaths = paths.toSet()
        trashPrefs.edit().putStringSet("deleted_album_paths", paths.toSet()).apply()
    }
    var pendingAlbumTrashUris by remember { mutableStateOf<Map<String, Set<Uri>>>(emptyMap()) }
    var trashRefreshGeneration by remember { mutableIntStateOf(0) }
    var trashLoading by remember { mutableStateOf(false) }
    var trashTab by remember { mutableStateOf("all") }
    var trashSubFilter by remember { mutableStateOf(TRASH_FILTER_ALL) }
    val selectedTrashUris = remember { mutableStateListOf<Uri>() }
    var hasAllFilesAccess by remember {
        mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager())
    }
    var pendingOpenTrash by remember { mutableStateOf(false) }
    var selectedTrashPhoto by remember { mutableStateOf<TrashPhotoEntry?>(null) }
    var showTrashPhotoDialog by remember { mutableStateOf(false) }
    var showPermanentDeleteDialog by remember { mutableStateOf(false) }
    var pendingPermanentDeleteUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingPermanentDeleteLabel by remember { mutableStateOf("사진") }
    var pendingPermanentDeleteBytes by remember { mutableStateOf(0L) }
    var pendingPermanentDeleteCount by remember { mutableIntStateOf(0) }
    var permanentDeleteBatches by remember { mutableStateOf<List<List<Uri>>>(emptyList()) }
    var permanentDeleteBatchIndex by remember { mutableIntStateOf(0) }
    var restoreBatches by remember { mutableStateOf<List<List<Uri>>>(emptyList()) }
    var restoreBatchIndex by remember { mutableIntStateOf(0) }
    // 복원 직후 [바로보기] 스낵바와 "복원된 항목" 임시 화면에서 쓸 복원 결과를 기억한다.
    val restoreSnackbarHost = remember { SnackbarHostState() }
    var pendingRestorePhotos by remember { mutableStateOf<List<RestoredPhoto>>(emptyList()) }
    var pendingRestoreCount by remember { mutableIntStateOf(0) }
    var restoredPhotos by remember { mutableStateOf<List<RestoredPhoto>>(emptyList()) }
    var restoredPreviewTab by remember { mutableStateOf("all") }
    var restoredPreviewFilter by remember { mutableStateOf(TRASH_FILTER_ALL) }
    var restoredRetrashedUris by remember { mutableStateOf<Set<Uri>>(emptySet()) }
    // "복원된 항목"에서 ‹로 돌아갈 화면(휴지통 / 휴지통 앨범 상세)
    var restoredOriginScreen by remember { mutableStateOf("trash") }
    var selectedRestoredPhoto by remember { mutableStateOf<RestoredPhoto?>(null) }
    var showRestoredPhotoDialog by remember { mutableStateOf(false) }
    var moveToTrashBatches by remember { mutableStateOf<List<List<Uri>>>(emptyList()) }
    var moveToTrashBatchIndex by remember { mutableIntStateOf(0) }
    var advanceEditorAfterTrash by remember { mutableStateOf(false) }
    var clearAlbumSelectionAfterTrash by remember { mutableStateOf(false) }
    // 원본 정리는 "원본" URI만 옮기므로 편집본 이력 상태를 건드리지 않는다(편집본은 계속 ACTIVE).
    var skipEditStatusAfterTrash by remember { mutableStateOf(false) }
    var trashSuccessMessage by remember { mutableStateOf<String?>(null) }
    // 휴지통 이동이 진행 중인지(직접 이동 중이거나 시스템 확인창을 기다리는 중).
    // 진행 중에는 refreshTrash()가 "삭제된 앨범" 기록을 정리하지 않게 막는다.
    var trashRequestInFlight by remember { mutableStateOf(false) }
    var editorQueue by remember { mutableStateOf<List<PhotoEntry>>(emptyList()) }
    var editorIndex by remember { mutableIntStateOf(0) }
    var activeEditAlbumPath by remember { mutableStateOf<String?>(null) }
    // 재편집 모드: 편집 큐의 사진들이 "이미 편집 앨범에 있는 편집본"이다.
    // 앨범명을 묻지 않고, [저장]은 새 편집본을 만들지 않고 그 편집본 파일만 교체한다.
    var editorReeditMode by remember { mutableStateOf(false) }
    var pendingAlbumName by remember { mutableStateOf("") }
    var pendingAlbumNameField by remember { mutableStateOf(TextFieldValue("")) }
    var pendingAlbumDateLabel by remember { mutableStateOf("") }
    var pendingAlbumLocationLabel by remember { mutableStateOf("위치 정보 없음") }
    var pendingQueueForAlbum by remember { mutableStateOf<List<PhotoEntry>>(emptyList()) }
    var showNewAlbumDialog by remember { mutableStateOf(false) }
    var albumManagementMode by remember { mutableStateOf(false) }
    val selectedAlbumPaths = remember { mutableStateListOf<String>() }
    // 앨범 상세(albumPhotos)에서 길게 눌러 드래그하거나 탭해 고른 사진들.
    val albumSelectedUris = remember { mutableStateListOf<Uri>() }
    var showRenameAlbumDialog by remember { mutableStateOf(false) }
    var renameAlbumName by remember { mutableStateOf("") }
    var renameAlbumNameField by remember { mutableStateOf(TextFieldValue("")) }
    var renameAlbumLocationLabel by remember { mutableStateOf("위치 정보 없음") }
    var renameAlbumDateLabel by remember { mutableStateOf("") }
    // 앨범 병합: 선택한 앨범 경로를 따로 기억해 두어야 팝업을 여는 도중 선택이 풀려도 유지된다.
    var showMergeAlbumsDialog by remember { mutableStateOf(false) }
    var mergeAlbumPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var mergeAlbumIsUpload by remember { mutableStateOf(false) }
    var mergeAlbumNameField by remember { mutableStateOf(TextFieldValue("")) }
    var mergeAlbumNameError by remember { mutableStateOf<String?>(null) }
    var mergeAlbumDateChips by remember { mutableStateOf<List<String>>(emptyList()) }
    var mergeAlbumDateHint by remember { mutableStateOf("날짜 확인 중...") }
    var mergeAlbumLocationChips by remember { mutableStateOf<List<String>>(emptyList()) }
    var mergeAlbumLocationHint by remember { mutableStateOf("위치 확인 중...") }
    var mergeInProgress by remember { mutableStateOf(false) }
    var showDeleteAlbumDialog by remember { mutableStateOf(false) }
    // 앨범 사진 목록(albumPhotos) 우상단 ⋮ [삭제]에서 띄우는 확인 팝업.
    var showDeleteSelectedPhotosDialog by remember { mutableStateOf(false) }
    // 재편집 [새 앨범] 이름 입력 팝업의 날짜·위치 추천 칩(기존 새 앨범 팝업과 같은 형식).
    var reeditAlbumDateLabel by remember { mutableStateOf("") }
    var reeditAlbumLocationLabel by remember { mutableStateOf("위치 정보 없음") }
    // 편집 앨범 상단 ⋮ 더보기 메뉴 팝업
    var showAlbumOverflowMenu by remember { mutableStateOf(false) }
    // 앨범 사진 목록(albumPhotos) 상단 ⋮ 더보기 메뉴 팝업. 하단에서 걷어낸 [삭제]가 여기로 올라왔다.
    var showAlbumPhotoOverflowMenu by remember { mutableStateOf(false) }
    var backupInitialPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var backupStartsOnHistory by remember { mutableStateOf(false) }
    // 용량 조절: `용량 조절` 앨범에서 길게 눌러 [용량 조절]을 누르면 뜨는 설정 팝업과 압축 진행 상태.
    var showResizeDialog by remember { mutableStateOf(false) }
    var resizeAlbumPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var resizeBasis by remember { mutableStateOf(ResizeBasis.TOTAL) }
    var resizePresetMb by remember { mutableStateOf<Int?>(TOTAL_TARGET_PRESETS_MB[1]) }
    var resizeCustomMb by remember { mutableStateOf("") }
    var resizePhotoCount by remember { mutableIntStateOf(0) }
    var resizeTotalBytes by remember { mutableStateOf(0L) }
    var resizeRunning by remember { mutableStateOf(false) }
    // (처리한 장수, 전체 장수). 진행 팝업의 "압축 중... (3/12)"에 쓴다.
    var resizeProgress by remember { mutableStateOf(0 to 0) }
    // 용량 조절 앨범별 "압축 전 용량·압축 완료 여부"를 기기에 남긴다(앱을 껐다 켜도 카드에 그대로 보이게).
    val resizeStateStore = remember(context) {
        ResizeAlbumStateStore(
            SharedPrefsResizeAlbumStateStorage(
                context.getSharedPreferences(RESIZE_STATE_PREFS_NAME, android.content.Context.MODE_PRIVATE)
            )
        )
    }
    // 저장된 압축 상태를 다시 읽어야 할 때 올린다(압축 완료·앨범 병합·기록 정리).
    var resizeStateVersion by remember { mutableIntStateOf(0) }
    // 원본 정리: 확인 팝업에 필요한 값을 미리 계산해 둔다.
    var showCleanupOriginalsDialog by remember { mutableStateOf(false) }
    var cleanupLoading by remember { mutableStateOf(false) }
    var cleanupAlbumLabel by remember { mutableStateOf("") }
    var cleanupKeptCount by remember { mutableIntStateOf(0) }
    var cleanupTargetUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var cleanupTargetBytes by remember { mutableStateOf(0L) }
    var showExitDialog by remember { mutableStateOf(false) }
    // 편집 화면의 현재 사진에 변경 사항이 있는지, 저장이 진행 중인지.
    // 시스템 뒤로가기에서 확인 팝업 없이 나갈지 판단하는 데 쓴다.
    var editorDirty by remember { mutableStateOf(false) }
    var editorSaving by remember { mutableStateOf(false) }
    // albumPhotos 썸네일을 탭하면 여는 전체 화면 크게 보기 뷰어
    var showAlbumPhotoViewer by remember { mutableStateOf(false) }
    var albumViewerStartIndex by remember { mutableIntStateOf(0) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showGalleryCalendar by remember { mutableStateOf(false) }
    var galleryDateFilter by remember { mutableStateOf<GalleryDateFilter?>(null) }
    var loading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var pullDistance by remember { mutableFloatStateOf(0f) }
    // 에디토리얼 벤토 그리드는 밴드(가로 한 줄) 단위 LazyColumn으로 그린다.
    val galleryListState = rememberLazyListState()
    val density = LocalDensity.current
    val refreshThreshold = with(density) { 72.dp.toPx() }
    // Declare permission state before the nested-scroll connection captures it.
    var hasGalleryAccess by remember { mutableStateOf(hasGalleryReadAccess(context)) }
    var hasFullGalleryAccess by remember { mutableStateOf(hasFullGalleryReadAccess(context)) }

    val pullRefreshConnection = remember(hasGalleryAccess, refreshing, refreshThreshold) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (hasGalleryAccess && !refreshing && galleryListState.firstVisibleItemIndex == 0 && galleryListState.firstVisibleItemScrollOffset == 0 && available.y > 0f) {
                    pullDistance = (pullDistance + available.y).coerceAtMost(refreshThreshold * 1.5f)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                val shouldRefresh = pullDistance >= refreshThreshold && hasGalleryAccess && !refreshing
                pullDistance = 0f
                if (shouldRefresh) {
                    scope.launch {
                        refreshing = true
                        val found = queryDevicePhotos(context)
                        photos.clear()
                        photos.addAll(found)
                        refreshing = false
                    }
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasGalleryAccess = hasGalleryReadAccess(context)
        hasFullGalleryAccess = hasFullGalleryReadAccess(context)
    }

    fun toggleAlbumNameToken(value: TextFieldValue, token: String): TextFieldValue {
        if (token.isBlank()) return value
        val text = value.text
        val removal = albumNameTokenRemovalRange(text, token)
        if (removal != null) {
            val before = text.substring(0, removal.first).trimEnd()
            val after = text.substring(removal.last + 1).trimStart()
            val updated = listOf(before, after).filter { it.isNotBlank() }.joinToString(" ")
            val cursor = if (after.isNotBlank()) before.length + 1 else before.length
            return TextFieldValue(updated, selection = TextRange(cursor.coerceIn(0, updated.length)))
        }
        val start = value.selection.start.coerceIn(0, text.length)
        val end = value.selection.end.coerceIn(start, text.length)
        val before = text.substring(0, start)
        val after = text.substring(end)
        val prefix = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
        val suffix = if (after.isNotEmpty() && !after.first().isWhitespace()) " " else ""
        val inserted = prefix + token + suffix
        val updated = before + inserted + after
        return TextFieldValue(updated, selection = TextRange(before.length + inserted.length))
    }

    // 새 앨범·이름 변경 팝업의 날짜 추천 문자열을 만든다.
    // 두 값(폴더명 기본값, 날짜 칩 문구) 모두 앨범 이름에 그대로 들어가는 표기라
    // "20261121-1122"처럼 같은 문자열을 쓴다(칩을 누르면 필드에 이 문자열이 들어간다).
    suspend fun resolveAlbumDateInfo(entries: List<PhotoEntry>): Pair<String, String> =
        withContext(Dispatchers.IO) {
            // 우선순위: MediaStore DATE_TAKEN → EXIF 촬영일시.
            // DATE_ADDED는 파일이 기기에 추가된 날짜이므로 촬영일로 오인하지 않는다.
            val dates = captureDateMillis(context.contentResolver, entries).sorted()

            if (dates.isEmpty()) return@withContext "새 편집 앨범" to "촬영 날짜 정보 없음"
            val localDates = dates.map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
            val dateName = albumDateRangeName(localDates)
            dateName to dateName
        }

    suspend fun resolveAlbumLocation(entries: List<PhotoEntry>): String =
        withContext(Dispatchers.IO) {
            // 앨범명에 쓸 도시 하나만 필요할 때는 상위 8개 좌표 버킷만 조회한다(기존과 동일).
            detectAlbumCities(context, entries, MAX_ALBUM_LOCATION_BUCKETS).firstOrNull() ?: "위치 정보 없음"
        }

    suspend fun showAlbumSetup(queue: List<PhotoEntry>) {
        editorQueue = queue
        editorIndex = 0
        // 갤러리에서 고른 사진을 새 편집 앨범으로 만드는 흐름은 재편집이 아니다.
        editorReeditMode = false
        val (name, dateLabel) = resolveAlbumDateInfo(queue)
        pendingAlbumName = name
        pendingAlbumNameField = TextFieldValue(name, selection = TextRange(name.length))
        pendingAlbumDateLabel = dateLabel
        pendingAlbumLocationLabel = resolveAlbumLocation(queue)
        showNewAlbumDialog = true
    }

    val mediaLocationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val queue = pendingQueueForAlbum
        if (queue.isNotEmpty()) {
            scope.launch {
                if (granted) {
                    showAlbumSetup(queue)
                } else {
                    editorQueue = queue
                    editorIndex = 0
                    editorReeditMode = false
                    val (name, dateLabel) = resolveAlbumDateInfo(queue)
                    pendingAlbumName = name
                    pendingAlbumNameField = TextFieldValue(name, selection = TextRange(name.length))
                    pendingAlbumDateLabel = dateLabel
                    pendingAlbumLocationLabel = "위치 권한 없음"
                    showNewAlbumDialog = true
                }
            }
        }
    }

    fun startEditingSelectedPhotos() {
        val queue = selected.mapNotNull { uri -> photos.firstOrNull { it.uri == uri } }
        if (queue.isEmpty()) return
        pendingQueueForAlbum = queue
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            context.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) {
            mediaLocationPermissionLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
        } else {
            scope.launch { showAlbumSetup(queue) }
        }
    }

    fun uniqueAlbumPath(name: String): String {
        val base = "${Environment.DIRECTORY_PICTURES}/PhotoEditor/"
        val safe = name.trim().replace(Regex("[\\\\/:*?\"<>|]"), "").ifBlank { "새 편집 앨범" }
        val existing = photos.map { it.relativePath }.toSet() + deletedAlbumPaths
        var candidateName = safe
        var suffix = 2
        while ("$base$candidateName/" in existing) {
            candidateName = "$safe ($suffix)"
            suffix++
        }
        return "$base$candidateName/"
    }

    // 열려 있는 앨범 상세의 사진 목록을 최신 MediaStore 결과로 맞준다.
    // (휴지통 이동·재편집 저장 후 빈 썸네일이 남지 않게 한다.)
    // 앨범 목록을 만들 때와 같은 규칙으로 빈 RELATIVE_PATH를 기본 편집 폴더로 본다.
    fun syncActiveAlbum(entries: List<PhotoEntry>) {
        val album = activeAlbum ?: return
        val updated = entries
            .filter { it.relativePath.ifBlank { "${Environment.DIRECTORY_PICTURES}/PhotoEditor/" } == album.relativePath }
            .sortedByDescending { it.date }
        activeAlbum = album.copy(photos = updated)
    }

    fun refreshPhotos() {
        scope.launch {
            val refreshed = withContext(Dispatchers.IO) { queryDevicePhotos(context) }
            photos.clear()
            photos.addAll(refreshed)
            // 사라진 용량 조절 앨범의 압축 기록은 정리한다. 권한이 온전히 있어 목록을 믿을 수 있을 때만 한다.
            if (Environment.isExternalStorageManager() || hasFullGalleryReadAccess(context)) {
                runCatching {
                    resizeStateStore.pruneMissing(
                        refreshed.map { it.relativePath }
                            .filter { it.startsWith("$PHOTO_EDITOR_UPLOAD_FOLDER/") }
                            .distinct()
                    )
                }.onSuccess { resizeStateVersion++ }
            }
            syncActiveAlbum(refreshed)
        }
    }

    fun refreshTrash() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            trashedPhotos.clear()
            return
        }
        val generation = ++trashRefreshGeneration
        scope.launch {
            trashLoading = true
            val result = runCatching { queryTrashedPhotos(context) }
            if (generation != trashRefreshGeneration) return@launch
            result.onSuccess { found ->
                trashedPhotos.clear()
                trashedPhotos.addAll(found)
                // Only prune on a successful, fully authorized query.
                if (Environment.isExternalStorageManager() && hasFullGalleryReadAccess(context) && moveToTrashBatches.isEmpty() && !trashRequestInFlight) {
                    val remainingPaths = found.map { it.relativePath }.toSet()
                    persistDeletedAlbumPaths(deletedAlbumPaths.intersect(remainingPaths))
                }
            }.onFailure {
                infoMessage = "휴지통을 불러오지 못했습니다: ${it.message ?: "알 수 없는 오류"}"
            }
            trashLoading = false
        }
    }

    fun renameAlbum(album: PhotoAlbum, newName: String) {
        val safeName = newName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "")
        if (safeName.isBlank()) {
            infoMessage = "앨범명을 입력해 주세요."
            return
        }
        scope.launch {
            val uploadBase = "${Environment.DIRECTORY_PICTURES}/PhotoEditor/Upload/"
            val editBase = "${Environment.DIRECTORY_PICTURES}/PhotoEditor/"
            // 용량 조절 앨범은 Upload/ 안에서만 이름을 바꾸고, 편집 앨범은 Upload 바깥에서만 바꾼다.
            val isUploadAlbum = album.relativePath.startsWith(uploadBase)
            val base = if (isUploadAlbum) uploadBase else editBase
            val sameGroup: (String) -> Boolean = if (isUploadAlbum) {
                { path -> path.startsWith(uploadBase) }
            } else {
                { path -> path.startsWith(editBase) && !path.startsWith(uploadBase) }
            }
            val targetName = run {
                val existingNames = photos
                    .filter { sameGroup(it.relativePath) && it.relativePath != album.relativePath }
                    .map { it.relativePath.trimEnd('/').substringAfterLast('/') }
                    .toSet() + deletedAlbumPaths.filter { sameGroup(it) && it != album.relativePath }
                    .map { it.trimEnd('/').substringAfterLast('/') }
                var candidate = safeName
                var suffix = 2
                while (candidate in existingNames) {
                    candidate = "$safeName ($suffix)"
                    suffix++
                }
                candidate
            }
            val newPath = "$base$targetName/"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val projection = arrayOf(MediaStore.Images.Media._ID)
                    resolver.query(collection, projection,
                        "${MediaStore.Images.Media.RELATIVE_PATH} = ?",
                        arrayOf(album.relativePath), null)?.use { cursor ->
                        val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                        while (cursor.moveToNext()) {
                            val uri = ContentUris.withAppendedId(collection, cursor.getLong(idIndex))
                            val values = ContentValues().apply { put(MediaStore.Images.Media.RELATIVE_PATH, newPath) }
                            resolver.update(uri, values, null, null)
                        }
                    }
                    // 파일 폴더가 새 이름으로 바뀐 뒤, 이력의 앨범 경로·백업 이력도 함께 맞춘다.
                    // 이 갱신이 실패해도 앨범 이름 변경 자체는 성공으로 둔다.
                    EditHistoryStore.renameAlbum(
                        context = context,
                        oldRelativePath = album.relativePath,
                        newRelativePath = newPath,
                        newAlbumName = targetName
                    )
                }
            }
            if (result.isSuccess) {
                // 이름이 바뀌며 사진이 빠져나간 예전 폴더가 완전히 비었으면 지운다.
                // (같은 이름으로 바꿨거나 일부 사진이 남아 있으면 비어 있지 않으므로 그대로 둔다.)
                val albumKeepPaths = photos.map { it.relativePath } - album.relativePath
                withContext(Dispatchers.IO) {
                    val storageRoot = Environment.getExternalStorageDirectory()
                    deleteEmptyAlbumFolders(storageRoot, listOf(album.relativePath))
                    sweepEmptyAlbumFolders(storageRoot, albumKeepPaths)
                }
                albumManagementMode = false
                selectedAlbumPaths.clear()
                refreshPhotos()
            } else {
                infoMessage = "앨범명을 변경하지 못했습니다: ${result.exceptionOrNull()?.message ?: "알 수 없는 오류"}"
            }
        }
    }

    // 병합 팝업의 추천 칩을 탭했을 때: 커서 위치에 띄어쓰기로 넣고, 이미 있으면 지운다.
    // 날짜 구간("A ~ B")의 한쪽만 지우면 남는 물결표·쉼표를 정리한다.
    fun toggleMergeNameToken(value: TextFieldValue, token: String): TextFieldValue {
        if (token.isBlank()) return value
        val cleaned = toggleAlbumNameToken(value, token).text
            .replace(Regex("\\s*~\\s*,"), ",")
            .replace(Regex(",\\s*~\\s*"), ", ")
            .replace(Regex("^\\s*~\\s*"), "")
            .replace(Regex("\\s*~\\s*$"), "")
            .replace(Regex(",\\s*,"), ",")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("\\s*,\\s*"), ", ")
            .trim()
            .trim(',')
            .trim()
        return TextFieldValue(cleaned, selection = TextRange(cleaned.length))
    }

    // 이름 변경 팝업을 연다. 선택한 앨범의 현재 이름을 넣고, 날짜·위치 추천을 확인해 채운다.
    fun openRenameAlbumDialog() {
        val selectedPath = selectedAlbumPaths.firstOrNull() ?: return
        val albumPhotosForRename = photos.filter { it.relativePath == selectedPath }
        if (albumPhotosForRename.isEmpty()) return
        val albumName = selectedPath.trimEnd('/').substringAfterLast('/')
        renameAlbumName = albumName
        renameAlbumNameField = TextFieldValue(albumName, selection = TextRange(albumName.length))
        renameAlbumLocationLabel = "위치 확인 중..."
        renameAlbumDateLabel = "날짜 확인 중..."
        showRenameAlbumDialog = true
        scope.launch {
            renameAlbumLocationLabel = resolveAlbumLocation(albumPhotosForRename)
            renameAlbumDateLabel = resolveAlbumDateInfo(albumPhotosForRename).second
        }
    }

    // 병합 팝업을 연다. 선택한 앨범 전체 사진에서 날짜·도시 후보를 모아 기본값과 칩으로 보여 준다.
    fun openMergeAlbumsDialog() {
        val paths = selectedAlbumPaths.toList()
        if (paths.size < 2) {
            infoMessage = "앨범을 2개 이상 선택해야 병합할 수 있어요."
            return
        }
        mergeAlbumPaths = paths
        mergeAlbumIsUpload = screen == "uploadAlbums"
        mergeAlbumNameField = TextFieldValue("")
        mergeAlbumNameError = null
        mergeAlbumDateChips = emptyList()
        mergeAlbumDateHint = "날짜 확인 중..."
        mergeAlbumLocationChips = emptyList()
        mergeAlbumLocationHint = "위치 확인 중..."
        mergeInProgress = false
        showMergeAlbumsDialog = true

        val entries = photos.filter { it.relativePath in paths }
        // EXIF GPS는 ACCESS_MEDIA_LOCATION 권한이 있어야 읽힌다(없으면 위치 칩을 만들 수 없다).
        val hasLocationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                context.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (entries.isEmpty()) {
            mergeAlbumDateHint = "촬영 날짜 정보 없음"
            mergeAlbumLocationHint = if (hasLocationPermission) "위치 정보 없음" else "위치 권한 없음"
            return
        }
        scope.launch {
            val dates = withContext(Dispatchers.IO) {
                captureDateMillis(context.contentResolver, entries)
                    .map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
                    .distinct()
                    .sorted()
            }
            val summary = summarizeAlbumDates(dates)
            // 요약 문자열(개별 날짜 2개 이상)과 개별 날짜 칩을 모두 올리고 중복만 제거한다.
            mergeAlbumDateChips = buildList {
                if (dates.size >= 2 && summary.isNotBlank()) add(summary)
                addAll(dates.map { albumDateName(it) })
            }.distinct()
            mergeAlbumDateHint = if (dates.isEmpty()) "촬영 날짜 정보 없음" else ""
            if (mergeAlbumNameField.text.isBlank() && summary.isNotBlank()) {
                mergeAlbumNameField = TextFieldValue(summary, selection = TextRange(summary.length))
            }
            val cities = if (hasLocationPermission) {
                withContext(Dispatchers.IO) {
                    detectAlbumCities(context, entries, MAX_MERGE_LOCATION_BUCKETS)
                }
            } else emptyList()
            mergeAlbumLocationChips = cities
            mergeAlbumLocationHint = when {
                cities.isNotEmpty() -> ""
                !hasLocationPermission -> "위치 권한 없음"
                else -> "위치 정보 없음"
            }
        }
    }

    // 실제 병합: 목표 폴더를 정해 MediaStore RELATIVE_PATH를 바꿔 사진을 옮긴다.
    fun mergeAlbums(targetPaths: List<String>, desiredName: String, isUpload: Boolean) {
        val safeName = sanitizeAlbumFolderName(desiredName)
        if (safeName.isBlank()) {
            mergeAlbumNameError = "앨범명을 입력해 주세요."
            return
        }
        if (targetPaths.size < 2) {
            mergeAlbumNameError = "병합할 앨범을 2개 이상 선택해 주세요."
            return
        }
        val uploadBase = "${Environment.DIRECTORY_PICTURES}/PhotoEditor/Upload/"
        val base = if (isUpload) uploadBase else "${Environment.DIRECTORY_PICTURES}/PhotoEditor/"
        val selectedNames = targetPaths.map { albumFolderNameOf(it) }.toSet()
        val otherNames = (photos.map { it.relativePath } + deletedAlbumPaths)
            .filter { it.startsWith(base) && it !in targetPaths && (isUpload || !it.startsWith(uploadBase)) }
            .map { albumFolderNameOf(it) }
            .toSet()
        val targetName = mergedAlbumFolderName(safeName, selectedNames, otherNames)
        // 목표 이름이 병합 대상 앨범 이름과 같으면 그 폴더를 그대로 합친다(접미사 없음).
        val targetPath = targetPaths.firstOrNull { albumFolderNameOf(it) == targetName } ?: "$base$targetName/"
        val moves = photos
            .filter { it.relativePath in targetPaths && it.relativePath != targetPath }
            .map { it.uri to it.name }
        val occupiedNames = photos
            .filter { it.relativePath == targetPath }
            .map { it.name }
            .toMutableSet()

        mergeInProgress = true
        mergeAlbumNameError = null
        scope.launch {
            val resolver = context.contentResolver
            val outcome = withContext(Dispatchers.IO) {
                runCatching { movePhotosToAlbum(resolver, moves, targetPath, occupiedNames) }
                    .getOrElse { AlbumMergeOutcome(0, moves.size, it.message ?: "알 수 없는 오류") }
            }
            mergeInProgress = false
            if (outcome.moved == 0 && outcome.failed > 0) {
                mergeAlbumNameError = "사진을 옮기지 못했습니다: ${outcome.error ?: "알 수 없는 오류"}"
                return@launch
            }
            showMergeAlbumsDialog = false
            // 병합으로 위치가 바뀐 편집본 이력의 경로와, 병합되어 없어진 앨범들의 ZIP 백업 이력을
            // 새 앨범 기준으로 맞춘다. 실패해도 이미 끝난 사진 이동은 되돌리지 않는다.
            withContext(Dispatchers.IO) {
                EditHistoryStore.mergeAlbums(
                    context = context,
                    movedUris = moves.map { it.first.toString() },
                    sourceAlbumPaths = targetPaths,
                    newRelativePath = targetPath,
                    newAlbumName = targetName
                )
            }
            // 사진이 모두 빠져나간 원본 앨범 폴더를 지운다. 완전히 빈 폴더만 지우고(숨김·휴지통 파일이
            // 하나라도 남아 있으면 그대로 둔다), 예전 병합으로 남아 있던 직계 빈 폴더도 이때 함께 정리한다.
            val albumKeepPaths = photos.map { it.relativePath }
            withContext(Dispatchers.IO) {
                val storageRoot = Environment.getExternalStorageDirectory()
                deleteEmptyAlbumFolders(storageRoot, targetPaths - targetPath)
                sweepEmptyAlbumFolders(storageRoot, albumKeepPaths)
            }
            // 병합으로 사라진 폴더는 휴지통 분류용 삭제 기록에서도 정리한다.
            persistDeletedAlbumPaths(deletedAlbumPaths - targetPaths.toSet() - setOf(targetPath))
            if (isUpload) {
                // 병합된 용량 조절 앨범은 사진 구성이 바뀌었으므로 미압축 상태로 시작한다.
                resizeStateStore.clearAll(targetPaths + targetPath)
                resizeStateVersion++
            }
            albumManagementMode = false
            selectedAlbumPaths.clear()
            refreshPhotos()
            val failedNote = if (outcome.failed > 0) {
                " (${outcome.failed}장은 옮기지 못했습니다: ${outcome.error ?: "권한"})"
            } else ""
            infoMessage = "앨범 ${targetPaths.size}개를 '$targetName' 앨범으로 병합했습니다. 사진 ${outcome.moved}장 이동$failedNote"
        }
    }

    // ---- 용량 조절 ----
    /**
     * 사진 묶음들을 `용량 조절`(Pictures/PhotoEditor/Upload) 앨범으로 **복사**한다.
     *
     * 편집 앨범 통째 복사와 앨범 안에서 고른 사진만 복사가 같은 규칙(원본 그대로 복사,
     * 같은 이름 폴더가 있으면 `이름_2`처럼 새 폴더)을 쓰도록 한 곳에 모았다.
     * 복사가 끝나면 목록을 먼저 새로 받아 용량 조절 앨범 화면으로 넘긴다.
     */
    suspend fun copyPhotoBundlesToResize(
        bundles: List<Pair<String, List<PhotoEntry>>>
    ): AlbumCopyOutcome {
        val taken = withContext(Dispatchers.IO) { queryUploadFolderNames(context).toMutableSet() }
        var copied = 0
        var failed = 0
        var firstError: String? = null
        for ((albumName, entries) in bundles) {
            if (entries.isEmpty()) continue
            val targetPath = nextResizeTargetPath(albumName, taken)
            // 방금 만든 폴더다. 같은 경로를 쓰던 예전 압축 기록이 남아 있으면 지우고 미압축으로 시작한다.
            resizeStateStore.clear(targetPath)
            val outcome = withContext(Dispatchers.IO) {
                copyPhotosToFolder(context, entries, targetPath)
            }
            copied += outcome.copied
            failed += outcome.failed
            if (firstError == null) firstError = outcome.error
        }
        if (copied == 0) {
            refreshPhotos()
            return AlbumCopyOutcome(0, failed, firstError)
        }
        // 목록을 먼저 새로 받은 뒤 화면을 넘겨, 복사한 앨범이 잠깐 비어 보이지 않게 한다.
        val refreshed = withContext(Dispatchers.IO) { queryDevicePhotos(context) }
        photos.clear()
        photos.addAll(refreshed)
        screen = "uploadAlbums"
        return AlbumCopyOutcome(copied, failed, firstError)
    }

    /** 용량 조절 복사 결과를 한 줄 안내 문구로 만든다. */
    fun resizeCopyMessage(outcome: AlbumCopyOutcome): String =
        if (outcome.copied == 0) {
            "용량 조절로 복사하지 못했어요: ${outcome.error ?: "권한"}"
        } else {
            "용량 조절로 복사했어요. (${outcome.copied}장" +
                    (if (outcome.failed > 0) ", ${outcome.failed}장 실패" else "") + ")"
        }

    /**
     * 편집 앨범들(앨범 통째)을 용량 조절 앨범으로 **복사**한다. 원본 편집본은 그대로 둔다.
     * 복사가 끝나면 용량 조절 앨범 목록으로 넘겨, 이어서 길게 눌러 압축할 수 있게 한다.
     */
    fun copyAlbumsToResize(paths: List<String>) {
        val bundles = paths.mapNotNull { path ->
            val albumPhotos = photos.filter { it.relativePath == path }.sortedByDescending { it.date }
            if (albumPhotos.isEmpty()) null else albumFolderNameOf(path) to albumPhotos
        }
        if (bundles.isEmpty()) {
            infoMessage = "용량 조절로 복사할 사진이 없어요."
            return
        }
        albumManagementMode = false
        selectedAlbumPaths.clear()
        scope.launch {
            infoMessage = resizeCopyMessage(copyPhotoBundlesToResize(bundles))
        }
    }

    /**
     * 편집 앨범 상세에서 고른 사진만 현재 앨범 이름의 용량 조절 앨범으로 **복사**한다.
     * 앨범 통째 복사와 같은 `_2` 규칙을 쓰므로 원래 앨범을 건드리지 않는다.
     */
    fun copySelectedAlbumPhotosToResize(album: PhotoAlbum?, selectedUris: List<Uri>) {
        val entries = album?.photos?.filter { it.uri in selectedUris }.orEmpty()
        val albumName = album?.let { albumFolderNameOf(it.relativePath) }.orEmpty()
        if (entries.isEmpty()) {
            infoMessage = "용량 조절로 복사할 사진이 없어요."
            return
        }
        albumSelectedUris.clear()
        // 용량 조절 목록으로 넘길 때 이전 앨범 선택 상태가 남지 않게 한다(앨범 통째 복사와 같다).
        albumManagementMode = false
        selectedAlbumPaths.clear()
        scope.launch {
            infoMessage = resizeCopyMessage(
                copyPhotoBundlesToResize(listOf(albumName to entries))
            )
        }
    }

    /**
     * 앨범 사진 목록에서 고른 사진을 고른 순서(1 → 2 → … → N) 그대로 다른 앱으로 공유한다.
     * 1장이면 ACTION_SEND, 2장 이상이면 ACTION_SEND_MULTIPLE이며 읽기 권한을 넘긴다.
     */
    fun shareAlbumPhotos(album: PhotoAlbum?, selectedUris: List<Uri>) {
        val available = album?.photos?.map { it.uri.toString() }.orEmpty()
        val uris = orderedShareUris(selectedUris.map { it.toString() }, available).map { Uri.parse(it) }
        if (uris.isEmpty()) return
        val multiple = uris.size >= 2
        val shareIntent = Intent(if (multiple) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).apply {
            type = SHARE_MIME_IMAGE
            if (multiple) {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            } else {
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
            val clip = ClipData.newUri(context.contentResolver, "photos", uris.first())
            uris.drop(1).forEach { uri -> clip.addItem(ClipData.Item(uri)) }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(shareIntent, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        }.onFailure {
            infoMessage = "공유할 앱을 찾을 수 없습니다."
        }
    }

    /** 용량 조절 설정 팝업을 연다. 지금 장수와 총 용량을 먼저 보여 준다. */
    fun openResizeDialog(paths: List<String>) {
        val entries = photos.filter { it.relativePath in paths }
        if (entries.isEmpty()) {
            infoMessage = "용량을 조절할 사진이 없어요."
            return
        }
        resizeAlbumPaths = paths
        resizeBasis = ResizeBasis.TOTAL
        resizePresetMb = TOTAL_TARGET_PRESETS_MB[1]
        resizeCustomMb = ""
        resizePhotoCount = entries.size
        resizeTotalBytes = entries.sumOf { it.sizeBytes }
        showResizeDialog = true
        // MediaStore SIZE를 못 읽은 사진이 있으면 한 번 더 확인해 합계를 채운다.
        if (entries.any { it.sizeBytes <= 0L }) {
            scope.launch {
                val sizeMap = withContext(Dispatchers.IO) {
                    queryPhotoSizesBytes(context, entries.map { it.uri })
                }
                if (resizeAlbumPaths == paths) {
                    resizeTotalBytes = entries.sumOf { sizeMap[it.uri.toString()] ?: it.sizeBytes }
                }
            }
        }
    }

    /**
     * 확정한 목표로 사진을 압축해 제자리 교체한다.
     * 전체 합계 기준은 앨범마다 합계를 맞추고(여러 앨범을 골랐을 때), 장당 기준은 사진마다 맞춘다.
     */
    fun startResize() {
        val paths = resizeAlbumPaths
        val entries = photos.filter { it.relativePath in paths }
        if (entries.isEmpty()) {
            showResizeDialog = false
            infoMessage = "용량을 조절할 사진이 없어요."
            return
        }
        val targetMb = resizePresetMb?.toDouble()
            ?: resizeCustomMb.trim().replace(',', '.').toDoubleOrNull()
            ?: 0.0
        val targetBytes = megabytesToBytes(targetMb)
        if (targetBytes <= 0L) {
            infoMessage = "목표 용량을 MB 단위 숫자로 입력해 주세요."
            return
        }
        val basis = resizeBasis
        showResizeDialog = false
        resizeRunning = true
        resizeProgress = 0 to entries.size
        scope.launch {
            var beforeSum = 0L
            var afterSum = 0L
            var replacedCount = 0
            var failedCount = 0
            var processed = 0
            try {
                val sizes = withContext(Dispatchers.IO) {
                    queryPhotoSizesBytes(context, entries.map { it.uri })
                }
                // 앨범별로 묶어, 전체 합계 기준은 앨범마다 목표 합계를 나눠 준다.
                for ((albumPath, groupEntries) in entries.groupBy { it.relativePath }) {
                    val ordered = groupEntries.sortedByDescending { it.date }
                    val beforeList = ordered.map { sizes[it.uri.toString()] ?: it.sizeBytes }
                    val targets = when (basis) {
                        ResizeBasis.TOTAL -> allocateTotalTargets(beforeList, targetBytes).targets
                        ResizeBasis.PER_PHOTO -> beforeList.map { targetBytes }
                    }
                    // 카드에 보여 줄 앨범 단위 합계. 여러 앨범을 한 번에 골라도 앨범마다 따로 남긴다.
                    var albumBeforeSum = 0L
                    var albumReplaced = 0
                    var albumFailed = 0
                    for ((index, photo) in ordered.withIndex()) {
                        resizeProgress = (processed + 1) to entries.size
                        val result = withContext(Dispatchers.IO) {
                            compressPhotoInPlace(context, photo, targets[index], beforeList[index])
                        }
                        albumBeforeSum += result.beforeBytes
                        afterSum += result.afterBytes
                        if (result.changed) {
                            replacedCount++
                            albumReplaced++
                        }
                        if (result.error != null) {
                            failedCount++
                            albumFailed++
                        }
                        processed++
                        resizeProgress = processed to entries.size
                    }
                    beforeSum += albumBeforeSum
                    // 앨범별 "압축 전 용량"과 완료 여부를 저장해, 다음에 앱을 열어도 카드에 그대로 보이게 한다.
                    if (shouldMarkResizeCompleted(albumReplaced, albumFailed)) {
                        resizeStateStore.markCompleted(albumPath, albumBeforeSum)
                        resizeStateVersion++
                    }
                }
                albumManagementMode = false
                selectedAlbumPaths.clear()
                refreshPhotos()
                val failedNote = if (failedCount > 0) " (${failedCount}장은 목표에 맞추지 못해 그대로 두었어요)" else ""
                val message = when {
                    replacedCount == 0 -> "이미 목표 용량 이하예요. (${formatBytes(beforeSum)})"
                    else -> "${formatBytes(beforeSum)} → ${formatBytes(afterSum)}로 압축했어요.$failedNote"
                }
                infoMessage = message
                // 용량 조절 결과를 화면 아래 안내 줄과 토스트로 함께 알린다.
                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
            } finally {
                // 어떤 이유로 멈춰도 진행 팝업이 화면을 막고 남지 않게 한다.
                resizeRunning = false
            }
        }
    }

    fun advanceEditorQueue() {
        editorIndex++
        if (editorIndex >= editorQueue.size) {
            editorQueue = emptyList()
            editorIndex = 0
            activeEditAlbumPath = null
            editorReeditMode = false
            editorDirty = false
            editorSaving = false
        }
    }

    /**
     * 편집 앨범에서 고른 앨범들에 들어 있는 편집본을 순서대로 편집 화면에 올린다(재편집).
     * 새 앨범명을 묻지 않고, 각 사진의 [저장]은 그 편집본 파일만 교체한다.
     */
    fun startReeditAlbums(paths: List<String>) {
        // 앨범 상세와 같은 순서(날짜 최신순)로, 고른 앨범 순서대로 큐를 만든다.
        val queue = paths
            .flatMap { path -> photos.filter { it.relativePath == path }.sortedByDescending { it.date } }
            .distinctBy { it.uri }
        if (queue.isEmpty()) {
            infoMessage = "재편집할 편집본이 없습니다."
            return
        }
        albumManagementMode = false
        selectedAlbumPaths.clear()
        editorReeditMode = true
        editorQueue = queue
        editorIndex = 0
        // 재편집은 기존 편집 앨범 안에서 고치므로 배치용 새 앨범을 만들지 않는다.
        activeEditAlbumPath = null
    }

    var moveToTrashLauncherRef: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>? = null

    // ---- 휴지통 이동 공통 처리 ----
    // 시스템 확인창(createTrashRequest)으로 옮기는 경로와, 모든 파일 접근 권한으로 직접 옮기는
    // 경로가 "이동 뒤 상태 갱신"을 똑같이 거치도록 한곳에 모았다.
    // 직접 옮긴 뒤에도 편집 화면 다음 사진 이동·앨범 선택 해제·삭제 앨범 기록·이력 상태가
    // 확인창 경로와 어긋나지 않아야 하기 때문이다.

    /** 진행 중이던 이동 요청의 대기 상태를 모두 비운다. */
    fun resetPendingTrashState() {
        moveToTrashBatches = emptyList()
        moveToTrashBatchIndex = 0
        pendingAlbumTrashUris = emptyMap()
        advanceEditorAfterTrash = false
        clearAlbumSelectionAfterTrash = false
        skipEditStatusAfterTrash = false
        trashSuccessMessage = null
        trashRequestInFlight = false
    }

    /** 실제로 휴지통에 들어간 URI들의 공통 후처리(이력 상태, 앨범 삭제 기록). */
    fun applyTrashedUris(completedUris: Set<Uri>) {
        if (completedUris.isEmpty()) return
        // 시스템 휴지통으로 실제 이동된 뒤에만 상태를 TRASHED로 바꾼다.
        // 편집본이 아닌 URI는 DB에 행이 없으므로 그냥 실제로 바뀌는 행이 없다(무해).
        // 원본 정리는 옮기는 URI가 "원본"이라 편집본 이력을 그대로 두어야 하므로 건너뛴다.
        if (!skipEditStatusAfterTrash) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    EditHistoryStore.updateStatus(
                        context,
                        completedUris.map { it.toString() },
                        PhotoStatus.TRASHED
                    )
                }
            }
        }
        val remaining = pendingAlbumTrashUris.mapValues { (_, uris) -> uris - completedUris }
        val completedPaths = remaining.filterValues { it.isEmpty() }.keys
        persistDeletedAlbumPaths(deletedAlbumPaths + completedPaths)
        pendingAlbumTrashUris = remaining.filterValues { it.isNotEmpty() }
    }

    /** 모든 항목이 끝난 뒤의 정리(편집 화면 다음 사진, 앨범 선택 해제, 목록 새로고침, 안내 문구). */
    fun finishTrashRequest() {
        val shouldAdvance = advanceEditorAfterTrash
        val shouldClearAlbumSelection = clearAlbumSelectionAfterTrash
        val successMessage = trashSuccessMessage
        resetPendingTrashState()
        // 앨범 상세에서 고른 사진이 휴지통으로 넘어갔으니 선택을 비운다.
        albumSelectedUris.clear()
        refreshPhotos()
        refreshTrash()
        if (shouldAdvance && editorQueue.isNotEmpty()) advanceEditorQueue()
        if (shouldClearAlbumSelection) {
            albumManagementMode = false
            selectedAlbumPaths.clear()
        }
        successMessage?.let { infoMessage = it }
    }

    /** 사용자가 시스템 확인창을 취소했다. 옮기지 못한 항목은 "복원된 항목" 목록에 그대로 둔다. */
    fun cancelTrashRequest() {
        restoredRetrashedUris = restoredRetrashedUris - moveToTrashBatches.flatten().toSet()
        resetPendingTrashState()
        refreshTrash()
    }

    /** 확인창을 띄우지도 못하고 중간에 실패했다(요청 생성 실패 등). */
    fun abortTrashRequest(batches: List<List<Uri>>, message: String) {
        restoredRetrashedUris = restoredRetrashedUris - batches.flatten().toSet()
        resetPendingTrashState()
        infoMessage = message
        refreshPhotos()
        refreshTrash()
    }

    /** 시스템 확인창 경로로 이동을 시작한다(권한이 없거나 직접 이동이 막힌 항목만 넘어온다). */
    fun launchSystemTrashRequest(requestUris: List<Uri>) {
        val batches = trashRequestBatches(requestUris)
        if (batches.isEmpty()) {
            finishTrashRequest()
            return
        }
        moveToTrashBatches = batches
        moveToTrashBatchIndex = 0
        trashRequestInFlight = true
        runCatching {
            val request = MediaStore.createTrashRequest(context.contentResolver, batches.first(), true)
            moveToTrashLauncherRef?.launch(IntentSenderRequest.Builder(request.intentSender).build())
        }.onFailure {
            abortTrashRequest(batches, "휴지통으로 이동하지 못했습니다: ${it.message ?: "알 수 없는 오류"}")
        }
    }

    /** 시스템 확인창 결과 처리. 한 묶음이 끝나면 다음 묶음을 띄우거나 마무리한다. */
    fun handleTrashResult(resultCode: Int) {
        if (resultCode != Activity.RESULT_OK) {
            cancelTrashRequest()
            return
        }
        applyTrashedUris(moveToTrashBatches.getOrNull(moveToTrashBatchIndex).orEmpty().toSet())
        val nextIndex = moveToTrashBatchIndex + 1
        if (nextIndex >= moveToTrashBatches.size) {
            finishTrashRequest()
            return
        }
        moveToTrashBatchIndex = nextIndex
        runCatching {
            val request = MediaStore.createTrashRequest(context.contentResolver, moveToTrashBatches[nextIndex], true)
            moveToTrashLauncherRef?.launch(IntentSenderRequest.Builder(request.intentSender).build())
        }.onFailure {
            abortTrashRequest(moveToTrashBatches, "휴지통으로 이동하지 못했습니다: ${it.message ?: "알 수 없는 오류"}")
        }
    }

    val moveToTrashLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        handleTrashResult(result.resultCode)
    }
    moveToTrashLauncherRef = moveToTrashLauncher

    // 복원된 사진의 위치(앨범/갤러리)로 바로 이동한다.
    // refreshPhotos()는 비동기라 복원 직후 photos가 아직 갱신 전일 수 있으므로,
    // 앨범을 열 때는 기기 사진을 직접 다시 조회해 상태를 맞춘 뒤 이동한다.
    suspend fun openRestoredLocation(location: RestoredLocation) {
        if (location.isGallery) {
            val dates = location.photos.map { it.entry.date }.filter { it > 0L }
            galleryDateFilter = if (dates.isNotEmpty()) {
                GalleryDateFilter(
                    startDate = Instant.ofEpochMilli(dates.min()).atZone(ZoneId.systemDefault()).toLocalDate(),
                    endDate = Instant.ofEpochMilli(dates.max()).atZone(ZoneId.systemDefault()).toLocalDate()
                )
            } else null
            screen = "gallery"
            return
        }
        var refreshed = withContext(Dispatchers.IO) { queryDevicePhotos(context) }
        var restoredAlbumPhotos = refreshed.filter { it.relativePath == location.relativePath }
        if (restoredAlbumPhotos.isEmpty()) {
            // 복원 직후 MediaStore 색인 반영이 아주 미세하게 늦을 수 있어 한 번 더 조회한다.
            delay(300)
            refreshed = withContext(Dispatchers.IO) { queryDevicePhotos(context) }
            restoredAlbumPhotos = refreshed.filter { it.relativePath == location.relativePath }
        }
        photos.clear()
        photos.addAll(refreshed)
        if (restoredAlbumPhotos.isNotEmpty()) {
            activeAlbum = PhotoAlbum(location.name, location.relativePath, restoredAlbumPhotos.sortedByDescending { it.date })
            screen = "albumPhotos"
        } else {
            infoMessage = "복원된 사진을 아직 불러오지 못했습니다. 앨범 목록에서 확인해 주세요."
            screen = if (location.relativePath.startsWith("${Environment.DIRECTORY_PICTURES}/PhotoEditor/Upload/")) "uploadAlbums" else "editAlbums"
        }
    }

    // [바로보기] 처리. 예전에는 LaunchedEffect(restoreOpenRequest)의 키를 본문에서 곧바로 null로 바꿨는데,
    // openRestoredLocation의 withContext(Dispatchers.IO)에서 일시중단되는 순간 리컴포지션이 일어나
    // 키가 바뀐 LaunchedEffect 코루틴이 취소(CancellationException)되어 앨범으로 이동하지 못했다.
    // 이제는 키와 무관한 코루틴(스낵바 액션을 받은 scope.launch)에서 이어서 실행한다.
    suspend fun openRestoredOutcome(outcome: RestoreOutcome) {
        val locations = buildRestoredLocations(outcome.photos.filter { it.entry.uri !in restoredRetrashedUris })
        when {
            locations.isEmpty() -> infoMessage = "복원된 사진을 찾지 못했습니다. 앨범 목록에서 확인해 주세요."
            // 한 곳만 복원되면 그 앨범/갤러리로 바로 이동한다.
            locations.size == 1 -> openRestoredLocation(locations.first())
            // 여러 위치가 섞여 있으면 위치별로 묶어 보여 주는 임시 화면으로 간다.
            else -> {
                restoredPreviewTab = "all"
                restoredPreviewFilter = TRASH_FILTER_ALL
                screen = "restoredPreview"
            }
        }
    }

    var restoreLauncherRef: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>? = null
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val nextIndex = restoreBatchIndex + 1
            if (nextIndex < restoreBatches.size) {
                restoreBatchIndex = nextIndex
                runCatching {
                    val request = MediaStore.createTrashRequest(context.contentResolver, restoreBatches[nextIndex], false)
                    restoreLauncherRef?.launch(IntentSenderRequest.Builder(request.intentSender).build())
                }.onFailure {
                    restoreBatches = emptyList()
                    pendingRestorePhotos = emptyList()
                    pendingRestoreCount = 0
                    infoMessage = "사진을 복원하지 못했습니다: ${it.message ?: "알 수 없는 오류"}"
                    refreshTrash()
                }
            } else {
                val restoredSnapshot = pendingRestorePhotos
                val restoredCount = pendingRestoreCount
                // 복원이 끝난 편집본은 다시 ACTIVE로 돌린다(휴지통에서 꺼낸 사진이 앨범에 보이므로).
                if (restoredSnapshot.isNotEmpty()) {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            EditHistoryStore.updateStatus(
                                context,
                                restoredSnapshot.map { it.entry.uri.toString() },
                                PhotoStatus.ACTIVE
                            )
                        }
                    }
                }
                pendingRestorePhotos = emptyList()
                pendingRestoreCount = 0
                restoreBatches = emptyList()
                restoreBatchIndex = 0
                selectedTrashUris.clear()
                refreshTrash()
                refreshPhotos()
                if (restoredCount > 0) {
                    val outcome = RestoreOutcome(restoredCount, restoredSnapshot)
                    restoredPhotos = restoredSnapshot
                    restoredRetrashedUris = emptySet()
                    restoredPreviewTab = "all"
                    restoredPreviewFilter = TRASH_FILTER_ALL
                    scope.launch {
                        restoreSnackbarHost.currentSnackbarData?.dismiss()
                        val message = if (restoredCount == 1) "1장 복원됨" else "${restoredCount}장 복원됨"
                        val snackbarResult = restoreSnackbarHost.showSnackbar(
                            message = message,
                            actionLabel = "바로보기",
                            withDismissAction = false,
                            duration = SnackbarDuration.Long
                        )
                        if (snackbarResult == SnackbarResult.ActionPerformed) {
                            // LaunchedEffect 키에 묶지 않고 이 코루틴에서 그대로 이어서 처리한다.
                            openRestoredOutcome(outcome)
                        }
                    }
                }
            }
        } else {
            restoreBatches = emptyList()
            restoreBatchIndex = 0
            pendingRestorePhotos = emptyList()
            pendingRestoreCount = 0
            refreshTrash()
        }
    }
    restoreLauncherRef = restoreLauncher

    var permanentDeleteLauncherRef: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>? = null
    val permanentDeleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val nextIndex = permanentDeleteBatchIndex + 1
            // 마지막 묶음까지 끝났을 때 상태를 DELETED로 바꾸려고 대상 URI를 미리 잡아 둔다.
            val permanentDeleteTargetUris = pendingPermanentDeleteUris.map { it.toString() }
            if (nextIndex < permanentDeleteBatches.size) {
                permanentDeleteBatchIndex = nextIndex
                runCatching {
                    val request = MediaStore.createDeleteRequest(context.contentResolver, permanentDeleteBatches[nextIndex])
                    permanentDeleteLauncherRef?.launch(IntentSenderRequest.Builder(request.intentSender).build())
                }.onFailure {
                    permanentDeleteBatches = emptyList()
                    pendingPermanentDeleteUris = emptyList()
                    infoMessage = "영구 삭제 요청을 실행하지 못했습니다: ${it.message ?: "알 수 없는 오류"}"
                    refreshTrash()
                }
            } else {
                permanentDeleteBatches = emptyList()
                permanentDeleteBatchIndex = 0
                pendingPermanentDeleteUris = emptyList()
                selectedTrashUris.clear()
                // 영구 삭제가 끝났으니 이력은 행을 지우지 않고 DELETED로 남긴다(추적용).
                // 영구 삭제된 사진의 즐겨찾기 키도 함께 정리한다.
                if (permanentDeleteTargetUris.isNotEmpty()) {
                    updateFavorites(favoriteUris - permanentDeleteTargetUris.toSet())
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            EditHistoryStore.updateStatus(
                                context,
                                permanentDeleteTargetUris,
                                PhotoStatus.DELETED
                            )
                        }
                    }
                }
                refreshTrash()
                refreshPhotos()
            }
        } else {
            permanentDeleteBatches = emptyList()
            permanentDeleteBatchIndex = 0
            pendingPermanentDeleteUris = emptyList()
            refreshTrash()
        }
    }
    permanentDeleteLauncherRef = permanentDeleteLauncher

    /**
     * 사진(URI)들을 시스템 휴지통으로 보낸다.
     *
     * 모든 파일 접근 권한(MANAGE_EXTERNAL_STORAGE)이 있으면 시스템 확인창 없이 MediaStore를
     * 직접 고쳐 바로 옮기고, 권한이 없거나 OS 정책상 직접 수정이 막힌 항목만 모아 기존
     * 확인창(createTrashRequest) 흐름으로 넘긴다. 두 경로 모두 [finishTrashRequest]에서
     * 같은 후처리를 거친다.
     */
    fun requestMoveToTrash(uris: List<Uri>, advanceEditor: Boolean = false, clearAlbumSelection: Boolean = false, deletedAlbums: List<PhotoAlbum> = emptyList(), skipEditHistoryUpdate: Boolean = false, successMessage: String? = null) {
        val route = trashRouteFor(Build.VERSION.SDK_INT, Environment.isExternalStorageManager())
        if (route == TrashRoute.UNSUPPORTED) {
            infoMessage = "시스템 휴지통은 Android 11 이상에서 지원됩니다. 사진은 삭제하지 않았습니다."
            return
        }
        val targets = uris.distinct()
        if (targets.isEmpty()) return
        resetPendingTrashState()
        pendingAlbumTrashUris = deletedAlbums.associate { it.relativePath to it.photos.map(PhotoEntry::uri).toSet() }.filterValues { it.isNotEmpty() }
        advanceEditorAfterTrash = advanceEditor
        clearAlbumSelectionAfterTrash = clearAlbumSelection
        skipEditStatusAfterTrash = skipEditHistoryUpdate
        trashSuccessMessage = successMessage
        trashRequestInFlight = true
        if (route == TrashRoute.SYSTEM_REQUEST) {
            launchSystemTrashRequest(targets)
            return
        }
        // 권한이 있어도 일부 항목은 OS 정책으로 막힐 수 있으므로, 실패한 항목만 모아 확인창으로 넘긴다.
        scope.launch {
            val attempts = attemptTrashDirectly(context, targets)
            val outcome = classifyDirectTrash(attempts)
            applyTrashedUris(outcome.succeeded.toSet())
            if (outcome.fallback.isEmpty()) {
                finishTrashRequest()
            } else {
                if (outcome.succeeded.isNotEmpty()) {
                    // 일부만 바로 옮겨졌을 때는 왜 확인창이 뜨는지 한 줄로 알려 준다.
                    infoMessage = directTrashFailureMessage(attempts.filterNot { it.isSuccess }.map { it.error })
                }
                launchSystemTrashRequest(outcome.fallback)
            }
        }
    }

    /**
     * 하단 선택 바의 [원본 정리]. 선택한 편집 앨범들의 ACTIVE 편집본에서 연결된 원본만 모아,
     * 기기에 실제로 남아 있는지 대조한 뒤 확인 팝업을 띄운다.
     *
     * 정리할 원본이 0장이면 팝업 없이 안내 문구만 보여 준다. 편집본 파일과 Room 이력은 건드리지 않는다.
     */
    fun openOriginalCleanup() {
        val paths = selectedAlbumPaths.toList()
        if (paths.isEmpty() || cleanupLoading) return
        // 편집 이력에는 끝 `/`가 붙은 경로만 기록되지만, 혹시 모를 예전 표기까지 놓치지 않게 두 가지를 넘긴다.
        val queryPaths = (paths + paths.map { it.trimEnd('/') }).filter { it.isNotBlank() }.distinct()
        cleanupLoading = true
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val edits = EditHistoryStore.activeEditsForAlbums(context, queryPaths)
                    val candidates = planCleanupCandidates(paths, edits)
                    if (candidates.isEmpty) {
                        null
                    } else {
                        // 휴지통에 있지 않고 지금 접근 가능한 사진만 "실제 존재"로 본다.
                        val deviceUris = queryDevicePhotos(context).mapTo(HashSet()) { it.uri.toString() }
                        val present = candidates.originalUris.filter { it in deviceUris }
                        val sizes = queryPhotoSizesBytes(context, present.map { Uri.parse(it) })
                        resolveCleanupPlan(candidates, deviceUris, sizes)
                    }
                }
            }
            cleanupLoading = false
            outcome.onSuccess { plan ->
                if (plan == null || plan.isEmpty) {
                    infoMessage = ORIGINAL_CLEANUP_EMPTY_MESSAGE
                } else {
                    cleanupAlbumLabel = originalCleanupAlbumLabel(
                        paths.map { path -> path.trimEnd('/').substringAfterLast('/').ifBlank { "앨범" } }
                    )
                    cleanupKeptCount = plan.keptEditCount
                    cleanupTargetUris = plan.originalUris.map { Uri.parse(it) }
                    cleanupTargetBytes = plan.totalBytes
                    showCleanupOriginalsDialog = true
                }
            }.onFailure {
                infoMessage = "원본 정리 대상을 확인하지 못했습니다: ${it.message ?: "알 수 없는 오류"}"
            }
        }
    }

    fun requestRestore(uris: List<Uri>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val distinctUris = uris.distinct()
        val batches = distinctUris.chunked(2000)
        if (batches.isEmpty()) return
        // 복원이 끝난 뒤 [바로보기]로 이동하려면 대상의 이름·경로·용량·날짜를 미리 기억해야 한다.
        // 휴지통 목록에서 사라지기 전에 스냅샷을 만든다.
        val byUri = trashedPhotos.associateBy { it.uri }
        val pathTotals = trashedPhotos.groupingBy { it.relativePath }.eachCount()
        val requestedByPath = distinctUris.mapNotNull { byUri[it] }.groupingBy { it.relativePath }.eachCount()
        pendingRestorePhotos = distinctUris.mapNotNull { byUri[it] }.map { entry ->
            // 삭제된 앨범(deletedAlbumPaths)에 속한 사진을 그 앨범 전체 단위로 되살릴 때만 앨범 복원으로 본다.
            val wholeAlbum = entry.relativePath in deletedAlbumPaths &&
                    requestedByPath[entry.relativePath] == pathTotals[entry.relativePath]
            RestoredPhoto(entry, wholeAlbum)
        }
        pendingRestoreCount = distinctUris.size
        restoredOriginScreen = if (screen == "trashAlbumPhotos") "trashAlbumPhotos" else "trash"
        restoreBatches = batches
        restoreBatchIndex = 0
        runCatching {
            val request = MediaStore.createTrashRequest(context.contentResolver, batches.first(), false)
            restoreLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        }.onFailure {
            restoreBatches = emptyList()
            pendingRestorePhotos = emptyList()
            pendingRestoreCount = 0
            infoMessage = "사진을 복원하지 못했습니다: ${it.message ?: "알 수 없는 오류"}"
        }
    }

    fun requestPermanentDelete(uris: List<Uri>, label: String) {
        val distinctUris = uris.distinct()
        if (distinctUris.isEmpty()) return
        val uriSet = distinctUris.toSet()
        pendingPermanentDeleteUris = distinctUris
        pendingPermanentDeleteLabel = label
        pendingPermanentDeleteCount = distinctUris.size
        pendingPermanentDeleteBytes = trashedPhotos.filter { it.uri in uriSet }.sumOf { it.sizeBytes }
        showPermanentDeleteDialog = true
    }

    fun confirmPermanentDelete() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val batches = pendingPermanentDeleteUris.distinct().chunked(2000)
        if (batches.isEmpty()) {
            showPermanentDeleteDialog = false
            return
        }
        permanentDeleteBatches = batches
        permanentDeleteBatchIndex = 0
        showPermanentDeleteDialog = false
        runCatching {
            val request = MediaStore.createDeleteRequest(context.contentResolver, batches.first())
            permanentDeleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        }.onFailure {
            permanentDeleteBatches = emptyList()
            infoMessage = "영구 삭제 요청을 실행하지 못했습니다: ${it.message ?: "알 수 없는 오류"}"
        }
    }

    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasAllFilesAccess = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        if (pendingOpenTrash) {
            pendingOpenTrash = false
            if (hasAllFilesAccess) {
                screen = "trash"
            } else {
                infoMessage = "휴지통을 보려면 모든 파일 접근 권한을 허용해야 합니다."
            }
        }
    }

    fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            infoMessage = "시스템 휴지통은 Android 11 이상에서 지원됩니다."
            return
        }
        if (Environment.isExternalStorageManager()) {
            hasAllFilesAccess = true
            screen = "trash"
            return
        }
        pendingOpenTrash = true
        val appSettings = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        runCatching { allFilesAccessLauncher.launch(appSettings) }.onFailure {
            val generalSettings = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            runCatching { allFilesAccessLauncher.launch(generalSettings) }.onFailure { error ->
                pendingOpenTrash = false
                infoMessage = "모든 파일 접근 설정을 열지 못했습니다: ${error.message ?: "알 수 없는 오류"}"
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasGalleryReadAccess(context)) {
            permissionLauncher.launch(galleryReadPermissions())
        } else {
            hasGalleryAccess = true
            hasFullGalleryAccess = hasFullGalleryReadAccess(context)
        }
    }

    LaunchedEffect(hasGalleryAccess) {
        if (hasGalleryAccess) {
            loading = true
            val found = queryDevicePhotos(context)
            photos.clear()
            photos.addAll(found)
            loading = false
        } else {
            photos.clear()
        }
    }

    // 표시할 폴더를 아직 한 번도 정하지 않았다면 기본값을 저장한다.
    // 기본값은 DCIM/Camera, 없으면 사진이 있는 폴더 전체다.
    // 사용자가 의도적으로 전부 해제한 경우(초기화 완료)에는 다시 덮어쓰지 않는다.
    LaunchedEffect(loading, photos.size) {
        if (loading || visibleFoldersInitialized || photos.isEmpty()) return@LaunchedEffect
        val folders = photos
            .map { galleryFolderPath(it.relativePath) }
            .filter { it.isNotEmpty() && !isPhotoEditorFolderPath(it) }
            .distinct()
        if (folders.isEmpty()) return@LaunchedEffect
        val defaults = if ("DCIM/Camera" in folders) setOf("DCIM/Camera") else folders.toSet()
        visibleFolders = defaults
        visibleFoldersInitialized = true
        galleryPrefs.edit()
            .putStringSet("visible_folders", defaults)
            .putBoolean("visible_folders_initialized", true)
            .apply()
    }

    LaunchedEffect(screen) {
        val wasAlbumList = previousScreen == "editAlbums" || previousScreen == "uploadAlbums"
        if (wasAlbumList && screen != previousScreen) {
            // Clear selection when leaving either album list, including switching
            // directly between editAlbums and uploadAlbums.
            selectedAlbumPaths.clear()
            albumManagementMode = false
        }
        if (screen == "trash" && previousScreen != "trash" && previousScreen != "trashAlbumPhotos") {
            // Entering the trash screen from elsewhere starts with the full list.
            trashSubFilter = TRASH_FILTER_ALL
        }
        if (previousScreen != screen && (screen == "trash" || screen == "trashAlbumPhotos")) {
            // 휴지통 화면을 드나들 때 이전 화면의 선택 상태가 남지 않도록 정리한다.
            selectedTrashUris.clear()
        }
        if (screen != "trash" && screen != "trashAlbumPhotos") selectedTrashUris.clear()
        if (screen != "albumPhotos") {
            albumSelectedUris.clear()
            showAlbumPhotoOverflowMenu = false
            showDeleteSelectedPhotosDialog = false
        }
        previousScreen = screen
    }

    LaunchedEffect(screen, hasAllFilesAccess, hasFullGalleryAccess) {
        if (screen == "trash" && hasAllFilesAccess && hasFullGalleryAccess) refreshTrash()
    }

    // 재편집 [새 앨범] 이름 입력 팝업의 날짜·위치 추천을 지금 열린 편집본 기준으로 준비한다.
    LaunchedEffect(editorReeditMode, editorQueue, editorIndex) {
        val current = editorQueue.getOrNull(editorIndex)
        if (editorReeditMode && current != null) {
            val entry = photos.firstOrNull { it.uri == current.uri } ?: current
            reeditAlbumDateLabel = resolveAlbumDateInfo(listOf(entry)).second
            reeditAlbumLocationLabel = resolveAlbumLocation(listOf(entry))
        }
    }

    val inEditor = editorQueue.isNotEmpty() && editorIndex in editorQueue.indices
    // 지금 화면에 선택된 항목(휴지통·앨범·사진·갤러리)이 있는지. 뒤로가기 한 단계를 정할 때 쓴다.
    fun hasScreenSelection(): Boolean = when (screen) {
        "trash", "trashAlbumPhotos" -> selectedTrashUris.isNotEmpty()
        "editAlbums", "uploadAlbums" -> albumManagementMode || selectedAlbumPaths.isNotEmpty()
        "albumPhotos" -> albumSelectedUris.isNotEmpty()
        "gallery" -> selected.isNotEmpty()
        else -> false
    }
    // 화면별 선택 상태가 있으면 먼저 해제하고 true를 돌려준다. 뒤로가기(상단 ‹ / 시스템)의 공통 첫 단계다.
    fun clearSelectionStep(): Boolean {
        if (!hasScreenSelection()) return false
        when (screen) {
            "trash", "trashAlbumPhotos" -> selectedTrashUris.clear()
            "editAlbums", "uploadAlbums" -> {
                albumManagementMode = false
                selectedAlbumPaths.clear()
            }
            "albumPhotos" -> {
                albumSelectedUris.clear()
                showAlbumPhotoOverflowMenu = false
            }
            "gallery" -> selected.clear()
        }
        return true
    }
    // 편집 화면을 닫고 갤러리 목록을 새로고침한다. 앞서 다른 사진을 [저장]해 기기에 편집본이
    // 생겼을 수 있으므로, 변경 사항 없이 나갈 때도 목록을 다시 읽어 새 파일이 바로 보이게 한다.
    fun exitEditorAndRefresh() {
        editorQueue = emptyList()
        editorIndex = 0
        activeEditAlbumPath = null
        editorReeditMode = false
        editorDirty = false
        editorSaving = false
        scope.launch {
            val refreshed = withContext(Dispatchers.IO) { queryDevicePhotos(context) }
            photos.clear()
            photos.addAll(refreshed)
            syncActiveAlbum(refreshed)
        }
    }
    // 편집 화면 뒤로가기: 변경 사항에 따라 바로 나가거나 종료 확인 팝업을 띄운다.
    SystemBackHandler(enabled = inEditor, diagTag = "EDITOR") {
        when (editorExitAction(editorDirty, editorSaving)) {
            EditorExitAction.EXIT -> exitEditorAndRefresh()
            EditorExitAction.CONFIRM -> showExitDialog = true
            EditorExitAction.BLOCK_WHILE_SAVING ->
                infoMessage = "사진을 저장하는 중입니다. 잠시 후 다시 시도해 주세요."
        }
    }
    // 그 밖의 화면 뒤로가기 처리도 이 한 곳에서만 한다.
    // 콜백 등록은 SystemBackHandler가 Activity의 OnBackInvokedDispatcher에 직접 한다(API 33+).
    //
    // 크게 보기(뷰어)가 떠 있는 동안에는 이 화면 핸들러를 끄고, 뷰어가 자기 뒤로가기 핸들러를
    // 따로 단다(AlbumPhotoViewer 안의 SystemBackHandler). 그래서 뷰어 화면에서는 무슨 일이 있어도
    // "뷰어 닫기" 한 단계만 실행되고, 같은 입력이 두 번 도착해도 앨범 목록 나가기까지 연달아
    // 실행되지 않는다(2026-12-28 실기기 영상: ◁ 한 번에 뷰어→앨범 목록으로 두 단계가 튀었음).
    SystemBackHandler(
        enabled = !inEditor && !showAlbumPhotoViewer && screen != "home",
        diagTag = "OUTER",
        diagDetail = "scr=$screen"
    ) {
        // 실기기 재확인용 진단 로그(한 줄): 뒤로가기 한 번이 어떤 상태로 들어오는지 logcat에서 본다.
        // `adb logcat -s PhotoEditorBack`
        android.util.Log.d("PhotoEditorBack", "back: viewer=$showAlbumPhotoViewer screen=$screen selected=${albumSelectedUris.size}")
        when (albumBackStep(showAlbumPhotoViewer, hasSelection = hasScreenSelection())) {
            AlbumBackStep.CLOSE_VIEWER -> {
                BackDiagLog.add("ACTION:CLOSE_VIEWER", "via=OUTER")
                showAlbumPhotoViewer = false
                return@SystemBackHandler
            }
            AlbumBackStep.CLEAR_SELECTION -> {
                BackDiagLog.add("ACTION:CLEAR_SEL")
                clearSelectionStep()
                return@SystemBackHandler
            }
            AlbumBackStep.LEAVE_SCREEN -> Unit
        }
        if (screen == "trashAlbumPhotos") selectedTrashUris.clear()
        val oldDiagScreen = screen
        val newDiagScreen = screenAfterBack(
            screen = screen,
            activeAlbumPath = activeAlbum?.relativePath,
            restoredOriginScreen = restoredOriginScreen,
            hasActiveTrashAlbum = trashedPhotos.any { it.relativePath == activeTrashAlbumPath }
        )
        BackDiagLog.add("ACTION:LEAVE", "$oldDiagScreen->$newDiagScreen")
        screen = newDiagScreen
        selected.clear()
        albumSelectedUris.clear()
    }
    SideEffect {
        BackDiagState.screen = screen
        BackDiagState.viewer = showAlbumPhotoViewer
        BackDiagState.editor = inEditor
        BackDiagState.sel = albumSelectedUris.size
    }

    if (inEditor) {
        PhotoEditorScreen(
            photo = editorQueue[editorIndex],
            currentIndex = editorIndex + 1,
            totalCount = editorQueue.size,
            reedit = editorReeditMode,
            reeditNewAlbumPrefill = nextReeditAlbumName(
                albumFolderNameOf(editorQueue[editorIndex].relativePath),
                (photos.map { albumFolderNameOf(it.relativePath) } + deletedAlbumPaths.map { albumFolderNameOf(it) }).toSet()
            ),
            reeditAlbumDateLabel = reeditAlbumDateLabel,
            reeditAlbumLocationLabel = reeditAlbumLocationLabel,
            onToggleAlbumNameToken = { value, token -> toggleAlbumNameToken(value, token) },
            onReeditNewAlbumPath = { name -> uniqueAlbumPath(name) },
            onSkip = { advanceEditorQueue() },
            onDelete = {
                requestMoveToTrash(listOf(editorQueue[editorIndex].uri), advanceEditor = true)
            },
            batchAlbumPath = activeEditAlbumPath,
            onSaved = { savedAlbumPath, savedUri, replacedFromUri ->
                // 재편집 [기존 앨범] 저장으로 편집본 URI가 바뀌면 즐겨찾기 하트도 새 URI로 옮긴다.
                // [새 앨범] 저장과 새 편집은 이전 편집본이 그대로 남으므로 옮기지 않는다.
                if (replacedFromUri != null) {
                    updateFavorites(remapFavoriteUri(favoriteUris, replacedFromUri.toString(), savedUri.toString()))
                }
                // 재편집은 기존 편집본을 제자리에서 교체했을 뿐이라, 배치 앨범 경로를 새로 잡지 않는다.
                if (!editorReeditMode && activeEditAlbumPath == null) activeEditAlbumPath = savedAlbumPath
                // Refresh MediaStore after each successful save so the new edit appears immediately.
                scope.launch {
                    val refreshed = withContext(Dispatchers.IO) { queryDevicePhotos(context) }
                    photos.clear()
                    photos.addAll(refreshed)
                    syncActiveAlbum(refreshed)
                }
                advanceEditorQueue()
            },
            onDirtyChanged = { editorDirty = it },
            onSavingChanged = { editorSaving = it },
            onError = { infoMessage = it }
        )
        if (showExitDialog) {
            AlertDialog(
                shape = RoundedCornerShape(CARD_CORNER_DP.dp),
                onDismissRequest = { showExitDialog = false },
                title = { Text("편집 모드를 종료할까요?") },
                text = { Text("현재 사진의 변경사항은 저장되지 않습니다.") },
                confirmButton = {
                    TextButton(onClick = {
                        showExitDialog = false
                        exitEditorAndRefresh()
                    }) {
                        Text("저장 없이 종료", fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExitDialog = false }) { Text("계속 편집") }
                }
            )
        }
    } else {
        val currentDevicePhotos = photos.toList()
        // 표시할 폴더(화이트리스트)에 포함된 폴더의 사진만 갤러리에 보여 준다.
        // 앱 전용 편집본/업로드본(Pictures/PhotoEditor 이하)은 목록에 없으므로 항상 제외된다.
        val galleryPhotos = currentDevicePhotos.filter { isGalleryVisiblePath(it.relativePath, visibleFolders) }
        val visibleGalleryPhotos = galleryPhotos.filter { photo -> galleryDateFilter?.matches(photo.date) ?: true }
        val latestGalleryPhotos = rememberUpdatedState(visibleGalleryPhotos)
        LaunchedEffect(galleryDateFilter) {
            selected.clear()
            galleryListState.scrollToItem(0)
        }
        // 폴더 선택 목록은 상위 폴더를 쪼개 나열하지 않고, 사진이 실제로 있는 말단 경로만 보여 준다.
        val galleryFolderCounts = currentDevicePhotos
            .map { galleryFolderPath(it.relativePath) }
            .filter { it.isNotEmpty() && !isPhotoEditorFolderPath(it) }
            .groupingBy { it }
            .eachCount()
        val availableFolders = galleryFolderCounts.keys
            .sortedWith(compareBy<String> { it.lowercase(Locale.ROOT) }.thenBy { it })
        val editedPhotos = currentDevicePhotos.filter {
            it.relativePath.startsWith("${Environment.DIRECTORY_PICTURES}/PhotoEditor/") &&
                    !it.relativePath.startsWith("${Environment.DIRECTORY_PICTURES}/PhotoEditor/Upload/")
        }
        val uploadPhotos = currentDevicePhotos.filter {
            it.relativePath.startsWith("${Environment.DIRECTORY_PICTURES}/PhotoEditor/Upload/")
        }
        val trashAlbums = trashedPhotos.filter { it.relativePath in deletedAlbumPaths }
            .groupBy { it.relativePath }
            .map { (path, items) ->
                TrashAlbum(path.trimEnd('/').substringAfterLast('/').ifBlank { "앨범" }, path, items.sortedByDescending { it.expiresAt })
            }
            .sortedByDescending { it.photos.maxOfOrNull { photo -> photo.expiresAt } ?: 0L }
        val trashLoosePhotos = trashedPhotos.filter { it.relativePath !in deletedAlbumPaths }
            .sortedByDescending { it.expiresAt }
        fun toggleTrashSelection(uris: List<Uri>) {
            val next = selectedTrashUris.toMutableSet()
            if (uris.isNotEmpty() && uris.all { it in next }) next.removeAll(uris.toSet()) else next.addAll(uris)
            selectedTrashUris.clear()
            selectedTrashUris.addAll(next)
        }
        val visibleTrashAlbums = trashAlbums.filter { trashFilterMatches(it.relativePath, trashSubFilter) }
        val visibleTrashPhotos = trashLoosePhotos.filter { trashFilterMatches(it.relativePath, trashSubFilter) }
        val displayedTrashUris = if (screen == "trashAlbumPhotos") {
            trashAlbums.firstOrNull { it.relativePath == activeTrashAlbumPath }?.photos?.map { it.uri }.orEmpty()
        } else when (trashTab) {
            "albums" -> visibleTrashAlbums.flatMap { it.photos }.map { it.uri }
            "photos" -> visibleTrashPhotos.map { it.uri }
            else -> visibleTrashAlbums.flatMap { it.photos }.map { it.uri } + visibleTrashPhotos.map { it.uri }
        }.distinct()
        val trashAllDisplayedSelected = displayedTrashUris.isNotEmpty() && displayedTrashUris.all { it in selectedTrashUris }
        fun makeAlbums(items: List<PhotoEntry>): List<PhotoAlbum> =
            items.groupBy { it.relativePath.ifBlank { "${Environment.DIRECTORY_PICTURES}/PhotoEditor/" } }
                .map { (path, albumPhotos) ->
                    val folderName = path.trimEnd('/').substringAfterLast('/').ifBlank { "앨범" }
                    PhotoAlbum(folderName, path, albumPhotos.sortedByDescending { it.date })
                }.sortedBy { it.name }

        val editAlbums = makeAlbums(editedPhotos)
        val uploadAlbums = makeAlbums(uploadPhotos)

        Scaffold(
            containerColor = CanvasColor,
            snackbarHost = {
                // 복원 완료 시 하단에 "N장 복원됨" + [바로보기] 버튼을 일정 시간 보여 준다.
                SnackbarHost(hostState = restoreSnackbarHost) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(CARD_CORNER_DP.dp),
                        containerColor = Ink,
                        contentColor = Color.White,
                        actionContentColor = Color(0xFF9FC2FF),
                        dismissActionContentColor = Color.White
                    )
                }
            },
            bottomBar = {
                AnimatedVisibility(visible = screen == "gallery" && selected.isNotEmpty()) {
                    // 시안 v3: 불투명 배경 + 단일 흰 카드 + 세로형 버튼. [해제]는 두지 않고 뒤로가기로 선택을 푼다.
                    SlimSelectionBar(
                        badgeText = "${selected.size}개 선택됨",
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                    ) {
                        SlimBarButton(
                            "plus",
                            "새 편집 앨범 만들기",
                            enabled = selected.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) { startEditingSelectedPhotos() }
                    }
                }
                AnimatedVisibility(visible = screen == "albumPhotos" && albumSelectedUris.isNotEmpty()) {
                    // 앨범 상세의 다중 선택 바.
                    // 편집 앨범 사진 목록: [재편집 | 용량 조절 | 즐겨찾기 | 공유]
                    // 용량 조절 사진 목록: [재편집 | 공유]
                    // [삭제]는 되돌리기 어려운 동작이라 상단 ⋮ 메뉴에 둔다.
                    val albumForBar = activeAlbum
                    val editAlbum = isReeditAlbumPath(albumForBar?.relativePath)
                    val actions = if (editAlbum) EDIT_ALBUM_PHOTO_ACTIONS else UPLOAD_ALBUM_PHOTO_ACTIONS
                    SlimSelectionBar(
                        badgeText = "${albumSelectedUris.size}개 선택됨",
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                    ) {
                        actions.forEachIndexed { index, action ->
                            if (index > 0) SlimBarDivider()
                            SlimBarButton(
                                action.icon,
                                action.label,
                                enabled = albumForBar != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                when (action) {
                                    AlbumPhotoAction.REEDIT -> {
                                        val queue = albumForBar?.photos?.filter { it.uri in albumSelectedUris }.orEmpty()
                                        if (queue.isNotEmpty()) {
                                            albumSelectedUris.clear()
                                            // 편집 앨범의 편집본을 고른 편집은 재편집(제자리 교체)이다.
                                            editorReeditMode = editAlbum
                                            editorQueue = queue
                                            editorIndex = 0
                                            activeEditAlbumPath = if (editorReeditMode) null else albumForBar?.relativePath
                                        }
                                    }
                                    AlbumPhotoAction.RESIZE -> copySelectedAlbumPhotosToResize(albumForBar, albumSelectedUris.toList())
                                    AlbumPhotoAction.FAVORITE -> toggleFavoritePhotos(albumSelectedUris.toList())
                                    AlbumPhotoAction.SHARE -> shareAlbumPhotos(albumForBar, albumSelectedUris.toList())
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(visible = screen == "editAlbums" && albumManagementMode) {
                    // 편집한 앨범(editAlbums)을 길게 눌러 고른 동안의 하단 선택 바:
                    // [원본 정리 | 재편집 | 용량 조절 | 앨범 합치기] 네 칸을 같은 폭으로 놓는다.
                    // 앨범 삭제·이름 변경은 되돌리기 어려운 앨범 자체 동작이라 상단 ⋮ 에만 둔다.
                    SlimSelectionBar(
                        badgeText = "${selectedAlbumPaths.size}개 선택됨",
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                    ) {
                        ALBUM_ACTION_BAR_ORDER.forEachIndexed { index, action ->
                            if (index > 0) SlimBarDivider()
                            SlimBarButton(
                                icon = action.icon,
                                label = action.label,
                                enabled = isAlbumActionEnabled(action, selectedAlbumPaths.size),
                                modifier = Modifier.weight(1f)
                            ) {
                                when (action) {
                                    AlbumAction.CLEANUP_ORIGINALS -> openOriginalCleanup()
                                    AlbumAction.REEDIT -> startReeditAlbums(selectedAlbumPaths.toList())
                                    AlbumAction.RESIZE -> copyAlbumsToResize(selectedAlbumPaths.toList())
                                    AlbumAction.MERGE -> openMergeAlbumsDialog()
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(visible = screen == "uploadAlbums" && albumManagementMode) {
                    // 용량 조절 앨범(uploadAlbums)의 선택 바: [앨범 합치기 | 용량 조절].
                    // 앨범 삭제·이름 변경은 편집 앨범과 같이 상단 ⋮ 메뉴에 둔다.
                    val selectedUploadAlbums = uploadAlbums.filter { it.relativePath in selectedAlbumPaths }
                    SlimSelectionBar(
                        badgeText = if (selectedAlbumPaths.size == 1) {
                            val album = selectedUploadAlbums.firstOrNull()
                            "${selectedAlbumPaths.size}개 선택됨 · ${album?.photos?.size ?: 0}장 ${formatBytes(album?.photos?.sumOf { it.sizeBytes } ?: 0L)}"
                        } else "${selectedAlbumPaths.size}개 선택됨",
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                    ) {
                        UPLOAD_ALBUM_ACTION_BAR_ORDER.forEachIndexed { index, action ->
                            if (index > 0) SlimBarDivider()
                            SlimBarButton(
                                icon = action.icon,
                                label = action.label,
                                enabled = isUploadAlbumActionEnabled(action, selectedAlbumPaths.size),
                                modifier = Modifier.weight(1f)
                            ) {
                                when (action) {
                                    UploadAlbumAction.MERGE -> openMergeAlbumsDialog()
                                    UploadAlbumAction.RESIZE -> openResizeDialog(selectedAlbumPaths.toList())
                                }
                            }
                        }
                    }
                }
            }
        ) { padding ->
            // 에디토리얼 화면(갤러리·앨범 사진)은 공통 제목 줄 대신 화면 안에서
            // 큰 제목 + 작은 날짜 라벨 헤더를 그리고, 좌우 여백도 조금 더 넉넉히 쓴다.
            val editorialScreen = screen == "gallery" || screen == "albumPhotos"
            Column(
                Modifier.fillMaxSize().padding(padding)
                    .padding(horizontal = if (editorialScreen) 20.dp else 16.dp)
                    .padding(top = 12.dp, bottom = 12.dp)
            ) {
                if (!editorialScreen) {
                Row(
                    Modifier.fillMaxWidth().height(44.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        when (screen) {
                            "settings" -> "설정"
                            "visibleFolders" -> "표시할 폴더 선택"
                            "gallery" -> "갤러리 사진 보기"
                            "editAlbums" -> "편집한 사진"
                            "uploadAlbums" -> "용량 조절"
                            "backup" -> "백업"
                            "albumPhotos" -> activeAlbum?.let { selectedAlbum ->
                                (editAlbums + uploadAlbums).firstOrNull { it.relativePath == selectedAlbum.relativePath }?.name ?: selectedAlbum.name
                            } ?: "앨범"
                            "trash" -> if (selectedTrashUris.isNotEmpty()) "${selectedTrashUris.size}개 선택됨" else "휴지통"
                            "trashAlbumPhotos" -> if (selectedTrashUris.isNotEmpty()) "${selectedTrashUris.size}개 선택됨"
                                else trashAlbums.firstOrNull { it.relativePath == activeTrashAlbumPath }?.name ?: "휴지통 앨범"
                            "restoredPreview" -> "복원된 항목"
                            else -> "PhotoEditor"
                        },
                        color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold
                    )
                    if (screen == "trash" || screen == "trashAlbumPhotos") {
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .clickable(enabled = displayedTrashUris.isNotEmpty()) {
                                    if (trashAllDisplayedSelected) {
                                        selectedTrashUris.clear()
                                    } else {
                                        selectedTrashUris.clear()
                                        selectedTrashUris.addAll(displayedTrashUris)
                                    }
                                }
                                .semantics { contentDescription = "전체 선택" },
                            contentAlignment = Alignment.Center
                        ) {
                            LucideIcon(
                                "check-check", Modifier.size(23.dp),
                                color = if (trashAllDisplayedSelected) Accent else Ink
                            )
                        }
                    }
                    if (screen == "editAlbums" || screen == "uploadAlbums") {
                        // 편집한 사진·용량 조절 앨범 목록 모두 우상단 ⋮ 메뉴로 앨범 자체를 다룬다
                        // ([이름 변경](tag-cog) · [앨범 삭제]). 용량 조절 앨범은 예전에 하단 바 끝에
                        // 있던 분리된 [삭제]를 없애고 이 메뉴로 옮겼다.
                        Spacer(Modifier.weight(1f))
                        Box {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape)
                                    .clickable { showAlbumOverflowMenu = true }
                                    .semantics { contentDescription = "더보기" },
                                contentAlignment = Alignment.Center
                            ) {
                                LucideIcon("ellipsis-vertical", Modifier.size(24.dp))
                            }
                            DropdownMenu(
                                expanded = showAlbumOverflowMenu,
                                onDismissRequest = { showAlbumOverflowMenu = false },
                                shape = RoundedCornerShape(CARD_CORNER_DP.dp),
                                containerColor = SurfaceWarm
                            ) {
                                // 앨범 안의 사진을 다루는 동작(원본 정리·재편집·용량 조절·앨범 합치기)은
                                // 길게 눌러 고른 뒤 하단 선택 바에서 하고, 여기에는 앨범 자체를 다루는
                                // [이름 변경]과 [앨범 삭제] 두 항목만 남긴다(항목이 둘뿐이라 구분선은 없다).
                                ALBUM_OVERFLOW_ORDER.forEach { action ->
                                    val enabled = isAlbumOverflowActionEnabled(action, selectedAlbumPaths.size)
                                    val contentColor = when {
                                        !enabled -> Muted.copy(alpha = 0.45f)
                                        action == AlbumOverflowAction.DELETE -> Color(0xFFC65C5C)
                                        else -> Ink
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                action.label,
                                                color = contentColor,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        },
                                        leadingIcon = {
                                            LucideIcon(action.icon, Modifier.size(19.dp), color = contentColor)
                                        },
                                        enabled = enabled,
                                        onClick = {
                                            showAlbumOverflowMenu = false
                                            when (action) {
                                                AlbumOverflowAction.RENAME -> openRenameAlbumDialog()
                                                AlbumOverflowAction.DELETE -> showDeleteAlbumDialog = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (screen == "backup") {
                        Spacer(Modifier.weight(1f))
                        // 백업 ZIP이 쌓이는 Download/PhotoEditor/Backups 폴더를 기기 파일 앱에서 연다.
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .clickable {
                                    if (!openBackupFolder(context)) {
                                        android.widget.Toast.makeText(
                                            context,
                                            "다운로드 폴더를 열 수 있는 앱을 찾을 수 없습니다.",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .semantics { contentDescription = "백업 폴더 열기" },
                            contentAlignment = Alignment.Center
                        ) {
                            LucideIcon("folder-symlink", Modifier.size(23.dp))
                        }
                    }
                    if (screen == "home") {
                        // 휴지통은 화면 맨 아래 메뉴로 옮겼다. 여기서는 [설정]만 둔다.
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.size(44.dp).clickable {
                            screen = "settings"
                            if (hasGalleryAccess) scope.launch {
                                val found = queryDevicePhotos(context)
                                photos.clear()
                                photos.addAll(found)
                            }
                        }.semantics { contentDescription = "설정" }, contentAlignment = Alignment.Center) {
                            LucideIcon("settings", Modifier.size(24.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                }

                when (screen) {
                    "settings" -> {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(LineWarm))
                            Row(Modifier.fillMaxWidth().clickable { screen = "visibleFolders" }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                LucideIcon("folder", Modifier.size(24.dp))
                                Text("표시할 폴더 선택", color = Ink, style = SectionTitleStyle)
                            }
                        }
                    }
                    "visibleFolders" -> {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(LineWarm))
                            Text(
                                "선택한 폴더의 사진만 갤러리 사진 보기에 표시됩니다.",
                                color = Muted, fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                            if (availableFolders.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("표시할 폴더가 없어요.", color = Muted, fontSize = 14.sp)
                                }
                            } else {
                                val folderListState = rememberLazyListState()
                                FastScrollFrame(
                                    target = rememberFastScrollTarget(folderListState),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    androidx.compose.foundation.lazy.LazyColumn(
                                        state = folderListState,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(availableFolders.size) { index ->
                                            val folder = availableFolders[index]
                                            val checked = folder in visibleFolders
                                            Row(Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox,
                                                onValueChange = { toggleVisibleFolder(folder) }).padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                LucideIcon("folder", Modifier.size(24.dp))
                                                Column(Modifier.weight(1f).semantics { contentDescription = folder },
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        folder.substringAfterLast('/').ifBlank { folder },
                                                        color = Ink, style = SectionTitleStyle
                                                    )
                                                    Text(folder, color = Muted, fontSize = 12.sp)
                                                }
                                                Text("${galleryFolderCounts[folder] ?: 0}장", color = Muted, fontSize = 13.sp)
                                                Checkbox(checked = checked, onCheckedChange = null)
                                            }
                                            Box(Modifier.fillMaxWidth().height(1.dp).background(LineWarm))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "home" -> {
                        // 한 화면 배분: 갤러리 카드는 4열 × 4줄 그리드 높이에 딱 맞추고(아래 자투리 없음),
                        // 편집한 사진·용량 조절 카드는 적정 높이(최대 HOME_ALBUM_CARD_MAX_DP)로 두며,
                        // 남는 높이는 화면 맨 아래 [휴지통]·[백업] 메뉴 위 여백으로 둔다.
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val homeRows = homeGalleryRows(galleryPhotos).size
                            val homeLayout = homeLayoutDp(maxWidth.value, maxHeight.value, homeRows)
                            Column(
                                Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(HOME_CARD_SPACING_DP.dp)
                            ) {
                                Box(
                                    Modifier.fillMaxWidth().height(homeLayout.galleryCardHeightDp.dp)
                                        .clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                                        .background(SurfaceWarm)
                                        .clickable { screen = "gallery" }
                                        .padding(HOME_CARD_PADDING_DP.dp)
                                ) {
                                    Column(
                                        Modifier.fillMaxSize(),
                                        // 제목은 위에, 그리드는 카드 바닥 여백 바로 위에 붙인다.
                                        // (글자 높이 추정이 몇 dp 어긋나도 아래 자투리 여백이 생기지 않는다.)
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("갤러리 사진 보기", color = Ink, style = SectionTitleStyle)
                                        if (loading) {
                                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(color = Accent)
                                            }
                                        } else if (galleryPhotos.isEmpty()) {
                                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                                Text("갤러리 사진 보기", color = Muted, fontSize = 14.sp)
                                            }
                                        } else {
                                            // 남은 폭·높이 중 작은 쪽에 맞춰 한 칸 크기를 정해 4줄이 모두 보이게 한다.
                                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                                val gap = HOME_GALLERY_GAP_DP.dp
                                                val cell = minOf(
                                                    homeLayout.cellDp,
                                                    homeGalleryCellDp(maxWidth.value, maxHeight.value)
                                                ).dp
                                                val rows = homeGalleryRows(galleryPhotos)
                                                // 16장 미만(마지막 줄 포함)은 왼쪽 위부터 채운다(가운데 정렬하지 않는다).
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalArrangement = Arrangement.spacedBy(gap, Alignment.Top)
                                                ) {
                                                    rows.forEach { rowPhotos ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.Start)
                                                        ) {
                                                            rowPhotos.forEach { photo ->
                                                                AlbumCoverImage(
                                                                    photo,
                                                                    Modifier.size(cell),
                                                                    cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(
                                    Modifier.fillMaxWidth().height(homeLayout.albumCardHeightDp.dp),
                                    horizontalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp)
                                ) {
                                    Box(
                                        Modifier.weight(1f).fillMaxHeight()
                                            .clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                                            .background(SurfaceWarm)
                                            .clickable { screen = "editAlbums" }
                                            .padding(CARD_PADDING_DP.dp)
                                    ) {
                                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("편집한 사진", color = Ink, style = SectionTitleStyle)
                                            AlbumPreviewRow(editAlbums, Modifier.weight(1f).fillMaxWidth())
                                        }
                                    }
                                    Box(
                                        Modifier.weight(1f).fillMaxHeight()
                                            .clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                                            .background(SurfaceWarm)
                                            .clickable { screen = "uploadAlbums" }
                                            .padding(CARD_PADDING_DP.dp)
                                    ) {
                                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("용량 조절", color = Ink, style = SectionTitleStyle)
                                            AlbumPreviewRow(uploadAlbums, Modifier.weight(1f).fillMaxWidth())
                                        }
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                // 화면 맨 아래 메뉴. 백업 화면 안에 [백업 만들기]·[백업 이력] 탭이 있어
                                // [백업] 하나로 열고(선택 앨범 없이), 이력은 그 안의 탭에서 본다.
                                Row(
                                    Modifier.fillMaxWidth().height(homeLayout.menuHeightDp.dp),
                                    horizontalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp)
                                ) {
                                    HomeMenuButton("trash", "휴지통", Modifier.weight(1f)) {
                                        screen = "trash"
                                    }
                                    HomeMenuButton("archive", "백업", Modifier.weight(1f)) {
                                        backupInitialPaths = emptySet()
                                        backupStartsOnHistory = false
                                        screen = "backup"
                                    }
                                }
                            }
                        }
                    }
                    "gallery" -> {
                        if (loading) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Accent)
                            }
                        } else {
                            // 에디토리얼 헤더 + 비대칭 벤토 그리드.
                            // 폭을 먼저 재서 4열 벤토 배치(plan)를 만들고, 그 배치의 실제 칸 사각형으로
                            // 드래그 hit-test를 한다.
                            BoxWithConstraints(Modifier.fillMaxSize()) {
                                val gridWidthDp = maxWidth.value
                                val galleryPlan = remember(visibleGalleryPhotos, gridWidthDp) {
                                    // 같은 날짜 사진끼리만 벤토 그리드로 묶고, 날짜마다 라벨을 둔다.
                                    planGalleryBento(
                                        visibleGalleryPhotos.map { it.date },
                                        visibleGalleryPhotos.map { bentoAspect(it.width, it.height) },
                                        gridWidthDp
                                    )
                                }
                                Column(Modifier.fillMaxSize()) {
                                    // 사진이 0장이어도 "갤러리" 헤더와 날짜 조회·필터 해제 아이콘은 위에 그대로 둔다.
                                    val filterClearIcon: (@Composable RowScope.() -> Unit)? = if (galleryDateFilter != null) {
                                        {
                                            // 조회기간 텍스트 바로 옆. 탭하면 날짜 필터를 푼다.
                                            Box(
                                                Modifier.size(36.dp).clip(CircleShape)
                                                    .clickable { galleryDateFilter = null }
                                                    .semantics { contentDescription = "필터 해제" },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                LucideIcon("calendar-x", Modifier.size(18.dp), color = Muted)
                                            }
                                        }
                                    } else {
                                        null
                                    }
                                    // 오른쪽 위 전체선택(check-check): 보이는 사진이 전부 선택되면 전체 해제,
                                    // 하나라도 빠져 있으면 보이는 사진을 전부 선택한다.
                                    val galleryAllVisibleSelected =
                                        allVisibleSelected(selected, visibleGalleryPhotos.map { it.uri })
                                    EditorialHeader(
                                        title = "갤러리",
                                        subtitle = when {
                                            galleryDateFilter != null -> galleryFilterSubtitle(galleryDateFilter!!)
                                            visibleGalleryPhotos.isEmpty() -> ""
                                            else -> editorialDateLabel(visibleGalleryPhotos)
                                        },
                                        subtitleIcon = filterClearIcon
                                    ) {
                                        Box(
                                            Modifier.size(44.dp).clip(CircleShape)
                                                .clickable(enabled = visibleGalleryPhotos.isNotEmpty()) {
                                                    val next = toggleVisibleSelection(
                                                        selected.toList(),
                                                        visibleGalleryPhotos.map { it.uri }
                                                    )
                                                    selected.clear()
                                                    selected.addAll(next)
                                                }
                                                .semantics {
                                                    contentDescription =
                                                        if (galleryAllVisibleSelected) "전체 선택 해제" else "전체 선택"
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            LucideIcon(
                                                "check-check", Modifier.size(22.dp),
                                                color = when {
                                                    visibleGalleryPhotos.isEmpty() -> Muted.copy(alpha = 0.4f)
                                                    galleryAllVisibleSelected -> Accent
                                                    else -> Ink
                                                }
                                            )
                                        }
                                        Spacer(Modifier.width(2.dp))
                                        Box(
                                            Modifier.size(44.dp).clip(CircleShape)
                                                .clickable { showGalleryCalendar = true }
                                                .semantics { contentDescription = "날짜 조회" },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            LucideIcon("calendar-days", Modifier.size(23.dp), color = Ink)
                                        }
                                    }
                                    if (visibleGalleryPhotos.isEmpty()) {
                                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                when {
                                                    !hasGalleryAccess -> {
                                                        Text("갤러리 사진 접근 권한이 필요해요", color = Ink, fontWeight = FontWeight.SemiBold)
                                                        Text("모든 사진을 표시하려면 사진 접근을 허용해 주세요.", color = Muted, fontSize = 13.sp)
                                                        Button(onClick = { permissionLauncher.launch(galleryReadPermissions()) }) { Text("갤러리 접근 허용") }
                                                    }
                                                    visibleFolders.isEmpty() -> {
                                                        Text("표시할 폴더가 없어요", color = Ink, fontWeight = FontWeight.SemiBold)
                                                        Text("표시할 폴더를 먼저 선택해 주세요.", color = Muted, fontSize = 13.sp)
                                                        TextButton(onClick = { screen = "visibleFolders" }) { Text("표시할 폴더 선택") }
                                                    }
                                                    // 날짜 필터 때문에 0장이면 제목·필터 해제 버튼 없이 안내 문구만 중앙에 둔다.
                                                    galleryDateFilter != null -> Text("선택한 날짜 범위에 해당하는 사진이 없어요", color = Muted, fontSize = 13.sp)
                                                    else -> {
                                                        Text("표시할 사진이 없어요", color = Ink, fontWeight = FontWeight.SemiBold)
                                                        Text("선택한 폴더에 사진이 있는지 확인해 주세요.", color = Muted, fontSize = 13.sp)
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        // 길게 누른 뒤 드래그하면 지나간 사진이 선택/해제되고,
                                        // 손가락이 위·아래 가장자리에 머물면 그리드가 스스로 스크롤된다.
                                        val galleryDrag = remember { DragRangeGesture<Uri>() }
                                        galleryDrag.items = { latestGalleryPhotos.value.map { it.uri } }
                                        galleryDrag.selected = { selected.toList() }
                                        galleryDrag.apply = { next ->
                                            selected.clear()
                                            selected.addAll(next)
                                        }
                                        // 날짜 라벨 줄이 사이에 껴 있어도 배치의 밴드만 골라 실제 칸 경계로 히트 테스트한다.
                                        galleryDrag.indexAt = { position ->
                                            dragIndexAt(
                                                galleryBentoItemBounds(
                                                    galleryPlan,
                                                    galleryListState.visibleBentoBands(),
                                                    density.density
                                                ),
                                                position
                                            )
                                        }
                                        DragRangeAutoScroll(
                                            gesture = galleryDrag,
                                            edgePx = with(density) { DRAG_AUTO_SCROLL_EDGE_DP.dp.toPx() },
                                            maxStepPx = with(density) { DRAG_AUTO_SCROLL_MAX_STEP_DP.dp.toPx() },
                                            bottomInsetPx = { 0f },
                                            scrollBy = { dy -> galleryListState.scrollBy(dy) }
                                        )
                                        GalleryBentoGrid(
                                            photos = visibleGalleryPhotos,
                                            plan = galleryPlan,
                                            bandState = galleryListState,
                                            selected = selected,
                                            favoriteUris = favoriteUris,
                                            onPhotoTap = { index ->
                                                val uri = visibleGalleryPhotos[index].uri
                                                if (selected.contains(uri)) selected.remove(uri) else selected.add(uri)
                                            },
                                            modifier = Modifier.weight(1f).fillMaxWidth()
                                                .nestedScroll(pullRefreshConnection)
                                                .dragRangeSelect(galleryDrag)
                                        )
                                    }
                                }
                            }
                        }
                        if (refreshing || pullDistance > 0f) {
                            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.size(36.dp).background(SurfaceWarm, CircleShape), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(22.dp), color = Accent, strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                    "editAlbums", "uploadAlbums" -> {
                        val albums = (if (screen == "editAlbums") editAlbums else uploadAlbums)
                            .sortedByDescending { it.photos.maxOfOrNull { photo -> photo.date } ?: 0L }
                        if (albums.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    if (screen == "editAlbums") "편집한 사진 앨범이 아직 없어요." else "용량 조절 앨범이 아직 없어요.",
                                    color = Muted, fontSize = 14.sp
                                )
                            }
                        } else {
                            val albumGridState = rememberLazyGridState()
                            // 앨범 목록도 길게 눌러 드래그하면 지나간 앨범이 선택/해제된다.
                            val albumDrag = remember { DragRangeGesture<String>() }
                            albumDrag.items = { albums.map { it.relativePath } }
                            albumDrag.selected = { selectedAlbumPaths.toList() }
                            albumDrag.apply = { next ->
                                selectedAlbumPaths.clear()
                                selectedAlbumPaths.addAll(next)
                            }
                            albumDrag.indexAt = { position -> albumGridState.dragIndexOf(position) }
                            albumDrag.onStart = { albumManagementMode = true }
                            albumDrag.onFinish = {
                                if (selectedAlbumPaths.isEmpty()) albumManagementMode = false
                            }
                            DragRangeAutoScroll(
                                gesture = albumDrag,
                                edgePx = with(density) { DRAG_AUTO_SCROLL_EDGE_DP.dp.toPx() },
                                maxStepPx = with(density) { DRAG_AUTO_SCROLL_MAX_STEP_DP.dp.toPx() },
                                bottomInsetPx = { 0f },
                                scrollBy = { dy -> albumGridState.scrollBy(dy) }
                            )
                            val albumScrollTarget = rememberFastScrollTarget(albumGridState)
                            FastScrollFrame(
                                target = albumScrollTarget,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    state = albumGridState,
                                    modifier = Modifier.fillMaxSize().dragRangeSelect(albumDrag),
                                    horizontalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp),
                                    verticalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp)
                                ) {
                                    items(albums.size, key = { albums[it].relativePath }, span = { index ->
                                        androidx.compose.foundation.lazy.grid.GridItemSpan(if (index % 3 == 0) 2 else 1)
                                    }) { index ->
                                        val album = albums[index]
                                        val wide = index % 3 == 0
                                        val isAlbumSelected = album.relativePath in selectedAlbumPaths
                                        Column(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                                                .background(if (isAlbumSelected) AccentSoft else SurfaceWarm)
                                                .pointerInput(album.relativePath, albumManagementMode) {
                                                    // 길게 누르기·드래그 선택은 그리드 전체 제스처가 맡는다.
                                                    detectTapGestures(
                                                        onTap = {
                                                            if ((screen == "editAlbums" || screen == "uploadAlbums") && albumManagementMode) {
                                                                if (album.relativePath in selectedAlbumPaths) selectedAlbumPaths.remove(album.relativePath)
                                                                else selectedAlbumPaths.add(album.relativePath)
                                                                if (selectedAlbumPaths.isEmpty()) albumManagementMode = false
                                                            } else {
                                                                albumSelectedUris.clear()
                                                                activeAlbum = album
                                                                screen = "albumPhotos"
                                                            }
                                                        }
                                                    )
                                                }
                                                .padding(CARD_PADDING_DP.dp),
                                            verticalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            val resizeState = if (screen == "uploadAlbums") {
                                                remember(album.relativePath, resizeStateVersion) {
                                                    resizeStateStore.stateOf(album.relativePath)
                                                }
                                            } else {
                                                ResizeAlbumState()
                                            }
                                            // 썸네일 오른쪽 아래에 장수 칩을 띄우고, 썸네일 아래 "N장" 글자 줄은 없앴다.
                                            Box(Modifier.fillMaxWidth().aspectRatio(if (wide) 1.8f else 1f)) {
                                                BentoAlbumCover(album.photos, Modifier.matchParentSize())
                                                Text(
                                                    "${album.photos.size}장",
                                                    modifier = Modifier.align(Alignment.BottomEnd)
                                                        .padding(6.dp)
                                                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                                    color = Color.White,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            if (screen == "uploadAlbums") {
                                                // 제목 바로 앞 expand 아이콘: 압축 전에는 연한 회색, 압축을 마치면 진한 올리브색.
                                                Row(verticalAlignment = Alignment.Top) {
                                                    LucideIcon(
                                                        "expand",
                                                        Modifier.padding(top = 2.dp).size(15.dp),
                                                        color = if (resizeState.compressed) {
                                                            Accent
                                                        } else {
                                                            Muted.copy(alpha = 0.4f)
                                                        }
                                                    )
                                                    Text(
                                                        album.name,
                                                        modifier = Modifier.padding(start = 5.dp).weight(1f, fill = false),
                                                        color = Ink,
                                                        style = SectionTitleStyle
                                                    )
                                                }
                                                // 제목 아래 칩: 압축 전에는 지금 용량, 압축을 마치면 "압축 전 → 지금".
                                                val albumTotalBytes = album.photos.sumOf { it.sizeBytes }
                                                val sizeLabel = resizeAlbumSizeChipLabel(resizeState, albumTotalBytes)
                                                if (sizeLabel != null) {
                                                    Text(
                                                        sizeLabel,
                                                        modifier = Modifier
                                                            .background(
                                                                if (resizeState.compressed) AccentSoft else SurfaceMuted,
                                                                RoundedCornerShape(50)
                                                            )
                                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                                        color = if (resizeState.compressed) Accent else Muted,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (resizeState.compressed) {
                                                            FontWeight.SemiBold
                                                        } else {
                                                            FontWeight.Normal
                                                        }
                                                    )
                                                }
                                            } else {
                                                Text(album.name, color = Ink, style = SectionTitleStyle)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "backup" -> {
                        BackupScreen(
                            albums = editAlbums.map { album ->
                                BackupAlbum(album.name, album.relativePath, album.photos.map { it.uri })
                            },
                            initialPaths = backupInitialPaths,
                            startsOnHistory = backupStartsOnHistory
                        )
                    }
                    "albumPhotos" -> {
                        val album = activeAlbum
                        if (album == null || album.photos.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("표시할 사진이 없어요.", color = Muted, fontSize = 14.sp)
                            }
                        } else {
                            // 에디토리얼 헤더(앨범명 크게 + 촬영일 범위 작게) + 비대칭 벤토 그리드.
                            val albumBandState = rememberLazyListState()
                            BoxWithConstraints(Modifier.fillMaxSize()) {
                                val albumWidthDp = maxWidth.value
                                val albumPlan = remember(album.relativePath, album.photos, albumWidthDp) {
                                    planBentoBands(
                                        album.photos.map { bentoAspect(it.width, it.height) },
                                        albumWidthDp
                                    )
                                }
                                Column(Modifier.fillMaxSize()) {
                                    EditorialHeader(
                                        title = album.name,
                                        subtitle = editorialDateLabel(album.photos)
                                    ) {
                                        // 하단 선택 바에서 걷어낸 [삭제]는 상단 오른쪽 ⋮ 메뉴로 올라왔다.
                                        // 사진을 고르지 않았으면 항목이 꺼져 있고, 누르면 고른 사진들을
                                        // 시스템 휴지통으로 보낸다(끝나면 finishTrashRequest가 선택을 비운다).
                                        Box {
                                            Box(
                                                Modifier.size(44.dp).clip(CircleShape)
                                                    .clickable { showAlbumPhotoOverflowMenu = true }
                                                    .semantics { contentDescription = "더보기" },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                LucideIcon("ellipsis-vertical", Modifier.size(24.dp))
                                            }
                                            DropdownMenu(
                                                expanded = showAlbumPhotoOverflowMenu,
                                                onDismissRequest = { showAlbumPhotoOverflowMenu = false },
                                                shape = RoundedCornerShape(CARD_CORNER_DP.dp),
                                                containerColor = SurfaceWarm
                                            ) {
                                                val deleteEnabled = albumSelectedUris.isNotEmpty()
                                                val deleteColor = if (deleteEnabled) {
                                                    Color(0xFFC65C5C)
                                                } else {
                                                    Muted.copy(alpha = 0.45f)
                                                }
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            "삭제",
                                                            color = deleteColor,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        LucideIcon("trash", Modifier.size(19.dp), color = deleteColor)
                                                    },
                                                    enabled = deleteEnabled,
                                                    onClick = {
                                                        showAlbumPhotoOverflowMenu = false
                                                        // 삭제 확인창(『N개의 사진을 삭제할까요?』)을 거쳐 휴지통으로 보낸다.
                                                        if (albumSelectedUris.isNotEmpty()) showDeleteSelectedPhotosDialog = true
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    // 일반 탭은 크게 보기, 선택 중 탭은 개별 토글,
                                    // 길게 누른 뒤 드래그하면 범위 연속 선택/해제한다.
                                    val albumPhotoDrag = remember { DragRangeGesture<Uri>() }
                                    albumPhotoDrag.items = { album.photos.map { it.uri } }
                                    albumPhotoDrag.selected = { albumSelectedUris.toList() }
                                    albumPhotoDrag.apply = { next ->
                                        albumSelectedUris.clear()
                                        albumSelectedUris.addAll(next)
                                    }
                                    albumPhotoDrag.indexAt = { position ->
                                        dragIndexAt(
                                            bentoItemBounds(
                                                albumPlan,
                                                albumBandState.visibleBentoBands(),
                                                density.density
                                            ),
                                            position
                                        )
                                    }
                                    DragRangeAutoScroll(
                                        gesture = albumPhotoDrag,
                                        edgePx = with(density) { DRAG_AUTO_SCROLL_EDGE_DP.dp.toPx() },
                                        maxStepPx = with(density) { DRAG_AUTO_SCROLL_MAX_STEP_DP.dp.toPx() },
                                        bottomInsetPx = { 0f },
                                        scrollBy = { dy -> albumBandState.scrollBy(dy) }
                                    )
                                    BentoPhotoGrid(
                                        photos = album.photos,
                                        plan = albumPlan,
                                        bandState = albumBandState,
                                        selected = albumSelectedUris,
                                        favoriteUris = favoriteUris,
                                        onPhotoTap = { index ->
                                            val photo = album.photos[index]
                                            val number = albumSelectedUris.indexOf(photo.uri) + 1
                                            if (albumSelectedUris.isNotEmpty()) {
                                                if (number > 0) albumSelectedUris.remove(photo.uri)
                                                else albumSelectedUris.add(photo.uri)
                                            } else {
                                                albumViewerStartIndex = index
                                                showAlbumPhotoViewer = true
                                                BackDiagLog.add("OPEN_VIEWER", "idx=$index scr=$screen")
                                            }
                                        },
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                            .dragRangeSelect(albumPhotoDrag)
                                    )
                                }
                            }
                        }
                    }
                    "trash" -> {
                        when {
                            Build.VERSION.SDK_INT < Build.VERSION_CODES.R -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("시스템 휴지통은 Android 11 이상에서 사용할 수 있어요.", color = Muted, fontSize = 14.sp)
                                }
                            }
                            !hasAllFilesAccess -> {
                                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center) {
                                    Text("휴지통을 보려면 모든 파일 접근 권한이 필요해요.", color = Ink, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = { requestAllFilesAccess() }) { Text("권한 설정 열기") }
                                }
                            }
                            !hasFullGalleryAccess -> {
                                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center) {
                                    Text("휴지통의 모든 사진을 조회하려면 사진 전체 접근 권한이 필요해요.", color = Ink, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = { permissionLauncher.launch(galleryReadPermissions()) }) { Text("사진 전체 접근 허용") }
                                }
                            }
                            trashLoading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = Accent)
                                }
                            }
                            else -> {
                                TrashScreenContent(
                                    allPhotos = trashedPhotos.toList(),
                                    albums = visibleTrashAlbums,
                                    photos = visibleTrashPhotos,
                                    selectedTab = trashTab,
                                    subFilter = trashSubFilter,
                                    selectedUris = selectedTrashUris.toSet(),
                                    onTabChange = { tab ->
                                        trashTab = tab
                                        trashSubFilter = TRASH_FILTER_ALL
                                        selectedTrashUris.clear()
                                    },
                                    onSubFilterChange = { filter ->
                                        trashSubFilter = filter
                                        selectedTrashUris.clear()
                                    },
                                    onSelectionChange = { next ->
                                        selectedTrashUris.clear()
                                        selectedTrashUris.addAll(next)
                                    },
                                    onRestoreSelected = { uris -> requestRestore(uris) },
                                    onDeleteSelected = { uris -> requestPermanentDelete(uris, "선택한 항목") },
                                    onOpenPhoto = { photo ->
                                        selectedTrashPhoto = photo
                                        showTrashPhotoDialog = true
                                    },
                                    onOpenAlbum = { album ->
                                        activeTrashAlbumPath = album.relativePath
                                        selectedTrashUris.clear()
                                        screen = "trashAlbumPhotos"
                                    }
                                )
                            }
                        }
                    }
                    "trashAlbumPhotos" -> {
                        val album = trashAlbums.firstOrNull { it.relativePath == activeTrashAlbumPath }
                        if (album == null || album.photos.isEmpty()) {
                            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center) {
                                Text("휴지통에서 앨범 사진을 찾을 수 없어요.", color = Muted, fontSize = 14.sp)
                                Spacer(Modifier.height(10.dp))
                                TextButton(onClick = { selectedTrashUris.clear(); screen = "trash" }) { Text("휴지통으로 돌아가기") }
                            }
                        } else {
                            val albumSelection = selectedTrashUris.filter { uri -> album.photos.any { it.uri == uri } }
                            val trashAlbumGridState = rememberLazyGridState()
                            // 3열 사진 그리드에서도 길게 눌러 끌면 범위 선택/해제 + 화면 끝 자동 스크롤.
                            val trashAlbumDrag = remember { DragRangeGesture<Uri>() }
                            trashAlbumDrag.items = { album.photos.map { it.uri } }
                            trashAlbumDrag.selected = { album.photos.map { it.uri }.filter { uri -> uri in albumSelection } }
                            trashAlbumDrag.apply = { next ->
                                selectedTrashUris.clear()
                                selectedTrashUris.addAll(next)
                            }
                            trashAlbumDrag.indexAt = { position -> trashAlbumGridState.dragIndexOf(position) }
                            DragRangeAutoScroll(
                                gesture = trashAlbumDrag,
                                edgePx = with(density) { DRAG_AUTO_SCROLL_EDGE_DP.dp.toPx() },
                                maxStepPx = with(density) { DRAG_AUTO_SCROLL_MAX_STEP_DP.dp.toPx() },
                                bottomInsetPx = { if (albumSelection.isNotEmpty()) with(density) { 112.dp.toPx() } else 0f },
                                scrollBy = { dy -> trashAlbumGridState.scrollBy(dy) }
                            )
                            Box(Modifier.fillMaxSize()) {
                                Column(Modifier.fillMaxSize()) {
                                    // 상단 요약 카드: 선택 중에는 선택한 항목 기준 바가 뜨므로
                                    // 앨범 전체 [앨범 복원]/[영구 삭제]는 숨겨 동작을 헷갈리지 않게 한다.
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                                            .background(SurfaceWarm)
                                            .padding(start = CARD_PADDING_DP.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            "${album.photos.size}장 · ${formatBytes(album.sizeBytes)}",
                                            color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f)
                                        )
                                        if (albumSelection.isEmpty()) {
                                            TextButton(onClick = { requestRestore(album.photos.map { it.uri }) }) { Text("앨범 복원") }
                                            TextButton(onClick = { requestPermanentDelete(album.photos.map { it.uri }, "${album.name} 앨범") }) {
                                                Text("영구 삭제", color = Color(0xFFC64B4B))
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    FastScrollFrame(
                                        target = rememberFastScrollTarget(trashAlbumGridState),
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        bottomInset = if (albumSelection.isNotEmpty()) 112.dp else 0.dp
                                    ) {
                                        LazyVerticalGrid(
                                            columns = GridCells.Fixed(3),
                                            state = trashAlbumGridState,
                                            modifier = Modifier.fillMaxSize().dragRangeSelect(trashAlbumDrag),
                                            contentPadding = PaddingValues(bottom = if (albumSelection.isNotEmpty()) 112.dp else 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp),
                                            verticalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp)
                                        ) {
                                            items(album.photos, key = { it.uri.toString() }) { photo ->
                                                TrashPhotoCard(
                                                    photo, Modifier.fillMaxWidth(),
                                                    selected = photo.uri in albumSelection,
                                                    selectionMode = albumSelection.isNotEmpty(),
                                                    onSelect = { toggleTrashSelection(listOf(photo.uri)) },
                                                    onOpen = {
                                                        selectedTrashPhoto = photo
                                                        showTrashPhotoDialog = true
                                                    }
                                                )
                                            }
                                    }
                                    }
                                }
                                if (albumSelection.isNotEmpty()) {
                                    // 시안 v3 휴지통 바: 한 카드 안 [복원 넓게 | 영구 삭제 좁게], 영구 삭제는 빨간 아이콘·글자만.
                                    SlimSelectionBar(
                                        badgeText = "${albumSelection.size}개 선택됨",
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    ) {
                                        SlimBarButton(
                                            "rotate-ccw",
                                            "복원",
                                            modifier = Modifier.weight(SELECTION_BAR_RESTORE_WEIGHT)
                                        ) {
                                            requestRestore(albumSelection.toList())
                                        }
                                        SlimBarDivider()
                                        SlimBarButton(
                                            "trash",
                                            "영구 삭제",
                                            destructive = true,
                                            modifier = Modifier.weight(SELECTION_BAR_DELETE_WEIGHT)
                                        ) {
                                            requestPermanentDelete(albumSelection.toList(), "${album.name} 앨범 선택")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "restoredPreview" -> {
                        // 여러 위치가 섞여 복원된 직후의 임시 화면. 위치별로 묶어 바로 열 수 있게 한다.
                        val visibleRestored = restoredPhotos.filter { it.entry.uri !in restoredRetrashedUris }
                        RestoredPreviewContent(
                            allPhotos = visibleRestored,
                            selectedTab = restoredPreviewTab,
                            subFilter = restoredPreviewFilter,
                            onTabChange = { tab ->
                                restoredPreviewTab = tab
                                restoredPreviewFilter = TRASH_FILTER_ALL
                            },
                            onSubFilterChange = { filter -> restoredPreviewFilter = filter },
                            onOpenLocation = { location -> scope.launch { openRestoredLocation(location) } },
                            onOpenPhoto = { photo ->
                                selectedRestoredPhoto = photo
                                showRestoredPhotoDialog = true
                            }
                        )
                    }
                }
            }
        }
    }
    // 앨범 사진 크게 보기(전체 화면 뷰어). 편집 화면이 열려 있으면 그쪽이 우선한다.
    if (!inEditor && showAlbumPhotoViewer) {
        val viewerAlbum = activeAlbum
        if (viewerAlbum != null) {
            AlbumPhotoViewer(
                photos = viewerAlbum.photos,
                initialIndex = albumViewerStartIndex,
                albumName = viewerAlbum.name,
                favoriteUris = favoriteUris,
                onToggleFavorite = { photo -> toggleSingleFavorite(photo) },
                // 뒤로가기는 이 뷰어가 직접 받아 뷰어만 닫는다(screen은 albumPhotos 그대로).
                onClose = { showAlbumPhotoViewer = false },
                onAlbumEmpty = {
                    // 남은 사진이 없으면 앨범 상세 대신 앨범 목록으로 돌아간다.
                    BackDiagLog.add("ACTION:ALBUM_EMPTY")
                    showAlbumPhotoViewer = false
                    screen = if (viewerAlbum.relativePath.startsWith("${Environment.DIRECTORY_PICTURES}/PhotoEditor/Upload/")) "uploadAlbums" else "editAlbums"
                },
                onEdit = { photo ->
                    showAlbumPhotoViewer = false
                    // 기존 편집기 진입 흐름과 같게 큐와 앨범 경로를 맞춰 연다.
                    // 편집 앨범(편집본)에서 열면 같은 편집본을 제자리에서 교체하는 재편집이고,
                    // 업로드용 앨범에서 열면 지금까지처럼 그 앨범 폴더에 새 편집본(_editNN)이 생긴다.
                    editorReeditMode = isReeditAlbumPath(viewerAlbum.relativePath)
                    editorQueue = listOf(photo)
                    editorIndex = 0
                    activeEditAlbumPath = if (editorReeditMode) null else viewerAlbum.relativePath
                },
                onDelete = { photo ->
                    // 시스템 휴지통 이동 확인창을 띄운다. 완료되면 refreshPhotos가
                    // activeAlbum을 갱신해 뷰어와 앨범 상세에서 같이 사라진다.
                    requestMoveToTrash(listOf(photo.uri))
                }
            )
        }
    }

    if (showNewAlbumDialog) {
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { showNewAlbumDialog = false; editorQueue = emptyList(); editorIndex = 0; activeEditAlbumPath = null },
            title = { Text("새 앨범 이름") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = pendingAlbumNameField,
                        onValueChange = {
                            pendingAlbumNameField = it
                            pendingAlbumName = it.text
                        },
                        singleLine = true,
                        label = { Text("앨범명") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val dateIncluded = pendingAlbumDateLabel.isNotBlank() && pendingAlbumName.contains(pendingAlbumDateLabel)
                        val locationAvailable = pendingAlbumLocationLabel.isNotBlank() &&
                                pendingAlbumLocationLabel !in setOf("위치 정보 없음", "위치 권한 없음", "위치 확인 중...")
                        val locationIncluded = locationAvailable && pendingAlbumName.contains(pendingAlbumLocationLabel)
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = pendingAlbumDateLabel.isNotBlank()) {
                                    val updated = toggleAlbumNameToken(pendingAlbumNameField, pendingAlbumDateLabel)
                                    pendingAlbumNameField = updated
                                    pendingAlbumName = updated.text
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LucideIcon("calendar-days", Modifier.size(17.dp), color = if (dateIncluded) Accent else Muted)
                            Text(pendingAlbumDateLabel, color = if (dateIncluded) Accent else Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = locationAvailable) {
                                    val updated = toggleAlbumNameToken(pendingAlbumNameField, pendingAlbumLocationLabel)
                                    pendingAlbumNameField = updated
                                    pendingAlbumName = updated.text
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LucideIcon("map-pinned", Modifier.size(17.dp), color = if (locationIncluded) Accent else Muted)
                            Text(pendingAlbumLocationLabel, color = if (locationIncluded) Accent else Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val safeName = pendingAlbumNameField.text.trim().replace(Regex("[\\\\/:*?\"<>|]"), "")
                    if (safeName.isBlank()) {
                        infoMessage = "앨범명을 입력해 주세요."
                    } else {
                        activeEditAlbumPath = uniqueAlbumPath(safeName)
                        showNewAlbumDialog = false
                        selected.clear()
                    }
                }) { Text("생성") }
            }
        )
    }

    if (showRenameAlbumDialog) {
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { showRenameAlbumDialog = false },
            title = { Text("앨범 이름 변경") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = renameAlbumNameField,
                        onValueChange = {
                            renameAlbumNameField = it
                            renameAlbumName = it.text
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val dateInfo = renameAlbumDateLabel
                    val dateIncluded = dateInfo.isNotBlank() && renameAlbumName.contains(dateInfo)
                    val locationAvailable = renameAlbumLocationLabel.isNotBlank() &&
                            renameAlbumLocationLabel !in setOf("위치 정보 없음", "위치 권한 없음", "위치 확인 중...")
                    val locationIncluded = locationAvailable && renameAlbumName.contains(renameAlbumLocationLabel)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = dateInfo.isNotBlank()) {
                                    val updated = toggleAlbumNameToken(renameAlbumNameField, dateInfo)
                                    renameAlbumNameField = updated
                                    renameAlbumName = updated.text
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LucideIcon("calendar-days", Modifier.size(17.dp), color = if (dateIncluded) Accent else Muted)
                            Text(dateInfo, color = if (dateIncluded) Accent else Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = locationAvailable) {
                                    val updated = toggleAlbumNameToken(renameAlbumNameField, renameAlbumLocationLabel)
                                    renameAlbumNameField = updated
                                    renameAlbumName = updated.text
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LucideIcon("map-pinned", Modifier.size(17.dp), color = if (locationIncluded) Accent else Muted)
                            Text(renameAlbumLocationLabel, color = if (locationIncluded) Accent else Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val selectedPath = selectedAlbumPaths.firstOrNull()
                    val albumPhotosForRename = photos.filter { it.relativePath == selectedPath }
                    if (selectedPath != null && albumPhotosForRename.isNotEmpty()) {
                        val albumName = selectedPath.trimEnd('/').substringAfterLast('/')
                        renameAlbum(PhotoAlbum(albumName, selectedPath, albumPhotosForRename), renameAlbumNameField.text)
                    }
                    showRenameAlbumDialog = false
                }) { Text("변경") }
            }
        )
    }

    if (showMergeAlbumsDialog) {
        val dateTokens = mergeAlbumDateChips.toSet()
        val locationTokens = mergeAlbumLocationChips.toSet()
        // 이미 날짜·위치 추천과 똑같은 문자열은 중복으로 띄우지 않는다.
        val albumNameTokens = mergeAlbumPaths
            .map { albumFolderNameOf(it) }
            .distinct()
            .filter { it.isNotBlank() && it !in dateTokens && it !in locationTokens }
        val mergePhotoCount = photos.count { it.relativePath in mergeAlbumPaths }
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { if (!mergeInProgress) showMergeAlbumsDialog = false },
            title = { Text("앨범 합치기") },
            text = {
                Column(
                    Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = mergeAlbumNameField,
                        onValueChange = {
                            mergeAlbumNameField = it
                            mergeAlbumNameError = null
                        },
                        singleLine = true,
                        label = { Text("새 앨범 이름") },
                        isError = mergeAlbumNameError != null,
                        supportingText = mergeAlbumNameError?.let { message ->
                            @Composable { Text(message) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "사진 ${mergePhotoCount}장을 한 앨범에 합칩니다.",
                        color = Muted, fontSize = 12.sp
                    )
                    // 날짜·위치·앨범 이름을 구분하지 않고 추천 칩을 하나의 목록으로 합쳐 병렬 나열한다.
                    val suggestionTokens = buildList {
                        addAll(mergeAlbumDateChips)
                        addAll(mergeAlbumLocationChips)
                        addAll(albumNameTokens)
                    }.distinct()
                    // 칩이 없는 종류의 안내 문구(날짜 확인 중…, 위치 권한 없음 등)만 따로 모은다.
                    val suggestionHints = buildList {
                        if (mergeAlbumDateChips.isEmpty() && mergeAlbumDateHint.isNotBlank()) add(mergeAlbumDateHint)
                        if (mergeAlbumLocationChips.isEmpty() && mergeAlbumLocationHint.isNotBlank()) add(mergeAlbumLocationHint)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (suggestionTokens.isEmpty()) {
                            Text(
                                suggestionHints.joinToString(" · ").ifBlank { "추천 이름 없음" },
                                color = Muted, fontSize = 12.sp
                            )
                        } else {
                            MergeSuggestionChips(
                                tokens = suggestionTokens,
                                nameText = mergeAlbumNameField.text,
                                onToggle = { token -> mergeAlbumNameField = toggleMergeNameToken(mergeAlbumNameField, token) }
                            )
                            if (suggestionHints.isNotEmpty()) {
                                Text(suggestionHints.joinToString(" · "), color = Muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !mergeInProgress,
                    onClick = { mergeAlbums(mergeAlbumPaths, mergeAlbumNameField.text, mergeAlbumIsUpload) }
                ) { Text(if (mergeInProgress) "합치는 중..." else "합치기") }
            }
        )
    }

    if (showResizeDialog) {
        val albumCount = resizeAlbumPaths.size
        val presets = if (resizeBasis == ResizeBasis.TOTAL) TOTAL_TARGET_PRESETS_MB else PER_PHOTO_TARGET_PRESETS_MB
        val targetMb = resizePresetMb?.toDouble()
            ?: resizeCustomMb.trim().replace(',', '.').toDoubleOrNull()
            ?: 0.0
        val targetBytes = megabytesToBytes(targetMb)
        val previewText = when {
            targetBytes <= 0L -> "목표 용량을 입력해 주세요."
            resizeBasis == ResizeBasis.PER_PHOTO -> "사진마다 ${formatBytes(targetBytes)} 이하"
            albumCount > 1 -> "앨범마다 합계 ${formatBytes(targetBytes)} 이하"
            else -> "합계 ${formatBytes(targetBytes)} 이하"
        }
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { showResizeDialog = false },
            title = { Text("용량 조절") },
            text = {
                Column(
                    Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 기준 선택: 전체 합계 / 장당
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(SurfaceWarm)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        listOf(ResizeBasis.TOTAL, ResizeBasis.PER_PHOTO).forEach { basis ->
                            val selected = resizeBasis == basis
                            Text(
                                basis.label,
                                color = if (selected) Color.White else Ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) Accent else Color.Transparent)
                                    .clickable {
                                        if (resizeBasis != basis) {
                                            resizeBasis = basis
                                            resizePresetMb = if (basis == ResizeBasis.TOTAL) {
                                                TOTAL_TARGET_PRESETS_MB[1]
                                            } else PER_PHOTO_TARGET_PRESETS_MB[0]
                                            resizeCustomMb = ""
                                        }
                                    }
                                    .padding(vertical = 8.dp)
                            )
                        }
                    }
                    Text(
                        buildString {
                            append("${resizePhotoCount}장 · ${formatBytes(resizeTotalBytes)}")
                            if (albumCount > 1) append(" · 앨범 ${albumCount}개")
                        },
                        color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (resizeBasis == ResizeBasis.TOTAL) {
                            if (albumCount > 1) "앨범마다 사진 전체 합계가 목표 이하가 되도록 나눠 압축해요."
                            else "사진 전체 합계가 목표 이하가 되도록 나눠 압축해요."
                        } else "사진 한 장마다 목표 이하가 되도록 압축해요.",
                        color = Muted, fontSize = 12.sp
                    )
                    // 목표 용량: 프리셋 칩 + 직접 입력
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            ResizePresetChip("${preset}MB", resizePresetMb == preset) {
                                resizePresetMb = preset
                                resizeCustomMb = ""
                            }
                        }
                        ResizePresetChip("직접 입력", resizePresetMb == null) {
                            resizePresetMb = null
                        }
                    }
                    if (resizePresetMb == null) {
                        androidx.compose.material3.OutlinedTextField(
                            value = resizeCustomMb,
                            onValueChange = { input ->
                                resizeCustomMb = input.filter { it.isDigit() || it == '.' || it == ',' }
                            },
                            singleLine = true,
                            label = { Text("목표 용량 (MB)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        "이 앨범의 사진 파일을 압축본으로 바꿔요. 편집한 사진 쪽 원본은 그대로 남아 있어요.",
                        color = Muted, fontSize = 11.sp
                    )
                    Text("목표: $previewText", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                TextButton(enabled = targetBytes > 0L, onClick = { startResize() }) { Text("압축") }
            }
        )
    }

    if (resizeRunning) {
        // 압축하는 동안에는 닫을 수 없는 진행 팝업("압축 중... (3/12)")을 띄운다.
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            title = { Text("용량 조절") },
            text = {
                Text(
                    "압축 중... (${resizeProgress.first}/${resizeProgress.second})",
                    color = Ink, fontSize = 14.sp
                )
            },
            confirmButton = {}
        )
    }

    if (showDeleteSelectedPhotosDialog) {
        // 편집 앨범·용량 조절 사진 목록에서 선택한 사진의 삭제 확인창.
        // 문구는 "N개의 사진을 삭제할까요?"로 통일하고, 단순 닫기용 취소 버튼은 두지 않는다.
        val selectedCount = albumSelectedUris.size
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { showDeleteSelectedPhotosDialog = false },
            title = { Text("${selectedCount}개의 사진을 삭제할까요?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteSelectedPhotosDialog = false
                    if (albumSelectedUris.isNotEmpty()) requestMoveToTrash(albumSelectedUris.toList())
                }) { Text("삭제", color = Danger) }
            }
        )
    }

    if (showDeleteAlbumDialog) {
        val targetAlbums = selectedAlbumPaths.mapNotNull { path ->
            val albumPhotosForDelete = photos.filter { it.relativePath == path }
            if (albumPhotosForDelete.isEmpty()) null
            else PhotoAlbum(path.trimEnd('/').substringAfterLast('/'), path, albumPhotosForDelete)
        }
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { showDeleteAlbumDialog = false },
            title = { Text(if (targetAlbums.size == 1) "${targetAlbums.first().name}을 정말 삭제할까요?" else "선택한 ${targetAlbums.size}개 앨범을 정말 삭제할까요?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteAlbumDialog = false
                    requestMoveToTrash(targetAlbums.flatMap { it.photos.map(PhotoEntry::uri) }, clearAlbumSelection = true, deletedAlbums = targetAlbums)
                }) { Text("삭제") }
            }
        )
    }

    if (showCleanupOriginalsDialog) {
        // 편집본은 그대로 두고, 그 편집본을 만든 원본만 시스템 휴지통으로 보내는 확인 팝업.
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { showCleanupOriginalsDialog = false },
            title = { Text("원본 사진을 정리할까요?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        cleanupAlbumLabel,
                        color = Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("유지되는 편집본 ${cleanupKeptCount}장", color = Muted, fontSize = 13.sp)
                    Text(
                        "정리 대상 원본 ${cleanupTargetUris.size}장 · 확보 가능 용량 ${formatBytes(cleanupTargetBytes)}",
                        color = Muted,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val targets = cleanupTargetUris
                    showCleanupOriginalsDialog = false
                    if (targets.isNotEmpty()) {
                        requestMoveToTrash(
                            uris = targets,
                            clearAlbumSelection = true,
                            skipEditHistoryUpdate = true,
                            successMessage = originalCleanupSuccessMessage(targets.size)
                        )
                    }
                }) { Text("정리") }
            }
        )
    }

    if (showTrashPhotoDialog) {
        selectedTrashPhoto?.let { photo ->
            AlertDialog(
                shape = RoundedCornerShape(CARD_CORNER_DP.dp),
                onDismissRequest = { showTrashPhotoDialog = false; selectedTrashPhoto = null },
                title = { Text(photo.name, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 다이얼로그 상단에 미리보기를 두고 바로 아래에서 복원·영구 삭제를 선택한다.
                        TrashPreviewImage(
                            photo,
                            Modifier.fillMaxWidth().height(200.dp),
                            contentScale = ContentScale.Fit
                        )
                        Text(
                            "${trashTypeLabel(photo.relativePath)} · ${formatBytes(photo.sizeBytes)} · ${trashExpiryLabel(photo.expiresAt)}",
                            color = Muted, fontSize = 12.sp
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showTrashPhotoDialog = false
                        selectedTrashPhoto = null
                        requestRestore(listOf(photo.uri))
                    }) { Text("복원") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            showTrashPhotoDialog = false
                            selectedTrashPhoto = null
                            requestPermanentDelete(listOf(photo.uri), "사진")
                        }) { Text("영구 삭제", color = Color(0xFFC64B4B)) }
                        TextButton(onClick = { showTrashPhotoDialog = false; selectedTrashPhoto = null }) { Text("닫기") }
                    }
                }
            )
        }
    }

    if (showRestoredPhotoDialog) {
        selectedRestoredPhoto?.let { photo ->
            AlertDialog(
                shape = RoundedCornerShape(CARD_CORNER_DP.dp),
                onDismissRequest = { showRestoredPhotoDialog = false; selectedRestoredPhoto = null },
                title = { Text(photo.entry.name, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrashPreviewImage(
                            photo.entry,
                            Modifier.fillMaxWidth().height(200.dp),
                            contentScale = ContentScale.Fit
                        )
                        Text(
                            "${trashTypeLabel(photo.entry.relativePath)} · ${formatBytes(photo.entry.sizeBytes)}",
                            color = Muted, fontSize = 12.sp
                        )
                        Text(
                            photo.entry.relativePath.ifBlank { "갤러리" },
                            color = Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showRestoredPhotoDialog = false
                        selectedRestoredPhoto = null
                        val location = buildRestoredLocations(listOf(photo)).firstOrNull()
                        if (location != null) scope.launch { openRestoredLocation(location) }
                    }) { Text("해당 위치 열기") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            // 복원을 취소하고 바로 다시 휴지통으로 보낸다. 임시 목록에서도 빼서 즉시 반영한다.
                            showRestoredPhotoDialog = false
                            selectedRestoredPhoto = null
                            restoredRetrashedUris = restoredRetrashedUris + photo.entry.uri
                            requestMoveToTrash(listOf(photo.entry.uri))
                        }) { Text("다시 휴지통", color = Color(0xFFC64B4B)) }
                        TextButton(onClick = { showRestoredPhotoDialog = false; selectedRestoredPhoto = null }) { Text("닫기") }
                    }
                }
            )
        }
    }

    if (showPermanentDeleteDialog) {
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { showPermanentDeleteDialog = false },
            title = { Text("영구 삭제하시겠습니까?") },
            text = {
                Text("${pendingPermanentDeleteLabel} ${pendingPermanentDeleteCount}개 · ${formatBytes(pendingPermanentDeleteBytes)}\n영구 삭제한 사진은 복원할 수 없습니다.")
            },
            confirmButton = {
                TextButton(onClick = { confirmPermanentDelete() }) { Text("영구 삭제", color = Color(0xFFC65C5C)) }
            }
        )
    }

    if (showGalleryCalendar) {
        // 달력에 찍는 '사진이 있는 날' 점: 갤러리에 보이는 폴더의 사진을 필터와 같은 기준(photo.date)으로 날짜만 모은다.
        val galleryPhotoDates = remember(photos.size, visibleFolders) {
            photos.mapNotNullTo(HashSet()) { entry ->
                if (entry.date <= 0L || !isGalleryVisiblePath(entry.relativePath, visibleFolders)) null
                else Instant.ofEpochMilli(entry.date).atZone(ZoneId.systemDefault()).toLocalDate()
            }
        }
        GalleryCalendarDialog(
            onDismiss = { showGalleryCalendar = false },
            onApply = { filter ->
                galleryDateFilter = filter
                showGalleryCalendar = false
            },
            onClear = {
                galleryDateFilter = null
                showGalleryCalendar = false
            },
            photoDates = galleryPhotoDates
        )
    }

    infoMessage?.let { message ->
        AlertDialog(shape = RoundedCornerShape(CARD_CORNER_DP.dp), onDismissRequest = { infoMessage = null }, title = { Text("안내") }, text = { Text(message) }, confirmButton = { TextButton(onClick = { infoMessage = null }) { Text("확인") } })
    }
}

/** 휴지통 화면의 카드 한 칸. 앨범 카드는 사진 묶음 전체가 하나의 선택 단위다. */
private sealed interface TrashGridCard {
    /** LazyVerticalGrid 항목 키(드래그 히트 테스트에서 선택 단위를 찾는 데도 쓴다). */
    val key: Any
    /** 6열 그리드에서 차지하는 칸 수. */
    val span: Int
    val uris: List<Uri>

    data class Album(val album: TrashAlbum, val wide: Boolean) : TrashGridCard {
        override val key: Any get() = "album:${album.relativePath}"
        override val span: Int get() = if (wide) 6 else 3
        override val uris: List<Uri> get() = album.photos.map { it.uri }
    }

    data class Photo(val photo: TrashPhotoEntry) : TrashGridCard {
        override val key: Any get() = "photo:${photo.uri}"
        override val span: Int get() = 2
        override val uris: List<Uri> get() = listOf(photo.uri)
    }
}

@Composable
private fun TrashScreenContent(
    allPhotos: List<TrashPhotoEntry>,
    albums: List<TrashAlbum>,
    photos: List<TrashPhotoEntry>,
    selectedTab: String,
    subFilter: String,
    selectedUris: Set<Uri>,
    onTabChange: (String) -> Unit,
    onSubFilterChange: (String) -> Unit,
    onSelectionChange: (Set<Uri>) -> Unit,
    onRestoreSelected: (List<Uri>) -> Unit,
    onDeleteSelected: (List<Uri>) -> Unit,
    onOpenPhoto: (TrashPhotoEntry) -> Unit,
    onOpenAlbum: (TrashAlbum) -> Unit
) {
    val selectionMode = selectedUris.isNotEmpty()
    val density = androidx.compose.ui.platform.LocalDensity.current

    fun toggleUris(uris: List<Uri>) {
        val next = selectedUris.toMutableSet()
        if (uris.isNotEmpty() && uris.all { it in next }) next.removeAll(uris.toSet())
        else next.addAll(uris)
        onSelectionChange(next)
    }

    Column(Modifier.fillMaxSize()) {
        // 상단 용량/개수 요약과 [비우기] 버튼은 두지 않는다. 전체 선택 후 [영구 삭제]로 비우는 방식만 남긴다.
        Text(
            "30일 경과 후 자동 삭제됩니다.",
            color = Muted, fontSize = 12.sp,
            modifier = Modifier.padding(start = 2.dp, top = 2.dp)
        )
        Spacer(Modifier.height(8.dp))
        if (allPhotos.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("휴지통이 비어 있어요.", color = Muted, fontSize = 14.sp)
            }
        } else {
            val showAlbums = selectedTab != "photos" && albums.isNotEmpty()
            val showPhotos = selectedTab != "albums" && photos.isNotEmpty()
            // 앨범 카드와 사진 카드를 화면에 보이는 순서대로 한 목록으로 만든다.
            // 드래그 선택은 이 목록의 단위(앨범=사진 묶음, 사진=1장)를 범위로 잡는다.
            val cards: List<TrashGridCard> = buildList {
                if (showAlbums) {
                    albums.forEachIndexed { index, album ->
                        add(TrashGridCard.Album(album, wide = index == 0))
                    }
                }
                if (showPhotos) photos.forEach { add(TrashGridCard.Photo(it)) }
            }
            val cardUris = cards.map { it.uris }
            val cardIndexByKey = cards.withIndex().associate { it.value.key to it.index }

            val trashGridState = rememberLazyGridState()
            val trashDrag = remember { DragRangeGesture<Int>() }
            trashDrag.items = { cardUris.indices.toList() }
            trashDrag.selected = {
                cardUris.indices.filter { index ->
                    val uris = cardUris[index]
                    uris.isNotEmpty() && uris.all { it in selectedUris }
                }
            }
            trashDrag.apply = { indices ->
                onSelectionChange(indices.flatMap { cardUris.getOrNull(it).orEmpty() }.toSet())
            }
            trashDrag.indexAt = { position ->
                val visibleItems = trashGridState.layoutInfo.visibleItemsInfo
                // 탭·필터 같은 머리말 줄에서 길게 누르면 엉뚱한 카드가 선택되지 않도록 비운다.
                val onHeader = visibleItems.any { item ->
                    item.key !in cardIndexByKey &&
                            position.x >= item.offset.x && position.x < item.offset.x + item.size.width &&
                            position.y >= item.offset.y && position.y < item.offset.y + item.size.height
                }
                if (onHeader) {
                    null
                } else {
                    val bounds = visibleItems.mapNotNull { item ->
                        val cardIndex = cardIndexByKey[item.key] ?: return@mapNotNull null
                        DragItemBounds(
                            index = cardIndex,
                            left = item.offset.x.toFloat(),
                            top = item.offset.y.toFloat(),
                            width = item.size.width.toFloat(),
                            height = item.size.height.toFloat()
                        )
                    }
                    dragIndexAt(bounds, position)
                }
            }
            DragRangeAutoScroll(
                gesture = trashDrag,
                edgePx = with(density) { DRAG_AUTO_SCROLL_EDGE_DP.dp.toPx() },
                maxStepPx = with(density) { DRAG_AUTO_SCROLL_MAX_STEP_DP.dp.toPx() },
                bottomInsetPx = { if (selectionMode) with(density) { 112.dp.toPx() } else 0f },
                scrollBy = { dy -> trashGridState.scrollBy(dy) }
            )

            Box(Modifier.fillMaxSize()) {
                FastScrollFrame(
                    target = rememberFastScrollTarget(trashGridState),
                    modifier = Modifier.fillMaxSize(),
                    bottomInset = if (selectionMode) 112.dp else 0.dp
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        state = trashGridState,
                        modifier = Modifier.fillMaxSize().dragRangeSelect(trashDrag),
                        contentPadding = PaddingValues(bottom = if (selectionMode) 112.dp else 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp),
                        verticalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp)
                    ) {
                        // 1차 탭과 2차 탭 영역을 한 덩어리로 묶어, 그리드의 카드 간격이 사이에 끼어들지 않게 한다.
                        // 두 탭 사이 간격 2dp와 2차 영역 32dp는 헤더 안에서 정해진다.
                        item(key = "trash-header", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) }) {
                            TrashTabsHeader(
                                selectedTab = selectedTab,
                                subFilter = subFilter,
                                onTabChange = onTabChange,
                                onSubFilterChange = onSubFilterChange
                            )
                        }
                        // 본문 섹션 제목("앨범 N개" / "사진 N장") 없이 카드와 그리드가 바로 이어진다.
                        // 빈 안내는 해당 탭을 직접 골랐을 때만 보여 준다.
                        if (selectedTab == "albums" && albums.isEmpty()) {
                            item(key = "trash-empty-albums", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) }) {
                                Text("휴지통에 보관된 앨범이 없어요.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                            }
                        }

                        items(
                            count = cards.size,
                            key = { cards[it].key },
                            span = { index -> androidx.compose.foundation.lazy.grid.GridItemSpan(cards[index].span) }
                        ) { index ->
                            when (val card = cards[index]) {
                                is TrashGridCard.Album -> {
                                    val album = card.album
                                    TrashAlbumCard(
                                        album, Modifier.fillMaxWidth(), wide = card.wide,
                                        selected = album.photos.all { it.uri in selectedUris },
                                        onSelect = { toggleUris(album.photos.map { it.uri }) },
                                        onOpen = {
                                            if (selectionMode) toggleUris(album.photos.map { it.uri })
                                            else onOpenAlbum(album)
                                        }
                                    )
                                }
                                is TrashGridCard.Photo -> {
                                    val photo = card.photo
                                    TrashPhotoCard(
                                        photo, Modifier.fillMaxWidth(),
                                        selected = photo.uri in selectedUris,
                                        selectionMode = selectionMode,
                                        onSelect = { toggleUris(listOf(photo.uri)) },
                                        onOpen = {
                                            if (selectionMode) toggleUris(listOf(photo.uri))
                                            else onOpenPhoto(photo)
                                        }
                                    )
                                }
                            }
                        }

                        if (selectedTab == "photos" && photos.isEmpty()) {
                            item(key = "trash-empty-photos", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(6) }) {
                                Text("휴지통에 보관된 사진이 없어요.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                            }
                        }
                    }
                }

                if (selectionMode) {
                    // 시안 v3 휴지통 바: 한 카드 안 [복원 넓게 | 영구 삭제 좁게], 영구 삭제는 빨간 아이콘·글자만.
                    SlimSelectionBar(
                        badgeText = "${selectedUris.size}개 선택됨",
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        SlimBarButton(
                            "rotate-ccw",
                            "복원",
                            modifier = Modifier.weight(SELECTION_BAR_RESTORE_WEIGHT)
                        ) {
                            onRestoreSelected(selectedUris.toList())
                        }
                        SlimBarDivider()
                        SlimBarButton(
                            "trash",
                            "영구 삭제",
                            destructive = true,
                            modifier = Modifier.weight(SELECTION_BAR_DELETE_WEIGHT)
                        ) {
                            onDeleteSelected(selectedUris.toList())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestoredPreviewContent(
    allPhotos: List<RestoredPhoto>,
    selectedTab: String,
    subFilter: String,
    onTabChange: (String) -> Unit,
    onSubFilterChange: (String) -> Unit,
    onOpenLocation: (RestoredLocation) -> Unit,
    onOpenPhoto: (RestoredPhoto) -> Unit
) {
    // 복원 결과를 위치별로 묶는다. 앨범 묶음 복원 = 앨범 탭, 낱장 복원 = 사진 탭.
    val locations = remember(allPhotos) { buildRestoredLocations(allPhotos) }
    val totalBytes = allPhotos.sumOf { it.entry.sizeBytes }
    val tabLocations = when (selectedTab) {
        "albums" -> locations.filter { it.fromAlbum }
        "photos" -> locations.filterNot { it.fromAlbum }
        else -> locations
    }
    val visibleLocations = tabLocations.mapNotNull { location ->
        val matched = location.photos.filter { trashFilterMatches(it.entry.relativePath, subFilter) }
        if (matched.isEmpty()) null else location.copy(photos = matched)
    }
    val subFilters: List<Triple<String, String, String?>> = if (selectedTab == "albums") {
        listOf(
            Triple(TRASH_FILTER_ALL, "전체", null),
            Triple(TRASH_FILTER_EDITED, "편집", "crop"),
            Triple(TRASH_FILTER_COMPRESSED, "용량", "expand")
        )
    } else {
        listOf(
            Triple(TRASH_FILTER_ALL, "전체", null),
            Triple(TRASH_FILTER_ORIGINAL, "원본", "camera"),
            Triple(TRASH_FILTER_EDITED, "편집", "crop"),
            Triple(TRASH_FILTER_COMPRESSED, "용량", "expand")
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                .background(SurfaceWarm)
                .padding(horizontal = CARD_PADDING_DP.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "총 ${allPhotos.size}장 · ${formatBytes(totalBytes)} · ${locations.size}개 위치로 복원됨",
                color = Ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrashFilterTab("전체", selectedTab == "all", Modifier.weight(1f)) { onTabChange("all") }
            TrashFilterTab("앨범", selectedTab == "albums", Modifier.weight(1f)) { onTabChange("albums") }
            TrashFilterTab("사진", selectedTab == "photos", Modifier.weight(1f)) { onTabChange("photos") }
        }
        if (selectedTab != "all") {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                subFilters.forEach { (key, label, icon) ->
                    TrashFilterTab(label, subFilter == key, Modifier.weight(1f), icon) {
                        onSubFilterChange(key)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (visibleLocations.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        allPhotos.isEmpty() -> "복원된 사진이 없어요."
                        selectedTab == "albums" -> "앨범으로 복원된 항목이 없어요."
                        selectedTab == "photos" -> "낱장으로 복원된 사진이 없어요."
                        else -> "표시할 사진이 없어요."
                    },
                    color = Muted, fontSize = 14.sp
                )
            }
        } else {
            val restoredListState = rememberLazyListState()
            FastScrollFrame(
                target = rememberFastScrollTarget(restoredListState),
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    state = restoredListState,
                    verticalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    visibleLocations.forEach { location ->
                        item(key = location.relativePath.ifBlank { "gallery" }) {
                            Column(verticalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp)) {
                                RestoredLocationHeader(location, onOpen = { onOpenLocation(location) })
                                location.photos.chunked(3).forEach { rowPhotos ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CARD_GAP_DP.dp)) {
                                        rowPhotos.forEach { photo ->
                                            RestoredPhotoTile(photo, Modifier.weight(1f)) { onOpenPhoto(photo) }
                                        }
                                        repeat(3 - rowPhotos.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestoredLocationHeader(location: RestoredLocation, onOpen: () -> Unit) {
    val kind = restoredLocationKind(location.relativePath)
    val badgeBackground = when (kind) {
        "crop" -> AccentSoft
        "expand" -> AccentSoft
        else -> LineWarm
    }
    val badgeContent = when (kind) {
        "crop" -> Accent
        "expand" -> Brass
        else -> Muted
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clip(RoundedCornerShape(CARD_CORNER_DP.dp)).background(badgeBackground)
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LucideIcon(kind, Modifier.size(12.dp), color = badgeContent)
            Text(
                trashTypeLabel(location.relativePath), color = badgeContent,
                fontSize = 11.sp, fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.width(6.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
            Text(
                location.name, color = Ink, style = SectionTitleStyle,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(4.dp))
            Text("(${location.photos.size}장)", color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.width(6.dp))
        Row(
            Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onOpen)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                if (location.isGallery) "갤러리 열기" else "앨범 열기",
                color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
            )
            LucideIcon("chevron-right", Modifier.size(13.dp), color = Accent, strokeWidth = 2.4f)
        }
    }
}

@Composable
private fun RestoredPhotoTile(
    photo: RestoredPhoto,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(PHOTO_CORNER_DP.dp)).background(SurfaceWarm)
            .clickable(onClick = onClick)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            TrashPreviewImage(photo.entry, Modifier.fillMaxSize())
        }
        Text(
            formatBytes(photo.entry.sizeBytes),
            color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 하단 선택 바(SlimSelectionBar) — 6개 화면 공통 규격(시안 v3).
 *
 * 불투명 배경 위에 선택 수를 두고, 그 아래 단일 흰 카드(높이 64dp·곡률 12dp) 안에
 * 세로 구분선과 세로형 버튼(아이콘 위·글자 아래)을 놓는다. 배경이 불투명해
 * "N개 선택됨" 글자가 사진 위에 겹쳐 보이지 않는다.
 */
@Composable
private fun SlimSelectionBar(
    badgeText: String,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Column(
        modifier.fillMaxWidth().background(CanvasColor).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            badgeText,
            color = Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth().height(SELECTION_BAR_HEIGHT_DP.dp),
            shape = RoundedCornerShape(SELECTION_BAR_CORNER_DP.dp),
            color = Color.White,
            shadowElevation = 3.dp
        ) {
            Row(
                Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

/** 선택 바 버튼 사이 세로 구분선. */
@Composable
private fun SlimBarDivider() {
    Box(Modifier.width(1.dp).height(24.dp).background(LineWarm))
}

/**
 * 선택 바의 세로형 버튼 하나: 아이콘 위, 글자 아래.
 * 네 칸짜리 바에서도 "앨범 합치기"가 잘리지 않게 글자는 11sp 한 줄, 아이콘은 19dp로 둔다.
 * 영구 삭제 같은 치명적 버튼은 배경색 없이 아이콘·글자만 빨간색([destructive])으로 둔다.
 */
@Composable
private fun SlimBarButton(
    icon: String,
    label: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val contentColor = when {
        !enabled -> Muted.copy(alpha = 0.45f)
        destructive -> Danger
        else -> Ink
    }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LucideIcon(icon, Modifier.size(19.dp), color = contentColor)
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = contentColor,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}
/**
 * 병합 앨범명 팝업의 추천 칩 영역.
 * 날짜 요약·개별 날짜·감지된 도시·기존 앨범 이름을 구분 없이 한 목록으로 받아,
 * FlowRow로 줄바꿈하며 병렬 나열한다. 아이콘 없는 미니 칩 스타일.
 * 탭하면 입력칸의 커서 위치에 띄어쓰기와 함께 들어가고, 이미 들어 있으면 빠진다(복수 선택).
 * 칩이 아주 많아도 팝업이 지나치게 커지지 않도록 높이를 제한하고 세로 스크롤한다.
 */
@OptIn(ExperimentalLayoutApi::class)
/** 용량 조절 팝업의 목표 용량 칩. */
@Composable
private fun ResizePresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Text(
        label,
        color = if (selected) Accent else Ink,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) AccentSoft else SurfaceMuted)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun MergeSuggestionChips(
    tokens: List<String>,
    nameText: String,
    onToggle: (String) -> Unit
) {
    FlowRow(
        Modifier.fillMaxWidth()
            .heightIn(max = 132.dp)
            .verticalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tokens.forEach { token ->
            val included = nameText.contains(token)
            Text(
                token,
                color = if (included) Accent else Ink,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (included) AccentSoft else SurfaceMuted)
                    .clickable { onToggle(token) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun TrashFilterTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    icon: String? = null,
    onClick: () -> Unit
) {
    // 복원된 항목 화면(RestoredPreviewContent) 전용 모양이다. 휴지통 화면은
    // TrashTabs.kt의 TrashTabsHeader(무테·밑줄 탭)를 쓰므로 이 컴포저블을 건드리지 않는다.
    Row(
        modifier.clip(RoundedCornerShape(CARD_CORNER_DP.dp))
            .background(if (selected) AccentSoft else SurfaceWarm)
            .clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            LucideIcon(icon, Modifier.size(13.dp), color = if (selected) Accent else Muted)
            Spacer(Modifier.size(3.dp))
        }
        Text(label, color = if (selected) Accent else Ink, fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun TrashAlbumCard(
    album: TrashAlbum,
    modifier: Modifier = Modifier,
    wide: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
    onOpen: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(CARD_CORNER_DP.dp))
            .background(SurfaceWarm)
            // 길게 누르기·드래그 선택은 휴지통 목록 전체의 제스처가 맡는다.
            .combinedClickable(onClick = onOpen, onLongClick = null)
            .padding(CARD_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box {
            TrashBentoCover(album.photos, Modifier.fillMaxWidth().height(if (wide) 150.dp else 112.dp))
            val typeIcon = trashPhotoTypeIcon(album.relativePath)
            Row(
                Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(7.dp))
                    .background(Color.Black.copy(alpha = 0.58f))
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LucideIcon(typeIcon, Modifier.size(13.dp), color = Color.White)
                Text(trashTypeLabel(album.relativePath), color = Color.White, fontSize = 10.sp)
            }
            TrashSelectionCheck(
                selected = selected,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
                onClick = onSelect
            )
        }
        Text(album.name, color = Ink, style = SectionTitleStyle,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "${album.photos.size}장 · ${formatBytes(album.sizeBytes)} · ${trashExpiryLabel(album.earliestExpiry)}",
            color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrashPhotoCard(
    photo: TrashPhotoEntry,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onSelect: () -> Unit = {},
    // 길게 누르기는 목록 전체의 드래그 선택 제스처가 맡는다(여기서 또 토글하면 두 번 뒤집힌다).
    onLongSelect: (() -> Unit)? = null,
    onOpen: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(CARD_CORNER_DP.dp))
            .background(SurfaceWarm)
            .combinedClickable(
                onClick = { if (selectionMode) onSelect() else onOpen() },
                onLongClick = onLongSelect
            )
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            TrashPreviewImage(photo, Modifier.fillMaxSize())
            // 좌상단에 원본·편집·용량 구분 배지를 표시한다.
            Row(
                Modifier.align(Alignment.TopStart).padding(4.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 3.dp, vertical = 3.dp)
            ) {
                LucideIcon(trashPhotoTypeIcon(photo.relativePath), Modifier.size(12.dp), color = Color.White)
            }
            TrashSelectionCheck(
                selected = selected,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                onClick = onSelect
            )
        }
        Text(
            "${formatBytes(photo.sizeBytes)} · ${trashExpiryLabel(photo.expiresAt)}",
            color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrashPreviewImage(
    photo: TrashPhotoEntry?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    cornerRadiusDp: Float = PHOTO_CORNER_DP
) {
    // 휴지통 썸네일도 같은 캐시·디코딩 파이프라인을 쓴다.
    var targetPx by remember(photo?.uri) { mutableIntStateOf(0) }
    val bitmap = rememberPhotoThumbnail(photo?.uri, targetPx)
    Box(
        modifier.clip(RoundedCornerShape(cornerRadiusDp.dp)).background(LineWarm)
            .onSizeChanged { targetPx = maxOf(it.width, it.height) }
    ) {
        bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = contentScale) }
    }
}

@Composable
private fun TrashBentoCover(photos: List<TrashPhotoEntry>, modifier: Modifier) {
    // 휴지통 앨범 카드의 콜라주도 같은 간격(1dp)·곡률(3dp)로 맞춘다.
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(HOME_GALLERY_GAP_DP.dp)) {
        if (photos.size <= 1) TrashPreviewImage(
            photos.firstOrNull(),
            Modifier.fillMaxSize(),
            cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
        )
        else {
            TrashPreviewImage(
                photos[0], Modifier.weight(1.6f).fillMaxHeight(),
                cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
            )
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(HOME_GALLERY_GAP_DP.dp)
            ) {
                TrashPreviewImage(
                    photos[1], Modifier.weight(1f).fillMaxWidth(),
                    cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
                )
                if (photos.size > 2) TrashPreviewImage(
                    photos[2], Modifier.weight(1f).fillMaxWidth(),
                    cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
                )
            }
        }
    }
}

@Composable
private fun TrashSelectionCheck(
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier.size(24.dp).clip(CircleShape)
            .background(if (selected) Accent else Color.Black.copy(alpha = 0.20f))
            .border(1.5.dp, if (selected) Color.White else Color.White, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) LucideIcon("check", Modifier.size(15.dp), color = Color.White, strokeWidth = 2.5f)
    }
}

@Composable
private fun AlbumCoverImage(
    photo: PhotoEntry?,
    modifier: Modifier = Modifier,
    cornerRadiusDp: Float = PHOTO_CORNER_DP
) {
    // 칸의 실제 픽셀 크기를 재서 그 크기에 맞는 썸네일만 읽는다(원본 해상도 디코딩 방지).
    var targetPx by remember(photo?.uri) { mutableIntStateOf(0) }
    val bitmap = rememberPhotoThumbnail(photo?.uri, targetPx)
    Box(
        modifier.clip(RoundedCornerShape(cornerRadiusDp.dp)).background(LineWarm)
            .onSizeChanged { targetPx = maxOf(it.width, it.height) },
        contentAlignment = Alignment.Center
    ) {
        bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/**
 * 캐시를 먼저 보고, 없으면 [ThumbnailLoader]로 읽어 오는 사진 썸네일 상태.
 * 스크롤로 다시 나타난 칸은 캐시에서 즉시 그려지고, 처음 보는 칸만 로딩 표시를 거친다.
 */
@Composable
private fun rememberPhotoThumbnail(uri: Uri?, targetPx: Int): Bitmap? {
    val context = LocalContext.current
    val bucket = if (targetPx > 0) ThumbnailLoader.bucketSize(targetPx) else 0
    var bitmap by remember(uri, bucket) { mutableStateOf(ThumbnailLoader.cached(uri, bucket)) }
    LaunchedEffect(uri, bucket) {
        bitmap = if (uri == null || bucket <= 0) null else ThumbnailLoader.load(context, uri, bucket)
    }
    return bitmap
}

@Composable
private fun AlbumPreviewRow(albums: List<PhotoAlbum>, modifier: Modifier = Modifier) {
    val previews = albums.sortedByDescending { it.photos.maxOfOrNull { photo -> photo.date } ?: 0L }
        .take(HOME_ALBUM_PREVIEW_MAX)
    // 앨범이 1개면 1칸 꽉 채우고, 2개면 2칸으로 나누며, 3개 이상이면 기존 1+2 콜라주를 그린다.
    // 빈 회색 칸을 남기지 않는다.
    when (homeAlbumPreviewLayout(previews.size)) {
        HomeAlbumPreviewLayout.NONE -> {
            Box(modifier, contentAlignment = Alignment.Center) {
                Text("앨범 없음", color = Muted, fontSize = 11.sp)
            }
        }
        HomeAlbumPreviewLayout.SINGLE -> {
            BentoPreviewTile(previews[0], modifier.fillMaxSize())
        }
        HomeAlbumPreviewLayout.PAIR -> {
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(HOME_GALLERY_GAP_DP.dp)) {
                BentoPreviewTile(previews[0], Modifier.weight(1f).fillMaxHeight())
                BentoPreviewTile(previews[1], Modifier.weight(1f).fillMaxHeight())
            }
        }
        HomeAlbumPreviewLayout.COLLAGE -> {
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(HOME_GALLERY_GAP_DP.dp)) {
                BentoPreviewTile(previews.getOrNull(0), Modifier.weight(1.6f).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(HOME_GALLERY_GAP_DP.dp)) {
                    BentoPreviewTile(previews.getOrNull(1), Modifier.weight(1f).fillMaxWidth())
                    BentoPreviewTile(previews.getOrNull(2), Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

/**
 * 홈 화면 맨 아래 메뉴 버튼([휴지통]·[백업]).
 * 편집한 사진·용량 조절 카드와 같은 SurfaceWarm 바탕·카드 모서리(5dp)를 쓰고 테두리는 두지 않는다.
 * 아이콘은 올리브 Accent, 글자는 Ink.
 */
@Composable
private fun HomeMenuButton(
    icon: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(CARD_CORNER_DP.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(CARD_CORNER_DP.dp),
        color = SurfaceWarm
    ) {
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            LucideIcon(icon, Modifier.size(18.dp), color = Accent)
            Spacer(Modifier.width(8.dp))
            Text(label, color = Ink, style = SectionTitleStyle)
        }
    }
}

@Composable
private fun BentoPreviewTile(album: PhotoAlbum?, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(HOME_GALLERY_CORNER_RADIUS_DP.dp)).background(LineWarm)) {
        if (album != null) {
            AlbumCoverImage(
                album.photos.firstOrNull(),
                Modifier.matchParentSize(),
                cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
            )
            Text(album.name, modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 4.dp, vertical = 2.dp),
                color = Color.White, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BentoAlbumCover(photos: List<PhotoEntry>, modifier: Modifier = Modifier) {
    // 카드 안쪽 사진 콜라주도 홈·갤러리와 같은 간격(1dp)·곡률(3dp)을 쓴다.
    // 바깥 카드의 둥근 모서리는 카드(Column)가 그대로 그리므로 여기서는 칸마다 곡률을 준다.
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(HOME_GALLERY_GAP_DP.dp)) {
        when (photos.size) {
            0, 1 -> AlbumCoverImage(
                photos.firstOrNull(),
                Modifier.fillMaxSize(),
                cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
            )
            2 -> {
                AlbumCoverImage(
                    photos[0], Modifier.weight(1f).fillMaxHeight(),
                    cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
                )
                AlbumCoverImage(
                    photos[1], Modifier.weight(1f).fillMaxHeight(),
                    cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
                )
            }
            else -> {
                AlbumCoverImage(
                    photos[0], Modifier.weight(1.6f).fillMaxHeight(),
                    cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
                )
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(HOME_GALLERY_GAP_DP.dp)
                ) {
                    AlbumCoverImage(
                        photos[1], Modifier.weight(1f).fillMaxWidth(),
                        cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
                    )
                    AlbumCoverImage(
                        photos[2], Modifier.weight(1f).fillMaxWidth(),
                        cornerRadiusDp = HOME_GALLERY_CORNER_RADIUS_DP
                    )
                }
            }
        }
    }
}

/**
 * 에디토리얼 헤더: 왼쪽 정렬한 큰 제목과 그 아래 작은 날짜·보조 라벨.
 * 제목과 사진 그리드 사이는 포토북처럼 넉넉히 띄운다.
 */
@Composable
private fun EditorialHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    subtitleIcon: (@Composable RowScope.() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier.fillMaxWidth().padding(top = 2.dp, bottom = 20.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = Ink,
                fontSize = 30.sp,
                lineHeight = 33.sp,
                letterSpacing = (-0.7).sp,
                fontWeight = FontWeight.Bold
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        subtitle,
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        letterSpacing = 0.2.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    // 부제 바로 옆에 붙는 아이콘(갤러리 조회기간의 필터 해제 등).
                    subtitleIcon?.invoke(this)
                }
            }
        }
        // 아이콘은 배경·테두리 없이 그대로 둬 사진의 색감을 가리지 않는다.
        trailing()
    }
}

/**
 * 갤러리 상단 부제에 쓰는 조회기간 라벨. 예) "조회기간: 2026.11.17~2026.11.19"
 * 하루만 골랐어도 시작일과 종료일을 같은 값으로 두 번 쓴다.
 */
internal fun galleryFilterSubtitle(filter: GalleryDateFilter): String {
    val start = filter.startDate
    if (start != null) {
        val formatter = DateTimeFormatter.ofPattern("yyyy.MM.dd")
        val end = filter.endDate ?: start
        return "조회기간: ${start.format(formatter)}~${end.format(formatter)}"
    }
    return "조회기간: ${filter.description()}"
}

/**
 * 에디토리얼 헤더의 작은 날짜 라벨. 예) "2025.01.12 — 2026.12.05 · 1,284장"
 * 사진이 모두 같은 날이면 날짜를 한 번만 쓴다.
 */
private fun editorialDateLabel(photos: List<PhotoEntry>): String {
    val count = NumberFormat.getNumberInstance(Locale.KOREA).format(photos.size)
    val dates = photos.map { it.date }.filter { it > 0L }
    if (dates.isEmpty()) return "${count}장"
    val formatter = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
    val first = formatter.format(Date(dates.min()))
    val last = formatter.format(Date(dates.max()))
    return if (first == last) "$first · ${count}장" else "$first — $last · ${count}장"
}

/**
 * 비대칭 벤토 그리드.
 *
 * [plan]의 밴드(가로 한 줄)를 LazyColumn 항목으로 하나씩 그린다. 밴드 안의 칸은 모두 밴드 높이를
 * 채우고 폭 합이 그리드 폭과 같아서 4열에 빈틈이 생기지 않는다. 칸 사이 간격 1dp, 모서리 3dp,
 * 테두리·그림자·카드 배경 없이 사진만 ContentScale.Crop으로 채운다.
 */
@Composable
private fun BentoPhotoGrid(
    photos: List<PhotoEntry>,
    plan: List<BentoBand>,
    bandState: LazyListState,
    selected: List<Uri>,
    onPhotoTap: (Int) -> Unit,
    favoriteUris: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val scrollTarget = rememberFastScrollTarget(bandState)
    FastScrollFrame(target = scrollTarget, modifier = modifier) {
        LazyColumn(
            state = bandState,
            modifier = Modifier.fillMaxSize().clipToBounds(),
            verticalArrangement = Arrangement.spacedBy(BENTO_GAP_DP.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(plan.size, key = { plan[it].tiles.first().index }) { bandIndex ->
                val band = plan[bandIndex]
                BentoBandContent(band, photos, selected, onPhotoTap, favoriteUris)
            }
        }
    }
}

/**
 * 날짜별로 나눈 갤러리 벤토 그리드.
 *
 * 같은 날짜 사진은 한 벤토 그리드로 묶이고, 날짜가 바뀌는 곳마다 구분선 없이 여백과 작은 날짜
 * 라벨을 둔다. 라벨 줄도 LazyColumn 항목이라, 칸 위치 hit-test는 배치의 줄 번호로 푼다.
 */
@Composable
private fun GalleryBentoGrid(
    photos: List<PhotoEntry>,
    plan: GalleryBentoPlan,
    bandState: LazyListState,
    selected: List<Uri>,
    onPhotoTap: (Int) -> Unit,
    favoriteUris: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val scrollTarget = rememberFastScrollTarget(bandState)
    FastScrollFrame(target = scrollTarget, modifier = modifier) {
        LazyColumn(
            state = bandState,
            modifier = Modifier.fillMaxSize().clipToBounds(),
            verticalArrangement = Arrangement.spacedBy(BENTO_GAP_DP.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // 항목 순서가 [GalleryBentoPlan.rows]와 같아야 hit-test가 정확하다.
            items(plan.rows.size, key = { plan.rows[it].itemIndex }) { rowIndex ->
                when (val row = plan.rows[rowIndex]) {
                    is GalleryDateHeaderRow -> GalleryDateHeader(row)
                    is GalleryBandRow -> BentoBandContent(row.band, photos, selected, onPhotoTap, favoriteUris)
                }
            }
        }
    }
}

/** 날짜가 바뀌는 지점의 작은 올리브 그레이 라벨. 구분선은 두지 않는다. */
@Composable
private fun GalleryDateHeader(row: GalleryDateHeaderRow) {
    Column(
        Modifier.fillMaxWidth().padding(
            top = (if (row.isFirst) GALLERY_DATE_FIRST_SPACING_DP else GALLERY_DATE_SECTION_SPACING_DP).dp,
            bottom = GALLERY_DATE_LABEL_GAP_DP.dp
        )
    ) {
        Text(
            row.label,
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.3.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

/** 밴드 한 줄: 배치도(plan)의 좌표 그대로 칸을 놓는다. */
@Composable
private fun BentoBandContent(
    band: BentoBand,
    photos: List<PhotoEntry>,
    selected: List<Uri>,
    onPhotoTap: (Int) -> Unit,
    favoriteUris: Set<String> = emptySet()
) {
    Box(Modifier.fillMaxWidth().height(band.heightDp.dp).clipToBounds()) {
        band.tiles.forEach { tile ->
            val photo = photos.getOrNull(tile.index) ?: return@forEach
            val number = selected.indexOf(photo.uri) + 1
            BentoPhotoTile(
                photo = photo,
                selectedNumber = number.takeIf { it > 0 },
                targetPx = bentoTileTargetPx(tile.widthDp, tile.heightDp),
                favorite = photo.uri.toString() in favoriteUris,
                modifier = Modifier
                    .offset(x = tile.xDp.dp, y = tile.yDp.dp)
                    .width(tile.widthDp.dp)
                    .height(tile.heightDp.dp)
            ) { onPhotoTap(tile.index) }
        }
    }
}

/** 칸이 실제로 차지하는 픽셀 크기(긴 변). 그 크기에 맞는 썸네일만 읽는다. */
@Composable
private fun bentoTileTargetPx(widthDp: Float, heightDp: Float): Int {
    val density = LocalDensity.current
    return with(density) { maxOf(widthDp, heightDp).dp.toPx() }.roundToInt()
}

/**
 * 벤토 그리드의 사진 한 칸. 라운드 3dp로 잘라 사진만 꽉 채운다.
 * 선택된 사진은 올리브 톤 오버레이와 번호 배지로 표시한다(기존 선택 표시 유지).
 */
@Composable
private fun BentoPhotoTile(
    photo: PhotoEntry,
    selectedNumber: Int?,
    targetPx: Int,
    modifier: Modifier = Modifier,
    favorite: Boolean = false,
    onClick: () -> Unit
) {
    val bitmap = rememberPhotoThumbnail(photo.uri, targetPx)
    Box(
        modifier
            .clip(RoundedCornerShape(BENTO_CORNER_RADIUS_DP.dp))
            .background(SurfaceMuted)
            .clickable(onClick = onClick)
    ) {
        bitmap?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        // 즐겨찾기된 사진은 썸네일 오른쪽 아래에 코랄 하트 배지를 단다(선택 번호 배지는 위쪽).
        if (favorite) {
            FavoriteThumbnailBadge(
                Modifier.align(Alignment.BottomEnd).padding(FAVORITE_BADGE_CORNER_PADDING_DP.dp)
            )
        }
        if (selectedNumber != null) {
            Box(Modifier.matchParentSize().background(Accent.copy(alpha = 0.26f)))
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp)
                    .clip(CircleShape).background(Accent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    selectedNumber.toString(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * 썸네일 오른쪽 아래 즐겨찾기 배지.
 *
 * 반투명 흰 원 배경 없이 Lucide `heart` 실루엣("heart-badge")을 코랄 [FavoriteCoral] 면채움으로 그린다.
 * 같은 모양의 반투명 검정 레이어를 1dp 아래에 깔아 밝은 잎·어두운 화분 위 모두에서 윤곽이
 * 은은하게 떠 보이게 한다.
 */
@Composable
private fun FavoriteThumbnailBadge(modifier: Modifier = Modifier) {
    Box(modifier.size(FAVORITE_BADGE_SIZE_DP.dp)) {
        // 은은한 어두운 그림자 레이어(반투명 검정 오프셋).
        LucideIcon(
            "heart-badge",
            Modifier.matchParentSize().offset(y = FAVORITE_BADGE_SHADOW_OFFSET_DP.dp),
            color = Color.Black.copy(alpha = FAVORITE_BADGE_SHADOW_ALPHA),
            strokeWidth = FAVORITE_BADGE_SHADOW_STROKE
        )
        // 선·원 배경 없는 코랄 면채움. 같은 색 아주 얇은 stroke로 끝만 부드럽게 지운다.
        LucideIcon(
            "heart-badge",
            Modifier.matchParentSize(),
            color = FavoriteCoral,
            strokeWidth = FAVORITE_BADGE_FILL_STROKE
        )
    }
}

// ---------------------------------------------------------------------------
// 앨범 사진 크게 보기(전체 화면 뷰어)
// ---------------------------------------------------------------------------

/**
 * 뷰어 한 페이지의 확대/이동 상태.
 * scale 1f에서 offset은 항상 0으로 돌려 두어 좌우 넘기기가 가능하게 한다.
 */
private class PhotoZoomState {
    var scale by mutableFloatStateOf(1f)
    var offsetX by mutableFloatStateOf(0f)
    var offsetY by mutableFloatStateOf(0f)
    val zoomed: Boolean get() = scale > 1.001f

    fun reset() {
        scale = 1f
        offsetX = 0f
        offsetY = 0f
    }
}

/**
 * 확대한 사진이 화면 밖으로 지나치게 밀려나지 않도록 이동 범위를 제한한다.
 * ContentScale.Fit으로 그려지는 실제 표시 크기와 확대 배율로 경계를 계산한다.
 */
private fun clampPhotoOffset(zoom: PhotoZoomState, bitmap: Bitmap?, boxSize: IntSize) {
    if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0 || boxSize.width <= 0 || boxSize.height <= 0) {
        zoom.offsetX = 0f
        zoom.offsetY = 0f
        return
    }
    val fitScale = minOf(
        boxSize.width.toFloat() / bitmap.width.toFloat(),
        boxSize.height.toFloat() / bitmap.height.toFloat()
    )
    val maxX = ((bitmap.width * fitScale * zoom.scale) - boxSize.width).coerceAtLeast(0f) / 2f
    val maxY = ((bitmap.height * fitScale * zoom.scale) - boxSize.height).coerceAtLeast(0f) / 2f
    zoom.offsetX = zoom.offsetX.coerceIn(-maxX, maxX)
    zoom.offsetY = zoom.offsetY.coerceIn(-maxY, maxY)
}

/**
 * 크게 보기에서 사진을 ContentScale.Fit으로 그릴 때의 표시 높이(dp).
 *
 * 가로는 화면 폭을 다 쓰고, 세로는 [areaHeightDp]에서 사진 정보 줄([infoBlockDp])만큼을 비운
 * 만큼까지만 쓴다. 그래서 1:1·4:3처럼 작은 사진은 원래 비율대로 가운데에 놓이고,
 * 9:16처럼 세로로 긴 사진도 정보 줄과 겹치지 않게 사진 바로 아래에 정보가 붙는다.
 * 사진 크기를 모르면 비워 둔 자리까지 가득 채운다.
 */
internal fun photoDisplayHeightDp(
    areaWidthDp: Float,
    areaHeightDp: Float,
    photoWidth: Int,
    photoHeight: Int,
    infoBlockDp: Float
): Float {
    if (areaWidthDp <= 0f || areaHeightDp <= 0f) return 0f
    val limit = (areaHeightDp - infoBlockDp).coerceAtLeast(0f)
    if (photoWidth <= 0 || photoHeight <= 0) return limit
    val fitHeight = areaWidthDp * photoHeight.toFloat() / photoWidth.toFloat()
    return minOf(limit, fitHeight)
}

/**
 * 앨범 안 사진 한 장을 화면에 크게 보여 주는 페이지.
 * - 두 손가락 핀치: 1~6배 확대/축소와 이동
 * - 더블탭: 1배와 2.5배 토글
 * - 한 번 탭: 상/하단 바 보이기/숨기기
 * - 확대 상태가 아니면 한 손가락 좌우 넘기기는 바깥 HorizontalPager에 넘긴다(소비하지 않는다).
 * - 사진은 위아래 여백 사이의 가운데에 두고, 사진 정보(앨범명·해상도·용량)는
 *   화면 맨 바닥이 아니라 사진 오른쪽 아래에 딱 붙여 보여 준다.
 */
@Composable
private fun ZoomablePhotoPage(
    photo: PhotoEntry,
    albumName: String,
    infoVisible: Boolean,
    zoomResetSignal: Int,
    onZoomedChange: (Boolean) -> Unit,
    onTap: () -> Unit
) {
    val context = LocalContext.current
    var bitmap by remember(photo.uri) { mutableStateOf<Bitmap?>(null) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    // 사진 정보 두 줄의 실제 높이(px). 사진이 그려지는 높이를 정할 때 이만큼 비워 둔다.
    var infoHeightPx by remember { mutableIntStateOf(0) }
    var fileInfo by remember(photo.uri) { mutableStateOf<PhotoFileInfo?>(null) }
    var infoLoading by remember(photo.uri) { mutableStateOf(true) }
    val zoom = remember(photo.uri) { PhotoZoomState() }

    LaunchedEffect(photo.uri) {
        bitmap = null
        // 화면에 보이는 만큼만 고해상도로 읽는다(원본이 수천만 화소여도 메모리 폭주를 막는다).
        bitmap = withContext(Dispatchers.IO) {
            decodeBitmap(context, photo.uri, 2600) ?: decodeSampledBitmap(context, photo.uri, 2600)
        }
    }
    LaunchedEffect(photo.uri) {
        infoLoading = true
        fileInfo = null
        fileInfo = withContext(Dispatchers.IO) { readPhotoFileInfo(context, photo.uri) }
        infoLoading = false
    }
    LaunchedEffect(zoomResetSignal) {
        if (zoomResetSignal > 0) zoom.reset()
    }
    LaunchedEffect(zoom.scale) { onZoomedChange(zoom.zoomed) }

    // 사진을 확대하는 동안에는 정보 줄을 흐리게 지워 확대된 사진을 가리지 않게 한다.
    val infoAlpha = animateFloatAsState(
        targetValue = if (infoVisible) 1f else 0f,
        label = "viewerInfoAlpha"
    )

    Box(
        Modifier.fillMaxSize()
            // 핀치 줌으로 키운 사진이 이 페이지(화면 한 장) 밖으로 새지 않게 자른다.
            // 페이지마다 자르므로 확대한 사진이 옆 장이나 상단 바 위로 그려지지 않는다.
            .clipToBounds()
            .pointerInput(photo.uri) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (zoom.zoomed) {
                            zoom.reset()
                        } else {
                            zoom.scale = 2.5f
                            zoom.offsetX = 0f
                            zoom.offsetY = 0f
                            clampPhotoOffset(zoom, bitmap, boxSize)
                        }
                    }
                )
            }
            .pointerInput(photo.uri) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (zoom.scale * zoomChange).coerceIn(1f, 6f)
                            if (nextScale <= 1.001f) {
                                zoom.reset()
                            } else {
                                zoom.scale = nextScale
                                zoom.offsetX += panChange.x
                                zoom.offsetY += panChange.y
                                clampPhotoOffset(zoom, bitmap, boxSize)
                            }
                            event.changes.forEach { it.consume() }
                        } else if (zoom.zoomed) {
                            // 확대 중에는 한 손가락 이동을 사진 이동으로 쓴다(페이지 넘김은 막혀 있다).
                            val change = event.changes.firstOrNull { it.pressed }
                            if (change != null) {
                                val delta = change.positionChange()
                                if (delta != Offset.Zero) {
                                    zoom.offsetX += delta.x
                                    zoom.offsetY += delta.y
                                    clampPhotoOffset(zoom, bitmap, boxSize)
                                    change.consume()
                                }
                            }
                        }
                        // 확대 상태가 아닐 때의 한 손가락 이동은 소비하지 않아 Pager가 페이지를 넘긴다.
                        if (event.changes.none { it.pressed }) break
                    }
                }
            }
    ) {
        val current = bitmap
        if (current == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    Modifier.size(28.dp),
                    color = Color.White.copy(alpha = 0.7f),
                    strokeWidth = 2.dp
                )
            }
        } else {
            // 정보 줄이 사진 바로 아래에 붙도록, 사진이 그려질 높이를 먼저 계산해 그 높이의 칸만 쓴다.
            // 사진은 그 칸 안에서 원래 비율대로 가운데에 놓이고, 정보 줄은 그 칸 바로 아래에 온다.
            BoxWithConstraints(
                Modifier.fillMaxSize().navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                val infoBlock = if (infoHeightPx > 0) {
                    with(LocalDensity.current) { infoHeightPx.toDp() }
                } else {
                    52.dp
                }
                val photoHeight = photoDisplayHeightDp(
                    areaWidthDp = maxWidth.value,
                    areaHeightDp = maxHeight.value,
                    photoWidth = current.width,
                    photoHeight = current.height,
                    infoBlockDp = infoBlock.value
                ).dp
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(photoHeight)
                            .onSizeChanged { boxSize = it }
                    ) {
                        Image(
                            bitmap = current.asImageBitmap(),
                            contentDescription = photo.name,
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                scaleX = zoom.scale
                                scaleY = zoom.scale
                                translationX = zoom.offsetX
                                translationY = zoom.offsetY
                            },
                            contentScale = ContentScale.Fit
                        )
                    }
                    // 사진 정보: 사진 바로 밑 여백의 위쪽에 붙고 오른쪽 정렬(앨범명 / 해상도·용량).
                    Column(
                        Modifier.fillMaxWidth()
                            .onSizeChanged { infoHeightPx = it.height }
                            .padding(start = 20.dp, end = 20.dp, top = 8.dp)
                            .graphicsLayer { alpha = infoAlpha.value },
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            albumName,
                            color = Muted, fontSize = 11.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (infoLoading) "정보 확인 중..."
                            else fileInfo?.let { photoInfoLabel(it.width, it.height, it.sizeBytes) } ?: "정보 확인 불가",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

/** 사진 보기 상단의 아이콘 전용 버튼(재편집·삭제). 밝은 배경 위에 테두리 없이 아이콘만 둔다. */
@Composable
private fun ViewerIconButton(
    icon: String,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        LucideIcon(icon, Modifier.size(22.dp), color = tint)
    }
}

/**
 * albumPhotos의 사진 하나를 전체 화면으로 크게 보는 뷰어.
 * 같은 앨범 안 사진을 좌우로 넘기고, 오른쪽 위 아이콘으로 재편집·휴지통 이동을 수행한다.
 */
@Composable
private fun AlbumPhotoViewer(
    photos: List<PhotoEntry>,
    initialIndex: Int,
    albumName: String,
    favoriteUris: Set<String> = emptySet(),
    onToggleFavorite: (PhotoEntry) -> Unit = {},
    onClose: () -> Unit,
    onAlbumEmpty: () -> Unit,
    onEdit: (PhotoEntry) -> Unit,
    onDelete: (PhotoEntry) -> Unit
) {
    val context = LocalContext.current
    // 사진이 지워지면 페이지 수가 바뀌므로 항상 최신 목록 크기를 읽는다.
    val pageCount = rememberUpdatedState(photos.size)
    val lastIndex = (photos.size - 1).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(0, lastIndex)) { pageCount.value }
    var chromeVisible by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    var zoomResetSignal by remember { mutableIntStateOf(0) }
    val currentIndex = pagerState.currentPage.coerceIn(0, lastIndex)
    val currentPhoto = photos.getOrNull(currentIndex)

    // 밝은 배경(CanvasColor)에서는 기본(어두운) 상태바·내비게이션바 아이콘이 잘 보이므로 그대로 두고,
    // 뷰어를 닫으면 원래 설정으로 되돌린다.
    DisposableEffect(Unit) {
        val activity = findHostActivity(context)
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, window.decorView) }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = true
        controller?.isAppearanceLightNavigationBars = true
        onDispose {
            if (previousStatus != null) controller.isAppearanceLightStatusBars = previousStatus
            if (previousNavigation != null) controller.isAppearanceLightNavigationBars = previousNavigation
        }
    }

    // 휴지통 이동으로 마지막 사진까지 사라지면 앨범 목록으로 돌아간다.
    LaunchedEffect(photos.size) {
        if (photos.isEmpty()) {
            onAlbumEmpty()
        } else if (pagerState.currentPage > photos.lastIndex) {
            pagerState.scrollToPage(photos.lastIndex)
        }
    }
    // 다른 사진으로 넘어가면 확대 상태를 풀어 다음 장도 전체가 보이게 한다.
    LaunchedEffect(pagerState.settledPage) {
        zoomed = false
        zoomResetSignal++
    }
    // 뒤로가기는 이 뷰어가 직접 받아 뷰어만 닫는다. 이 핸들러는 오직 onClose()만 부르고
    // 화면(screen)은 건드리지 않는다. 뷰어가 떠 있는 동안 바깥 화면 핸들러는 꺼져 있으므로,
    // 같은 입력이 두 번 도착해도 앨범 목록 나가기까지 연달아 실행되지 않는다.
    // (`albumBackStep(showAlbumPhotoViewer = true, …)` = CLOSE_VIEWER와 같은 규칙)
    SystemBackHandler(enabled = true, diagTag = "VIEWER") {
        android.util.Log.d("PhotoEditorBack", "viewer back: close viewer")
        BackDiagLog.add("ACTION:CLOSE_VIEWER", "via=VIEWER")
        onClose()
    }

    Surface(color = CanvasColor, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // 상단 바: 사진 순서를 정중앙에, 재편집·삭제는 오른쪽 위 아이콘으로만 둔다.
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top)
            ) {
                Box(
                    Modifier.fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .height(44.dp)
                ) {
                    Text(
                        "${currentIndex + 1} / ${photos.size}",
                        color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    Row(
                        Modifier.align(Alignment.CenterEnd),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ViewerIconButton("pencil-line", "재편집", Ink) {
                            currentPhoto?.let(onEdit)
                        }
                        // 즐겨찾기 하트 토글: 오른쪽 위 pencil-line · trash 사이에 둔다(채워진 하트 ↔ 빈 하트).
                        val isCurrentFavorite = currentPhoto?.uri?.toString()?.let { it in favoriteUris } == true
                        ViewerIconButton(
                            icon = if (isCurrentFavorite) "heart-filled" else "heart",
                            label = if (isCurrentFavorite) "즐겨찾기 해제" else "즐겨찾기",
                            tint = if (isCurrentFavorite) Danger else Ink
                        ) {
                            currentPhoto?.let(onToggleFavorite)
                        }
                        ViewerIconButton("trash", "삭제", Danger) {
                            currentPhoto?.let(onDelete)
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                // 확대 중에는 페이지 넘김을 막아 두 손가락/한 손가락 이동이 사진 이동으로 쓰이게 한다.
                // clipToBounds: 확대한 사진이 이 영역(상단 바 아래) 밖으로 나가 상단 바의
                // 재편집·삭제 아이콘과 사진 순서(1 / N)를 가리지 않게 한다.
                modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                userScrollEnabled = !zoomed
            ) { page ->
                val photo = photos.getOrNull(page)
                if (photo != null) {
                    ZoomablePhotoPage(
                        photo = photo,
                        albumName = albumName,
                        // 정보는 상·하단 바가 보이고 확대 중이 아닐 때만 보인다.
                        infoVisible = chromeVisible && !zoomed,
                        zoomResetSignal = zoomResetSignal,
                        onZoomedChange = { isZoomed -> if (page == currentIndex) zoomed = isZoomed },
                        onTap = { chromeVisible = !chromeVisible }
                    )
                }
            }
        }
    }
}

// 비율 카드의 항목 이름. 화면 문구와 EditState 값이 다르므로 한 곳에서 맞춘다.
internal const val RATIO_FREE_LABEL = "직접 조절"
internal const val RATIO_CIRCLE_LABEL = "원형"

/** 비율 카드에서 방향별로 보여 줄 항목. 첫 두 개(원본·직접 조절)는 모든 방향에 있다. */
internal fun ratioLabelsFor(orientation: String): List<String> = when (orientation) {
    "가로" -> listOf(CROP_RATIO_ORIGINAL, RATIO_FREE_LABEL, "1:1", "4:3", "3:2", "5:4", "16:9")
    "원형" -> listOf(RATIO_CIRCLE_LABEL)
    else -> listOf(CROP_RATIO_ORIGINAL, RATIO_FREE_LABEL, "1:1", "3:4", "4:5", "2:3", "9:16")
}

/** 카드·칩에 보이는 이름을 EditState의 비율 이름으로 바꾼다. */
private fun ratioStateLabel(display: String): String = when (display) {
    RATIO_FREE_LABEL -> CROP_RATIO_FREE
    else -> display
}

/**
 * 사진 편집 화면: 삼성 갤러리 스타일 통합 편집 화면.
 *
 * 화면에 들어오면 곧바로 크롭 박스(모서리 L자·변 막대 핸들 + 3x3 격자)가 켜진 캔버스다.
 * 따로 '자르기 모드'로 들어가지 않는다.
 *
 * - 배경 레이어: 기울기·회전·반전·핀치 줌·이동이 모두 반영된 전체 사진을 어둡게(디밍)
 * - 전경 레이어: 같은 사진을 크롭 박스(또는 원형)로 클리핑해 원래 색감으로
 * 그래서 박스 바깥으로 밀려난 부분은 언제나 어둡고, 박스 안쪽은 항상 원본 색감이며,
 * 기울기를 돌려도 사진이 자동으로 확대(커버 배율)되어 박스 안에 빈 모서리가 생기지 않는다.
 *
 * [reedit]가 true면 이미 편집 앨범에 있는 편집본을 다시 고치는 중이다. 이때는 Room DB 이력으로
 * 원본과 저장된 편집 설정을 찾아([planReeditLoad]) 원본 전체를 기준으로 열고,
 * 원본이 없으면 편집본 자체를 0°에서 연다(상단 `image-off` 아이콘으로 알림). [저장]은 새 편집본을
 * 만들지 않고 그 편집본 파일 하나만 같은 자리에서 교체하며, [건너뛰기]는 파일·이력을 건드리지 않는다.
 */
@Composable
private fun PhotoEditorScreen(
    photo: PhotoEntry,
    currentIndex: Int,
    totalCount: Int,
    reedit: Boolean,
    reeditNewAlbumPrefill: String,
    reeditAlbumDateLabel: String,
    reeditAlbumLocationLabel: String,
    onToggleAlbumNameToken: (TextFieldValue, String) -> TextFieldValue,
    onReeditNewAlbumPath: (String) -> String,
    onSkip: () -> Unit,
    onDelete: () -> Unit,
    batchAlbumPath: String?,
    onSaved: (String, Uri, Uri?) -> Unit,
    onDirtyChanged: (Boolean) -> Unit,
    onSavingChanged: (Boolean) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var original by remember(photo.uri) { mutableStateOf<Bitmap?>(null) }
    var history by remember(photo.uri) { mutableStateOf(listOf(EditState())) }
    var historyIndex by remember(photo.uri) { mutableIntStateOf(0) }
    // 제스처 하나(핸들 드래그·박스 이동·핀치 줌·기울기 슬라이더)는 Undo 한 단계다.
    var cropGestureStart by remember(photo.uri) { mutableStateOf<EditState?>(null) }
    var tiltGestureStart by remember(photo.uri) { mutableStateOf<EditState?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showDeleteDialog by remember(photo.uri) { mutableStateOf(false) }
    // 재편집 [저장] 저장 위치 선택(기존 앨범 / 새 앨범)과 새 앨범 이름 입력 팝업
    var showSaveDestinationDialog by remember(photo.uri) { mutableStateOf(false) }
    var showReeditAlbumNameDialog by remember(photo.uri) { mutableStateOf(false) }
    var reeditAlbumNameField by remember(photo.uri) { mutableStateOf(TextFieldValue("")) }
    // 하단 툴바에서 펼친 도구. null이면 기본 4버튼 툴바, "crop"이면 비율 선택, "tilt"면 기울기 슬라이더.
    var activeTool by remember(photo.uri) { mutableStateOf<String?>(null) }
    var ratioOrientation by remember(photo.uri) { mutableStateOf("세로") }
    var ratioOrientationChosen by remember(photo.uri) { mutableStateOf(false) }
    // 비율 칩 목록의 스크롤 위치. 가로/세로 비율을 오가도 위치가 유지된다.
    val cropRatioScroll = rememberScrollState()
    val rotateIconAngle = remember { Animatable(0f) }
    // 도구를 펼칠 때 아이콘이 왼쪽으로 이동하고 상세 옵션이 뒤따라 나타나는 타임라인.
    val iconTravel = remember { Animatable(0f) }
    val detailAlpha = remember { Animatable(0f) }
    // 도구별 고유 모션(자르기 수축·기울기 흔들림·진입 펄스)의 진행 값.
    val toolMotion = remember { Animatable(0f) }
    val cropCornerConverge = remember { Animatable(0f) }
    // 반전 아이콘은 통째로 돌리지 않고, 기준선은 고정한 채 좌우 도형만 반전시킨다.
    val flipProgress = remember { Animatable(0f) }
    // 회전·반전은 비트맵을 다시 만들기 때문에, 새 사진이 나타나는 순간 이전 모습에서
    // 이어지도록 표시 레이어에 보정 회전·반전을 잠깐 얹는다.
    val photoRotationCompensation = remember { Animatable(0f) }
    val photoFlipCompensation = remember { Animatable(1f) }
    val state = history[historyIndex]

    // 재편집에서 이 사진을 어떻게 열지(원본+레시피 / 편집본+초기 상태). 사진을 열 때 DB 이력으로 정한다.
    var reeditPlan by remember(photo.uri) { mutableStateOf<ReeditLoadPlan?>(null) }
    // 이번 편집에서 '처음 열었을 때'의 상태. 재편집이면 저장해 둔 레시피, 아니면 빈 상태(0°).
    // 이 값과 달라졌을 때만 바뀐 것으로 보고, 상단 [restore]는 이 상태로 돌아간다.
    val baseline = reeditPlan?.initialState ?: EditState()
    val stateChanged = if (reedit) state != baseline else state.changed

    // 상위 화면(뒤로가기 처리)이 현재 사진의 변경 사항과 저장 진행 상태를 알 수 있도록 알린다.
    LaunchedEffect(stateChanged) { onDirtyChanged(stateChanged) }
    LaunchedEffect(saving) { onSavingChanged(saving) }

    // 캔버스에 깔 '전체 사진'. 회전·반전만 구워 두고 기울기·확대·이동·크롭은 화면에서 얹는다.
    // (기울기를 여기서 굽지 않아야 슬라이더를 움직일 때마다 비트맵을 다시 만들지 않는다.)
    val canvasBaseState = remember(state.rotation, state.flipX, state.flipY) {
        EditState(rotation = state.rotation, flipX = state.flipX, flipY = state.flipY)
    }
    val canvasBitmap = remember(original, state.rotation, state.flipX, state.flipY) {
        original?.let { downscaleForPreview(applyTransforms(it, canvasBaseState)) }
    }
    // 기준 사진의 비율(회전 반영). 크롭 박스·기울기 확대가 모두 이 비율 위에서 계산된다.
    val baseAspect = canvasBitmap?.let { if (it.height == 0) 1f else it.width.toFloat() / it.height.toFloat() }
        ?: original?.let { baseAspectOf(it.width, it.height, state.rotation) } ?: 1f
    val cropRect = effectiveCropRect(state, baseAspect)

    LaunchedEffect(photo.uri) {
        // 사진마다 편집을 새로 시작한다. 이전 사진의 기울기·확대·비율이 넘어오지 않는다.
        reeditPlan = null
        history = listOf(EditState())
        historyIndex = 0
        cropGestureStart = null
        tiltGestureStart = null
        activeTool = null
        iconTravel.snapTo(0f)
        detailAlpha.snapTo(0f)
        toolMotion.snapTo(0f)
        cropCornerConverge.snapTo(0f)
        rotateIconAngle.snapTo(0f)
        photoRotationCompensation.snapTo(0f)
        photoFlipCompensation.snapTo(1f)
        // 재편집이면 DB 이력에서 원본 URI와 저장된 레시피를 먼저 찾는다.
        // 원본이 남아 있으면 원본 전체 + 레시피로, 없으면 편집본 자체를 0°에서 연다.
        val plan = if (reedit) {
            withContext(Dispatchers.IO) { loadReeditPlan(context, photo.uri) }
        } else null
        reeditPlan = plan
        history = listOf(plan?.initialState ?: EditState())
        historyIndex = 0
        val loadUri = plan?.sourceUri?.let { uriText -> Uri.parse(uriText) } ?: photo.uri
        original = withContext(Dispatchers.IO) { decodeBitmap(context, loadUri, 0) }
    }

    LaunchedEffect(canvasBitmap) {
        if (canvasBitmap != null && !ratioOrientationChosen) {
            ratioOrientation = if (baseAspect >= 1f) "가로" else "세로"
        }
    }

    fun update(next: EditState) {
        // 같은 프레임에서 연달아 상태가 바뀔 수 있으므로 리컴포지션 전 값이 아니라
        // 히스토리의 현재 값을 기준으로 비교한다.
        val updated = historyAfterEdit(history, historyIndex, next) ?: return
        history = updated.first
        historyIndex = updated.second
    }

    fun rotatePhoto() {
        scope.launch {
            rotateIconAngle.snapTo(0f)
            photoRotationCompensation.snapTo(90f)
            launch {
                rotateIconAngle.animateTo(-20f, tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                rotateIconAngle.animateTo(0f, tween(250, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            }
            update(stateAfterRotate(history[historyIndex], baseAspect))
            photoRotationCompensation.animateTo(0f, tween(400, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
    }

    fun flipPhoto() {
        scope.launch {
            flipProgress.snapTo(0f)
            val iconAnimation = launch {
                flipProgress.animateTo(1f, tween(450, easing = androidx.compose.animation.core.LinearEasing))
            }
            withFrameNanos { }   // 아이콘 애니메이션의 첫 프레임을 먼저 그린다.
            photoFlipCompensation.snapTo(-1f)
            update(stateAfterFlip(history[historyIndex], baseAspect))
            photoFlipCompensation.animateTo(1f, tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            iconAnimation.join()
        }
    }

    // 비율을 고르면 박스 모양만 바뀌고 저장은 아직 확정되지 않는다. 비율 변경 자체가
    // Undo 한 단계로 남아, 바로 되돌리면 고르기 전 박스로 돌아간다.
    fun applyRatioState(label: String) {
        val circle = label == RATIO_CIRCLE_LABEL
        update(
            cropStateForRatio(
                history[historyIndex],
                if (circle) "1:1" else label,
                circle,
                baseAspect
            )
        )
    }

    fun closeTool() {
        if (activeTool == null) return
        scope.launch {
            val hideOptions = launch { detailAlpha.animateTo(0f, tween(180)) }
            val returnIcon = launch { iconTravel.animateTo(0f, tween(180)) }
            hideOptions.join()
            returnIcon.join()
            activeTool = null
        }
    }

    fun openTool(tool: String) {
        if (activeTool == tool) {
            closeTool()
            return
        }
        // 이미 잡혀 있는 비율이 있으면 그 방향(가로/세로/원형)부터 보여 준다.
        if (tool == "crop") {
            val fixedRatio = state.cropRatio?.let { cropRatioOrNull(it) }
            ratioOrientation = when {
                state.cropCircle -> "원형"
                fixedRatio != null && fixedRatio > 1.001f -> "가로"
                fixedRatio != null && fixedRatio < 0.999f -> "세로"
                else -> ratioOrientation
            }
        }
        activeTool = tool
        scope.launch {
            iconTravel.snapTo(0f)
            detailAlpha.snapTo(0f)
            toolMotion.snapTo(0f)
            if (tool == "crop") {
                cropCornerConverge.snapTo(0f)
                cropCornerConverge.animateTo(1f, tween(250, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                cropCornerConverge.animateTo(0f, tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            }
            // 고유 모션을 먼저 시작하고, 200ms 지점부터 왼쪽 이동을 겹쳐 진행한다.
            toolMotion.animateTo(1f, tween(
                durationMillis = when (tool) { "flip" -> 450; "crop" -> 450; else -> 500 },
                easing = androidx.compose.animation.core.LinearEasing
            ))
        }
    }

    fun chooseRatio(label: String) {
        applyRatioState(label)
        // 원형을 고르면 방향도 원형으로 맞춰 둔다(다시 열었을 때 선택이 보이도록).
        if (label == RATIO_CIRCLE_LABEL) ratioOrientation = "원형"
        // 비율 항목을 탭하면 툴바가 스스로 닫히고 기본 4버튼 툴바로 돌아간다.
        closeTool()
    }

    fun chooseOrientation(orientation: String) {
        ratioOrientation = orientation
        ratioOrientationChosen = true
        // 방향을 고르면 그 방향의 기본 비율을 바로 적용한다(툴바는 비율 칩 목록으로 넘어간다).
        applyRatioState(
            when (orientation) {
                "가로" -> "4:3"
                "원형" -> RATIO_CIRCLE_LABEL
                else -> "3:4"
            }
        )
    }

    fun resetTilt() {
        tiltGestureStart = null
        update(history[historyIndex].copy(tiltDegrees = 0f))
    }

    /**
     * 실제 저장 실행.
     * - 재편집 [기존 앨범](destinationAlbumPath == null): 기존 편집본을 같은 자리에서 교체한다(기존 로직 그대로).
     * - 재편집 [새 앨범](destinationAlbumPath != null): 새 앨범 폴더에 새 편집본을 저장하고 이전 편집본은 그대로 둔다.
     * - 새 편집: 갤러리에서 고른 사진을 새 편집 앨범에 저장한다.
     */
    fun performSave(source: Bitmap, plan: ReeditLoadPlan?, destinationAlbumPath: String?) {
        val unchanged = reedit && plan != null && state == plan.initialState
        val saveToNewAlbum = reedit && plan != null && !unchanged && destinationAlbumPath != null
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                if (reedit && plan != null) {
                    if (unchanged) {
                        Result.success(
                            SavedEdit(
                                uri = Uri.parse(plan.editedUri),
                                relativePath = photo.relativePath,
                                displayName = photo.name
                            )
                        )
                    } else if (destinationAlbumPath != null) {
                        // 새 앨범 저장: 이전 편집본은 지우지 않고 그대로 두며, 새 앨범에 새 편집본을 만든다.
                        saveReeditedCopyToNewAlbum(context, photo, source, state, plan, destinationAlbumPath).onSuccess { edit ->
                            recordReeditedCopyAsNew(context, plan, photo, edit, state)
                        }
                    } else {
                        saveReeditedCopy(context, photo, source, state, plan).onSuccess { edit ->
                            // 이력의 레시피(파일이 옮겨졌으면 URI·이름도)를 최신 상태로 맞춘다.
                            // 이력 갱신이 실패해도 방금 교체한 사진 파일은 그대로 둔다.
                            if (edit.uri.toString() == plan.editedUri) {
                                EditHistoryStore.updateEditRecipe(
                                    context = context,
                                    editedUri = plan.editedUri,
                                    editRecipeJson = EditRecipeJson.encode(state)
                                )
                            } else {
                                EditHistoryStore.replaceEditedCopy(
                                    context = context,
                                    oldEditedUri = plan.editedUri,
                                    newEditedUri = edit.uri.toString(),
                                    newDisplayName = edit.displayName,
                                    newRelativePath = edit.relativePath,
                                    editRecipeJson = EditRecipeJson.encode(state)
                                )
                            }
                        }
                    }
                } else {
                    val saved = saveEditedCopy(context, photo, source, state, batchAlbumPath)
                    // 저장이 끝난 뒤에만 이력을 남긴다. 이력 기록이 실패해도 저장 결과는 그대로 살린다.
                    saved.onSuccess { edit -> recordEditedPhotoHistory(context, photo, edit, state) }
                    saved
                }
            }
            saving = false
            if (result.isSuccess) {
                val saved = result.getOrThrow()
                val message = if (unchanged) "변경한 것이 없어 그대로 두었습니다" else "저장됨"
                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                // 재편집 [기존 앨범] 교체로 URI가 바뀌었을 때만 즐겨찾기 키를 새 URI로 옮긴다.
                val replacedFrom = if (reedit && plan != null && !saveToNewAlbum && !unchanged &&
                    saved.uri.toString() != plan.editedUri
                ) Uri.parse(plan.editedUri) else null
                delay(350)
                onSaved(saved.relativePath, saved.uri, replacedFrom)
            } else onError("편집본 저장에 실패했습니다: ${result.exceptionOrNull()?.message ?: "알 수 없는 오류"}")
        }
    }


    /**
     * [저장]. 갤러리에서 고른 사진을 새 편집 앨범으로 만들 때는 새 편집본 파일을 만들고,
     * 재편집에서는 기존 편집본 파일 하나만 같은 앨범·같은 이름으로 교체한다(다른 사진·앨범은 그대로).
     */
    fun saveCurrentPhoto() {
        val source = original
        if (source == null) {
            onError("사진을 불러오는 중입니다.")
            return
        }
        val plan = reeditPlan
        if (reedit && plan == null) {
            onError("재편집 정보를 불러오는 중입니다.")
            return
        }
        // 처음 열었을 때와 같은 상태면 파일을 다시 인코딩하지 않는다(화질 손실만 생긴다).
        val unchanged = reedit && plan != null && state == plan.initialState
        // 재편집으로 실제로 바뀐 내용을 저장할 때는 저장 위치부터 묻는다.
        // 제목: "재편집본은 어디에 저장할까요?" / 버튼: [기존 앨범] · [새 앨범] (단순 닫기용 취소 없음)
        if (reedit && plan != null && !unchanged) {
            showSaveDestinationDialog = true
            return
        }
        performSave(source, plan, destinationAlbumPath = null)
    }

    // 선택 도구별 진입 애니메이션. 아이콘 이동과 상세 옵션은 같은 타임라인에서 겹쳐 진행한다.
    LaunchedEffect(activeTool) {
        if (activeTool != null) {
            iconTravel.snapTo(0f)
            detailAlpha.snapTo(0f)
            delay(200)
            launch { iconTravel.animateTo(1f, tween(220)) }
            launch { detailAlpha.animateTo(1f, tween(210)) }
        }
    }

    val selectedRatioLabel = when {
        state.cropCircle -> RATIO_CIRCLE_LABEL
        state.cropRatio == null -> CROP_RATIO_ORIGINAL
        state.cropRatio == CROP_RATIO_FREE || state.cropRatio == "자유형" -> RATIO_FREE_LABEL
        else -> state.cropRatio
    }

    Scaffold(containerColor = CanvasColor, bottomBar = {
        Column(
            Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.92f))
                .navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 도구 상자: 밝은 오프화이트 바. 도구를 고르면 아이콘이 왼쪽으로 이동하며 상세 옵션을 연다.
            BoxWithConstraints(
                Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                    .background(Color.White.copy(alpha = 0.85f))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                val widthPx = constraints.maxWidth.toFloat()
                val density = LocalDensity.current
                val initialIndex = when (activeTool) { "crop" -> 2; "tilt" -> 3; else -> 0 }
                val startOffset = (widthPx * (initialIndex + 0.5f) / 4f - with(density) { 22.dp.toPx() }).coerceAtLeast(0f)
                if (activeTool == null) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        EditorToolButton("rotate", "회전", rotation = rotateIconAngle.value, onClick = { rotatePhoto() })
                        EditorToolButton("flip", "반전", flipProgress = flipProgress.value, onClick = { flipPhoto() })
                        EditorToolButton("crop", "자르기", onClick = { openTool("crop") })
                        EditorToolButton("tilt", "기울기", onClick = { openTool("tilt") })
                    }
                } else {
                    val offset = startOffset * (1f - iconTravel.value)
                    // 도구별 고유 모션: 자르기는 프레임이 조여졌다 펼쳐지고(cropConverge),
                    // 기울기는 수평 기준선을 고정한 채 사각형만 좌우로 흔들린 뒤 제자리로 돌아온다(tiltDelta).
                    val tiltDelta = if (activeTool == "tilt") {
                        kotlin.math.sin(toolMotion.value * Math.PI * 2.0).toFloat() * 16f * (1f - toolMotion.value)
                    } else 0f
                    val pulse = if (toolMotion.value < 0.16f) 1f + 0.18f * kotlin.math.sin((toolMotion.value / 0.16f) * Math.PI).toFloat() else 1f
                    Box(
                        // 아이콘을 다시 누르면 펼친 도구를 닫아 기본 4버튼 툴바로 돌아간다.
                        Modifier.offset { IntOffset(offset.toInt(), 0) }
                            .width(48.dp).fillMaxHeight().clickable { closeTool() },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            LucideIcon(activeTool!!, Modifier.size(30.dp).graphicsLayer {
                                scaleX = pulse
                                scaleY = pulse
                            }, cropConverge = if (activeTool == "crop") cropCornerConverge.value else 0f, tiltDelta = tiltDelta)
                            Text(
                                if (activeTool == "crop") "자르기" else "기울기",
                                color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Row(
                        Modifier.padding(start = 58.dp).fillMaxHeight().fillMaxWidth()
                            .graphicsLayer { alpha = detailAlpha.value },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        when (activeTool) {
                            "crop" -> {
                                // 방향(가로/세로/원형)과 비율 칩을 한 화면에 두 줄로 보여 준다.
                                // 비율을 탭하면 툴바가 닫히고 기본 4버튼 툴바로 돌아간다.
                                Column(
                                    Modifier.fillMaxWidth().fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CropChip("가로", ratioOrientation == "가로", fontSize = 12.sp) { chooseOrientation("가로") }
                                        CropChip("세로", ratioOrientation == "세로", fontSize = 12.sp) { chooseOrientation("세로") }
                                        CropChip("원형", ratioOrientation == "원형", fontSize = 12.sp) { chooseOrientation("원형") }
                                    }
                                    // 비율이 바뀌어도 화면 폭을 넘지 않도록 좌우 스크롤 안에서 알약 칩으로 나열한다.
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(cropRatioScroll),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ratioLabelsFor(ratioOrientation).forEach { ratio ->
                                            CropChip(
                                                if (ratioOrientation == "원형") "원형 1:1" else ratio,
                                                ratio == selectedRatioLabel,
                                                fontSize = 12.sp
                                            ) { chooseRatio(ratioStateLabel(ratio)) }
                                        }
                                    }
                                }
                            }
                            "tilt" -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    // 각도 숫자는 아래 TiltRuler와 똑같은 가로 영역(초기화 아이콘 40dp 자리 제외)에
                                    // 두어, 숫자 중심과 슬라이더의 기준선이 수직으로 일치하게 한다.
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                            Text(
                                                "${"%.1f".format(Locale.US, state.tiltDegrees)}°",
                                                color = Ink,
                                                fontSize = 13.sp,
                                                lineHeight = 15.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        // 오른쪽 초기화 아이콘과 같은 폭의 빈 자리(균형 스페이서).
                                        Spacer(Modifier.width(40.dp))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TiltRuler(
                                            value = state.tiltDegrees,
                                            onGestureStart = {
                                                if (tiltGestureStart == null) tiltGestureStart = history[historyIndex]
                                            },
                                            onValueChange = { raw ->
                                                val degrees = if (kotlin.math.abs(raw) < 0.25f) 0f else raw
                                                val current = history[historyIndex]
                                                // 기울기는 크롭 박스나 비율을 새로 만들지 않는다.
                                                val next = stateAfterTiltChange(current, degrees)
                                                if (next != current) {
                                                    history = history.toMutableList().also { it[historyIndex] = next }
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            },
                                            onGestureEnd = {
                                                val start = tiltGestureStart
                                                if (start != null) {
                                                    val committed = historyAfterGesture(history, historyIndex, start, history[historyIndex])
                                                    if (committed != null) {
                                                        history = committed.first
                                                        historyIndex = committed.second
                                                    }
                                                }
                                                tiltGestureStart = null
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        // 오른쪽 초기화 아이콘: 항상 보이고, 배경 없이 들어간다.
                                        Box(
                                            modifier = Modifier.width(40.dp).height(44.dp).clickable { resetTilt() },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            LucideIcon(
                                                name = "undo-2",
                                                modifier = Modifier.size(24.dp),
                                                color = Ink,
                                                strokeWidth = 2f
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    Modifier.weight(1f).height(58.dp).clickable(enabled = !saving, onClick = { showDeleteDialog = true }),
                    color = Color(0xFFFCEAEA), shape = RoundedCornerShape(CARD_CORNER_DP.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        LucideIcon("trash", Modifier.size(21.dp), color = Color(0xFFC65C5C))
                        Spacer(Modifier.height(3.dp))
                        Text("삭제", color = Color(0xFFC65C5C), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    Modifier.weight(1f).height(58.dp).clickable(enabled = !saving, onClick = onSkip),
                    color = LineWarm, shape = RoundedCornerShape(CARD_CORNER_DP.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        LucideIcon("chevron-last", Modifier.size(21.dp), color = Muted)
                        Spacer(Modifier.height(3.dp))
                        Text("건너뛰기", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    Modifier.weight(3f).height(58.dp).clickable(enabled = !saving, onClick = { saveCurrentPhoto() }),
                    color = Color(0xFFB8DC78), shape = RoundedCornerShape(CARD_CORNER_DP.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        if (saving) CircularProgressIndicator(Modifier.size(21.dp), color = Color(0xFF30451D), strokeWidth = 2.dp)
                        else LucideIcon("save", Modifier.size(21.dp), color = Color(0xFF30451D))
                        Spacer(Modifier.height(3.dp))
                        Text("저장", color = Color(0xFF30451D), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)) {
            Box(Modifier.fillMaxWidth().height(52.dp)) {
                Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                    IconAction("undo", enabled = historyIndex > 0, onClick = { historyIndex-- })
                    IconAction("redo", enabled = historyIndex < history.lastIndex, onClick = { historyIndex++ })
                }
                // 순서 카운터(1 / N)를 화면 정중앙에 둔다. 원본이 없는 재편집이면 바로 옆에
                // image-off 아이콘을 붙여, 탭하면 원본 손실 안내를 보여 준다.
                Row(
                    Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        "$currentIndex / $totalCount",
                        color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium
                    )
                    if (reeditPlan?.isOriginalMissing == true) {
                        Box(
                            Modifier.size(24.dp).clip(CircleShape)
                                .clickable {
                                    android.widget.Toast.makeText(
                                        context,
                                        "원본이 삭제되어 편집본 기준으로 수정합니다",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .semantics { contentDescription = "원본 없음" },
                            contentAlignment = Alignment.Center
                        ) {
                            LucideIcon("image-off", Modifier.size(15.dp), color = Muted)
                        }
                    }
                }
                Box(Modifier.align(Alignment.CenterEnd)) {
                    IconAction(
                        "restore",
                        enabled = if (reedit) state != baseline else state.changed,
                        onClick = { update(if (reedit) baseline else EditState()) }
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF0D0D0D))) {
                val bitmap = canvasBitmap
                if (bitmap == null) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                } else {
                    EditorCanvas(
                        bitmap = bitmap,
                        state = state,
                        cropRect = cropRect,
                        baseAspect = baseAspect,
                        rotationCompensation = photoRotationCompensation.value,
                        flipCompensation = photoFlipCompensation.value,
                        onGestureStart = {
                            if (cropGestureStart == null) cropGestureStart = history[historyIndex]
                        },
                        onChange = { next ->
                            // 제스처 중에는 Undo 단계를 늘리지 않고 현재 항목만 덮어쓴다.
                            history = history.toMutableList().also { it[historyIndex] = next }
                        },
                        onGestureEnd = {
                            val start = cropGestureStart
                            if (start != null) {
                                val committed = historyAfterGesture(history, historyIndex, start, history[historyIndex])
                                if (committed != null) {
                                    history = committed.first
                                    historyIndex = committed.second
                                }
                            }
                            cropGestureStart = null
                        },
                        // 툴바 바깥(사진)을 누르면 펼친 도구를 닫아 기본 4버튼 툴바로 돌아간다.
                        onTap = { if (activeTool != null) closeTool() },
                        // 툴바는 하단 액션 바 위에 자리하므로(Scaffold bottomBar) 캔버스는 남은 영역을 그대로 쓴다.
                        // 크롭 박스는 캔버스 안쪽 여백(2dp)에서 시작해 핸들이 툴바에 가리지 않는다.
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    if (showSaveDestinationDialog) {
        // 재편집 [저장] 저장 위치 선택: 제목 "재편집본은 어디에 저장할까요?" / [기존 앨범] · [새 앨범].
        // 단순 닫기용 취소 버튼과 부가 설명 문구는 두지 않는다.
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { showSaveDestinationDialog = false },
            title = { Text("재편집본은 어디에 저장할까요?") },
            confirmButton = {
                TextButton(onClick = {
                    showSaveDestinationDialog = false
                    val source = original
                    val plan = reeditPlan
                    if (source != null && plan != null) performSave(source, plan, destinationAlbumPath = null)
                }) { Text("기존 앨범") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveDestinationDialog = false
                    reeditAlbumNameField = TextFieldValue(
                        reeditNewAlbumPrefill,
                        selection = TextRange(reeditNewAlbumPrefill.length)
                    )
                    showReeditAlbumNameDialog = true
                }) { Text("새 앨범") }
            }
        )
    }

    if (showReeditAlbumNameDialog) {
        // 새 앨범 이름 입력 팝업: <기존 앨범명>_1(이미 있으면 _2, _3…)을 미리 채우고,
        // 기존 새 앨범 팝업처럼 촬영 날짜·위치 추천 칩을 함께 둔다.
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { showReeditAlbumNameDialog = false },
            title = { Text("새 앨범 이름") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = reeditAlbumNameField,
                        onValueChange = { reeditAlbumNameField = it },
                        singleLine = true,
                        label = { Text("앨범명") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val dateIncluded = reeditAlbumDateLabel.isNotBlank() &&
                            reeditAlbumNameField.text.contains(reeditAlbumDateLabel)
                        val locationAvailable = reeditAlbumLocationLabel.isNotBlank() &&
                            reeditAlbumLocationLabel !in setOf("위치 정보 없음", "위치 권한 없음", "위치 확인 중...")
                        val locationIncluded = locationAvailable &&
                            reeditAlbumNameField.text.contains(reeditAlbumLocationLabel)
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = reeditAlbumDateLabel.isNotBlank()) {
                                    reeditAlbumNameField = onToggleAlbumNameToken(reeditAlbumNameField, reeditAlbumDateLabel)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LucideIcon("calendar-days", Modifier.size(17.dp), color = if (dateIncluded) Accent else Muted)
                            Text(reeditAlbumDateLabel, color = if (dateIncluded) Accent else Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = locationAvailable) {
                                    reeditAlbumNameField = onToggleAlbumNameToken(reeditAlbumNameField, reeditAlbumLocationLabel)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LucideIcon("map-pinned", Modifier.size(17.dp), color = if (locationIncluded) Accent else Muted)
                            Text(reeditAlbumLocationLabel, color = if (locationIncluded) Accent else Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val safeName = reeditAlbumNameField.text.trim().replace(Regex("[\\\\/:*?\"<>|]"), "")
                    if (safeName.isBlank()) {
                        onError("앨범명을 입력해 주세요.")
                    } else {
                        val path = onReeditNewAlbumPath(safeName)
                        showReeditAlbumNameDialog = false
                        val source = original
                        val plan = reeditPlan
                        if (source != null && plan != null) performSave(source, plan, destinationAlbumPath = path)
                    }
                }) { Text("생성") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            shape = RoundedCornerShape(CARD_CORNER_DP.dp),
            onDismissRequest = { if (!saving) showDeleteDialog = false },
            title = { Text(if (reedit) "이 편집본을 삭제할까요?" else "사진을 삭제할까요?") },
            confirmButton = {
                TextButton(
                    enabled = !saving,
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    }
                ) { Text("삭제", color = Color(0xFFC65C5C)) }
            }
        )
    }
}

/**
 * 통합 편집 캔버스.
 *
 * [bitmap]은 회전·반전만 구운 전체 사진이다. 이 위에
 *  1) 배경 레이어 — 기울기·핀치 줌·이동을 모두 반영한 전체 사진을 어둡게(디밍)
 *  2) 전경 레이어 — 같은 사진을 크롭 박스(원형이면 원)로 클리핑해 원래 색감으로
 * 겹쳐 그린다. 그래서 박스 바깥으로 밀려난 영역은 언제나 디밍되고, 박스 안쪽은 늘 원본 색감이다.
 *
 * 기울기를 돌리면 사진을 [tiltCoverScale]만큼 자동으로 확대해, 회전으로 생길 모서리 여백이
 * 박스 안에 절대 들어오지 않는다(저장이 남기는 내접 사각형과 같은 배율).
 *
 * 제스처
 * - 모서리·변 핸들 드래그: 크롭 박스 크기 조절(고정 비율이면 비율 유지)
 * - 박스 안쪽 한 손가락 드래그: 박스 이동
 * - 두 손가락: 사진 자체 확대·축소 및 이동
 */
@Composable
private fun EditorCanvas(
    bitmap: Bitmap,
    state: EditState,
    cropRect: CropRect,
    baseAspect: Float,
    rotationCompensation: Float,
    flipCompensation: Float,
    onGestureStart: () -> Unit,
    onChange: (EditState) -> Unit,
    onGestureEnd: () -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latest by rememberUpdatedState(state)
    val latestCropRect by rememberUpdatedState(cropRect)
    val change by rememberUpdatedState(onChange)
    val startGesture by rememberUpdatedState(onGestureStart)
    val endGesture by rememberUpdatedState(onGestureEnd)
    val tapAction by rememberUpdatedState(onTap)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val grabRadius = with(density) { 30.dp.toPx() }
    val minHandlePx = with(density) { 48.dp.toPx() }
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    BoxWithConstraints(
        modifier.background(Color(0xFF0D0D0D)).clipToBounds()
            .pointerInput(imageBitmap, baseAspect) {
                awaitEachGesture {
                    val photo = editRectFor(
                        Size(size.width.toFloat(), size.height.toFloat()),
                        baseAspect,
                        inset = with(density) { 2.dp.toPx() }
                    )
                    if (photo.width <= 0f || photo.height <= 0f) return@awaitEachGesture
                    val first = awaitFirstDown(requireUnconsumed = false)
                    val startState = latest
                    val startRect = latestCropRect.takeIf { it.isValid } ?: CropRect.FULL
                    val handle = cropHandleAt(
                        first.position.x, first.position.y,
                        photo.left, photo.top, photo.width, photo.height,
                        startRect, grabRadius
                    )
                    var mode = when {
                        handle == null -> CanvasGestureMode.NONE
                        handle == CropHandle.INSIDE -> CanvasGestureMode.MOVE
                        else -> CanvasGestureMode.RESIZE
                    }
                    var activeHandle = handle
                    var anchorRect = startRect
                    var accumulated = Offset.Zero
                    var travelled = 0f
                    var pinching = false
                    var began = false
                    var working = startState
                    fun begin() {
                        if (!began) {
                            began = true
                            startGesture()
                        }
                    }
                    if (mode == CanvasGestureMode.RESIZE) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            // 두 손가락: 사진 자체를 확대·이동한다. 아직 박스가 명시되어 있지 않으면
                            // 지금 보이는 박스를 기준으로 삼아, 저장도 같은 박스를 쓰게 한다.
                            begin()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (!pinching) {
                                pinching = true
                                mode = CanvasGestureMode.PHOTO
                                anchorRect = latestCropRect.takeIf { it.isValid } ?: CropRect.FULL
                                event.changes.forEach { it.consume() }
                                continue
                            }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val focalX = (centroid.x - photo.left) / photo.width
                            val focalY = (centroid.y - photo.top) / photo.height
                            var view = clampPhotoView(anchorRect, working.photoView)
                            if (zoomChange.isFinite() && kotlin.math.abs(zoomChange - 1f) > 0.0005f) {
                                view = zoomPhotoView(
                                    anchorRect, view,
                                    view.scale * zoomChange.coerceIn(0.5f, 2f),
                                    focalX, focalY
                                )
                            }
                            if (panChange.x.isFinite() && panChange.y.isFinite()) {
                                view = panPhotoView(
                                    anchorRect, view,
                                    panChange.x / photo.width, panChange.y / photo.height
                                )
                            }
                            if (view != working.photoView) {
                                working = working.copy(
                                    cropRect = working.cropRect ?: anchorRect
                                ).withPhotoView(view)
                                change(working)
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        if (mode == CanvasGestureMode.PHOTO) {
                            // 한 손가락만 남으면 확대를 끝내고 남은 손가락은 흘려보낸다.
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        val pointer = event.changes.firstOrNull { it.id == first.id } ?: break
                        val delta = pointer.positionChange()
                        if (!pointer.pressed) break
                        travelled += delta.getDistance()
                        if (mode == CanvasGestureMode.NONE) {
                            // 핸들도 박스 안쪽도 아닌 곳: 두 번째 손가락이 오면 확대, 손을 떼면 탭.
                            continue
                        }
                        pointer.consume()
                        begin()
                        accumulated += delta
                        val minWidth = maxOf(CROP_MIN_FRACTION, minHandlePx / photo.width)
                        val minHeight = maxOf(CROP_MIN_FRACTION, minHandlePx / photo.height)
                        val lockRatio = cropLockRatio(working.cropRatio, baseAspect)
                        val nextRect = if (mode == CanvasGestureMode.MOVE) {
                            moveCropRect(
                                anchorRect,
                                accumulated.x / photo.width,
                                accumulated.y / photo.height
                            )
                        } else {
                            resizeCropRect(
                                anchorRect, activeHandle ?: CropHandle.INSIDE,
                                accumulated.x / photo.width, accumulated.y / photo.height,
                                lockRatio, baseAspect, minWidth, minHeight
                            )
                        }
                        if (nextRect != (working.cropRect ?: startRect)) {
                            working = working.copy(
                                cropRect = nextRect,
                                cropX = 0f, cropY = 0f, cropScale = 1f, cropContentScale = 1f
                            ).withPhotoView(clampPhotoView(nextRect, working.photoView))
                            change(working)
                        }
                    }
                    if (began) {
                        endGesture()
                    } else if (mode == CanvasGestureMode.NONE && travelled < with(density) { 8.dp.toPx() }) {
                        tapAction()
                    }
                }
            }
    ) {
        val viewport = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val photo = editRectFor(viewport, baseAspect, inset = with(density) { 2.dp.toPx() })
        val frame = Rect(
            photo.left + cropRect.left * photo.width,
            photo.top + cropRect.top * photo.height,
            photo.left + cropRect.right * photo.width,
            photo.top + cropRect.bottom * photo.height
        )
        // 기울기로 사진이 돌아가면, 돌린 사진이 사진 영역을 꽉 채우도록 자동으로 확대한다.
        // (저장이 남기는 기울기 내접 사각형과 같은 배율이라 박스 안에 빈 모서리가 생기지 않는다.)
        val cover = if (kotlin.math.abs(state.tiltDegrees) >= 0.01f) {
            tiltCoverScale(baseAspect, state.tiltDegrees)
        } else 1f
        // 박스가 사진 밖을 보지 않도록 항상 한 번 더 가둔다(비율을 키운 직후 등).
        val view = clampPhotoView(cropRect, state.photoView)
        val layerScale = cover * view.scale
        val photoWidthDp = with(density) { photo.width.toDp() }
        val photoHeightDp = with(density) { photo.height.toDp() }

        val photoLayer: @Composable (Boolean) -> Unit = { dimmed ->
            // 사진은 photo 사각형(= 크롭 박스가 0..1로 매핑되는 바로 그 영역) 안에서만 그린다.
            // 회전·확대는 사각형 안쪽 Image가 하고, 사각형 바깥으로 삐져나오는 부분은 여기서 잘린다.
            // 이래야 사용자가 눈으로 보는 사진 경계와 핸들이 닿을 수 있는 경계가 정확히 같아진다.
            Box(
                Modifier.offset { IntOffset(photo.left.roundToInt(), photo.top.roundToInt()) }
                    .size(photoWidthDp, photoHeightDp)
                    .clipToBounds()
            ) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = layerScale * flipCompensation
                        scaleY = layerScale
                        rotationZ = state.tiltDegrees + rotationCompensation
                        translationX = view.panX * photo.width
                        translationY = view.panY * photo.height
                    }
                ) {
                    Image(
                        imageBitmap,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds
                    )
                }
                if (dimmed) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
                }
            }
        }

        // 1) 배경 레이어: 전체 사진 + 디밍
        Box(Modifier.fillMaxSize()) { photoLayer(true) }
        // 2) 전경 레이어: 크롭 박스(또는 원) 안쪽만 원래 색감으로
        Box(
            Modifier.fillMaxSize().drawWithContent {
                val path = Path().apply {
                    if (state.cropCircle) addOval(frame) else addRect(frame)
                }
                clipPath(path) { this@drawWithContent.drawContent() }
            }
        ) { photoLayer(false) }

        // 3) 테두리·격자·핸들
        Canvas(Modifier.fillMaxSize()) {
            if (state.cropCircle) {
                drawOval(
                    color = Color.White.copy(alpha = 0.92f),
                    topLeft = frame.topLeft,
                    size = frame.size,
                    style = Stroke(1.5.dp.toPx())
                )
            } else {
                drawRect(
                    color = Color.White.copy(alpha = 0.92f),
                    topLeft = frame.topLeft,
                    size = frame.size,
                    style = Stroke(1.dp.toPx())
                )
                for (i in 1..2) {
                    drawLine(
                        Color.White.copy(alpha = 0.55f),
                        Offset(frame.left + frame.width * i / 3f, frame.top),
                        Offset(frame.left + frame.width * i / 3f, frame.bottom),
                        1.dp.toPx()
                    )
                    drawLine(
                        Color.White.copy(alpha = 0.55f),
                        Offset(frame.left, frame.top + frame.height * i / 3f),
                        Offset(frame.right, frame.top + frame.height * i / 3f),
                        1.dp.toPx()
                    )
                }
            }
            drawCropHandles(frame, thickness = 3.dp.toPx(), arm = 22.dp.toPx())
        }
    }
}

/** 캔버스 제스처의 역할. */
private enum class CanvasGestureMode { NONE, MOVE, RESIZE, PHOTO }

// 자르기 비율/방향 선택용 둥근 알약 칩. 선택된 항목은 진한 배경 + 흰색 글씨로 구분한다.
@Composable
private fun CropChip(label: String, selected: Boolean, fontSize: androidx.compose.ui.unit.TextUnit = 11.sp, onClick: (() -> Unit)? = null) {
    Box(
        Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (selected) Ink else LineWarm)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) Color.White else Muted,
            fontSize = fontSize,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

// 달력 격자 한 칸의 높이와, 달마다 주 수가 달라도 팝업 크기가 흔들리지 않도록 고정하는 주 수(6주).
private val CalendarCellHeight = 38.dp
private const val CalendarGridWeeks = 6

@Composable
private fun GalleryCalendarDialog(
    onDismiss: () -> Unit,
    onApply: (GalleryDateFilter) -> Unit,
    onClear: () -> Unit,
    photoDates: Set<LocalDate> = emptySet()
) {
    val today = remember { LocalDate.now() }
    // 사진이 있는 가장 오래된/가장 늦은 달까지는 항상 넘겨 볼 수 있게 범위를 잡는다.
    val firstMonth = remember(photoDates) { CalendarPaging.rangeStart(photoDates) }
    val lastMonth = remember(photoDates, today) { CalendarPaging.rangeEnd(today, photoDates) }
    val pageCount = remember(firstMonth, lastMonth) { CalendarPaging.pageCount(firstMonth, lastMonth) }
    val pagerState = rememberPagerState(
        // 열 때는 지금 보고 있는 달(이번 달)에서 시작한다.
        initialPage = CalendarPaging.pageOf(YearMonth.from(today), firstMonth).coerceIn(0, pageCount - 1)
    ) { pageCount }
    val scope = rememberCoroutineScope()
    // 스와이프 중에도 상단 제목이 지금 화면 가운데에 걸린 달을 그대로 따라간다.
    val visibleMonth = CalendarPaging.monthOf(pagerState.currentPage, firstMonth)

    var startDate by remember { mutableStateOf<LocalDate?>(null) }
    var endDate by remember { mutableStateOf<LocalDate?>(null) }
    var page by remember { mutableStateOf("days") } // days, months, years
    var selectedMonths by remember { mutableStateOf(setOf<YearMonth>()) }
    var selectedYears by remember { mutableStateOf(setOf<Int>()) }

    fun chooseDate(date: LocalDate) {
        if (startDate == null || endDate != null) {
            startDate = date
            endDate = null
        } else {
            val first = minOf(startDate!!, date)
            val last = maxOf(startDate!!, date)
            startDate = first
            endDate = last
        }
    }

    // 상단 화살표도 스와이프와 같은 페이지 상태를 쓴다(animateScrollToPage).
    fun moveMonth(steps: Int) {
        // 연타할 때 애니메이션 중인 목표 페이지를 기준으로 세어 한 달씩 밀리지 않게 한다.
        val base = if (pagerState.isScrollInProgress) pagerState.targetPage else pagerState.currentPage
        val target = (base + steps).coerceIn(0, pageCount - 1)
        if (target != base) scope.launch { pagerState.animateScrollToPage(target) }
    }

    AlertDialog(
        shape = RoundedCornerShape(CARD_CORNER_DP.dp),
        onDismissRequest = onDismiss,
        title = {
            when (page) {
                "days" -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(36.dp).clip(CircleShape).clickable { moveMonth(-1) }, contentAlignment = Alignment.Center) {
                        LucideIcon("chevron-left", Modifier.size(22.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { page = "years"; selectedYears = setOf(visibleMonth.year) }) {
                            Text("${visibleMonth.year}년", color = Ink, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { page = "months"; selectedMonths = setOf(visibleMonth) }) {
                            Text("${visibleMonth.monthValue}월", color = Ink, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(Modifier.size(36.dp).clip(CircleShape).clickable { moveMonth(1) }, contentAlignment = Alignment.Center) {
                        LucideIcon("chevron-right", Modifier.size(22.dp))
                    }
                }
                "months" -> Text("${visibleMonth.year}년 월 선택", color = Ink)
                else -> Text("연도 선택", color = Ink)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (page) {
                    "days" -> {
                        val weekdays = listOf("일", "월", "화", "수", "목", "금", "토")
                        Row(Modifier.fillMaxWidth()) {
                            weekdays.forEach { day ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    Text(day, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        // 한 페이지가 한 달. 좌우로 넘기면 이전/다음 달이 따라온다.
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxWidth().height(CalendarCellHeight * CalendarGridWeeks),
                            pageSpacing = 16.dp
                        ) { pageIndex ->
                            CalendarMonthGrid(
                                month = CalendarPaging.monthOf(pageIndex, firstMonth),
                                startDate = startDate,
                                endDate = endDate,
                                photoDates = photoDates,
                                onSelectDate = { date -> chooseDate(date) }
                            )
                        }
                        // 선택한 날짜 범위만 표시한다(안내 문구는 두지 않는다).
                        if (startDate != null) {
                            Text(
                                if (endDate == null) "$startDate ~ $startDate" else "$startDate ~ $endDate",
                                color = Muted,
                                fontSize = 12.sp
                            )
                        }
                    }
                    "months" -> {
                        Text("월을 하나 또는 여러 개 선택할 수 있어요.", color = Muted, fontSize = 12.sp)
                        for (row in 0 until 4) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (column in 0 until 3) {
                                    val month = YearMonth.of(visibleMonth.year, row * 3 + column + 1)
                                    val checked = month in selectedMonths
                                    Box(Modifier.weight(1f).clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                                        .background(if (checked) Accent.copy(alpha = 0.16f) else CanvasColor)
                                        .clickable { selectedMonths = if (checked) selectedMonths - month else selectedMonths + month }
                                        .padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                                        Text("${month.monthValue}월", color = if (checked) Accent else Ink, fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Text("최근 10년 중 하나 또는 여러 해를 선택하세요.", color = Muted, fontSize = 12.sp)
                        val currentYear = LocalDate.now().year
                        for (row in 0 until 5) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (column in 0..1) {
                                    val year = currentYear - (row * 2 + column)
                                    val checked = year in selectedYears
                                    Box(Modifier.weight(1f).clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                                        .background(if (checked) Accent.copy(alpha = 0.16f) else CanvasColor)
                                        .clickable { selectedYears = if (checked) selectedYears - year else selectedYears + year }
                                        .padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                                        Text("${year}년", color = if (checked) Accent else Ink, fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (page) {
                    "days" -> {
                        val start = startDate
                        if (start != null) onApply(GalleryDateFilter(startDate = start, endDate = endDate))
                    }
                    "months" -> if (selectedMonths.isNotEmpty()) onApply(GalleryDateFilter(months = selectedMonths))
                    else -> if (selectedYears.isNotEmpty()) onApply(GalleryDateFilter(years = selectedYears))
                }
            }) { Text("조회") }
        },
        dismissButton = {
            TextButton(onClick = onClear) { Text("전체 보기") }
        }
    )
}

/** 달력 팝업의 한 달 페이지. 스와이프 중에는 옆 달 페이지가 함께 보인다. */
@Composable
private fun CalendarMonthGrid(
    month: YearMonth,
    startDate: LocalDate?,
    endDate: LocalDate?,
    photoDates: Set<LocalDate>,
    onSelectDate: (LocalDate) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        for (week in 0 until CalendarGridWeeks) {
            Row(Modifier.fillMaxWidth().height(CalendarCellHeight)) {
                for (column in 0..6) {
                    val day = CalendarPaging.dayAt(month, week, column)
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            val date = month.atDay(day)
                            CalendarDayCell(
                                day = day,
                                date = date,
                                startDate = startDate,
                                endDate = endDate,
                                hasPhotos = date in photoDates,
                                onClick = { onSelectDate(date) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 날짜 한 칸: 선택 원, 기간 연결 띠, 사진이 있는 날의 점. */
@Composable
private fun CalendarDayCell(
    day: Int,
    date: LocalDate,
    startDate: LocalDate?,
    endDate: LocalDate?,
    hasPhotos: Boolean,
    onClick: () -> Unit
) {
    val isStart = date == startDate
    val isEnd = date == endDate
    val selected = isStart || isEnd
    val hasDistinctRange = startDate != null && endDate != null && startDate != endDate
    val isMiddle = hasDistinctRange && date > startDate!! && date < endDate!!
    val isRangeEndpoint = hasDistinctRange && (isStart || isEnd)

    // Draw the pale range ribbon independently behind the endpoint circles.
    // Endpoint cells contribute only their inner half; middle cells fill edge-to-edge.
    Box(
        Modifier.fillMaxWidth().fillMaxHeight().clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isMiddle || isRangeEndpoint) {
            Canvas(Modifier.fillMaxSize()) {
                val ribbonHeight = 24.dp.toPx()
                val top = (size.height - ribbonHeight) / 2f
                val left = if (isStart) size.width / 2f else 0f
                val right = if (isEnd) size.width / 2f else size.width
                drawRect(
                    color = Accent.copy(alpha = 0.15f),
                    topLeft = androidx.compose.ui.geometry.Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(right - left, ribbonHeight)
                )
            }
        }
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(if (selected) Accent else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                day.toString(),
                color = if (selected) Color.White else if (isMiddle) Accent else Ink,
                fontSize = 13.sp,
                fontWeight = if (selected || isMiddle) FontWeight.Bold else FontWeight.Normal
            )
            if (hasPhotos) {
                // 사진이 있는 날 표시(작은 점). 선택된 날은 흰 점으로 원 위에 얹는다.
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                        .size(4.dp).clip(CircleShape)
                        .background(if (selected) Color.White else Accent)
                )
            }
        }
    }
}

@Composable
private fun EditorToolButton(icon: String, label: String, rotation: Float = 0f, flipProgress: Float = 0f, onClick: () -> Unit) {
    Column(Modifier.width(64.dp).fillMaxHeight().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        // 편집 도구 아이콘은 30dp, 선 굵기 2px로 통일한다.
        LucideIcon(icon, Modifier.size(30.dp).graphicsLayer { rotationZ = rotation }, strokeWidth = 2f, flipProgress = flipProgress)
        Spacer(Modifier.height(5.dp))
        Text(label, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun IconAction(name: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        LucideIcon(name, Modifier.size(24.dp), color = if (enabled) Ink else Muted.copy(alpha = 0.35f))
    }
}

// 아이콘 자체에 좌표 애니메이션이 있어 ImageVector 대신 Canvas로 그리는 이름들.
// crop은 두 모서리를 중앙으로 수축시키고, tilt는 가운데 수평선을 고정한 채 사각형만 기울인다.
// flip은 가운데 세로 점선(기준선)을 고정한 채 좌우 꺾쇠만 기준선 중심으로 수평 반전시킨다.
// rotate는 ImageVector(Lucide 원문)를 그대로 그리고 바깥 graphicsLayer로 회전시킨다.
private val CanvasAnimatedIcons = setOf("crop", "tilt", "flip")

@Composable
internal fun LucideIcon(name: String, modifier: Modifier = Modifier, color: Color = Ink, strokeWidth: Float = 2f, cropConverge: Float = 0f, tiltDelta: Float = 0f, flipProgress: Float = 0f) {
    // 공식 Lucide SVG 원문을 ImageVector로 옮긴 아이콘은 원본 형태 그대로 그린다.
    // color는 Icon의 tint로, strokeWidth는 (이름, 굵기) 조합별 ImageVector로 반영한다.
    // crop/tilt/flip은 도형 좌표가 움직이는 애니메이션(cropConverge·tiltDelta·flipProgress)이 필요해
    // 아래 Canvas 구현을 쓴다.
    val vector = remember(name, strokeWidth) {
        if (name in CanvasAnimatedIcons) null else LucideIcons.get(name, strokeWidth)
    }
    if (vector != null) {
        Icon(imageVector = vector, contentDescription = null, modifier = modifier, tint = color)
        return
    }
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        fun line(vararg xy: Float) {
            val path = Path().apply { moveTo(xy[0] * sx, xy[1] * sy); for (i in 2 until xy.size step 2) lineTo(xy[i] * sx, xy[i + 1] * sy) }
            drawPath(path, color, style = Stroke(width = strokeWidth * sx, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
        when (name) {
            "save-check" -> { line(12.5f,21f,5f,21f,3f,19f,3f,5f,5f,3f,15f,3f,20f,8f,20f,12f); line(7f,3f,7f,7f,8f,8f,15f,8f); line(7f,14f,7f,21f); line(16f,19f,18f,21f,22f,17f) }
            "skip" -> { line(6f,5f,12f,12f,6f,19f); line(13f,5f,19f,12f,13f,19f) }
            "crop" -> {
                // 두 ㄴ/ㄱ 크롭 모서리를 각각 중앙(12,12) 방향으로 수축시킨다.
                // 경로 좌표만 보간하므로 선 굵기는 유지되고, 복귀 시 원래 위치로 돌아온다.
                val cornerScale = 1f - 0.22f * cropConverge.coerceIn(0f, 1f)
                fun cx(x: Float) = (12f + (x - 12f) * cornerScale) * sx
                fun cy(y: Float) = (12f + (y - 12f) * cornerScale) * sy
                val a = Path().apply {
                    moveTo(cx(6f), cy(2f))
                    lineTo(cx(6f), cy(16f))
                    quadraticTo(cx(6f), cy(18f), cx(8f), cy(18f))
                    lineTo(cx(22f), cy(18f))
                }
                val b = Path().apply {
                    moveTo(cx(18f), cy(22f))
                    lineTo(cx(18f), cy(8f))
                    quadraticTo(cx(18f), cy(6f), cx(16f), cy(6f))
                    lineTo(cx(2f), cy(6f))
                }
                drawPath(a, color, style = Stroke(width = strokeWidth*sx, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawPath(b, color, style = Stroke(width = strokeWidth*sx, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            "tilt" -> {
                // 공식 Lucide square(x=3..21, y=3..21, rx=2)를 중심 (12,12) 기준 0.77배로 줄인 사각형.
                // 모서리 반경도 같은 비율(2 * 0.77)로 줄어 형태가 유지되고, 선 굵기는 다른 도구와 같이 2로 남긴다.
                // 가운데 수평선(M2 12h20)은 고정한 채 사각형만 -15도에서 좌우로 흔들린다.
                val half = 9f * 0.77f
                val radius = 2f * 0.77f
                val left = 12f - half
                val top = 12f - half
                val right = 12f + half
                val bottom = 12f + half
                fun px(v: Float) = v * sx
                fun py(v: Float) = v * sy
                // 모서리 호의 바운딩 박스(중심 반경 radius)
                fun arcRect(cxUnit: Float, cyUnit: Float) = Rect(
                    px(cxUnit - radius), py(cyUnit - radius),
                    px(cxUnit + radius), py(cyUnit + radius)
                )
                val square = Path().apply {
                    moveTo(px(left + radius), py(top))
                    lineTo(px(right - radius), py(top))
                    arcTo(arcRect(right - radius, top + radius), -90f, 90f, false)
                    lineTo(px(right), py(bottom - radius))
                    arcTo(arcRect(right - radius, bottom - radius), 0f, 90f, false)
                    lineTo(px(left + radius), py(bottom))
                    arcTo(arcRect(left + radius, bottom - radius), 90f, 90f, false)
                    lineTo(px(left), py(top + radius))
                    arcTo(arcRect(left + radius, top + radius), 180f, 90f, false)
                    close()
                }
                val stroke = Stroke(width = strokeWidth*sx, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
                // 사각형만 돌린다. 수평선(기준선)은 아이콘의 수평을 그대로 유지한다.
                withTransform({ rotate(-15f + tiltDelta, pivot = Offset(size.width / 2f, size.height / 2f)) }) {
                    drawPath(square, color, style = stroke)
                }
                line(2f,12f,22f,12f)
            }
            "flip" -> {
                // 공식 carets-to-axis-dashed-vertical. 가운데 세로 점선(기준선)은 고정하고,
                // 좌우 꺾쇠만 기준선(12,12) 중심으로 수평 반전시킨다.
                // progress 0 → 0.5 → 1 에서 scaleX = 1 → -1 → 1 이므로,
                // 두 꺾쇠가 서로 반대편으로 미끄러져 자리를 바꿨다가 제자리로 돌아온다.
                val paths = LUCIDE_SVG_PATHS.getValue("flip")
                val mirror = flipMirrorScale(flipProgress)
                val stroke = Stroke(width = strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
                fun pathOf(data: String): Path = PathParser().parsePathString(data).toPath()
                withTransform({ scale(sx, sy, pivot = Offset.Zero) }) {
                    // 기준선(세로 점선 4개)은 움직이지 않는다.
                    paths.filter { it.startsWith("M12 ") }.forEach { drawPath(pathOf(it), color, style = stroke) }
                    withTransform({ scale(mirror, 1f, pivot = Offset(12f, 12f)) }) {
                        paths.filterNot { it.startsWith("M12 ") }.forEach { drawPath(pathOf(it), color, style = stroke) }
                    }
                }
            }
        }
    }
}


/**
 * 화면(viewport) 안에 해당 비율(aspect = 너비/높이)로 들어가는 가운데 정렬 직사각형.
 * inset만큼 안쪽으로 넣어도 같은 비율을 유지한다.
 */
internal fun editRectFor(viewport: Size, aspect: Float, inset: Float = 0f): Rect {
    val safeAspect = if (aspect.isFinite() && aspect > 0f) aspect else 1f
    val availableW = (viewport.width - inset * 2f).coerceAtLeast(1f)
    val availableH = (viewport.height - inset * 2f).coerceAtLeast(1f)
    var width = availableW
    var height = availableW / safeAspect
    if (height > availableH) {
        height = availableH
        width = availableH * safeAspect
    }
    val left = (viewport.width - width) / 2f
    val top = (viewport.height - height) / 2f
    return Rect(left, top, left + width, top + height)
}

/**
 * 편집 영역과 같은 비율의 사진을 degrees만큼 돌렸을 때, 편집 영역을 빈틈없이 채우는 최소 확대 배율.
 * 회전한 사각형 안에 들어가는 가장 큰 중심 사각형의 비율이 1/이 배율이므로,
 * [applyTransforms]의 기울기 저장 크롭(이진 탐색으로 찾는 최대 중심 사각형)과 기하가 일치한다.
 */
internal fun tiltCoverScale(aspect: Float, degrees: Float): Float {
    if (kotlin.math.abs(degrees) < 0.01f) return 1f
    val safeAspect = if (aspect.isFinite() && aspect > 0f) aspect else 1f
    val radians = Math.toRadians(degrees.toDouble())
    val cos = kotlin.math.abs(kotlin.math.cos(radians))
    val sin = kotlin.math.abs(kotlin.math.sin(radians))
    return (cos + sin * maxOf(safeAspect, 1f / safeAspect)).toFloat().coerceAtLeast(1f)
}

/**
 * 기울기 도구 미리보기에서, 돌린 사진을 몇 배 확대해야 저장이 남기는 영역이 프레임을 꼭 채는지.
 *
 * 저장은 먼저 원본 비율(회전 반영)의 기울기 최대 내접 사각형(기준 사진)을 남기고, 자르기 비율을 골랐으면
 * 그 기준 사진 위에서 프레임만큼 한 번 더 자른다. 미리보기는 아직 기울기를 굽지 않은 비율 크롭 사진을
 * 돌려서 보여주므로, 두 단계 크롭이 남기는 높이와 비율 크롭 높이의 비로 배율을 낸다.
 * 사진 비율([sourceAspect])이 프레임 비율([frameAspect])과 같으면 [tiltCoverScale]과 같은 값이다.
 */
internal fun tiltPreviewCoverScale(sourceAspect: Float, frameAspect: Float, degrees: Float): Float {
    if (kotlin.math.abs(degrees) < 0.01f) return 1f
    val safeSource = if (sourceAspect.isFinite() && sourceAspect > 0f) sourceAspect else 1f
    val safeFrame = if (frameAspect.isFinite() && frameAspect > 0f) frameAspect else 1f
    if (kotlin.math.abs(safeSource - safeFrame) < 0.0005f) return tiltCoverScale(safeFrame, degrees)
    // 사진 높이를 1로 둔 정규화 좌표.
    // 저장이 먼저 남기는 기준 사진(원본 비율의 기울기 내접 사각형)의 높이.
    val baseHeight = tiltBaseHeightNormalized(safeSource, degrees)
    // 그 기준 사진 위에서 자르기 프레임(비율 frameAspect)이 차지하는 높이.
    val croppedHeight = minOf(baseHeight, baseHeight * safeSource.toDouble() / safeFrame.toDouble())
    // 미리보기 사진 안에 들어 있는 비율 크롭의 높이.
    val ratioCropHeight = minOf(1.0, safeSource.toDouble() / safeFrame.toDouble())
    if (croppedHeight <= 0.0) return 1f
    return (ratioCropHeight / croppedHeight).toFloat().coerceAtLeast(1f)
}

private fun decodeBitmap(context: android.content.Context, uri: Uri, maxDimension: Int): Bitmap? {
    return runCatching {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            if (maxDimension > 0) {
                val width = info.size.width
                val height = info.size.height
                val scale = minOf(1f, maxDimension.toFloat() / maxOf(width, height).toFloat())
                decoder.setTargetSize((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
            }
        }
    }.getOrNull()
}

/**
 * ImageDecoder가 열지 못하는 포맷을 위한 샘플링 디코딩 보조 함수.
 * 부분 샘플링으로 화면 크기에 맞는 비트맵만 만든다.
 */
private fun decodeSampledBitmap(context: android.content.Context, uri: Uri, maxDimension: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    }
    var sampleSize = 1
    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > maxDimension) sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    }
}.getOrNull()

internal fun cropRatioValue(value: String?): Float = value?.split(":")?.let { parts ->
    if (parts.size == 2) (parts[0].toFloatOrNull() ?: 1f) / (parts[1].toFloatOrNull() ?: 1f) else 1f
} ?: 1f

/**
 * 사진(imageWidth×imageHeight, 픽셀) 위에 놓이는 자르기 프레임의 크기.
 * 화면(CropEditor·clampCropPan)과 저장(applyTransforms -> cropWindowInPixels)이 같은 식을 쓰도록
 * 한 곳에서만 계산해, 프레임이 곧 저장될 영역이 되게 한다.
 */
internal fun cropFrameSize(imageWidth: Float, imageHeight: Float, ratio: Float, cropScale: Float): Pair<Float, Float> {
    val safeRatio = if (ratio.isFinite() && ratio > 0f) ratio else 1f
    val scale = cropScale.coerceIn(0.15f, 1f)
    val width = minOf(imageWidth, imageHeight * safeRatio) * scale
    val height = minOf(imageHeight, imageWidth / safeRatio) * scale
    return width to height
}

/** 프레임이 사진 안에서 움직일 수 있는 정규화 범위(사진 크기 대비). 이 밖으로 나가면 여백이 보인다. */
internal fun cropPanBounds(imageWidth: Float, imageHeight: Float, ratio: Float, cropScale: Float): Pair<Float, Float> {
    if (imageWidth <= 0f || imageHeight <= 0f) return 0f to 0f
    val (frameWidth, frameHeight) = cropFrameSize(imageWidth, imageHeight, ratio, cropScale)
    return ((imageWidth - frameWidth) / (2f * imageWidth)).coerceAtLeast(0f) to
            ((imageHeight - frameHeight) / (2f * imageHeight)).coerceAtLeast(0f)
}

/** 자르기 결과로 저장될 픽셀 창. android.graphics 없이 계산해 단위 테스트에서 검증한다. */
internal data class CropPixelWindow(val left: Int, val top: Int, val width: Int, val height: Int)

/** 저장 결과의 자르기 창. CropEditor의 프레임과 같은 식(cropFrameSize)을 쓴다. */
internal fun cropWindowInPixels(imageWidth: Int, imageHeight: Int, ratio: Float, state: EditState): CropPixelWindow {
    val w = imageWidth.coerceAtLeast(1)
    val h = imageHeight.coerceAtLeast(1)
    val (frameWidth, frameHeight) = cropFrameSize(w.toFloat(), h.toFloat(), ratio, state.cropScale)
    val cw = frameWidth.toInt().coerceIn(1, w)
    val ch = frameHeight.toInt().coerceIn(1, h)
    val x = ((w - cw) / 2f + state.cropX * w).toInt().coerceIn(0, w - cw)
    val y = ((h - ch) / 2f + state.cropY * h).toInt().coerceIn(0, h - ch)
    return CropPixelWindow(x, y, cw, ch)
}

/**
 * 기울기 [degrees]만큼 돌린 사진(contentWidth×contentHeight) 안에 투명 모서리 없이 들어가는,
 * 비율 [aspect]인 최대 중심 사각형의 높이(픽셀).
 *
 * 저장(applyTransforms)과 미리보기가 같은 기하를 쓰도록 이진 탐색은 여기 한 곳에만 둔다.
 * 사각형의 모서리를 사진 좌표계로 되돌렸을 때 사진 사각형 안이면 들어간다고 본다.
 */
internal fun inscribedTiltCropHeight(
    aspect: Float,
    degrees: Float,
    contentWidth: Double,
    contentHeight: Double,
    maxHeight: Double
): Double {
    val safeAspect = if (aspect.isFinite() && aspect > 0f) aspect.toDouble() else 1.0
    if (contentWidth <= 0.0 || contentHeight <= 0.0) return 1.0
    val radians = Math.toRadians(degrees.toDouble())
    val cosA = kotlin.math.cos(radians)
    val sinA = kotlin.math.sin(radians)
    var low = 0.0
    var high = maxHeight.coerceAtLeast(0.0)
    repeat(36) {
        val candidateH = (low + high) / 2.0
        val candidateW = candidateH * safeAspect
        val corners = listOf(
            -candidateW / 2 to -candidateH / 2,
            candidateW / 2 to -candidateH / 2,
            -candidateW / 2 to candidateH / 2,
            candidateW / 2 to candidateH / 2
        )
        val fits = corners.all { (x, y) ->
            val originalX = cosA * x + sinA * y
            val originalY = -sinA * x + cosA * y
            kotlin.math.abs(originalX) <= contentWidth / 2.0 && kotlin.math.abs(originalY) <= contentHeight / 2.0
        }
        if (fits) low = candidateH else high = candidateH
    }
    return low
}

/** 원본 사진의 비율(90° 회전 반영). 자르기 기준 사진과 기울기 내접 사각형의 비율이다. */
internal fun baseAspectOf(width: Int, height: Int, rotation: Int): Float {
    if (width <= 0 || height <= 0) return 1f
    val aspect = width.toFloat() / height.toFloat()
    return if (rotation % 180 == 0) aspect else 1f / aspect
}

/**
 * 자르기 비율 문자열("4:3")을 너비/높이 배율로. 알 수 없는 값이면 null.
 * "자유"(예전 화면의 "자유형")는 비율 고정 없이 박스 모양을 그대로 쓰므로 null이다.
 */
internal fun cropRatioOrNull(value: String?): Float? = when (value) {
    null, "자유", "자유형" -> null
    "1:1" -> 1f; "3:4" -> 3f / 4f; "4:3" -> 4f / 3f
    "4:5" -> 4f / 5f; "5:4" -> 5f / 4f; "2:3" -> 2f / 3f
    "3:2" -> 3f / 2f; "3:5" -> 3f / 5f; "5:3" -> 5f / 3f
    "9:16" -> 9f / 16f; "16:9" -> 16f / 9f
    else -> null
}

/**
 * 기울기를 구운 사진(transformed) 위에서 자르기 기준 사진으로 남길 창.
 *
 * 원본 비율(90° 회전 반영)의 최대 내접 직사각형을 가운데에서 잡는다. 자르기 비율을 받지 않으므로
 * 화면에서 비율을 바꿔도 기준 사진의 크기·가로세로가 변하지 않는다. 기울기가 없으면 사진 전체다.
 */
internal fun tiltedBaseWindow(
    transformedWidth: Int,
    transformedHeight: Int,
    sourceWidth: Int,
    sourceHeight: Int,
    rotation: Int,
    degrees: Float,
    contentScale: Float = 1f
): CropPixelWindow {
    val w = transformedWidth.coerceAtLeast(1)
    val h = transformedHeight.coerceAtLeast(1)
    if (kotlin.math.abs(degrees) < 0.01f) return CropPixelWindow(0, 0, w, h)
    val baseAspect = baseAspectOf(sourceWidth, sourceHeight, rotation)
    // 자르기 확대(cropContentScale)는 매트릭스로 사진에 먼저 적용되므로 탐색도 확대된 사진
    // 크기로 해야 한다. 그래야 화면(확대된 기준 사진)에서 고른 프레임과 저장 영역의 배율이 같다.
    val zoom = if (contentScale > 1.0001f) contentScale else 1f
    val contentWidth = if (rotation % 180 == 0) sourceWidth.toFloat() else sourceHeight.toFloat()
    val contentHeight = if (rotation % 180 == 0) sourceHeight.toFloat() else sourceWidth.toFloat()
    val inscribedHeight = inscribedTiltCropHeight(
        aspect = baseAspect,
        degrees = degrees,
        contentWidth = contentWidth * zoom.toDouble(),
        contentHeight = contentHeight * zoom.toDouble(),
        maxHeight = minOf(h.toDouble(), w.toDouble() / baseAspect.toDouble())
    )
    val baseHeight = inscribedHeight.toInt().coerceIn(1, h)
    val baseWidth = (baseHeight * baseAspect).toInt().coerceIn(1, w)
    return CropPixelWindow((w - baseWidth) / 2, (h - baseHeight) / 2, baseWidth, baseHeight)
}

/**
 * 사진 높이를 1로 둔 정규화 좌표에서, 기울기 [degrees]만큼 돌린 사진 안에 들어가는
 * 원본 비율([sourceAspect]) 최대 내접 사각형의 높이. 자르기 기준 사진의 높이이기도 하다.
 */
internal fun tiltBaseHeightNormalized(sourceAspect: Float, degrees: Float): Double {
    val safeSource = if (sourceAspect.isFinite() && sourceAspect > 0f) sourceAspect else 1f
    if (kotlin.math.abs(degrees) < 0.01f) return 1.0
    return inscribedTiltCropHeight(safeSource, degrees, safeSource.toDouble(), 1.0, 1.0)
}

/** 미리보기용으로 긴 변을 maxSide 이하로 줄인다. 이미 작으면 원본을 그대로 돌려준다. */
private fun downscaleForPreview(bitmap: Bitmap, maxSide: Int = 1600): Bitmap {
    val longest = maxOf(bitmap.width, bitmap.height)
    if (longest <= maxSide) return bitmap
    val scale = maxSide.toFloat() / longest
    return Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * scale).toInt().coerceAtLeast(1),
        (bitmap.height * scale).toInt().coerceAtLeast(1),
        true
    )
}

@Composable
private fun TiltRuler(
    value: Float,
    onGestureStart: () -> Unit,
    onValueChange: (Float) -> Unit,
    onGestureEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestValue by rememberUpdatedState(value)
    val startGesture by rememberUpdatedState(onGestureStart)
    val changeValue by rememberUpdatedState(onValueChange)
    val endGesture by rememberUpdatedState(onGestureEnd)
    val density = LocalDensity.current
    val pixelsPerDegree = with(density) { 12.dp.toPx() }

    Canvas(
        modifier.fillMaxWidth().height(48.dp)
            .pointerInput(pixelsPerDegree) {
                detectDragGestures(
                    onDragStart = { startGesture() },
                    onDragEnd = { endGesture() },
                    onDragCancel = { endGesture() }
                ) { change, dragAmount ->
                    change.consume()
                    // Dragging the ruler moves the tick marks beneath a fixed center pointer.
                    changeValue((latestValue - dragAmount.x / pixelsPerDegree).coerceIn(-45f, 45f))
                }
            }
            .pointerInput(pixelsPerDegree) {
                detectTapGestures { position ->
                    startGesture()
                    // Select the tick touched by the user, then place it beneath the fixed pointer.
                    changeValue((latestValue + (position.x - size.width / 2f) / pixelsPerDegree).coerceIn(-45f, 45f))
                    endGesture()
                }
            }
    ) {
        val center = size.width / 2f
        val step = pixelsPerDegree / 10f
        val visibleDegrees = size.width / pixelsPerDegree / 2f
        val firstTick = kotlin.math.floor((value - visibleDegrees) * 10f).toInt() - 1
        val lastTick = kotlin.math.ceil((value + visibleDegrees) * 10f).toInt() + 1

        // Tick positions are offset by the current angle; the center indicator never moves.
        for (tickIndex in firstTick..lastTick) {
            val tickDegrees = tickIndex / 10f
            if (tickDegrees !in -45f..45f) continue
            val x = center + (tickDegrees - value) * pixelsPerDegree
            if (x !in 0f..size.width) continue
            val major = tickIndex % 10 == 0
            val half = tickIndex % 5 == 0
            val tickHeight = when {
                major -> 19.dp.toPx()
                half -> 12.dp.toPx()
                else -> 6.dp.toPx()
            }
            // Center every tick vertically: different lengths grow equally upward and downward.
            val tickCenterY = size.height / 2f
            drawLine(
                color = Ink.copy(alpha = if (major) 0.72f else 0.34f),
                start = Offset(x, tickCenterY - tickHeight / 2f),
                end = Offset(x, tickCenterY + tickHeight / 2f),
                strokeWidth = if (major) 1.5.dp.toPx() else 1.dp.toPx()
            )
        }

        // Fixed center pointer: it indicates the currently selected angle.
        drawLine(Accent, Offset(center, 0f), Offset(center, size.height), 2.dp.toPx())
        drawCircle(Accent, 3.dp.toPx(), Offset(center, 3.dp.toPx()))
    }
}

/**
 * Keeps the crop frame fully covered by the source image.
 * cropX/cropY are normalized image translations; their allowed range is
 * calculated from the actual crop-frame size so no empty/out-of-source area
 * can appear inside the crop frame.
 */
internal fun clampCropPan(
    imageWidthPx: Int,
    imageHeightPx: Int,
    viewportWidth: Int,
    viewportHeight: Int,
    ratio: Float,
    cropScale: Float,
    contentScale: Float,
    proposedX: Float,
    proposedY: Float
): Pair<Float, Float> {
    val fit = minOf(
        viewportWidth.toFloat() / imageWidthPx.coerceAtLeast(1),
        viewportHeight.toFloat() / imageHeightPx.coerceAtLeast(1)
    )
    val displayedWidth = imageWidthPx * fit * contentScale
    val displayedHeight = imageHeightPx * fit * contentScale
    val (maxOffsetX, maxOffsetY) = cropPanBounds(displayedWidth, displayedHeight, ratio, cropScale)
    return proposedX.coerceIn(-maxOffsetX, maxOffsetX) to
            proposedY.coerceIn(-maxOffsetY, maxOffsetY)
}


/** 네 모서리의 흰 L자 핸들과 네 변 중앙의 막대 핸들. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCropHandles(
    frame: Rect,
    thickness: Float,
    arm: Float
) {
    val color = Color.White
    val cap = androidx.compose.ui.graphics.StrokeCap.Round
    fun line(start: Offset, end: Offset) = drawLine(color, start, end, thickness, cap = cap)
    val armX = minOf(arm, frame.width / 2f)
    val armY = minOf(arm, frame.height / 2f)
    line(Offset(frame.left, frame.top + armY), Offset(frame.left, frame.top))
    line(Offset(frame.left, frame.top), Offset(frame.left + armX, frame.top))
    line(Offset(frame.right - armX, frame.top), Offset(frame.right, frame.top))
    line(Offset(frame.right, frame.top), Offset(frame.right, frame.top + armY))
    line(Offset(frame.left, frame.bottom - armY), Offset(frame.left, frame.bottom))
    line(Offset(frame.left, frame.bottom), Offset(frame.left + armX, frame.bottom))
    line(Offset(frame.right - armX, frame.bottom), Offset(frame.right, frame.bottom))
    line(Offset(frame.right, frame.bottom), Offset(frame.right, frame.bottom - armY))
    val barX = minOf(armX * 0.9f, frame.width * 0.2f)
    val barY = minOf(armY * 0.9f, frame.height * 0.2f)
    line(Offset(frame.center.x - barX, frame.top), Offset(frame.center.x + barX, frame.top))
    line(Offset(frame.center.x - barX, frame.bottom), Offset(frame.center.x + barX, frame.bottom))
    line(Offset(frame.left, frame.center.y - barY), Offset(frame.left, frame.center.y + barY))
    line(Offset(frame.right, frame.center.y - barY), Offset(frame.right, frame.center.y + barY))
}

private fun applyTransforms(source: Bitmap, state: EditState): Bitmap {
    if (!state.changed) return source
    val matrix = Matrix().apply {
        postScale(if (state.flipX) -1f else 1f, if (state.flipY) -1f else 1f)
        postRotate(state.rotation.toFloat() + state.tiltDegrees)
    }
    if (state.cropContentScale > 1.0001f) {
        matrix.postScale(state.cropContentScale, state.cropContentScale)
    }
    val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    // 1) 기울기 보정: 자르기 화면(CropEditor)이 기준 사진으로 쓰는 것과 같은 영역을 남긴다.
    //    원본 비율(90° 회전 반영)의 최대 내접 직사각형이라 자르기 비율과 무관하게 고정된다.
    //    비율을 기준 사진에 미리 구우면 비율을 고를 때마다 사진이 그 비율로 다시 잘려
    //    크기와 가로세로가 함께 변한다(화면에서 비율을 바꿀 때 사진이 늘었다 줄었다 하던 버그).
    val baseWindow = tiltedBaseWindow(
        transformedWidth = transformed.width,
        transformedHeight = transformed.height,
        sourceWidth = source.width,
        sourceHeight = source.height,
        rotation = state.rotation,
        degrees = state.tiltDegrees,
        contentScale = state.cropContentScale
    )
    val base = if (
        baseWindow.left == 0 && baseWindow.top == 0 &&
        baseWindow.width == transformed.width && baseWindow.height == transformed.height
    ) transformed else Bitmap.createBitmap(
        transformed, baseWindow.left, baseWindow.top, baseWindow.width, baseWindow.height
    )
    // 2) 자르기: 통합 편집 화면의 박스(CropEditor)와 같은 정규화 좌표에서 픽셀 창을 낸다.
    //    비율이 고정되어 있어도 박스가 최종 모양이므로 비율을 다시 계산하지 않는다(자유 비율 포함).
    //    사진 확대(핀치 줌)·이동도 같은 정규화 값(cropWindowForPhotoRect)으로 함께 녹여,
    //    화면에 밝게 보이는 박스 안쪽이 그대로 저장된다.
    //    예전 기록처럼 박스가 없는 상태만 기존 중앙 프레임 식(cropWindowInPixels)으로 계산한다.
    val cropRect = state.cropRect
    val ratio = state.cropRatio?.let { cropRatioOrNull(it) }
    val photoView = PhotoView(state.photoScale, state.photoX, state.photoY)
    val viewMoved = state.photoScale > 1.0001f ||
        kotlin.math.abs(state.photoX) > 0.0001f || kotlin.math.abs(state.photoY) > 0.0001f
    val window = when {
        cropRect != null -> cropWindowForPhotoRect(cropRect, base.width, base.height, photoView)
        ratio != null -> cropWindowInPixels(base.width, base.height, ratio, state)
        viewMoved -> cropWindowForPhotoRect(CropRect.FULL, base.width, base.height, photoView)
        else -> return base
    }
    // Final export guard: every edge is clamped to the actual bitmap bounds.
    val safeLeft = window.left.coerceIn(0, base.width - 1)
    val safeTop = window.top.coerceIn(0, base.height - 1)
    val safeWidth = window.width.coerceIn(1, base.width - safeLeft)
    val safeHeight = window.height.coerceIn(1, base.height - safeTop)
    val cropped = Bitmap.createBitmap(base, safeLeft, safeTop, safeWidth, safeHeight)
    // Bitmap.createBitmap() may return the original object when the matrix is identity.
    // Never recycle the editor's source bitmap: Compose may need it again on the next
    // recomposition (for example, when the user selects another crop ratio).
    // Bitmap lifetime is managed by the runtime; preview may still reference it.
    if (!state.cropCircle) return cropped
    val diameter = minOf(cropped.width, cropped.height)
    val square = Bitmap.createBitmap(diameter, diameter, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(square)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    val path = android.graphics.Path().apply { addCircle(diameter / 2f, diameter / 2f, diameter / 2f, android.graphics.Path.Direction.CW) }
    canvas.save()
    canvas.clipPath(path)
    val offsetX = (cropped.width - diameter) / 2
    val offsetY = (cropped.height - diameter) / 2
    canvas.drawBitmap(cropped, android.graphics.Rect(offsetX, offsetY, offsetX + diameter, offsetY + diameter), android.graphics.Rect(0, 0, diameter, diameter), paint)
    canvas.restore()
    // The crop result can itself be the source bitmap when no pixel crop was needed.
    if (cropped !== source && !cropped.isRecycled) cropped.recycle()
    return square
}

private data class SavedEdit(
    val uri: Uri,
    val relativePath: String,
    val displayName: String = "",
    val sizeBytes: Long = 0L,
    val dateTaken: Long = 0L
)

private fun createNextEditAlbumPath(context: android.content.Context): String {
    val dateName = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(Date())
    val base = "${Environment.DIRECTORY_PICTURES}/PhotoEditor/"
    val existingPaths = mutableSetOf<String>()
    context.contentResolver.query(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        arrayOf(MediaStore.Images.Media.RELATIVE_PATH),
        null, null, null
    )?.use { cursor ->
        val pathIndex = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
        if (pathIndex >= 0) {
            while (cursor.moveToNext()) {
                if (!cursor.isNull(pathIndex)) existingPaths.add(cursor.getString(pathIndex).orEmpty())
            }
        }
    }
    var suffix = 0
    while (true) {
        val albumName = if (suffix == 0) dateName else "$dateName ($suffix)"
        val candidate = "$base$albumName/"
        if (candidate !in existingPaths) return candidate
        suffix++
    }
}

/**
 * 재편집할 편집본을 어떻게 열지 정한다(DB 이력 조회 + 원본 존재 확인, IO).
 *
 * 규칙은 [planReeditLoad]에 있고, 여기서는 "지금 이 기기에서" 원본이 열리는지만 확인해 넘긴다.
 */
private suspend fun loadReeditPlan(context: android.content.Context, editedUri: Uri): ReeditLoadPlan {
    val entity = EditHistoryStore.findEditedPhoto(context, editedUri.toString())
    val originalUri = entity?.originalUri
    val originalExists = !originalUri.isNullOrBlank() && mediaUriExists(context, originalUri)
    return planReeditLoad(
        editedUri = editedUri.toString(),
        recipeJson = entity?.editRecipeJson,
        originalUri = originalUri,
        originalExists = originalExists
    )
}

/**
 * 이 URI가 지금 기기에서 실제로 열리는지 확인한다(재편집에서 '원본이 남아 있는지').
 * 파일 URI와 MediaStore content URI 둘 다 본다.
 */
private fun mediaUriExists(context: android.content.Context, uriText: String): Boolean {
    if (uriText.isBlank()) return false
    val uri = runCatching { Uri.parse(uriText) }.getOrNull() ?: return false
    if (uri.scheme == "file") {
        return uri.path?.let { path -> java.io.File(path).exists() } == true
    }
    return runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)
}

/**
 * 재편집 [저장]: **기존 편집본 하나만** 같은 앨범·같은 파일명으로 교체한다.
 *
 * - 기준 이미지([source])는 원본이 남아 있으면 원본, 없으면 편집본 자신이다([ReeditLoadPlan]).
 * - 새 그림을 같은 앨범에 임시 이름의 새 파일로 먼저 완성하고, 성공한 뒤에만 기존 편집본을 지운다.
 *   (기존 파일을 열어 덮어쓰면 인코딩이 중간에 실패했을 때 멀쩡한 편집본이 깨진다.)
 * - 마지막에 새 파일 이름을 기존 편집본 이름으로 되돌려, 앨범 안 순서·이름이 그대로 보이게 한다.
 * - ThumbnailLoader 캐시를 두 URI 모두 비워, 목록 썸네일이 예전 그림으로 남지 않게 한다.
 *
 * 파일이 옮겨졌는지(이름 되돌리기 실패 등)는 돌려주는 URI로 알 수 있고,
 * DB 이력 행을 새 파일로 옮기는 것은 부르는 쪽 책임이다.
 */
private suspend fun saveReeditedCopy(
    context: android.content.Context,
    photo: PhotoEntry,
    source: Bitmap,
    state: EditState,
    plan: ReeditLoadPlan
): Result<SavedEdit> = runCatching {
    val resolver = context.contentResolver
    val targetUri = Uri.parse(plan.editedUri)
    require(targetUri.scheme == "content") { "편집본 위치를 확인할 수 없습니다." }

    val existingMime = runCatching { resolver.getType(targetUri) }.getOrNull()
    val outputMime = reeditOutputMime(existingMime, state.cropCircle)
    val format = when (outputMime) {
        "image/png" -> Bitmap.CompressFormat.PNG
        "image/webp" -> Bitmap.CompressFormat.WEBP
        else -> Bitmap.CompressFormat.JPEG
    }
    val extension = editFileExtension(outputMime)
    val albumPath = photo.relativePath.ifBlank { "${Environment.DIRECTORY_PICTURES}/PhotoEditor/" }
    val oldName = photo.name.ifBlank { queryPhotoMetadata(context, targetUri).first }
    val tempName = "${oldName.substringBeforeLast('.', oldName)}_reedit.$extension"

    // 1) 같은 앨범에 새 파일을 임시 이름으로 만들고 끝까지 쓴다.
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, tempName)
        put(MediaStore.Images.Media.MIME_TYPE, outputMime)
        put(MediaStore.Images.Media.RELATIVE_PATH, albumPath)
        val taken = if (photo.dateTaken > 0L) photo.dateTaken else photo.date
        if (taken > 0L) put(MediaStore.Images.Media.DATE_TAKEN, taken)
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val output = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("편집본을 저장할 위치를 만들지 못했습니다.")
    try {
        resolver.openOutputStream(output)?.use { stream ->
            val edited = applyTransforms(source, state)
            if (!edited.compress(format, 95, stream)) error("이미지 인코딩에 실패했습니다.")
            if (edited !== source && !edited.isRecycled) edited.recycle()
        } ?: error("편집본 파일을 열지 못했습니다.")
        // 촬영일시·기기·GPS 등 메타데이터는 기존 편집본에 복사돼 있으므로 그 파일에서 옮긴다.
        // (방향·해상도 태그는 제외된다 — 픽셀은 이미 최종 방향이다.)
        copyExifMetadata(resolver, targetUri, output)
        resolver.update(
            output,
            ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
            null,
            null
        )
    } catch (e: Exception) {
        resolver.delete(output, null, null)
        throw e
    }

    // 2) 새 파일이 완성된 뒤에만 기존 편집본을 지운다. 지우지 못하면 새 파일도 지워 원래 상태로 돌린다.
    val deleted = runCatching { resolver.delete(targetUri, null, null) }.getOrDefault(0)
    if (deleted <= 0) {
        resolver.delete(output, null, null)
        error("기존 편집본을 교체하지 못했습니다.")
    }

    // 3) 임시 이름을 기존 편집본 이름으로 되돌려, 앨범 안 이름과 순서가 그대로 보이게 한다.
    if (tempName != oldName) {
        runCatching {
            resolver.update(
                output,
                ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, oldName) },
                null,
                null
            )
        }
    }

    // 4) 목록 썸네일 캐시를 비운다(같은 URI의 내용이 바뀌었을 수 있다).
    ThumbnailLoader.invalidate(targetUri)
    ThumbnailLoader.invalidate(output)

    val (storedName, storedDate) = queryPhotoMetadata(context, output)
    SavedEdit(
        uri = output,
        relativePath = albumPath,
        displayName = storedName,
        sizeBytes = queryPhotoSizeBytes(context, output),
        dateTaken = storedDate
    )
}

/**
 * 재편집 [새 앨범] 저장: 새 앨범 폴더([destinationPath])에 새 편집본을 만들고
 * 이전 편집본은 지우지 않고 그대로 둔다.
 *
 * 같은 앨범에 임시 이름으로 썼다가 지우고 이름을 되돌리는 [saveReeditedCopy]와 달리,
 * 새 앨범 폴더는 비어 있으므로 기존 편집본과 같은 이름으로 바로 저장한다.
 * 기준 이미지·인코딩·EXIF 복사는 [saveReeditedCopy]와 같은 규칙을 쓴다.
 */
private suspend fun saveReeditedCopyToNewAlbum(
    context: android.content.Context,
    photo: PhotoEntry,
    source: Bitmap,
    state: EditState,
    plan: ReeditLoadPlan,
    destinationPath: String
): Result<SavedEdit> = runCatching {
    val resolver = context.contentResolver
    val sourceEditedUri = Uri.parse(plan.editedUri)
    require(sourceEditedUri.scheme == "content") { "편집본 위치를 확인할 수 없습니다." }

    val existingMime = runCatching { resolver.getType(sourceEditedUri) }.getOrNull()
    val outputMime = reeditOutputMime(existingMime, state.cropCircle)
    val format = when (outputMime) {
        "image/png" -> Bitmap.CompressFormat.PNG
        "image/webp" -> Bitmap.CompressFormat.WEBP
        else -> Bitmap.CompressFormat.JPEG
    }
    val extension = editFileExtension(outputMime)
    val albumPath = if (destinationPath.endsWith("/")) destinationPath else "$destinationPath/"
    val oldName = photo.name.ifBlank { queryPhotoMetadata(context, sourceEditedUri).first }
    val outputName = "${oldName.substringBeforeLast('.', oldName)}.$extension"

    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, outputName)
        put(MediaStore.Images.Media.MIME_TYPE, outputMime)
        put(MediaStore.Images.Media.RELATIVE_PATH, albumPath)
        val taken = if (photo.dateTaken > 0L) photo.dateTaken else photo.date
        if (taken > 0L) put(MediaStore.Images.Media.DATE_TAKEN, taken)
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val output = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("편집본을 저장할 위치를 만들지 못했습니다.")
    try {
        resolver.openOutputStream(output)?.use { stream ->
            val edited = applyTransforms(source, state)
            if (!edited.compress(format, 95, stream)) error("이미지 인코딩에 실패했습니다.")
            if (edited !== source && !edited.isRecycled) edited.recycle()
        } ?: error("편집본 파일을 열지 못했습니다.")
        // 촬영일시·기기·GPS 등 메타데이터는 기존 편집본에 복사되어 있으므로 그 파일에서 옮긴다.
        copyExifMetadata(resolver, sourceEditedUri, output)
        resolver.update(
            output,
            ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
            null,
            null
        )
    } catch (e: Exception) {
        resolver.delete(output, null, null)
        throw e
    }
    val (storedName, storedDate) = queryPhotoMetadata(context, output)
    SavedEdit(
        uri = output,
        relativePath = albumPath,
        displayName = storedName,
        sizeBytes = queryPhotoSizeBytes(context, output),
        dateTaken = storedDate
    )
}

/**
 * 재편집 [새 앨범] 저장 뒤 Room DB 이력에 새 편집본 행을 더한다.
 * 기존 편집본의 이력 행(원본 연결·원본 정보)을 그대로 복사해 새 URI·새 경로·새 레시피로 남긴다.
 * 이력이 없으면(원본이 삭제된 재편집 등) 지금 정보로 새 행을 만든다.
 */
private suspend fun recordReeditedCopyAsNew(
    context: android.content.Context,
    plan: ReeditLoadPlan,
    photo: PhotoEntry,
    saved: SavedEdit,
    state: EditState
) {
    runCatching {
        val now = System.currentTimeMillis()
        val sourceRow = EditHistoryStore.findEditedPhoto(context, plan.editedUri)
        val entity = if (sourceRow != null) {
            sourceRow.copy(
                id = 0L,
                editedUri = saved.uri.toString(),
                editedRelativePath = saved.relativePath,
                editedDisplayName = saved.displayName,
                editRecipeJson = EditRecipeJson.encode(state),
                status = PhotoStatus.ACTIVE,
                createdAt = now,
                updatedAt = now
            )
        } else {
            EditedPhotoEntity(
                originalUri = plan.sourceUri,
                originalRelativePath = photo.relativePath,
                originalDisplayName = photo.name,
                originalDateTaken = if (photo.dateTaken > 0L) photo.dateTaken else photo.date,
                originalSizeBytes = queryPhotoSizeBytes(context, Uri.parse(plan.sourceUri)),
                editedUri = saved.uri.toString(),
                editedRelativePath = saved.relativePath,
                editedDisplayName = saved.displayName,
                editRecipeJson = EditRecipeJson.encode(state),
                status = PhotoStatus.ACTIVE,
                createdAt = now,
                updatedAt = now
            )
        }
        EditHistoryStore.recordEditedPhoto(context, entity)
    }.onFailure { android.util.Log.w("PhotoEditorDb", "재편집 새 앨범 이력 기록을 건너뜁니다(저장은 완료).", it) }
}

private suspend fun saveEditedCopy(
    context: android.content.Context,
    photo: PhotoEntry,
    original: Bitmap,
    state: EditState,
    batchAlbumPath: String?
): Result<SavedEdit> = runCatching {
    val resolver = context.contentResolver
    // A batch gets its album only when its first edited photo is actually saved.
    val destinationPath = batchAlbumPath ?: createNextEditAlbumPath(context)
    val sourceMime = resolver.getType(photo.uri) ?: "image/jpeg"
    val outputMime = if (!state.changed) sourceMime else if (state.cropCircle) "image/png" else when (sourceMime) {
        "image/png" -> "image/png"
        "image/webp" -> "image/webp"
        else -> "image/jpeg"
    }
    val extension = when (outputMime) { "image/png" -> "png"; "image/webp" -> "webp"; "image/heic" -> "heic"; "image/heif" -> "heif"; else -> "jpg" }
    val baseName = photo.name.substringBeforeLast('.', photo.name)
    var editNumber = 1
    var outputName: String
    do {
        outputName = "${baseName}_edit${editNumber.toString().padStart(2, '0')}.$extension"
        editNumber++
    } while (mediaNameExists(context, outputName) && editNumber < 1000)
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, outputName)
        put(MediaStore.Images.Media.MIME_TYPE, outputMime)
        put(MediaStore.Images.Media.RELATIVE_PATH, destinationPath)
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val output = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("저장 위치를 만들지 못했습니다.")
    try {
        resolver.openOutputStream(output)?.use { stream ->
            if (!state.changed) {
                resolver.openInputStream(photo.uri)?.use { input -> input.copyTo(stream) } ?: error("원본 파일을 읽지 못했습니다.")
            } else {
                val edited = applyTransforms(original, state)
                val format = when (outputMime) { "image/png" -> Bitmap.CompressFormat.PNG; "image/webp" -> Bitmap.CompressFormat.WEBP; else -> Bitmap.CompressFormat.JPEG }
                if (!edited.compress(format, 95, stream)) error("이미지 인코딩에 실패했습니다.")
                if (edited !== original && !edited.isRecycled) edited.recycle()
            }
        } ?: error("저장 파일을 열지 못했습니다.")
        // Re-apply source metadata after encoding. The encoded bitmap already has
        // its pixels in the correct orientation, so the source Orientation tag
        // must not be copied (doing so would rotate the result a second time).
        if (state.changed) {
            copyExifMetadata(resolver, photo.uri, output)
        }
        val complete = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
        resolver.update(output, complete, null, null)
    } catch (e: Exception) {
        resolver.delete(output, null, null)
        throw e
    }
    // 저장이 끝난 파일의 실제 이름·촬영시각·크기를 다시 읽어 이력에 남길 값을 채운다.
    val (storedName, storedDate) = queryPhotoMetadata(context, output)
    SavedEdit(
        uri = output,
        relativePath = destinationPath,
        displayName = storedName,
        sizeBytes = queryPhotoSizeBytes(context, output),
        dateTaken = storedDate
    )
}

/**
 * 편집본 저장 직후 Room DB에 원본↔편집본 연결과 편집 설정을 조용히 남긴다.
 *
 * 이 함수 안에서 무슨 일이 생겨도 예외를 밖으로 던지지 않는다.
 * DB 기록은 보조 작업이므로, 실패하더라도 방금 저장한 사진 파일과 화면 흐름은 그대로 둔다.
 */
private suspend fun recordEditedPhotoHistory(
    context: android.content.Context,
    photo: PhotoEntry,
    saved: SavedEdit,
    state: EditState
) {
    runCatching {
        val now = System.currentTimeMillis()
        EditHistoryStore.recordEditedPhoto(
            context,
            EditedPhotoEntity(
                originalUri = photo.uri.toString(),
                originalRelativePath = photo.relativePath,
                originalDisplayName = photo.name,
                originalDateTaken = if (photo.dateTaken > 0L) photo.dateTaken else photo.date,
                originalSizeBytes = queryPhotoSizeBytes(context, photo.uri),
                editedUri = saved.uri.toString(),
                editedRelativePath = saved.relativePath,
                editedDisplayName = saved.displayName,
                editRecipeJson = EditRecipeJson.encode(state),
                status = PhotoStatus.ACTIVE,
                createdAt = now,
                updatedAt = now
            )
        )
    }.onFailure { android.util.Log.w("PhotoEditorDb", "편집 이력 기록을 건너뜁니다(저장은 완료).", it) }
}


/**
 * Copies capture metadata from the source image to the newly encoded edit.
 *
 * Orientation and pixel-dimension tags are intentionally excluded:
 * applyTransforms() writes the transformed pixels in their final orientation,
 * and the output dimensions must describe the newly encoded image.
 * MakerNote is also excluded because it may contain offsets tied to the
 * original file layout.
 */
internal fun copyExifMetadata(
    resolver: android.content.ContentResolver,
    sourceUri: Uri,
    destinationUri: Uri
) {
    // Explicit types prevent IDE/Kotlin inference from widening EXIF tag names to Any.
    val metadataTags: List<String> = listOf(
        // Capture date/time
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_OFFSET_TIME,
        ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
        ExifInterface.TAG_SUBSEC_TIME,
        ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
        ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,

        // Device and lens
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_SOFTWARE,
        ExifInterface.TAG_ARTIST,
        ExifInterface.TAG_COPYRIGHT,
        ExifInterface.TAG_LENS_MAKE,
        ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_LENS_SERIAL_NUMBER,
        ExifInterface.TAG_BODY_SERIAL_NUMBER,

        // Exposure and photographic settings
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_EXPOSURE_PROGRAM,
        ExifInterface.TAG_ISO_SPEED_RATINGS,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_SHUTTER_SPEED_VALUE,
        ExifInterface.TAG_APERTURE_VALUE,
        ExifInterface.TAG_BRIGHTNESS_VALUE,
        ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
        ExifInterface.TAG_MAX_APERTURE_VALUE,
        ExifInterface.TAG_METERING_MODE,
        ExifInterface.TAG_FLASH,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
        ExifInterface.TAG_WHITE_BALANCE,
        ExifInterface.TAG_SCENE_CAPTURE_TYPE,
        ExifInterface.TAG_EXPOSURE_MODE,
        ExifInterface.TAG_CONTRAST,
        ExifInterface.TAG_SATURATION,
        ExifInterface.TAG_SHARPNESS,

        // GPS location and timestamp
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        ExifInterface.TAG_GPS_AREA_INFORMATION,
        ExifInterface.TAG_GPS_IMG_DIRECTION,
        ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
        ExifInterface.TAG_GPS_SPEED,
        ExifInterface.TAG_GPS_SPEED_REF,
        ExifInterface.TAG_GPS_DEST_BEARING,
        ExifInterface.TAG_GPS_DEST_BEARING_REF,
        ExifInterface.TAG_GPS_MAP_DATUM,

        // Descriptive metadata
        ExifInterface.TAG_IMAGE_DESCRIPTION,
        ExifInterface.TAG_USER_COMMENT
    )

    val sourceExif = resolver.openInputStream(sourceUri)?.use { input ->
        ExifInterface(input)
    } ?: return

    val attributes: List<Pair<String, String>> = metadataTags.mapNotNull { tag: String ->
        val value: String? = sourceExif.getAttribute(tag)
        if (value == null) null else Pair(tag, value)
    }
    if (attributes.isEmpty()) return

    val outputDescriptor = resolver.openFileDescriptor(destinationUri, "rw")
        ?: error("편집본 EXIF 정보를 기록할 수 없습니다.")

    outputDescriptor.use { descriptor ->
        val destinationExif = ExifInterface(descriptor.fileDescriptor)
        attributes.forEach { attribute: Pair<String, String> ->
            destinationExif.setAttribute(attribute.first, attribute.second)
        }
        destinationExif.saveAttributes()
    }
}

internal fun queryPhotoMetadata(context: android.content.Context, uri: Uri): Pair<String, Long> {
    var name = "photo_${System.currentTimeMillis()}.jpg"
    var date = System.currentTimeMillis()
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, MediaStore.Images.Media.DATE_TAKEN, MediaStore.Images.Media.DATE_ADDED), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                val takenIndex = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
                val addedIndex = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                date = when {
                    takenIndex >= 0 && !cursor.isNull(takenIndex) && cursor.getLong(takenIndex) > 0 -> cursor.getLong(takenIndex)
                    addedIndex >= 0 && !cursor.isNull(addedIndex) -> cursor.getLong(addedIndex) * 1000L
                    else -> date
                }
            }
        }
    }
    return name to date
}

internal fun queryPhotoSizeBytes(context: android.content.Context, uri: Uri): Long = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else 0L
        } else 0L
    } ?: 0L
}.getOrDefault(0L)

/**
 * 여러 사진의 파일 용량을 한 번에 읽는다(URI → 바이트).
 *
 * "원본 정리"는 원본이 수백 장일 수 있어 URI마다 열어 보지 않고
 * MediaStore 이미지 표를 ID 조건으로 묶어 조회한다. 읽지 못한 값은 단건 조회로 한 번 더 확인하고,
 * 그래도 모르면 0으로 둔다(용량 표시는 참고값이다).
 */
private suspend fun queryPhotoSizesBytes(
    context: android.content.Context,
    uris: List<Uri>
): Map<String, Long> = withContext(Dispatchers.IO) {
    if (uris.isEmpty()) return@withContext emptyMap()
    val idToUri = LinkedHashMap<Long, String>()
    for (uri in uris.distinct()) {
        val id = runCatching { ContentUris.parseId(uri) }.getOrNull()
        if (id != null && id >= 0L) idToUri[id] = uri.toString()
    }
    val sizes = HashMap<String, Long>()
    val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    for (ids in idToUri.keys.chunked(800)) {
        val placeholders = ids.joinToString(",") { "?" }
        runCatching {
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.Images.Media._ID, MediaStore.MediaColumns.SIZE),
                "${MediaStore.Images.Media._ID} IN ($placeholders)",
                ids.map { it.toString() }.toTypedArray(),
                null
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val sizeIndex = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                while (cursor.moveToNext()) {
                    val uri = idToUri[cursor.getLong(idIndex)] ?: continue
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) sizes[uri] = cursor.getLong(sizeIndex)
                }
            }
        }
    }
    uris.distinct().associate { uri ->
        val key = uri.toString()
        key to (sizes[key] ?: queryPhotoSizeBytes(context, uri))
    }
}

private fun mediaNameExists(context: android.content.Context, displayName: String): Boolean {
    val cursor = context.contentResolver.query(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        arrayOf(MediaStore.Images.Media._ID),
        "${MediaStore.Images.Media.DISPLAY_NAME} = ?",
        arrayOf(displayName),
        null
    )
    return cursor?.use { it.moveToFirst() } ?: false
}
