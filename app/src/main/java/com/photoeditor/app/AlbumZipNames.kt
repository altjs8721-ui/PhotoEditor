package com.photoeditor.app

private val unsupportedFileNameCharacters = Regex("[\\\\/:*?\"<>|\\p{Cc}]")

internal fun albumZipFileName(albumName: String): String =
    "${usableFileName(albumName, "앨범")}.zip"

internal fun uniqueZipEntryName(name: String, used: MutableSet<String>): String {
    val cleanName = usableFileName(name, "사진")
    val extensionIndex = cleanName.lastIndexOf('.').takeIf { it > 0 } ?: cleanName.length
    val stem = cleanName.substring(0, extensionIndex)
    val extension = cleanName.substring(extensionIndex)
    var candidate = cleanName
    var number = 2
    while (!used.add(candidate.lowercase(java.util.Locale.ROOT))) {
        candidate = "$stem (${number++})$extension"
    }
    return candidate
}

private fun usableFileName(name: String, fallback: String): String =
    name.replace(unsupportedFileNameCharacters, "_")
        .takeUnless { it.isBlank() || it == "." || it == ".." } ?: fallback
