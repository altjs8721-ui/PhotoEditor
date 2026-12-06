package com.photoeditor.app

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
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
}
