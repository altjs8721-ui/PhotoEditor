package com.photoeditor.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.photoeditor.app.CARD_CORNER_DP

// 에디토리얼 팔레트(앱 화면과 같은 값). 따뜻한 오프화이트 배경 + 딥 올리브 포인트.
private val OliveInk = Color(0xFF262A24)
private val OliveMuted = Color(0xFF6E7368)
private val OliveAccent = Color(0xFF4A5D3F)
private val WarmCanvas = Color(0xFFF7F5F0)
private val WarmSurface = Color(0xFFFCFAF5)
private val WarmSurfaceVariant = Color(0xFFF0EDE3)
private val WarmLine = Color(0xFFE5E0D4)
private val SoftOlive = Color(0xFFEBEFE2)

/**
 * Material 기본 색(보라 계열)을 쓰지 않고, 앱 전체를 오프화이트·올리브로 통일한다.
 * 버튼·체크박스·탭·진행 표시·팝업처럼 Material3 컴포넌트가 그리는 색도 함께 바뀐다.
 */
private val LightColorScheme = lightColorScheme(
    primary = OliveAccent,
    onPrimary = Color.White,
    primaryContainer = SoftOlive,
    onPrimaryContainer = OliveInk,
    secondary = Color(0xFF5C6650),
    onSecondary = Color.White,
    secondaryContainer = SoftOlive,
    onSecondaryContainer = OliveInk,
    tertiary = Color(0xFF8C7A52),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF1EBDC),
    onTertiaryContainer = Color(0xFF332A15),
    background = WarmCanvas,
    onBackground = OliveInk,
    surface = WarmSurface,
    onSurface = OliveInk,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = OliveMuted,
    surfaceContainer = WarmSurface,
    surfaceContainerHigh = WarmSurface,
    surfaceContainerHighest = WarmSurfaceVariant,
    surfaceContainerLow = WarmCanvas,
    surfaceContainerLowest = Color.White,
    outline = WarmLine,
    outlineVariant = WarmLine,
    error = Color(0xFFC64B4B),
    onError = Color.White
)

/**
 * Material 기본 도형을 앱 카드 스펙(모서리 5dp)으로 통일한다.
 * 버튼·텍스트필드·팝업처럼 Material 컴포넌트가 스스로 그리는 도형도 같은 곡률을 쓴다.
 */
private val MinimalShapes = Shapes(
    extraSmall = RoundedCornerShape(CARD_CORNER_DP.dp),
    small = RoundedCornerShape(CARD_CORNER_DP.dp),
    medium = RoundedCornerShape(CARD_CORNER_DP.dp),
    large = RoundedCornerShape(CARD_CORNER_DP.dp),
    extraLarge = RoundedCornerShape(CARD_CORNER_DP.dp)
)

@Composable
fun PhotoEditorTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        shapes = MinimalShapes,
        content = content
    )
}
