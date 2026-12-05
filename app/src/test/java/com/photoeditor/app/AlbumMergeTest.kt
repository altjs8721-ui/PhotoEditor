package com.photoeditor.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 앨범 병합의 순수 계산 규칙을 확인한다.
 * (파일 이동·Geocoder·EXIF는 기기/시스템 호출이라 단위 테스트에서 제외한다.)
 */
class AlbumMergeTest {

    private fun date(text: String): LocalDate = LocalDate.parse(text)

    @Test
    fun consecutiveDatesBecomeOneRange() {
        assertEquals(
            "2026-12-01 ~ 2026-12-03",
            summarizeAlbumDates(listOf(date("2026-12-01"), date("2026-12-02"), date("2026-12-03")))
        )
    }

    @Test
    fun separatedDatesAreJoinedWithComma() {
        assertEquals(
            "2026-11-10, 2026-12-03",
            summarizeAlbumDates(listOf(date("2026-11-10"), date("2026-12-03")))
        )
    }

    @Test
    fun rangesAndLooseDatesAreMixed() {
        assertEquals(
            "2026-11-10, 2026-12-01 ~ 2026-12-02",
            summarizeAlbumDates(listOf(date("2026-11-10"), date("2026-12-01"), date("2026-12-02")))
        )
    }

    @Test
    fun datesAreDeduplicatedAndSortedBeforeSummarizing() {
        assertEquals(
            "2026-11-10, 2026-12-01 ~ 2026-12-03",
            summarizeAlbumDates(
                listOf(
                    date("2026-12-03"),
                    date("2026-12-01"),
                    date("2026-11-10"),
                    date("2026-12-01"),
                    date("2026-12-02")
                )
            )
        )
    }

    @Test
    fun singleDateStaysAsItIs() {
        assertEquals("2026-12-01", summarizeAlbumDates(listOf(date("2026-12-01"))))
    }

    @Test
    fun emptyDatesMakeAnEmptySummary() {
        assertEquals("", summarizeAlbumDates(emptyList()))
    }

    @Test
    fun folderNameKeepsCommaTildeSpaceAndParentheses() {
        // 날짜 범위 표기에 필요한 문자는 그대로 두고 금지 문자만 뺀다.
        assertEquals(
            "2026-11-10, 2026-12-01 ~ 2026-12-02 부산 (해운대)",
            sanitizeAlbumFolderName("2026-11-10, 2026-12-01 ~ 2026-12-02 부산 (해운대)")
        )
        assertEquals("부산해운대 2026", sanitizeAlbumFolderName(" 부산/해운대: 2026*  "))
        assertEquals("abcdefgh", sanitizeAlbumFolderName("a\\b\"c<d>e|f?g*h"))
        assertEquals("", sanitizeAlbumFolderName("   "))
    }

    @Test
    fun mergeIntoOneOfTheSelectedAlbumsKeepsItsName() {
        // 병합 대상 앨범 이름과 같으면 (2)를 붙이지 않고 그 폴더로 합친다.
        assertEquals(
            "부산 해파랑길 1코스",
            mergedAlbumFolderName(
                desired = "부산 해파랑길 1코스",
                selectedNames = setOf("부산 해파랑길 1코스", "2026-12-01"),
                otherNames = setOf("부산 해파랑길 1코스", "2026-12-01")
            )
        )
    }

    @Test
    fun mergeIntoAnotherExistingAlbumGetsASuffix() {
        assertEquals(
            "후쿠오카 (2)",
            mergedAlbumFolderName(
                desired = "후쿠오카",
                selectedNames = setOf("부모님", "여행"),
                otherNames = setOf("후쿠오카")
            )
        )
        assertEquals(
            "후쿠오카 (3)",
            mergedAlbumFolderName(
                desired = "후쿠오카",
                selectedNames = setOf("부모님", "여행"),
                otherNames = setOf("후쿠오카", "후쿠오카 (2)")
            )
        )
    }

    @Test
    fun freshNameIsUsedAsItIs() {
        assertEquals(
            "엄마랑 부산",
            mergedAlbumFolderName("엄마랑 부산", setOf("a", "b"), setOf("c"))
        )
        assertEquals("", mergedAlbumFolderName("   ", setOf("a", "b"), setOf("c")))
    }

    @Test
    fun fileNameCollisionGetsAnIndexBeforeTheExtension() {
        assertEquals("IMG_0001.jpg", uniqueMediaFileName("IMG_0001.jpg", emptySet()))
        assertEquals("IMG_0001_1.jpg", uniqueMediaFileName("IMG_0001.jpg", setOf("IMG_0001.jpg")))
        assertEquals(
            "IMG_0001_2.jpg",
            uniqueMediaFileName("IMG_0001.jpg", setOf("IMG_0001.jpg", "IMG_0001_1.jpg"))
        )
        assertEquals("noext_1", uniqueMediaFileName("noext", setOf("noext")))
    }
}
