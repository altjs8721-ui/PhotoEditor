package com.photoeditor.app

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 앱 전체 미니멀 디자인 수치.
 *
 * 홈·갤러리·앨범 목록·앨범 상세·휴지통·백업·편집 화면이 같은 값을 쓴다.
 * 화면마다 숫자를 따로 적지 않고 이 상수들을 참조해, 한 곳만 고치면 전체가 함께 바뀌게 한다.
 *
 * - 카드·섹션(컨테이너): 모서리 [CARD_CORNER_DP], 테두리 없음, 안쪽 여백 [CARD_PADDING_DP],
 *   카드 사이 간격 [CARD_GAP_DP]
 * - 사진 썸네일: 모서리 [PHOTO_CORNER_DP], 사진 사이 간격 [PHOTO_GAP_DP]
 * - 카드·섹션·목록 항목 제목: [SectionTitleStyle] (나눔바른고딕 13sp SemiBold)
 *
 * 색은 [AppColors]의 팔레트를 그대로 쓴다(이 파일은 수치와 글꼴만 정한다).
 */

/** 카드·섹션·컨테이너의 모서리 곡률(dp). */
internal const val CARD_CORNER_DP = 5f

/** 카드와 카드 사이의 가로·세로 간격(dp). */
internal const val CARD_GAP_DP = 2f

/** 카드 안쪽 여백(dp). */
internal const val CARD_PADDING_DP = 12f

/** 사진 썸네일의 모서리 곡률(dp). */
internal const val PHOTO_CORNER_DP = 3f

/** 사진과 사진 사이의 가로·세로 간격(dp). */
internal const val PHOTO_GAP_DP = 1f

/** 카드·섹션·목록 항목 제목의 글자 크기(sp). */
internal const val TITLE_SP = 13

/**
 * 휴지통 화면 전용 탭 규격.
 *
 * - 1차 탭(전체/앨범/사진): [TRASH_PRIMARY_TAB_HEIGHT_DP] 높이, 3등분, 배경 투명,
 *   [TRASH_PRIMARY_TAB_SP]sp, 선택 SemiBold + [TRASH_PRIMARY_UNDERLINE_DP]dp Accent 밑줄,
 *   미선택 Normal + [TRASH_PRIMARY_DIVIDER_DP]dp LineWarm 구분선
 * - 1·2차 사이 간격: [TRASH_TAB_GAP_DP]
 * - 2차 탭 영역: 탭과 무관하게 항상 [TRASH_SECONDARY_BAR_HEIGHT_DP] 고정 높이,
 *   [TRASH_SECONDARY_TAB_SP]sp, 항목 사이 [TRASH_SECONDARY_TAB_GAP_DP]dp
 */

/** 휴지통 1차 탭 한 줄 높이(dp). */
internal const val TRASH_PRIMARY_TAB_HEIGHT_DP = 36f

/** 휴지통 1차 탭과 2차 탭 영역 사이 간격(dp). */
internal const val TRASH_TAB_GAP_DP = 2f

/** 휴지통 2차 탭 영역의 고정 높이(dp). 1차 탭 선택과 무관하게 늘 같다. */
internal const val TRASH_SECONDARY_BAR_HEIGHT_DP = 32f

/** 휴지통 2차 탭 항목 사이 가로 간격(dp). */
internal const val TRASH_SECONDARY_TAB_GAP_DP = 20f

/** 휴지통 1차 탭 글자 크기(sp). */
internal const val TRASH_PRIMARY_TAB_SP = 13

/** 휴지통 2차 탭·안내 문구 글자 크기(sp). */
internal const val TRASH_SECONDARY_TAB_SP = 12

/** 선택된 1차 탭의 밑줄 두께(dp). */
internal const val TRASH_PRIMARY_UNDERLINE_DP = 2f

/** 미선택 1차 탭의 하단 구분선 두께(dp). */
internal const val TRASH_PRIMARY_DIVIDER_DP = 0.5f

/**
 * 하단 선택 바(SlimSelectionBar) 공통 규격 — 시안 v3.
 *
 * 불투명 배경 위에 단일 흰 카드 + 세로 구분선 + 세로형 버튼(아이콘 위·글자 아래).
 * 높이 64dp, 곡률 12dp. 휴지통은 한 카드 안에서 복원 넓게 · 영구 삭제 좁게 나눈다.
 */

/** 하단 선택 바 흰 카드 높이(dp). */
internal const val SELECTION_BAR_HEIGHT_DP = 64f

/** 하단 선택 바 흰 카드 모서리 곡률(dp). */
internal const val SELECTION_BAR_CORNER_DP = 12f

/** 휴지통 선택 바에서 복원 버튼의 폭 비중(넓게). */
internal const val SELECTION_BAR_RESTORE_WEIGHT = 5.4f

/** 휴지통 선택 바에서 영구 삭제 버튼의 폭 비중(좁게). */
internal const val SELECTION_BAR_DELETE_WEIGHT = 1.25f

