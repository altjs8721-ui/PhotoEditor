package com.photoeditor.app

/**
 * 갤러리 상단 전체선택(check-check) 아이콘의 순수 계산 규칙.
 *
 * 대상은 화면에 보이는 사진([visible])뿐이다. 날짜 필터로 가려진 사진이나 다른 화면의 선택은
 * 건드리지 않는다. Uri를 직접 다루지 않고 타입을 일반화해 두어 JVM 단위 테스트에서 확인한다.
 */

/** 보이는 항목이 하나 이상 있고 그 전부가 이미 선택되어 있는지. 빈 목록은 "전체 선택"이 아니다. */
internal fun <T> allVisibleSelected(current: Collection<T>, visible: List<T>): Boolean =
    visible.isNotEmpty() && visible.all { it in current }

/**
 * 전체선택 버튼을 눌렀을 때의 새 선택 목록.
 *
 * - 보이는 항목이 모두 선택되어 있으면 → 보이는 항목만 선택에서 뺀다(전체 해제).
 * - 하나라도 빠져 있으면 → 기존 선택 순서를 그대로 두고, 없는 항목을 보이는 순서대로 뒤에 붙인다.
 * - 보이는 항목이 없으면 → 누를 수 없는 상태이므로 선택을 바꾸지 않는다.
 */
internal fun <T> toggleVisibleSelection(current: List<T>, visible: List<T>): List<T> {
    if (visible.isEmpty()) return current
    if (allVisibleSelected(current, visible)) {
        val visibleSet = visible.toHashSet()
        return current.filterNot { it in visibleSet }
    }
    // 화면이 같은 항목을 두 번 넘겨도 한 번만 들어가게 하면서 기존 순서를 지킨다.
    val seen = current.toHashSet()
    val result = current.toMutableList()
    visible.forEach { if (seen.add(it)) result.add(it) }
    return result
}
