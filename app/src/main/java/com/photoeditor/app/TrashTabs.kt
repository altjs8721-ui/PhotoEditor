package com.photoeditor.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 휴지통 화면의 1차 탭(전체/앨범/사진)과 2차 탭(전체·원본·편집·용량) 규격.
 *
 * 1차 탭: 36dp 높이, 3등분, 배경 투명. 선택은 Accent 글자 + 2dp Accent 밑줄,
 *   미선택은 Ink 글자 + 0.5dp LineWarm 구분선. 13sp, 선택 SemiBold / 미선택 Normal.
 * 2차 탭 영역(고정 32dp): 1차·2차 사이는 정확히 2dp. `전체` 탭에서는 버튼 없이
 *   "모든 항목" 안내만, 앨범/사진 탭에서는 좌측부터 20dp 간격으로 필터를 둔다.
 *   칸 높이가 탭과 무관하게 늘 같아, 탭을 바꿔도 목록의 시작 Y가 움직이지 않는다.
 *
 * 복원된 항목 화면(RestoredPreviewContent)은 이 헤더를 쓰지 않고 기존
 * `TrashFilterTab` 모양을 그대로 유지한다(그 화면 디자인은 바꾸지 않는다).
 */

internal const val TRASH_FILTER_ALL = "all"
internal const val TRASH_FILTER_ORIGINAL = "original"
internal const val TRASH_FILTER_EDITED = "edited"
internal const val TRASH_FILTER_COMPRESSED = "compressed"

/** 설계 스펙의 "전체" 키. 2차 필터의 `전체`와 같은 값을 쓴다. */
internal const val TRASH_TAB_ALL = "all"
internal const val TRASH_TAB_ALBUMS = "albums"
internal const val TRASH_TAB_PHOTOS = "photos"

/** `전체` 탭에서 2차 탭 영역에 보이는 안내 문구. */
internal const val TRASH_ALL_HINT = "모든 항목"

/** 휴지통 2차 탭 한 항목. [icon]은 Lucide 아이콘 이름이고 null이면 아이콘 없이 글자만. */
internal data class TrashSubTab(
    val key: String,
    val label: String,
    val icon: String?
)

/**
 * 1차 탭에 따라 2차 탭 영역에 놓을 항목.
 * `전체`는 필터 버튼 없이 안내 문구만 보이므로 빈 목록이다.
 */
internal fun trashSubTabs(selectedTab: String): List<TrashSubTab> = when (selectedTab) {
    TRASH_TAB_ALBUMS -> listOf(
        TrashSubTab(TRASH_FILTER_ALL, "전체", null),
        TrashSubTab(TRASH_FILTER_EDITED, "편집", "crop"),
        TrashSubTab(TRASH_FILTER_COMPRESSED, "용량", "expand")
    )
    TRASH_TAB_PHOTOS -> listOf(
        TrashSubTab(TRASH_FILTER_ALL, "전체", null),
        TrashSubTab(TRASH_FILTER_ORIGINAL, "원본", "camera"),
        TrashSubTab(TRASH_FILTER_EDITED, "편집", "crop"),
        TrashSubTab(TRASH_FILTER_COMPRESSED, "용량", "expand")
    )
    else -> emptyList()
}

/**
 * 휴지통 헤더(1차 탭 + 2dp 간격 + 2차 탭 영역)의 총 높이(dp).
 * 인자를 받지 않으므로 어느 탭에서도 같은 값이며, 목록의 시작 Y가 흔들리지 않는다.
 */
internal fun trashHeaderHeightDp(): Float =
    TRASH_PRIMARY_TAB_HEIGHT_DP + TRASH_TAB_GAP_DP + TRASH_SECONDARY_BAR_HEIGHT_DP

/**
 * 휴지통 목록 맨 위에 붙는 통합 헤더.
 *
 * 1차 탭과 2차 탭 영역을 한 덩어리(Column)로 묶어, 그리드의 카드 간격(2dp)이
 * 두 탭 사이에 끼어들지 않게 한다. 간격은 이 안의 [Spacer]가 정확히 [TRASH_TAB_GAP_DP]로 만든다.
 */
@Composable
internal fun TrashTabsHeader(
    selectedTab: String,
    subFilter: String,
    onTabChange: (String) -> Unit,
    onSubFilterChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(TRASH_PRIMARY_TAB_HEIGHT_DP.dp)) {
            TrashPrimaryTab("전체", selectedTab == TRASH_TAB_ALL, Modifier.weight(1f)) {
                onTabChange(TRASH_TAB_ALL)
            }
            TrashPrimaryTab("앨범", selectedTab == TRASH_TAB_ALBUMS, Modifier.weight(1f)) {
                onTabChange(TRASH_TAB_ALBUMS)
            }
            TrashPrimaryTab("사진", selectedTab == TRASH_TAB_PHOTOS, Modifier.weight(1f)) {
                onTabChange(TRASH_TAB_PHOTOS)
            }
        }
        Spacer(Modifier.height(TRASH_TAB_GAP_DP.dp))
        // 표시·숨김 애니메이션을 두지 않는다. 탭을 바꾸면 내용만 갈아끼우고 칸 높이는 32dp 그대로다.
        Box(
            Modifier.fillMaxWidth().height(TRASH_SECONDARY_BAR_HEIGHT_DP.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (selectedTab == TRASH_TAB_ALL) {
                Text(
                    TRASH_ALL_HINT,
                    color = Muted,
                    fontFamily = NanumBarunGothic,
                    fontSize = TRASH_SECONDARY_TAB_SP.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.padding(start = 2.dp)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TRASH_SECONDARY_TAB_GAP_DP.dp)
                ) {
                    trashSubTabs(selectedTab).forEach { tab ->
                        TrashSecondaryTab(tab, selected = subFilter == tab.key) {
                            onSubFilterChange(tab.key)
                        }
                    }
                }
            }
        }
    }
}

/** 1차 탭 한 칸. 배경·라운드 없이 글자와 하단 선만 그린다. 터치 영역은 36dp 전체. */
@Composable
private fun TrashPrimaryTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(modifier.height(TRASH_PRIMARY_TAB_HEIGHT_DP.dp).clickable(onClick = onClick)) {
        Text(
            label,
            color = if (selected) Accent else Ink,
            fontFamily = NanumBarunGothic,
            fontSize = TRASH_PRIMARY_TAB_SP.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier.align(Alignment.Center)
        )
        // 선택/미선택 모두 같은 자리(칸 바닥)에 선을 그어, 상태가 바뀌어도 글자가 움직이지 않는다.
        Box(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(
                    (if (selected) TRASH_PRIMARY_UNDERLINE_DP else TRASH_PRIMARY_DIVIDER_DP).dp
                )
                .background(if (selected) Accent else LineWarm)
        )
    }
}

/** 2차 탭 한 항목. 배경·테두리·밑줄 없이 아이콘과 글자만, 수직 중앙 정렬. */
@Composable
private fun TrashSecondaryTab(
    tab: TrashSubTab,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier.height(TRASH_SECONDARY_BAR_HEIGHT_DP.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (tab.icon != null) {
            LucideIcon(tab.icon, Modifier.size(13.dp), color = if (selected) Accent else Muted)
        }
        Text(
            tab.label,
            color = if (selected) Accent else Muted,
            fontFamily = NanumBarunGothic,
            fontSize = TRASH_SECONDARY_TAB_SP.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}
