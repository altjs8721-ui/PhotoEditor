package com.photoeditor.app

import com.photoeditor.app.data.EditRecipeJson
import com.photoeditor.app.data.MIME_JPEG
import com.photoeditor.app.data.MIME_PNG
import com.photoeditor.app.data.MIME_WEBP
import com.photoeditor.app.data.editFileExtension
import com.photoeditor.app.data.nextReeditAlbumName
import com.photoeditor.app.data.planReeditLoad
import com.photoeditor.app.data.reeditOutputMime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 편집 앨범 재편집의 순수 로직 확인.
 *
 * - 원본이 남아 있을 때 / 없을 때의 로딩 분기(기준 이미지·시작 상태·원본 손실 표시)
 * - 저장된 편집 설정(EditState)을 JSON으로 남겼다가 그대로 되살리는지
 * - 재편집 [저장]이 고를 출력 형식과 파일 확장자
 * - ThumbnailLoader 캐시 키(같은 URI로 내용이 바뀌었을 때 예전 썸네일을 지우는 규칙)
 *
 * (Room 조회·MediaStore 파일 교체는 안드로이드 런타임이 필요해 단위 테스트에서 제외한다.)
 */
class ReeditTest {

    private val edited = "content://media/external/images/media/200"
    private val original = "content://media/external/images/media/100"

    private val recipe = EditState(
        rotation = 90,
        flipX = true,
        tiltDegrees = -2.5f,
        cropRatio = "4:3",
        cropRect = CropRect(0.1f, 0.2f, 0.9f, 0.8f),
        photoScale = 1.4f,
        photoX = 0.05f,
        photoY = -0.02f
    )

    // ---- 로딩 분기 ----

    @Test
    fun originalStillThereOpensTheOriginalWithTheSavedRecipe() {
        val plan = planReeditLoad(
            editedUri = edited,
            recipeJson = EditRecipeJson.encode(recipe),
            originalUri = original,
            originalExists = true
        )

        // 원본 전체를 기준으로 열어야 이전에 잘랐던 영역도 다시 넓힐 수 있다.
        assertEquals(original, plan.sourceUri)
        assertEquals(recipe, plan.initialState)
        assertFalse(plan.isOriginalMissing)
        assertTrue(plan.hasHistory)
        assertEquals(edited, plan.editedUri)
    }

    @Test
    fun savedRecipeSurvivesTheJsonRoundTrip() {
        val restored = EditRecipeJson.decode(EditRecipeJson.encode(recipe))
        assertEquals(recipe, restored)
        // 재편집은 이 값 그대로 편집 화면을 열므로, 크롭 박스·확대·이동까지 같아야 한다.
        assertEquals(0.1f, restored!!.cropRect!!.left, 0.0001f)
        assertEquals(-2.5f, restored.tiltDegrees, 0.0001f)
        assertEquals(1.4f, restored.photoScale, 0.0001f)
    }

    @Test
    fun blankRecipeWithAnExistingOriginalStartsFromScratchButKeepsTheOriginal() {
        val plan = planReeditLoad(
            editedUri = edited,
            recipeJson = null,
            originalUri = original,
            originalExists = true
        )

        assertEquals(original, plan.sourceUri)
        assertEquals(EditState(), plan.initialState)
        assertFalse(plan.isOriginalMissing)
    }

    @Test
    fun brokenRecipeFallsBackToTheDefaultState() {
        val plan = planReeditLoad(
            editedUri = edited,
            recipeJson = "{rotation:",
            originalUri = original,
            originalExists = true
        )

        assertEquals(original, plan.sourceUri)
        assertEquals(EditState(), plan.initialState)
        assertFalse(plan.isOriginalMissing)
    }

    @Test
    fun missingOriginalOpensTheEditedCopyAtZeroDegrees() {
        val plan = planReeditLoad(
            editedUri = edited,
            recipeJson = EditRecipeJson.encode(recipe),
            originalUri = original,
            originalExists = false
        )

        // 이미 잘린 편집본에 예전 크롭을 또 적용하면 이중 크롭이 된다. 초기 상태에서 연다.
        assertEquals(edited, plan.sourceUri)
        assertEquals(EditState(), plan.initialState)
        assertTrue(plan.isOriginalMissing)
        assertTrue(plan.hasHistory)
    }

    @Test
    fun noHistoryRowIsTreatedAsLostOriginal() {
        val plan = planReeditLoad(editedUri = edited, recipeJson = null, originalUri = null, originalExists = false)

        assertEquals(edited, plan.sourceUri)
        assertEquals(EditState(), plan.initialState)
        assertTrue(plan.isOriginalMissing)
        assertFalse(plan.hasHistory)
    }

