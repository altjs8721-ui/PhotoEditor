package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

/**
 * 용량 조절의 순수 계산(목표 배분·품질 탐색·해상도 단계·복사 폴더 이름)을 확인한다.
 * 실제 파일 인코딩과 MediaStore 교체는 기기에서만 확인할 수 있어 단위 테스트에서 제외한다.
 */
class PhotoCompressionTest {

    private val mb = 1024L * 1024L

    // ---- 목표 용량 배분(전체 합계 기준) ----

    @Test
    fun megabytesToBytesUsesBinaryMegabytes() {
        assertEquals(1_048_576L, megabytesToBytes(1.0))
        assertEquals(20_971_520L, megabytesToBytes(20.0))
        assertEquals(524_288L, megabytesToBytes(0.5))
        assertEquals(0L, megabytesToBytes(0.0))
    }

    @Test
    fun totalAllocationLeavesEverythingWhenAlreadyUnderTarget() {
        val sizes = listOf(1 * mb, 2 * mb, 300_000L)
        val result = allocateTotalTargets(sizes, 10 * mb)
        assertEquals(sizes, result.targets)
        assertTrue(!result.floorApplied)
    }

    @Test
    fun totalAllocationSplitsProportionallySoSumFitsTarget() {
        // 12장 48MB → 20MB. 큰 사진일수록 더 많이 줄어야 한다.
        val sizes = listOf(8 * mb, 6 * mb, 5 * mb, 4 * mb, 3 * mb, 3 * mb, 4 * mb, 5 * mb, 4 * mb, 3 * mb, 2 * mb, 1 * mb)
        val target = 20 * mb
        val result = allocateTotalTargets(sizes, target)
        assertEquals(sizes.size, result.targets.size)
        assertTrue("합계가 목표를 넘었습니다: ${result.targets.sum()}", result.targets.sum() <= target)
        assertTrue(!result.floorApplied)
        result.targets.forEachIndexed { index, value ->
            assertTrue("현재 크기보다 커졌습니다", value <= sizes[index])
            assertTrue("목표가 최소값보다 작습니다", value >= MIN_PHOTO_TARGET_BYTES)
        }
        // 크기 순서대로 배분되므로 가장 큰 사진의 목표가 가장 크다.
        assertTrue(result.targets[0] > result.targets[11])
    }

    @Test
    fun totalAllocationKeepsVerySmallPhotosUntouched() {
        // 10KB 사진은 자기 몫보다 작으므로 그대로 두고, 10MB 사진만 남은 예산으로 줄인다.
        val sizes = listOf(10_000L, 10 * mb)
        val result = allocateTotalTargets(sizes, 5 * mb)
        assertEquals(10_000L, result.targets[0])
        assertTrue(result.targets[1] <= 5 * mb)
        assertTrue(result.targets.sum() <= 5 * mb)
    }

    @Test
    fun totalAllocationHitsTargetExactlyWhenBudgetAllows() {
        // 정수 내림으로 남는 바이트는 큰 사진에 더해져 목표를 꽉 채운다.
        val result = allocateTotalTargets(listOf(3 * mb, 3 * mb, 3 * mb), 4 * mb)
        assertEquals(4 * mb, result.targets.sum())
    }

    @Test
    fun totalAllocationFloorsWhenTargetIsImpossible() {
        // 100장을 1MB로 줄이면 한 장에 10KB 남짓이라 최소 목표(20KB)로 올린다.
        val sizes = List(100) { 1 * mb }
        val result = allocateTotalTargets(sizes, 1 * mb)
        assertTrue(result.floorApplied)
        assertTrue(result.targets.all { it == MIN_PHOTO_TARGET_BYTES })
        assertTrue(result.targets.sum() > 1 * mb)
    }

    @Test
    fun totalAllocationHandlesEmptyInput() {
        assertEquals(emptyList<Long>(), allocateTotalTargets(emptyList(), 5 * mb).targets)
    }

    // ---- 품질 이진 탐색 + 해상도 축소 ----

    @Test
    fun scaleStepsStartAtDecodeLimitAndGoDownToMinimum() {
        val steps = scaleStepsFor(4000, 3000)
        assertEquals(DECODE_MAX_LONG_EDGE, steps.first())
        assertEquals(steps.sortedDescending(), steps)
        assertEquals(steps.distinct(), steps)
        assertTrue(steps.all { it >= COMPRESS_MIN_LONG_EDGE })
        assertTrue(steps.size > 3)
    }

    @Test
    fun scaleStepsKeepSmallPhotosAtTheirOwnSize() {
        assertEquals(listOf(800, 680), scaleStepsFor(800, 600))
        assertEquals(listOf(500), scaleStepsFor(500, 400))
    }

    @Test
    fun sampleSizeHalvesLongEdgeUntilItFitsDecodeLimit() {
        assertEquals(1, sampleSizeFor(1200, 900))
        assertEquals(2, sampleSizeFor(4000, 3000))
        assertEquals(4, sampleSizeFor(8000, 6000))
        assertTrue(max(8000, 6000) / sampleSizeFor(8000, 6000) <= DECODE_MAX_LONG_EDGE)
    }

    @Test
    fun fitWithinTargetUsesHighestQualityAtFullResolution() {
        // q92·2560px = 약 6.0MB. 목표 7MB면 품질을 낮출 이유가 없다.
        val result = fitWithinTarget(7 * mb, 4000, 3000, fakeEncoder())
        assertEquals(JPEG_QUALITY_MAX, result?.quality)
        assertEquals(DECODE_MAX_LONG_EDGE, result?.longEdge)
    }

