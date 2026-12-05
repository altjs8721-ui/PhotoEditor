package com.photoeditor.app

import com.photoeditor.app.data.EditHistoryStore
import com.photoeditor.app.data.EditRecipeJson
import com.photoeditor.app.data.EditedPhotoEntity
import com.photoeditor.app.data.PhotoStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 편집 설정 JSON 직렬화와 DB 이력 기록의 순수 로직을 확인한다.
 *
 * (Room DAO·MediaStore는 안드로이드 기기/에뮬레이터가 필요한 부분이라 단위 테스트에서는 뺐다.
 *  여기서는 그 전 단계인 "어떤 문자열이 DB에 들어가고, 그것이 같은 EditState로 돌아오는가"를 고정한다.)
 */
class EditRecipeJsonTest {

    @Test
    fun defaultStateRoundTrip() {
        val state = EditState()
        val decoded = EditRecipeJson.decode(EditRecipeJson.encode(state))
        assertEquals(state, decoded)
    }

    @Test
    fun fullStateRoundTrip() {
        val state = EditState(
            rotation = -90,
            flipX = true,
            flipY = true,
            tiltDegrees = -12.5f,
            cropRatio = "16:9",
            cropCircle = true,
            cropX = 0.25f,
            cropY = -0.125f,
            cropScale = 1.75f,
            cropContentScale = 2.5f
        )
        assertEquals(state, EditRecipeJson.decode(EditRecipeJson.encode(state)))
    }

    @Test
    fun circleCropWithNullRatioRoundTrip() {
        val state = EditState(cropCircle = true, cropRatio = null, cropScale = 3f)
        val decoded = EditRecipeJson.decode(EditRecipeJson.encode(state))
        assertEquals(state, decoded)
        assertNull(decoded!!.cropRatio)
    }

    @Test
    fun cropRectRoundTrip() {
        val state = EditState(
            cropRatio = "자유",
            cropRect = CropRect(0.125f, 0.25f, 0.875f, 0.75f)
        )
        val decoded = EditRecipeJson.decode(EditRecipeJson.encode(state))
        assertEquals(state, decoded)
        assertEquals(CropRect(0.125f, 0.25f, 0.875f, 0.75f), decoded!!.cropRect)
    }

    @Test
    fun legacyRecipeWithoutCropRectDecodesAsNullBox() {
        // 예전 기록은 박스 키가 없다. 그때는 null로 두고 기존 중앙 프레임 식으로 읽는다.
        val decoded = EditRecipeJson.decode("{\"cropRatio\":\"3:4\",\"cropScale\":0.6}")
        assertNull(decoded!!.cropRect)
        assertEquals(0.6f, decoded.cropScale, 0.0001f)
    }

    @Test
    fun brokenCropRectFallsBackToNull() {
        // 네 값 중 하나가 없거나 뒤집혀 있으면 박스를 버리고 예전 방식으로 돌아간다.
        assertNull(
            EditRecipeJson.decode("{\"cropRectLeft\":0.2,\"cropRectTop\":0.2,\"cropRectRight\":0.8}")!!.cropRect
        )
        assertNull(
            EditRecipeJson.decode(
                "{\"cropRectLeft\":0.9,\"cropRectTop\":0.9,\"cropRectRight\":0.1,\"cropRectBottom\":0.1}"
            )!!.cropRect
        )
    }

    @Test
    fun encodedJsonHasStableKeysAndTypes() {
        val json = EditRecipeJson.encode(EditState(rotation = 90, cropRatio = "1:1"))
        // DB에 쌓이는 형식 자체를 고정한다. 키 이름을 바꾸면 기존 기록을 못 읽게 된다.
        listOf(
            "\"rotation\":90",
            "\"flipX\":false",
            "\"flipY\":false",
            "\"tiltDegrees\":0.0",
            "\"cropRatio\":\"1:1\"",
            "\"cropCircle\":false",
            "\"cropX\":",
            "\"cropY\":",
            "\"cropScale\":",
            "\"cropContentScale\":"
        ).forEach { fragment ->
            assertTrue("JSON에 $fragment 이(가) 있어야 합니다: $json", json.contains(fragment))
        }
        assertTrue(json.startsWith("{"))
        assertTrue(json.endsWith("}"))
    }

