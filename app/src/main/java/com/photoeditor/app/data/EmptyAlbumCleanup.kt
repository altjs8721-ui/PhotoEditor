package com.photoeditor.app.data

import java.io.File

/**
 * 앨범 병합·이름 변경으로 사진이 모두 빠져나간 원본 앨범 폴더를 지우는 안전한 정리 로직.
 *
 * 사진을 옮기는 일은 MediaStore의 `RELATIVE_PATH` 갱신이 하고, 그 갱신은 파일을 새 폴더로
 * 옮겨 줄 뿐 원래 폴더(디렉터리)는 그대로 남긴다. 그래서 기기 파일 앱에는 사진이 하나도 없는
 * 앨범 폴더가 계속 쌓인다. 이 파일은 그 폴더만 골라 지우는 규칙을 화면(MainActivity)에서
 * 떼어 두어 JVM 단위 테스트로 고정한다.
 *
 * 규칙(모두 만족할 때만 지운다):
 *
 * 1) 경로가 앱 앨범 폴더 안(`Pictures/PhotoEditor/...`, `Pictures/PhotoEditor/Upload/...`)의
 *    **개별 앨범 폴더**여야 한다. 루트 폴더 자체(`Pictures/PhotoEditor/`,
 *    `Pictures/PhotoEditor/Upload/`)는 절대 지우지 않는다. `..`가 섞인 경로는 아예 받지 않는다.
 * 2) 실제 디렉터리가 있고(`exists && isDirectory`) 목록이 읽혀야 한다(`listFiles() != null`).
 *    목록을 읽지 못하면(권한 부족 등) 비었다고 단정하지 않고 그대로 둔다.
 * 3) 목록이 **완전히 비어 있어야** 한다. `.pending-…`, `.trashed-…`, `.nomedia` 같은 숨김 파일,
 *    일반 파일, 하위 폴더가 하나라도 있으면 지우지 않는다.
 *
 * 참고: 위 2)·3)을 통과해도 `File.delete()`는 비어 있지 않은 디렉터리에서 실패하므로
 * (운영체제가 `ENOTEMPTY`로 거부) 어떤 경우에도 사진 파일이 함께 지워지지 않는다.
 */

/** 앱 편집 앨범이 사는 폴더(기기 기준 상대 경로). */
internal const val ALBUM_ROOT_PATH = "Pictures/PhotoEditor/"

/** 용량 조절(업로드용) 앨범이 사는 폴더. 이 폴더 자체도 지우지 않는다. */
internal const val ALBUM_UPLOAD_ROOT_PATH = "Pictures/PhotoEditor/Upload/"

/** 지우지 않는 루트 폴더 목록. */
internal val ALBUM_ROOT_PATHS = listOf(ALBUM_ROOT_PATH, ALBUM_UPLOAD_ROOT_PATH)

/**
 * RELATIVE_PATH를 `Pictures/PhotoEditor/...` 형태(끝 `/`)로 정리한다.
 * 빈 값이나 `..`가 섞인 경로는 null(정리 대상으로 쓰지 않는다).
 */
internal fun normalizeAlbumFolderPath(relativePath: String?): String? {
    val raw = relativePath?.trim()?.replace('\\', '/') ?: return null
    if (raw.isEmpty()) return null
    val segments = raw.split('/').filter { it.isNotEmpty() && it != "." }
    if (segments.isEmpty()) return null
    if (segments.any { it == ".." }) return null
    return segments.joinToString("/") + "/"
}

/**
 * [relativePath]가 지워도 되는 "개별 앨범 폴더"이면 정리된 경로를, 아니면 null을 돌려준다.
 * - 루트 폴더(`Pictures/PhotoEditor/`, `Pictures/PhotoEditor/Upload/`)는 null.
 * - 앱 앨범 폴더 밖(`DCIM/Camera/` 등)은 null.
 */
internal fun albumFolderToClean(relativePath: String?): String? {
    val path = normalizeAlbumFolderPath(relativePath) ?: return null
    if (path in ALBUM_ROOT_PATHS) return null
    if (ALBUM_ROOT_PATHS.none { path.startsWith(it) }) return null
    return path
}

/**
 * [dir]이 완전히 빈 디렉터리일 때만 지운다. 하나라도 들어 있거나 목록을 읽지 못하면 그대로 둔다.
 * @return 실제로 지웠으면 true
 */
internal fun deleteEmptyDirectory(dir: File): Boolean {
    if (!dir.exists() || !dir.isDirectory) return false
    // 권한 부족 등으로 목록을 못 읽으면(null) 비었다고 보지 않는다.
    val files = dir.listFiles() ?: return false
    if (files.isNotEmpty()) return false
    return runCatching { dir.delete() }.getOrDefault(false)
}

/**
 * [storageRoot] 아래(예: `Environment.getExternalStorageDirectory()`)의 [relativePath] 폴더가
 * 완전히 비어 있으면 지운다.
 * @return 실제로 지웠으면 true
 */
internal fun deleteEmptyAlbumFolder(storageRoot: File, relativePath: String?): Boolean {
    val path = albumFolderToClean(relativePath) ?: return false
    return deleteEmptyDirectory(File(storageRoot, path))
}

/**
 * 여러 앨범 폴더를 차례로 확인해, 완전히 빈 폴더만 지운다.
 * @return 실제로 지운 폴더의 상대 경로(끝 `/`, 처음 나온 순서)
 */
internal fun deleteEmptyAlbumFolders(
    storageRoot: File,
    relativePaths: Collection<String?>
): List<String> {
    val deleted = LinkedHashSet<String>()
    for (relativePath in relativePaths) {
        val path = albumFolderToClean(relativePath) ?: continue
        if (path in deleted) continue
        if (deleteEmptyAlbumFolder(storageRoot, path)) deleted += path
    }
    return deleted.toList()
}

/**
 * 앱 앨범 루트 바로 아래의 직계 폴더 중 완전히 빈 폴더를 정리한다.
 *
 * 병합·이름 변경이 끝난 시점에 한 번 돌려, 이 수정 전에 남아 있던 빈 폴더까지 함께 치운다.
 * [keepPaths]에 있는 폴더(지금 사진이 들어 있는 앨범 등)는 비어 있어도 건드리지 않는다.
 * 루트 폴더는 [albumFolderToClean]이 걸러 주므로 `Upload` 폴더 자체는 대상이 되지 않는다.
 *
 * @return 실제로 지운 폴더의 상대 경로(끝 `/`)
 */
internal fun sweepEmptyAlbumFolders(
    storageRoot: File,
    keepPaths: Collection<String?>
): List<String> {
    val keep = keepPaths.mapNotNull { albumFolderToClean(it) }.toSet()
    val deleted = mutableListOf<String>()
    for (rootPath in ALBUM_ROOT_PATHS) {
        val rootDir = File(storageRoot, rootPath)
        val children = rootDir.listFiles() ?: continue
        for (child in children) {
            if (!child.isDirectory) continue
            val relative = albumFolderToClean("$rootPath${child.name}/") ?: continue
            if (relative in keep) continue
            if (deleteEmptyDirectory(child)) deleted += relative
        }
    }
    return deleted
}