    @Test
    fun fitWithinTargetFindsHighestQualityThatFits() {
        val target = 3 * mb
        val encoder = fakeEncoder()
        val result = fitWithinTarget(target, 4000, 3000, encoder)!!
        assertTrue(result.quality in JPEG_QUALITY_MIN..JPEG_QUALITY_MAX)
        assertTrue(result.bytes.size <= target)
        // 한 단계 높은 품질은 목표를 넘어야 "가장 높은 품질"이다.
        val higher = encoder(result.quality + 1, result.longEdge)!!
        assertTrue(higher.bytes.size > target)
    }

    @Test
    fun fitWithinTargetLowersResolutionWhenQualityAloneIsNotEnough() {
        val target = 700_000L
        val result = fitWithinTarget(target, 4000, 3000, fakeEncoder())!!
        assertTrue(result.longEdge < DECODE_MAX_LONG_EDGE)
        assertTrue(result.quality in JPEG_QUALITY_MIN..JPEG_QUALITY_MAX)
        assertTrue(result.bytes.size <= target)
    }

    @Test
    fun fitWithinTargetReturnsNullWhenNothingFits() {
        val alwaysBig = { quality: Int, longEdge: Int ->
            EncodedImage(quality, longEdge, ByteArray(100_001))
        }
        assertNull(fitWithinTarget(100_000L, 4000, 3000, alwaysBig))
    }

    @Test
    fun fitWithinTargetStopsWhenEncoderFails() {
        var calls = 0
        val failing = { quality: Int, longEdge: Int ->
            calls++
            null
        }
        assertNull(fitWithinTarget(1 * mb, 4000, 3000, failing))
        assertEquals(1, calls)
    }

    @Test
    fun fitWithinTargetRejectsNonPositiveTarget() {
        assertNull(fitWithinTarget(0L, 4000, 3000, fakeEncoder()))
    }

    /** 품질과 해상도에 비례해 커지는 가짜 JPEG 인코더(품질 1당 장변²의 1/100 바이트). */
    private fun fakeEncoder(): (Int, Int) -> EncodedImage? = { quality, longEdge ->
        val bytes = (quality.toLong() * longEdge * longEdge / 100).toInt().coerceAtLeast(1)
        EncodedImage(quality, longEdge, ByteArray(bytes))
    }

    // ---- 복사 폴더 이름 ----

    @Test
    fun copyNameKeepsOriginalWhenFree() {
        assertEquals("여행", uniqueAlbumCopyName("여행", emptySet()))
    }

    @Test
    fun copyNameAddsSuffixWhenFolderExists() {
        assertEquals("여행_2", uniqueAlbumCopyName("여행", setOf("여행")))
        assertEquals("여행_3", uniqueAlbumCopyName("여행", setOf("여행", "여행_2")))
        // 이미지가 들어 있지 않은 빈 폴더 이름도 겹치면 피한다.
        assertEquals("여행_2", uniqueAlbumCopyName("여행", setOf("쇼핑", "여행")))
    }

    @Test
    fun copyNameCleansForbiddenCharactersAndFallsBackToDefault() {
        assertEquals("ab", uniqueAlbumCopyName("a/b", emptySet()))
        assertEquals("용량 조절", uniqueAlbumCopyName("   ", emptySet()))
    }

    // ---- 복사 대상 폴더 경로(편집 앨범 통째 복사·선별 복사 공통) ----

    @Test
    fun resizeTargetPathUsesAlbumNameWithResizeSuffixUnderUploadFolder() {
        // 삼성 갤러리가 경로만 다른 같은 이름 폴더를 합쳐 보이지 않게 `<앨범명>_용량조절`로 만든다.
        assertEquals(
            "Pictures/PhotoEditor/Upload/여행_용량조절/",
            nextResizeTargetPath("여행", mutableSetOf())
        )
        assertEquals("여행_용량조절", resizeAlbumFolderBase("여행"))
    }

    @Test
    fun resizeTargetPathAvoidsExistingFoldersAndRegistersUsedName() {
        val taken = mutableSetOf("여행_용량조절")
        assertEquals("Pictures/PhotoEditor/Upload/여행_용량조절_2/", nextResizeTargetPath("여행", taken))
        // 같은 묶음에서 다시 같은 앨범을 복사해도 이미 쓴 이름을 피한다.
        assertEquals("Pictures/PhotoEditor/Upload/여행_용량조절_3/", nextResizeTargetPath("여행", taken))
        // 앨범 여러 개를 한 번에 복사하면 각자 이름의 폴더를 쓴다.
        assertEquals("Pictures/PhotoEditor/Upload/쇼핑_용량조절/", nextResizeTargetPath("쇼핑", taken))
    }

    @Test
    fun resizeTargetPathDoesNotDoubleTheSuffix() {
        assertEquals("여행_용량조절", resizeAlbumFolderBase("여행_용량조절"))
        assertEquals(
            "Pictures/PhotoEditor/Upload/여행_용량조절/",
            nextResizeTargetPath("여행_용량조절", mutableSetOf())
        )
    }

    @Test
    fun resizeTargetPathCleansNameAndFallsBackToDefault() {
        assertEquals(
            "Pictures/PhotoEditor/Upload/용량 조절/",
            nextResizeTargetPath("   ", mutableSetOf())
        )
        assertEquals("Pictures/PhotoEditor/Upload/ab_용량조절/", nextResizeTargetPath("a/b", mutableSetOf()))
    }
}
