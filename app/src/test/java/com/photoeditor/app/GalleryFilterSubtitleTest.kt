package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * 갤러리 상단 부제의 조회기간 라벨 서식.
 * 날짜 범위는 하루만 골라도 `yyyy.MM.dd~yyyy.MM.dd`로 시작일·종료일을 두 번 쓴다.
 */
class GalleryFilterSubtitleTest {

    @Test
    fun dateRangeUsesDottedDatesWithTilde() {
        val filter = GalleryDateFilter(
            startDate = LocalDate.of(2026, 11, 17),
            endDate = LocalDate.of(2026, 11, 19)
        )
        assertEquals("조회기간: 2026.11.17~2026.11.19", galleryFilterSubtitle(filter))
    }

    @Test
    fun singleDayRepeatsTheSameDate() {
        val filter = GalleryDateFilter(startDate = LocalDate.of(2026, 12, 24))
        assertEquals("조회기간: 2026.12.24~2026.12.24", galleryFilterSubtitle(filter))
    }

    @Test
    fun monthAndYearFiltersFallBackToTheirDescription() {
        assertEquals(
            "조회기간: 2026년 11월",
            galleryFilterSubtitle(GalleryDateFilter(months = setOf(YearMonth.of(2026, 11))))
        )
        assertEquals(
            "조회기간: 2025년",
            galleryFilterSubtitle(GalleryDateFilter(years = setOf(2025)))
        )
    }
}