    @Test
    fun blankOriginalUriIsTreatedAsLostOriginal() {
        val plan = planReeditLoad(editedUri = edited, recipeJson = null, originalUri = "  ", originalExists = true)

        assertEquals(edited, plan.sourceUri)
        assertTrue(plan.isOriginalMissing)
        assertFalse(plan.hasHistory)
    }

    // ---- 저장 형식 ----

    @Test
    fun jpegEditStaysJpegUnlessACircleCropNeedsTransparency() {
        assertEquals(MIME_JPEG, reeditOutputMime("image/jpeg", cropCircle = false))
        assertEquals(MIME_PNG, reeditOutputMime("image/jpeg", cropCircle = true))
    }

    @Test
    fun pngAndWebpKeepTheirFormat() {
        assertEquals(MIME_PNG, reeditOutputMime("image/png", cropCircle = false))
        assertEquals(MIME_PNG, reeditOutputMime("IMAGE/PNG", cropCircle = true))
        assertEquals(MIME_WEBP, reeditOutputMime("image/webp", cropCircle = false))
        // WebP는 투명을 담을 수 있으니 원형 크롭에도 형식을 바꾸지 않는다.
        assertEquals(MIME_WEBP, reeditOutputMime("image/webp", cropCircle = true))
    }

    @Test
    fun unknownOrHeicFormatsFallBackToJpeg() {
        assertEquals(MIME_JPEG, reeditOutputMime(null, cropCircle = false))
        assertEquals(MIME_JPEG, reeditOutputMime("", cropCircle = false))
        assertEquals(MIME_JPEG, reeditOutputMime("image/heic", cropCircle = false))
    }

    @Test
    fun extensionFollowsTheMimeType() {
        assertEquals("jpg", editFileExtension(MIME_JPEG))
        assertEquals("png", editFileExtension(MIME_PNG))
        assertEquals("webp", editFileExtension(MIME_WEBP))
        assertEquals("jpg", editFileExtension("image/gif"))
    }

    // ---- 썸네일 캐시 무효화 ----

    @Test
    fun everyBucketOfTheEditedUriIsInvalidated() {
        val keys = ThumbnailCacheKeys.keysFor(edited)

        assertEquals(ThumbnailCacheKeys.SIZE_BUCKETS.size, keys.size)
        assertTrue(keys.all { ThumbnailCacheKeys.matches(it, edited) })
        // 버킷 값이 키 앞에 붙어 같은 URI라도 크기별로 따로 캐시된다는 것을 함께 고정한다.
        assertEquals("256|$edited", ThumbnailCacheKeys.key(edited, 256))
    }

    @Test
    fun keysOfOtherUrisAreNotTouched() {
        val other = "content://media/external/images/media/201"
        val keys = ThumbnailCacheKeys.keysFor(edited)

        assertTrue(keys.none { ThumbnailCacheKeys.matches(it, other) })
        // 접미사가 같은 다른 항목을 지우지 않는다.
        assertFalse(ThumbnailCacheKeys.matches(ThumbnailCacheKeys.key("$edited-2", 256), edited))
        // 빈 URI로는 아무 키도 지우지 않는다.
        assertFalse(ThumbnailCacheKeys.matches(ThumbnailCacheKeys.key(edited, 256), ""))
    }

    @Test
    fun requestedSizeIsRoundedUpToABucket() {
        assertEquals(128, ThumbnailCacheKeys.bucketFor(1))
        assertEquals(256, ThumbnailCacheKeys.bucketFor(256))
        assertEquals(384, ThumbnailCacheKeys.bucketFor(257))
        assertEquals(1024, ThumbnailCacheKeys.bucketFor(5000))
        assertEquals(ThumbnailCacheKeys.DEFAULT_BUCKET, ThumbnailCacheKeys.bucketFor(0))
    }

    // ---- 재편집 [새 앨범] 기본 이름 ----

    @Test
    fun reeditNewAlbumPrefillIsExistingAlbumNameWithUnderscoreOne() {
        // 기존 앨범 이름 입력 칸의 프리필: <기존 앨범명>_1
        assertEquals("20261205_1", nextReeditAlbumName("20261205", emptySet()))
    }

    @Test
    fun reeditNewAlbumPrefillSkipsExistingSuffixes() {
        assertEquals("20261205_2", nextReeditAlbumName("20261205", setOf("20261205_1")))
        assertEquals(
            "20261205_4",
            nextReeditAlbumName("20261205", setOf("20261205_1", "20261205_2", "20261205_3", "다른앨범"))
        )
        // 기존 앨범 이름 자체는 있어도 _1부터 센다(새 앨범이라 이름이 겹치지 않는다).
        assertEquals("부산_1", nextReeditAlbumName("부산", setOf("부산")))
    }
}
