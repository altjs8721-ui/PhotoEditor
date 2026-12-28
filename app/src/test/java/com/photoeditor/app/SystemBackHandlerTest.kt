package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 시스템 뒤로가기 등록 방식(SDK별 분기)과 매니페스트 설정을 고정한다.
 *
 * 한동안 개별 사진 크게 보기(뷰어)에서 3버튼 내비게이션 `◁`를 눌러도 화면이 닫히지 않았다.
 * 원인은 두 가지였다.
 * 1) `AndroidManifest.xml`의 `enableOnBackInvokedCallback="false"` — targetSdk 36+ 기기에서
 *    시스템이 뒤로가기를 OnBackInvokedDispatcher로 보내는데, 이 값이 콜백 등록을 막았다.
 * 2) androidx.activity-compose 1.13.0의 Compose `BackHandler`가 API 34+에서
 *    `OnBackAnimationCallback`을 등록하는데, 진행(progress) 이벤트가 없는 3버튼 `◁`에서는
 *    시스템이 `onBackInvoked()`를 건너뛴다. 그래서 일반 `OnBackInvokedCallback`을 직접 등록한다.
 */
class SystemBackHandlerTest {

    @Test
    fun api33AndAboveRegistersPlainPlatformCallback() {
        // Android 13(API 33) 이상 + 활성 상태 → 플랫폼 OnBackInvokedCallback 직접 등록.
        assertEquals(
            SystemBackMode.PLATFORM_ON_BACK_INVOKED,
            systemBackMode(sdkInt = 33, enabled = true, hasHostActivity = true)
        )
        assertEquals(
            SystemBackMode.PLATFORM_ON_BACK_INVOKED,
            systemBackMode(sdkInt = 36, enabled = true, hasHostActivity = true)
        )
        assertEquals(
            SystemBackMode.PLATFORM_ON_BACK_INVOKED,
            systemBackMode(sdkInt = 37, enabled = true, hasHostActivity = true)
        )
    }

    @Test
    fun api32AndBelowUsesLegacyOnBackPressedPath() {
        // Android 12 이하에는 OnBackInvokedDispatcher가 없으므로 예전 BackHandler를 쓴다.
        assertEquals(
            SystemBackMode.LEGACY_BACK_HANDLER,
            systemBackMode(sdkInt = 29, enabled = true, hasHostActivity = true)
        )
        assertEquals(
            SystemBackMode.LEGACY_BACK_HANDLER,
            systemBackMode(sdkInt = 32, enabled = true, hasHostActivity = true)
        )
    }

    @Test
    fun disabledHandlerRegistersNothing() {
        // 홈 화면처럼 가로챌 것이 없을 때는 등록하지 않는다(시스템 기본 뒤로가기/홈 애니메이션에 맡김).
        for (sdk in listOf(29, 32, 33, 36, 37)) {
            assertEquals(
                SystemBackMode.NONE,
                systemBackMode(sdkInt = sdk, enabled = false, hasHostActivity = true)
            )
        }
    }

    @Test
    fun api33AndAboveWithoutActivityFallsBackToNothing() {
        // 호스트 Activity를 못 찾으면 OnBackInvokedDispatcher를 등록할 수 없다.
        assertEquals(
            SystemBackMode.NONE,
            systemBackMode(sdkInt = 36, enabled = true, hasHostActivity = false)
        )
    }

    @Test
    fun manifestEnablesOnBackInvokedCallback() {
        // enableOnBackInvokedCallback="false"면 targetSdk 36+에서 뒤로가기 콜백이 시스템에 등록되지 않는다.
        val manifest = manifestFile().readText()
        assertTrue(
            "AndroidManifest.xml에 android:enableOnBackInvokedCallback=\"true\"가 있어야 한다",
            Regex("""android:enableOnBackInvokedCallback\s*=\s*"true"""").containsMatchIn(manifest)
        )
        assertFalse(
            "AndroidManifest.xml에 enableOnBackInvokedCallback=\"false\"가 남아 있으면 안 된다",
            Regex("""android:enableOnBackInvokedCallback\s*=\s*"false"""").containsMatchIn(manifest)
        )
    }

    @Test
    fun productionSourcesDoNotRegisterOnBackAnimationCallback() {
        // 3버튼 뒤로가기에서 시스템이 완료를 건너뛰는 OnBackAnimationCallback을 앱이 직접 쓰지 않는다.
        // (Compose BackHandler는 API 32 이하에서만 쓰도록 SystemBackHandler 안에 가둔다.)
        val mainSources = File(sourceDir(), "com/photoeditor/app")
            .listFiles { file -> file.isFile && file.extension == "kt" }
            .orEmpty()
        val forbidden = Regex("""OnBackAnimationCallback\s*[({]""")
        val offenders = mainSources.filter { forbidden.containsMatchIn(it.readText()) }
        assertTrue(
            "OnBackAnimationCallback을 등록하는 파일: ${offenders.map { it.name }}",
            offenders.isEmpty()
        )
    }

    private fun sourceDir(): File =
        sequenceOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("app/src/main을 찾을 수 없습니다: ${File(".").absolutePath}")

    private fun manifestFile(): File =
        sequenceOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.isFile }
            ?: error("AndroidManifest.xml을 찾을 수 없습니다: ${File(".").absolutePath}")
}
