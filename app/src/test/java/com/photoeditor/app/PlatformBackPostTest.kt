package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * API 36 실기기에서 확인된 문제와 수정을 고정한다.
 *
 * 진단판(`diag-back`)은 `OnBackInvokedCallback` 안에서 진단용 Compose 상태를 함께 바꿔서 동작했지만,
 * 정상판(`2cb4625`)은 콜백 안에서 `showAlbumPhotoViewer = false` 상태만 바꾸고 끝나
 * 화면이 다음 입력까지 갱신되지 않았다. `OnBackInvokedCallback.onBackInvoked()`는
 * 플랫폼 입력 단계(`NativePreImeInputStage`) 안에서 동기 호출되기 때문이다.
 *
 * 그래서 플랫폼 콜백은
 * 1. 같은 입력의 중복 도달을 게이트로 거른 뒤,
 * 2. 실제 상태 변경을 메인 Looper의 다음 일반 UI 메시지(`Handler(Looper.getMainLooper()).post`)로 넘겨
 *    입력 단계 밖에서 실행하고,
 * 3. 상태를 바꾼 직후 `Snapshot.sendApplyNotifications()`와 `decorView.postInvalidateOnAnimation()`으로
 *    다음 VSync 프레임에 반드시 리컴포지션·다시 그리기가 일어나게 한다.
 */
class PlatformBackPostTest {

    @Test
    fun acceptedPressRunsOnNextMainMessageNotInsideCallback() {
        var now = 1_000L
        val gate = BackPressGate(minIntervalMs = 400L, clockMs = { now })
        val events = mutableListOf<String>()
        val queued = mutableListOf<() -> Unit>()
        val accepted = schedulePlatformBack(
            gate = gate,
            post = { block ->
                events += "post"
                queued += block
            },
            onBack = { events += "onBack" },
            afterStateChange = { events += "flush" }
        )
        assertTrue("첫 뒤로가기는 받아야 한다", accepted)
        assertEquals("콜백 안에서는 상태를 바꾸지 않고 post만 해야 한다", listOf("post"), events)
        assertEquals("예약된 UI 메시지는 정확히 1개여야 한다", 1, queued.size)

        queued.removeAt(0).invoke()
        assertEquals(
            "post된 메시지가 상태를 바꾸고 이어서 프레임 갱신을 요청해야 한다",
            listOf("post", "onBack", "flush"),
            events
        )
    }

    @Test
    fun duplicateDeliveryWithinWindowNeverPostsTwice() {
        var now = 5_000L
        val gate = BackPressGate(minIntervalMs = 400L, clockMs = { now })
        val queued = mutableListOf<() -> Unit>()
        val post: (() -> Unit) -> Unit = { block -> queued += block }

        assertTrue(schedulePlatformBack(gate, post, { }, { }))
        now += 80L
        assertFalse("같은 누름의 두 번째 도달은 post조차 하지 않는다", schedulePlatformBack(gate, post, { }, { }))
        now += 319L // 399ms — 아직 같은 입력 창
        assertFalse(schedulePlatformBack(gate, post, { }, { }))
        assertEquals("실행 예약은 한 번뿐이어야 한다", 1, queued.size)
    }

    @Test
    fun newPressAfterWindowIsScheduledAgain() {
        var now = 10_000L
        val gate = BackPressGate(minIntervalMs = 400L, clockMs = { now })
        val queued = mutableListOf<() -> Unit>()
        val post: (() -> Unit) -> Unit = { block -> queued += block }

        assertTrue(schedulePlatformBack(gate, post, { }, { }))
        now += 2_600L // 영상에서 두 번째로 누른 간격
        assertTrue("400ms가 지난 새 누름은 다시 예약한다", schedulePlatformBack(gate, post, { }, { }))
        assertEquals(2, queued.size)
    }

    @Test
    fun frameRequestRunsEvenIfBackActionThrows() {
        var now = 20_000L
        val gate = BackPressGate(minIntervalMs = 400L, clockMs = { now })
        val queued = mutableListOf<() -> Unit>()
        var flushed = false
        assertTrue(
            schedulePlatformBack(
                gate = gate,
                post = { block -> queued += block },
                onBack = { error("일부러 낸 오류") },
                afterStateChange = { flushed = true }
            )
        )
        val thrown = runCatching { queued.removeAt(0).invoke() }.exceptionOrNull()
        assertTrue("onBack의 예외는 그대로 전파된다", thrown != null)
        assertTrue("상태 변경이 실패해도 다음 프레임 요청은 해야 한다", flushed)
    }

    @Test
    fun platformCallbackPostsToMainLooperAndRequestsNextFrame() {
        val script = sourceFile("SystemBackHandler.kt").readText()
        assertTrue(
            "플랫폼 콜백은 메인 Looper Handler로 넘겨야 한다",
            Regex("""Handler\(\s*Looper\.getMainLooper\(\)\s*\)""").containsMatchIn(script)
        )
        assertTrue(
            "메인 Looper로 post해야 한다",
            Regex("""mainHandler\.post\(""").containsMatchIn(script)
        )
        assertTrue(
            "상태 변경 뒤 Snapshot.sendApplyNotifications()를 불러야 한다",
            script.contains("Snapshot.sendApplyNotifications()")
        )
        assertTrue(
            "상태 변경 뒤 decorView.postInvalidateOnAnimation()으로 다음 VSync 다시 그리기를 요청해야 한다",
            Regex("""decorView\?\.postInvalidateOnAnimation\(\)""").containsMatchIn(script)
        )
        assertFalse(
            "플랫폼 콜백이 입력 단계 안에서 곧바로 invokeBackOnce를 부르면 안 된다",
            Regex("""OnBackInvokedCallback\s*\{\s*invokeBackOnce""").containsMatchIn(script)
        )
        assertFalse(
            "OnBackInvokedCallback 안에서 onBack()을 직접 부르면 안 된다",
            Regex("""OnBackInvokedCallback\s*\{[^}]*\bonBack\(\)""").containsMatchIn(script)
        )
    }

    @Test
    fun debugDiagnosticOverlayIsNotInProductionSources() {
        // diag-back(bbcf1c5)의 검은 진단 오버레이·진단 버퍼는 정상판에 남기지 않는다.
        val dir = sequenceOf(
            File("src/main/java/com/photoeditor/app"),
            File("app/src/main/java/com/photoeditor/app")
        ).firstOrNull { it.isDirectory } ?: error("app/src/main/java/com/photoeditor/app을 찾을 수 없습니다")
        val forbidden = Regex("""BackDiag|PE diag|BackDiagOverlay""")
        val offenders = dir.listFiles { file -> file.isFile && file.extension == "kt" }
            .orEmpty()
            .filter { forbidden.containsMatchIn(it.readText()) }
        assertTrue("진단 코드가 남은 파일: ${offenders.map { it.name }}", offenders.isEmpty())
    }

    private fun sourceFile(name: String): File =
        sequenceOf(
            File("src/main/java/com/photoeditor/app", name),
            File("app/src/main/java/com/photoeditor/app", name)
        ).firstOrNull { it.isFile }
            ?: error("$name 소스를 찾을 수 없습니다: ${File(".").absolutePath}")
}
