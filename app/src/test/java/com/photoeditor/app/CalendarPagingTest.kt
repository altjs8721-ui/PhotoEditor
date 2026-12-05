package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * 달력 팝업의 월 페이지 ↔ YearMonth 변환과 요일 격자 계산을 확인한다.
 * (실제 스와이프·애니메이션은 Compose 런타임이라 실기기에서 확인한다.)
 */
class CalendarPagingTest {

    @Test
    fun `첫 페이지는 1970년 1월이고 그 달에서 시작한다`() {
        assertEquals(YearMonth.of(1970, 1), CalendarPaging.DefaultFirstMonth)
        assertEquals(0, CalendarPaging.pageOf(YearMonth.of(1970, 1)))
        assertEquals(YearMonth.of(1970, 1), CalendarPaging.monthOf(0))
    }

    @Test
    fun `페이지와 달 변환이 서로 되돌아온다`() {
        val today = LocalDate.of(2026, 12, 5)
        val first = CalendarPaging.rangeStart(emptySet())
        val last = CalendarPaging.rangeEnd(today, emptySet())
        val count = CalendarPaging.pageCount(first, last)

        assertEquals(804, count) // 1970-01 ~ 2036-12
        for (month in listOf(
            YearMonth.of(1970, 1),
            YearMonth.of(1999, 12),
            YearMonth.of(2026, 12),
            YearMonth.of(2036, 12)
        )) {
            val page = CalendarPaging.pageOf(month, first)
            assertTrue("$month page=$page", page in 0 until count)
            assertEquals(month, CalendarPaging.monthOf(page, first))
        }
    }

    @Test
    fun `기본 범위는 1970년부터 오늘 10년 뒤까지다`() {
        val today = LocalDate.of(2026, 12, 5)
        assertEquals(YearMonth.of(1970, 1), CalendarPaging.rangeStart(emptySet()))
        assertEquals(YearMonth.of(2036, 12), CalendarPaging.rangeEnd(today, emptySet()))
    }

    @Test
    fun `범위 밖 사진 날짜가 있으면 그 달까지 넓힌다`() {
        val today = LocalDate.of(2026, 12, 5)
        val dates = listOf(
            LocalDate.of(1965, 3, 2),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2045, 7, 20)
        )
        assertEquals(YearMonth.of(1965, 3), CalendarPaging.rangeStart(dates))
        assertEquals(YearMonth.of(2045, 7), CalendarPaging.rangeEnd(today, dates))
        // 넓힌 범위에서도 페이지 변환이 어긋나지 않는다.
        val first = CalendarPaging.rangeStart(dates)
        val last = CalendarPaging.rangeEnd(today, dates)
        val count = CalendarPaging.pageCount(first, last)
        for (month in listOf(YearMonth.of(1965, 3), YearMonth.of(2045, 7))) {
            val page = CalendarPaging.pageOf(month, first)
            assertTrue(page in 0 until count)
            assertEquals(month, CalendarPaging.monthOf(page, first))
        }
    }

    @Test
    fun `일요일 시작 격자의 첫 칸 오프셋`() {
        assertEquals(2, CalendarPaging.weekdayOffset(YearMonth.of(2026, 12))) // 12월 1일 화요일
        assertEquals(0, CalendarPaging.weekdayOffset(YearMonth.of(2026, 2)))  // 2월 1일 일요일
        assertEquals(6, CalendarPaging.weekdayOffset(YearMonth.of(2026, 8)))  // 8월 1일 토요일
        assertEquals(4, CalendarPaging.weekdayOffset(YearMonth.of(1970, 1)))  // 1월 1일 목요일
    }

    @Test
    fun `달마다 필요한 주 수는 4주에서 6주 사이`() {
        assertEquals(4, CalendarPaging.weekRows(YearMonth.of(2026, 2)))
        assertEquals(5, CalendarPaging.weekRows(YearMonth.of(2026, 12)))
        assertEquals(6, CalendarPaging.weekRows(YearMonth.of(2026, 8)))
    }

    @Test
    fun `1970년부터 100년치 어느 달이든 6주 격자에 들어간다`() {
        // 팝업은 스와이프 중 크기가 흔들리지 않도록 6주 높이를 고정으로 쓴다.
        var month = YearMonth.of(1970, 1)
        val end = YearMonth.of(2069, 12)
        while (month <= end) {
            assertTrue("$month rows=${CalendarPaging.weekRows(month)}", CalendarPaging.weekRows(month) in 4..6)
            month = month.plusMonths(1)
        }
    }

    @Test
    fun `격자의 모든 날짜가 정확히 한 번씩 제 요일 칸에 놓인다`() {
        var month = YearMonth.of(2024, 1)
        val end = YearMonth.of(2030, 12)
        while (month <= end) {
            val seen = mutableListOf<Int>()
            for (week in 0 until 6) {
                for (column in 0..6) {
                    val day = CalendarPaging.dayAt(month, week, column)
                    if (day == null) continue
                    seen += day
                    assertEquals(
                        "$month ${day}일은 ${column}번째 열(일요일=0)에 온다",
                        month.atDay(day).dayOfWeek.value % 7,
                        column
                    )
                }
            }
            assertEquals("$month 날짜 수", (1..month.lengthOfMonth()).toList(), seen)
            month = month.plusMonths(1)
        }
    }

    @Test
    fun `그 달에 없는 칸은 null이다`() {
        val month = YearMonth.of(2026, 12) // 1일이 화요일 → 0,1번 칸은 빈 칸
        assertNull(CalendarPaging.dayAt(month, 0, 0))
        assertNull(CalendarPaging.dayAt(month, 0, 1))
        assertEquals(1, CalendarPaging.dayAt(month, 0, 2))
        assertEquals(31, CalendarPaging.dayAt(month, 4, 4))
        assertNull(CalendarPaging.dayAt(month, 4, 5))
    }
}