    @Test
    fun nullRatioIsWrittenAsJsonNull() {
        val json = EditRecipeJson.encode(EditState(cropRatio = null))
        assertTrue(json.contains("\"cropRatio\":null"))
    }

    @Test
    fun quotedRatioIsEscapedAndRestored() {
        val ratio = "custom \"wide\" \\ 2:1"
        val decoded = EditRecipeJson.decode(EditRecipeJson.encode(EditState(cropRatio = ratio)))
        assertEquals(ratio, decoded!!.cropRatio)
    }

    @Test
    fun brokenJsonReturnsNull() {
        assertNull(EditRecipeJson.decode(null))
        assertNull(EditRecipeJson.decode(""))
        assertNull(EditRecipeJson.decode("   "))
        assertNull(EditRecipeJson.decode("not json"))
        assertNull(EditRecipeJson.decode("{\"rotation\":}"))
        assertNull(EditRecipeJson.decode("{\"rotation\":90"))
        assertNull(EditRecipeJson.decode("[1,2,3]"))
    }

    @Test
    fun missingKeysFallBackToDefaults() {
        val decoded = EditRecipeJson.decode("{\"rotation\":180}")
        assertEquals(EditState(rotation = 180), decoded)
    }

    @Test
    fun unknownKeysAreIgnored() {
        val decoded = EditRecipeJson.decode("{\"rotation\":90,\"futureField\":\"x\",\"cropCircle\":true}")
        assertEquals(EditState(rotation = 90, cropCircle = true), decoded)
    }

    @Test
    fun whitespaceAndKeyOrderDoNotMatter() {
        val decoded = EditRecipeJson.decode(
            "{\n  \"cropCircle\" : true ,\n  \"rotation\" : 270 ,\n  \"cropRatio\" : \"4:3\"\n}"
        )
        assertEquals(EditState(rotation = 270, cropCircle = true, cropRatio = "4:3"), decoded)
    }

    @Test
    fun nonFiniteNumbersAreStoredAsZero() {
        val json = EditRecipeJson.encode(EditState(tiltDegrees = Float.NaN, cropScale = Float.POSITIVE_INFINITY))
        assertFalse(json.contains("NaN"))
        assertFalse(json.contains("Infinity"))
        val decoded = EditRecipeJson.decode(json)!!
        assertEquals(0f, decoded.tiltDegrees, 0f)
        assertEquals(0f, decoded.cropScale, 0f)
    }

    @Test
    fun statusValuesAreTheOnesStoredInDatabase() {
        // 상태 문자열은 DB에 그대로 들어가므로 값이 바뀌면 기존 기록 해석이 깨진다.
        assertEquals("ACTIVE", PhotoStatus.ACTIVE)
        assertEquals("TRASHED", PhotoStatus.TRASHED)
        assertEquals("DELETED", PhotoStatus.DELETED)
    }

    @Test
    fun newEditedPhotoRecordStartsActive() {
        val entity = EditedPhotoEntity(
            originalUri = "content://media/external/images/media/1",
            originalRelativePath = "DCIM/Camera/",
            originalDisplayName = "IMG_0001.jpg",
            originalDateTaken = 1_760_000_000_000L,
            originalSizeBytes = 4_000_000L,
            editedUri = "content://media/external/images/media/2",
            editedRelativePath = "Pictures/PhotoEditor/2026-12-05 부산/",
            editedDisplayName = "IMG_0001_edit01.jpg",
            editRecipeJson = EditRecipeJson.encode(EditState(rotation = 90)),
            createdAt = 1_760_000_100_000L,
            updatedAt = 1_760_000_100_000L
        )
        assertEquals(PhotoStatus.ACTIVE, entity.status)
        assertEquals(0L, entity.id)
    }

    @Test
    fun uriBatchesStayUnderSqliteVariableLimit() {
        val uris = (1..2000).map { "content://media/external/images/media/$it" }
        val batches = EditHistoryStore.chunkedBatches(uris)
        assertTrue(batches.all { it.size <= EditHistoryStore.MAX_URIS_PER_STATEMENT })
        assertEquals(uris, batches.flatten())
        assertTrue(EditHistoryStore.chunkedBatches(emptyList<String>()).isEmpty())
    }
}
