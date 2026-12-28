package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 같은 물리적 뒤로가기 한 번이 두 경로로 중복 도착해도 한 단계만 진행하도록 막는 문.
 *
 * 2026-12-28 실기기 영상(PhotoEditor 10bac7c): 사진 뷰어(`4 / 128`)에서 3버튼 `◁`를 두 번 눌렀는데
 * 첫 번째는 아무 변화가 없고 두 번째에 뷰어를 닫으면서 앨범 사진 목록을 통째로 건너뛰고
 * `편집한 사진`(앨범 목록)으로 튀었다. Android 16은 `◁` 한 번을 앱 콜백에 두 번 전달한다
 * (`ViewRootImpl.doOnBackKeyEvent`가 ACTION_UP에서 onBackInvoked를 부른 뒤에도 이벤트를
 * cancel만 하고 다음 단계로 FORWARD). 콜백이 \"현재 상태를 보고 다음 한 단계\"를 정하면
 * 첫 번째 호출로 뷰어를 닫고, 이어서 들어온 두 번째 호출이 이미 닫힌 상태를 보고
 * 앨범 목록 나가기까지 실행한다. 그래서 한 입력의 중복 도착을 시간 창으로 합친다.
 */
class BackPressGateTest {

    @Test
    fun firstPressIsAccepted() {
        val gate = BackPressGate(minIntervalMs = 400, clockMs = { 1_000L })
        assertTrue(gate.tryEnter())
    }

    @Test
    fun duplicateDeliveryOfOnePressIsDropped() {
        // 같은 누름의 두 경로(누름·뗌)가 수십~수백 ms 안에 도착한다.
        var now = 5_000L
        val gate = BackPressGate(minIntervalMs = 400, clockMs = { now })
        assertTrue("첫 도착은 처리한다", gate.tryEnter())
        assertFalse("같은 누름의 두 번째 도착은 버린다", gate.tryEnter())
        now += 150L
        assertFalse(gate.tryEnter())
        now += 249L // 누른 지 399ms — 아직 같은 입력 창
        assertFalse(gate.tryEnter())
    }

    @Test
    fun pressIsAcceptedAgainAfterTheWindow() {
        var now = 10_000L
        val gate = BackPressGate(minIntervalMs = 400, clockMs = { now })
        assertTrue(gate.tryEnter())
        now += 400L
        assertTrue("400ms가 지나면 새 누름으로 받는다", gate.tryEnter())
        now += 1_000L
        assertTrue(gate.tryEnter())
    }

    @Test
    fun viewerCloseThenQuickSecondTapStillCountsAsNewPress() {
        // 뷰어 닫기(1단계) 뒤 사용자가 한참 있다 다시 누른 경우(영상에서는 2.6초 뒤)는
        // 새 누름이므로 다음 단계(앨범 목록 나가기)로 넘어가야 한다.
        var now = 3_580L
        val gate = BackPressGate(minIntervalMs = 400, clockMs = { now })
        assertTrue(gate.tryEnter())
        now = 6_170L
        assertTrue(gate.tryEnter())
    }

    @Test
    fun resetClearsTheLastAcceptedTime() {
        var now = 20_000L
        val gate = BackPressGate(minIntervalMs = 400, clockMs = { now })
        assertTrue(gate.tryEnter())
        assertFalse(gate.tryEnter())
        gate.reset()
        assertTrue(gate.tryEnter())
    }

    @Test
    fun defaultWindowCoversAWholeTap() {
        assertEquals(400L, BackPressGate.DEFAULT_MIN_INTERVAL_MS)
    }

    @Test
    fun backInvocationGoesThroughTheGateAndFlushesComposeState() {
        // SystemBackHandler는 뒤로가기를 BackPressGate를 거쳐 실행하고, 상태를 바꾼 뒤
        // Snapshot.sendApplyNotifications()로 즉시 반영을 알린다.
        // PLATFORM 경로는 콜백 안에서 바로 실행하지 않고 schedulePlatformBack(게이트)으로
        // 메인 Looper의 다음 UI 메시지에 넘긴다(입력 단계 밖에서 상태 변경 + 다음 프레임 요청).
        val script = SystemBackHandlerSources.combined()
        assertTrue(
            "PLATFORM 경로가 schedulePlatformBack(게이트)을 거쳐야 한다",
            Regex("""OnBackInvokedCallback\s*\{[^}]*schedulePlatformBack\(""").containsMatchIn(script)
        )
        assertTrue(
            "PLATFORM 경로가 전역 게이트(systemBackPressGate)를 넘겨야 한다",
            Regex("""schedulePlatformBack\(\s*gate\s*=\s*systemBackPressGate""").containsMatchIn(script)
        )
        assertTrue(
            "schedulePlatformBack이 게이트를 확인해야 한다",
            Regex("""if\s*\(!gate\.tryEnter\(\)\)""").containsMatchIn(script)
        )
        assertTrue(
            "상태 변경 뒤 Snapshot.sendApplyNotifications()를 불러야 한다",
            script.contains("Snapshot.sendApplyNotifications()")
        )
    }

    @Test
    fun viewerOwnsItsBackAndOnlyClosesItself() {
        // 뷰어가 떠 있는 동안에는 화면 핸들러가 꺼지고, 뷰어의 핸들러는 onClose()만 부른다.
        // → 같은 입력이 두 번 들어와도 뷰어만 닫히고 앨범 목록 나가기까지 실행되지 않는다.
        val main = MainActivitySources.text()
        assertTrue(
            "화면 핸들러는 뷰어가 떠 있는 동안 꺼져 있어야 한다",
            main.contains("SystemBackHandler(enabled = !inEditor && !showAlbumPhotoViewer && screen != \"home\")")
        )
        val viewerBlock = main.substringAfter("private fun AlbumPhotoViewer(")
            .substringBefore("// 비율 카드의 항목 이름")
        assertTrue(
            "AlbumPhotoViewer가 자기 SystemBackHandler를 가져야 한다",
            Regex("""SystemBackHandler\(enabled = true\)\s*\{[^}]*onClose\(\)""").containsMatchIn(viewerBlock)
        )
        val viewerHandler = Regex("""SystemBackHandler\(enabled = true\)\s*\{[^}]*}""").find(viewerBlock)?.value
            ?: error("AlbumPhotoViewer 안에서 SystemBackHandler를 찾지 못했습니다")
        assertTrue("뷰어의 뒤로가기 핸들러는 onClose()만 불러야 한다", viewerHandler.contains("onClose()"))
        assertFalse(
            "뷰어의 뒤로가기 핸들러가 화면(screen)을 다른 화면으로 바꾸면 안 된다",
            Regex("""screen\s*=\s*["a-z]""").containsMatchIn(viewerHandler)
        )
        assertFalse(
            "뷰어의 뒤로가기 핸들러가 screenAfterBack을 부르면 안 된다",
            viewerHandler.contains("screenAfterBack")
        )
    }
}

private object SystemBackHandlerSources {
    fun combined(): String = sourceFile("SystemBackHandler.kt").readText()
}

private object MainActivitySources {
    fun text(): String = sourceFile("MainActivity.kt").readText()
}

private fun sourceFile(name: String): File =
    sequenceOf(
        File("src/main/java/com/photoeditor/app", name),
        File("app/src/main/java/com/photoeditor/app", name)
    ).firstOrNull { it.isFile }
        ?: error("$name 소스를 찾을 수 없습니다: ${File(".").absolutePath}")
