package com.photoeditor.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 앱 전체 미니멀 디자인 수치(DesignSpec)가 합의한 값 그대로인지 확인한다.
 * 화면 배치는 Compose 런타임이라 실기기에서 보고, 여기서는 숫자·글꼴만 고정한다.
 */
class DesignSpecTest {

    @Test
    fun cardSpecUsesFiveDpCornersTwoDpGapsAndTwelveDpPadding() {
        assertEquals(5f, CARD_CORNER_DP, 0f)
        assertEquals(2f, CARD_GAP_DP, 0f)
        assertEquals(12f, CARD_PADDING_DP, 0f)
    }

    @Test
    fun photoSpecUsesThreeDpCornersAndOneDpGaps() {
        assertEquals(3f, PHOTO_CORNER_DP, 0f)
        assertEquals(1f, PHOTO_GAP_DP, 0f)
    }

    @Test
    fun everyPhotoGridSharesTheSamePhotoSpec() {
        // 홈 4×4, 앨범 미리보기 콜라주, 갤러리·앨범 상세 벤토, 휴지통 콜라주가 같은 값을 쓴다.
        assertEquals(PHOTO_GAP_DP, HOME_GALLERY_GAP_DP, 0f)
        assertEquals(PHOTO_GAP_DP, BENTO_GAP_DP, 0f)
        assertEquals(PHOTO_CORNER_DP, HOME_GALLERY_CORNER_RADIUS_DP, 0f)
        assertEquals(PHOTO_CORNER_DP, BENTO_CORNER_RADIUS_DP, 0f)
    }

    @Test
    fun homeCardsShareTheCardSpec() {
        assertEquals(CARD_PADDING_DP, HOME_CARD_PADDING_DP, 0f)
        assertEquals(CARD_GAP_DP, HOME_CARD_SPACING_DP, 0f)
    }

    @Test
    fun sectionTitleIsThirteenSpSemiBoldNanumBarunGothic() {
        assertEquals(13, TITLE_SP)
        assertEquals(13f, SectionTitleStyle.fontSize.value, 0f)
        assertEquals(FontWeight.SemiBold, SectionTitleStyle.fontWeight)
        assertEquals(NanumBarunGothic, SectionTitleStyle.fontFamily)
    }

    @Test
    fun trashTabsUseTheHandoverSpec() {
        // 1차 탭 36dp·3등분, 1·2차 사이 2dp, 2차 영역 고정 32dp.
        assertEquals(36f, TRASH_PRIMARY_TAB_HEIGHT_DP, 0f)
        assertEquals(2f, TRASH_TAB_GAP_DP, 0f)
        assertEquals(32f, TRASH_SECONDARY_BAR_HEIGHT_DP, 0f)
        // 1차 13sp, 2차 12sp.
        assertEquals(13, TRASH_PRIMARY_TAB_SP)
        assertEquals(12, TRASH_SECONDARY_TAB_SP)
        // 선택 2dp Accent 밑줄, 미선택 0.5dp LineWarm 구분선.
        assertEquals(2f, TRASH_PRIMARY_UNDERLINE_DP, 0f)
        assertEquals(0.5f, TRASH_PRIMARY_DIVIDER_DP, 0f)
        // 2차 항목은 균등 분할하지 않고 20dp 간격으로 좌측부터 놓는다.
        assertEquals(20f, TRASH_SECONDARY_TAB_GAP_DP, 0f)
    }

    @Test
    fun selectionBarUsesTheV3Spec() {
        // 시안 v3: 높이 64dp, 곡률 12dp, 휴지통 복원:영구 삭제 ≈ 5.4 : 1.25
        assertEquals(64f, SELECTION_BAR_HEIGHT_DP, 0f)
        assertEquals(12f, SELECTION_BAR_CORNER_DP, 0f)
        assertEquals(5.4f, SELECTION_BAR_RESTORE_WEIGHT, 0f)
        assertEquals(1.25f, SELECTION_BAR_DELETE_WEIGHT, 0f)
    }

    @Test
    fun favoriteBadgeIsCoralHeartWithSubtleDarkShadow() {
        // 썸네일 우하단 즐겨찾기 배지: 흰 원 없이 20dp 코랄(#F28B7E) 하트 + alpha 0.5 그림자 1dp.
        assertEquals(20f, FAVORITE_BADGE_SIZE_DP, 0f)
        assertEquals(4f, FAVORITE_BADGE_CORNER_PADDING_DP, 0f)
        assertEquals(1f, FAVORITE_BADGE_SHADOW_OFFSET_DP, 0f)
        assertEquals(0.5f, FAVORITE_BADGE_SHADOW_ALPHA, 0f)
        assertTrue(FAVORITE_BADGE_SHADOW_ALPHA in 0.45f..0.55f)
        assertEquals(Color(0xFFF28B7E), FavoriteCoral)
        // 얇은 같은 색 stroke: 면채움을 해치지 않을 만큼 가늘다.
        assertTrue(FAVORITE_BADGE_FILL_STROKE <= 1f)
    }
}
