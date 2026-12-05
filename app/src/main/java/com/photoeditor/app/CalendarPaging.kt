package com.photoeditor.app

import java.time.LocalDate
import java.time.YearMonth

/**
 * 갤러리 달력 팝업의 월 페이지 계산.
 *
 * 달력 본문은 HorizontalPager로 그리며, 페이지 0이 [DefaultFirstMonth]이고 한 페이지가 한 달이다.
 * 화면에 보이는 달(YearMonth)과 페이지 인덱스의 변환, 요일 격자 계산만 담는 순수 함수 모음이라
 * 단위 테스트(CalendarPagingTest)로 확인한다.
 */
internal object CalendarPaging {

    /** 사진 날짜가 그보다 앞서는 경우가 아니면 달력이 시작하는 달. */
    val DefaultFirstMonth: YearMonth = YearMonth.of(1970, 1)

    /** 오늘을 기준으로 다음 달로 넘길 수 있는 기본 범위(10년). */
    const val DefaultFutureYears: Long = 10

    /**
     * 달력의 첫 달. 1970년 1월보다 오래된 사진이 있으면 그 사진의 달까지 넓힌다.
     * (사진 날짜 메타데이터가 1970년 이전인 경우에도 그 달에서 도트를 볼 수 있게)
     */
    fun rangeStart(
        photoDates: Collection<LocalDate>,
        default: YearMonth = DefaultFirstMonth
    ): YearMonth {
        val earliest = photoDates.minOrNull()?.let { YearMonth.from(it) } ?: return default
        return minOf(default, earliest)
    }

    /**
     * 달력의 마지막 달. 오늘 + 10년을 기본으로 하고, 그보다 나중 날짜의 사진이 있으면 그 달까지 넓힌다.
     */
    fun rangeEnd(
        today: LocalDate,
        photoDates: Collection<LocalDate>,
        futureYears: Long = DefaultFutureYears
    ): YearMonth {
        val default = YearMonth.from(today).plusYears(futureYears)
        val latest = photoDates.maxOrNull()?.let { YearMonth.from(it) } ?: return default
        return maxOf(default, latest)
    }

    /** 1970년 1월을 0으로 두는 달 번호(연속된 달을 셀 때 쓴다). */
    private fun monthIndex(month: YearMonth): Long = month.year * 12L + (month.monthValue - 1)

    /** [firstMonth]~[lastMonth]를 한 달에 한 페이지로 그렸을 때의 페이지 수(최소 1). */
    fun pageCount(firstMonth: YearMonth, lastMonth: YearMonth): Int {
        val months = monthIndex(lastMonth) - monthIndex(firstMonth)
        return if (months < 0L) 1 else (months + 1L).toInt()
    }

    /** [month]가 그 달력에서 몇 번째 페이지인지. 범위 밖이면 음수이거나 페이지 수 이상이 된다. */
    fun pageOf(month: YearMonth, firstMonth: YearMonth = DefaultFirstMonth): Int =
        (monthIndex(month) - monthIndex(firstMonth)).toInt()

    /** [page]번째 페이지가 나타내는 달. */
    fun monthOf(page: Int, firstMonth: YearMonth = DefaultFirstMonth): YearMonth =
        firstMonth.plusMonths(page.toLong())

    /** 그 달 1일 앞에 놓이는 빈 칸 수. 달력은 일요일 시작이므로 일요일이 0이다. */
    fun weekdayOffset(month: YearMonth): Int = month.atDay(1).dayOfWeek.value % 7

    /** 그 달을 다 보여 주는 데 필요한 주(행) 수. 4~6주. */
    fun weekRows(month: YearMonth): Int =
        (weekdayOffset(month) + month.lengthOfMonth() + 6) / 7

    /**
     * 격자의 ([week], [column]) 칸에 표시할 날짜(1~31). 그 달에 없는 칸(앞뒤 빈 칸)은 null.
     * [column]은 일요일이 0이다.
     */
    fun dayAt(month: YearMonth, week: Int, column: Int): Int? {
        val dayNumber = week * 7 + column - weekdayOffset(month) + 1
        return dayNumber.takeIf { it in 1..month.lengthOfMonth() }
    }
}