/**
 * 앱 글꼴: 나눔바른고딕 (NAVER, SIL Open Font License).
 *
 * `res/font`에 넣은 NanumBarunGothic 원본 TTF(Regular/Bold)를 그대로 쓴다.
 * SemiBold(600)는 Bold 파일을 물려 쓰고, 굵기 목록에 없으면 Compose가 가장 가까운 굵기를 고른다.
 */
internal val NanumBarunGothic = FontFamily(
    Font(R.font.nanum_barun_gothic, FontWeight.Normal),
    Font(R.font.nanum_barun_gothic_bold, FontWeight.SemiBold),
    Font(R.font.nanum_barun_gothic_bold, FontWeight.Bold)
)

/**
 * 카드·섹션·목록 항목 제목 스타일: 나눔바른고딕 13sp SemiBold(600).
 * 색은 `Text(style = SectionTitleStyle, color = Ink)`처럼 부르는 쪽에서 정한다.
 * (상단 큰 페이지 헤더는 화면 계층상 기존 크기를 쓰고 글꼴만 나눔바른고딕이 적용된다.)
 */
internal val SectionTitleStyle = TextStyle(
    fontFamily = NanumBarunGothic,
    fontSize = TITLE_SP.sp,
    fontWeight = FontWeight.SemiBold
)

/**
 * 패스트 스크롤바 규격.
 *
 * - 오른쪽 가장자리 터치 영역: [FAST_SCROLL_TOUCH_WIDTH_DP]dp 폭, 핸들 위아래로
 *   [FAST_SCROLL_TOUCH_MARGIN_DP]dp 여유
 * - 핸들(알약): 폭 [FAST_SCROLL_HANDLE_WIDTH_DP]dp, 오른쪽 끝에서 [FAST_SCROLL_HANDLE_END_DP]dp 떨어짐,
 *   최소 높이 [FAST_SCROLL_MIN_THUMB_HEIGHT_DP]dp
 * - 표시: 멈춘 뒤 [FAST_SCROLLBAR_HIDE_DELAY_MS]ms 뒤 페이드아웃,
 *   나타날 때 [FAST_SCROLLBAR_FADE_IN_MS]ms / 사라질 때 [FAST_SCROLLBAR_FADE_OUT_MS]ms
 */

/** 패스트 스크롤바 터치 영역 폭(dp). */
internal const val FAST_SCROLL_TOUCH_WIDTH_DP = 32f

/** 핸들 위아래 터치 여유(dp). */
internal const val FAST_SCROLL_TOUCH_MARGIN_DP = 20f

/** 핸들 알약 폭(dp). */
internal const val FAST_SCROLL_HANDLE_WIDTH_DP = 6f

/** 핸들과 화면 오른쪽 끝 사이 간격(dp). */
internal const val FAST_SCROLL_HANDLE_END_DP = 4f

/** 핸들 최소 높이(dp). 짧은 목록에서도 잡기 좋은 크기를 보장한다. */
internal const val FAST_SCROLL_MIN_THUMB_HEIGHT_DP = 40f

/** 스크롤·드래그가 멈춘 뒤 핸들이 사라지기까지 기다리는 시간(ms). */
internal const val FAST_SCROLLBAR_HIDE_DELAY_MS = 1000L

/** 핸들이 나타나는 시간(ms). */
internal const val FAST_SCROLLBAR_FADE_IN_MS = 140

/** 핸들이 사라지는 시간(ms). */
internal const val FAST_SCROLLBAR_FADE_OUT_MS = 320

/**
 * 썸네일 오른쪽 아래 즐겨찾기 배지 규격.
 *
 * 흰 원 배경 없이 Lucide heart 실루엣을 코랄([FavoriteCoral]) 면채움으로 그린다.
 * 밝은 잎·어두운 화분 위 모두에서 보이도록 같은 하트 모양의 반투명 검정 그림자 레이어를
 * 아래로 [FAVORITE_BADGE_SHADOW_OFFSET_DP]dp 내려 깐다(투명도 [FAVORITE_BADGE_SHADOW_ALPHA]).
 */

/** 즐겨찾기 하트 배지 크기(dp). */
internal const val FAVORITE_BADGE_SIZE_DP = 20f

/** 썸네일 모서리에서 배지까지의 여백(dp). */
internal const val FAVORITE_BADGE_CORNER_PADDING_DP = 4f

/** 배지 뒤 검정 그림자 레이어의 아래쪽 오프셋(dp). */
internal const val FAVORITE_BADGE_SHADOW_OFFSET_DP = 1f

/** 배지 뒤 검정 그림자 레이어의 투명도(0.45~0.55 범위의 은은한 그림자). */
internal const val FAVORITE_BADGE_SHADOW_ALPHA = 0.5f

/** 코랄 면채움 하트 끝을 부드럽게 하는 같은 색 얇은 stroke 두께(24 viewport 기준). */
internal const val FAVORITE_BADGE_FILL_STROKE = 0.75f

/** 그림자 레이어의 stroke 두께(24 viewport 기준). */
internal const val FAVORITE_BADGE_SHADOW_STROKE = 1f
