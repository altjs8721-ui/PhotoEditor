package com.photoeditor.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import com.photoeditor.app.NanumBarunGothic

/**
 * 앱 전체 기본 글꼴을 나눔바른고딕으로 통일한다.
 *
 * MaterialTheme은 이 Typography의 bodyLarge를 기본 글자 스타일(LocalTextStyle)로 내려 주므로,
 * 화면 코드에서 굳이 fontFamily를 적지 않은 글자도 모두 나눔바른고딕으로 그려진다.
 * 크기·줄 간격은 Material3 기본값을 그대로 두고 글꼴만 바꾼다(제목 크기는 화면별 스펙을 따른다).
 */
private val Base = Typography()

private fun TextStyle.withNanumBarunGothic(): TextStyle = copy(fontFamily = NanumBarunGothic)

val Typography = Base.copy(
    displayLarge = Base.displayLarge.withNanumBarunGothic(),
    displayMedium = Base.displayMedium.withNanumBarunGothic(),
    displaySmall = Base.displaySmall.withNanumBarunGothic(),
    headlineLarge = Base.headlineLarge.withNanumBarunGothic(),
    headlineMedium = Base.headlineMedium.withNanumBarunGothic(),
    headlineSmall = Base.headlineSmall.withNanumBarunGothic(),
    titleLarge = Base.titleLarge.withNanumBarunGothic(),
    titleMedium = Base.titleMedium.withNanumBarunGothic(),
    titleSmall = Base.titleSmall.withNanumBarunGothic(),
    bodyLarge = Base.bodyLarge.withNanumBarunGothic(),
    bodyMedium = Base.bodyMedium.withNanumBarunGothic(),
    bodySmall = Base.bodySmall.withNanumBarunGothic(),
    labelLarge = Base.labelLarge.withNanumBarunGothic(),
    labelMedium = Base.labelMedium.withNanumBarunGothic(),
    labelSmall = Base.labelSmall.withNanumBarunGothic()
)
