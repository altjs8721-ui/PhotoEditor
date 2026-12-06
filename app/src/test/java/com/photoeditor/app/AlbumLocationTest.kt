package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 앨범 추천 위치 칩의 순수 계산 규칙을 확인한다.
 * (Geocoder·EXIF 같은 기기/시스템 호출은 단위 테스트에서 제외한다.)
 */
class AlbumLocationTest {

    private fun place(
        countryCode: String? = "KR",
        countryName: String? = null,
        adminArea: String? = null,
        subAdminArea: String? = null,
        locality: String? = null
    ) = AlbumPlace(
        countryCode = countryCode,
        countryName = countryName,
        adminArea = adminArea,
        subAdminArea = subAdminArea,
        locality = locality
    )

    private fun names(labels: List<AlbumLocationLabel>): List<String> = labels.map { it.name }

    @Test
    fun domesticAlbumUsesTheNeighborhoodFirst() {
        assertEquals(
            listOf("구암동"),
            names(
                albumLocationLabels(
                    place(
                        countryName = "대한민국",
                        adminArea = "대구광역시",
                        subAdminArea = "북구",
                        locality = "구암동"
                    )
                )
            )
        )
    }

    @Test
    fun domesticAlbumFallsBackToProvince() {
        assertEquals(
            listOf("대구광역시"),
            names(albumLocationLabels(place(countryName = "대한민국", adminArea = "대구광역시")))
        )
    }

    @Test
    fun missingCountryCodeIsTreatedAsDomestic() {
        assertEquals(
            listOf("화롄시"),
            names(albumLocationLabels(place(countryCode = null, locality = "화롄시")))
        )
    }

    @Test
    fun overseasAlbumDropsVillagesAndKeepsCountryAndProvince() {
        // 대만 사진: 마을(Dahan Village)은 빼고 국가(대만)와 시/도(화롄현)만 남긴다.
        assertEquals(
            listOf("대만", "화롄현"),
            names(
                albumLocationLabels(
                    place(
                        countryCode = "TW",
                        countryName = "대만",
                        adminArea = "화롄현",
                        subAdminArea = "자오시",
                        locality = "Dahan Village"
                    )
                )
            )
        )
    }

    @Test
    fun overseasAlbumUsesSubAdminAreaOnlyWhenAdminAreaIsBlank() {
        assertEquals(
            listOf("일본", "도쿄도"),
            names(
                albumLocationLabels(
                    place(
                        countryCode = "JP",
                        countryName = "일본",
                        adminArea = null,
                        subAdminArea = "도쿄도",
                        locality = "신주쿠"
                    )
                )
            )
        )
    }

    @Test
    fun overseasAlbumDoesNotRepeatTheCountryAsAProvince() {
        assertEquals(
            listOf("싱가포르"),
            names(
                albumLocationLabels(
                    place(countryCode = "SG", countryName = "싱가포르", adminArea = "싱가포르")
                )
            )
        )
    }

    @Test
    fun overseasAlbumWithoutCountryOrProvinceShowsNoChip() {
        // 국가·시/도가 없고 마을 이름만 잡히면 칩을 띄우지 않는다.
        assertEquals(
            emptyList<String>(),
            names(
                albumLocationLabels(
                    place(
                        countryCode = "TW",
                        countryName = " ",
                        adminArea = "",
                        subAdminArea = null,
                        locality = "Wujie Township"
                    )
                )
            )
        )
    }

    @Test
    fun countryChipComesFirstThenRegionsByPhotoCount() {
        val buckets = listOf(
            listOf(AlbumLocationLabel("화롄현")) to 25,
            listOf(AlbumLocationLabel("대만", isCountry = true), AlbumLocationLabel("화롄현")) to 40,
            listOf(AlbumLocationLabel("이란현")) to 15
        )
        assertEquals(listOf("대만", "화롄현", "이란현"), aggregateAlbumLocationChips(buckets))
    }

    @Test
    fun sameRegionAcrossBucketsIsSummedUp() {
        val buckets = listOf(
            listOf(AlbumLocationLabel("대만", isCountry = true)) to 60,
            listOf(AlbumLocationLabel("화롄현")) to 40,
            listOf(AlbumLocationLabel("화롄현")) to 35,
            listOf(AlbumLocationLabel("타이베이시")) to 20
        )
        // 화롄현 75장이 타이베이시 20장보다 앞선다.
        assertEquals(listOf("대만", "화롄현", "타이베이시"), aggregateAlbumLocationChips(buckets))
    }

    @Test
    fun domesticChipsStayInPhotoCountOrder() {
        val buckets = listOf(
            listOf(AlbumLocationLabel("수성구")) to 3,
            listOf(AlbumLocationLabel("구암동")) to 10
        )
        assertEquals(listOf("구암동", "수성구"), aggregateAlbumLocationChips(buckets))
    }

    @Test
    fun emptyBucketsMakeNoChips() {
        assertEquals(emptyList<String>(), aggregateAlbumLocationChips(emptyList()))
    }
}
