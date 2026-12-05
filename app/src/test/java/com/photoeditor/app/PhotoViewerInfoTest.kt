package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 크게 보기 뷰어 상단 정보 줄의 표시 규칙을 확인한다.
 * (실제 파일 읽기·MediaStore 조회는 기기 호출이라 단위 테스트에서 제외한다.)
 */
class PhotoViewerInfoTest {

    @Test
    fun resolutionAndSizeAreJoinedWithMiddleDot() {
        assertEquals("4000 × 3000 · 3.3 MB", photoInfoLabel(4000, 3000, 3_500_000L))
    }

    @Test
    fun kilobyteSizeKeepsOneDecimal() {
        assertEquals("1080 × 1920 · 500.0 KB", photoInfoLabel(1080, 1920, 512_000L))
    }

    @Test
    fun unknownSizeIsAnnouncedInsteadOfZero() {
        assertEquals("3968 × 2976 · 용량 확인 불가", photoInfoLabel(3968, 2976, 0L))
    }

    @Test
    fun unknownResolutionIsAnnouncedInsteadOfZero() {
        assertEquals("해상도 확인 불가 · 2.0 MB", photoInfoLabel(0, 0, 2_097_152L))
    }

    @Test
    fun allUnknownValuesAreAnnounced() {
        assertEquals("해상도 확인 불가 · 용량 확인 불가", photoInfoLabel(0, 0, 0L))
    }

    @Test
    fun negativeValuesAreTreatedAsUnknown() {
        assertEquals("해상도 확인 불가 · 용량 확인 불가", photoInfoLabel(-1, 100, -5L))
    }
}
