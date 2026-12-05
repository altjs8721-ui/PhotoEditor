package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 크게 보기에서 사진과 사진 정보(앨범명·해상도·용량)의 세로 배치를 확인한다.
 *
 * 정보 줄은 화면 맨 바닥이 아니라 사진 오른쪽 아래에 딱 붙는다. 그래서 사진이 그려지는 높이는
 * 화면 비율을 지키는 높이와 (영역 높이 - 정보 줄 높이) 중 작은 값이어야 한다.
 * (실제 화면 배치는 Compose가 하고, 여기서는 그 높이 계산만 순수 계산으로 고정한다.)
 */
class PhotoViewerLayoutTest {

    private val areaWidth = 411f
    private val areaHeight = 800f
    private val infoBlock = 52f

    @Test
    fun squarePhotoKeepsItsOwnHeightAndLeavesRoomBelowForInfo() {
        assertEquals(
            411f,
            photoDisplayHeightDp(areaWidth, areaHeight, 1080, 1080, infoBlock),
            0.01f
        )
    }

    @Test
    fun landscapePhotoUsesTheOriginalRatio() {
        // 4:3 가로 사진은 폭에 맞춰지므로 높이는 폭의 3/4.
        assertEquals(
            308.25f,
            photoDisplayHeightDp(areaWidth, areaHeight, 4000, 3000, infoBlock),
            0.01f
        )
    }

    @Test
    fun portraitPhotoUsesTheOriginalRatio() {
        // 3:4 세로 사진은 폭에 맞춰지므로 높이는 폭의 4/3.
        assertEquals(
            548f,
            photoDisplayHeightDp(areaWidth, areaHeight, 3024, 4032, infoBlock),
            0.01f
        )
    }

    @Test
    fun tallPhotoStopsAboveTheInfoBlockSoInfoIsNotPushedOffScreen() {
        // 9:16 사진은 폭에 맞추면 730.7dp다. 화면이 700dp로 낮으면 정보 줄 자리를 남긴 648dp까지만 쓴다.
        assertEquals(
            700f - infoBlock,
            photoDisplayHeightDp(areaWidth, 700f, 1080, 1920, infoBlock),
            0.01f
        )
    }

    @Test
    fun narrowButVeryTallPhotoNeverGoesNegative() {
        // 정보 줄보다 화면이 낮으면 사진 자리는 0이 되고 음수로 내려가지 않는다.
        assertEquals(
            0f,
            photoDisplayHeightDp(areaWidth, 40f, 1080, 1920, infoBlock),
            0.01f
        )
    }

    @Test
    fun unknownPhotoSizeFillsTheSpaceAboveTheInfoBlock() {
        // MediaStore에 해상도가 없어 아직 모를 때는 남은 자리를 다 쓴다(읽은 뒤 비율로 다시 잡힌다).
        assertEquals(
            areaHeight - infoBlock,
            photoDisplayHeightDp(areaWidth, areaHeight, 0, 0, infoBlock),
            0.01f
        )
    }

    @Test
    fun emptyAreaHasNoPhotoHeight() {
        assertEquals(0f, photoDisplayHeightDp(0f, areaHeight, 1080, 1080, infoBlock), 0.01f)
        assertEquals(0f, photoDisplayHeightDp(areaWidth, 0f, 1080, 1080, infoBlock), 0.01f)
    }
}
