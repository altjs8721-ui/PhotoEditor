package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumZipNamesTest {
    @Test
    fun keepsTheAlbumNameIncludingCommas() {
        assertEquals("제주, 여름.zip", albumZipFileName("제주, 여름"))
    }

    @Test
    fun replacesUnsupportedCharactersAndKeepsTheRest() {
        assertEquals("제주_ 여름_가을.zip", albumZipFileName("제주: 여름/가을"))
        assertEquals("a_______b.zip", albumZipFileName("a\\?*<>|\"b"))
    }

    @Test
    fun zipEntriesStayAtTheArchiveRootAndHaveUniqueNames() {
        val used = mutableSetOf<String>()
        assertEquals("_.jpg", uniqueZipEntryName("?.jpg", used))
        assertEquals("_ (2).JPG", uniqueZipEntryName("*.JPG", used))
        assertEquals(".._photo.jpg", uniqueZipEntryName("../photo.jpg", used))
        assertEquals("사진", uniqueZipEntryName("..", used))
    }
}
