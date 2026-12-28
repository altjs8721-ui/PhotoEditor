package com.photoeditor.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalContext

/**
 * 시스템 뒤로가기(3버튼 내비게이션 `◁` · 제스처)를 받는 방식.
 *
 * 예전에는 Compose `BackHandler`(androidx.activity-compose 1.13.0)에 맡겼는데, 이 라이브러리는
 * 내부적으로 NavigationEventDispatcher를 거쳐 API 34+ 에서 **`OnBackAnimationCallback`**을
 * 시스템에 등록한다. 그런데 AOSP `WindowOnBackInvokedDispatcher.onBackInvoked()`는
 * `callback instanceof OnBackAnimationCallback && !isBackAnimationInProgress()`이면
 * `onBackInvoked()`를 로그만 남기고 건너뛴다("ProgressAnimator was not in progress,
 * skip onBackInvoked()"). 3버튼 `◁`처럼 손가락 제스처 진행(progress) 없이 눌리는 뒤로가기에서는
 * 이 조건에 걸려 콜백이 완료되지 않아 화면이 닫히지 않았다.
 *
 * 그래서 뒤로가기는 플랫폼의 **일반 `OnBackInvokedCallback`**(OnBackAnimationCallback 아님)을
 * Activity의 `onBackInvokedDispatcher`에 우선순위 PRIORITY_DEFAULT로 직접 등록한다. 일반 콜백은
 * 진행 상태와 무관하게 `onBackInvoked()`가 호출된다. Android 13(API 33) 미만에서만 예전
 * `BackHandler`(onBackPressed 경로)를 쓴다.
 *
 * 이 앱의 `BackHandler` 사용은 전부 이 컴포저블을 거쳐야 한다. API 33+ 에서 `BackHandler`를
 * 직접 쓰면 AndroidX가 OnBackAnimationCallback을 같은 우선순위로 함께 등록해 서로 가로챌 수 있다.
 */
internal enum class SystemBackMode {
    /** API 33+ · Activity 있음: 일반 OnBackInvokedCallback을 직접 등록한다. */
    PLATFORM_ON_BACK_INVOKED,

    /** API 32 이하: 예전 onBackPressed 경로(Compose BackHandler)를 쓴다. */
    LEGACY_BACK_HANDLER,

    /** 지금 화면에서는 뒤로가기를 가로채지 않는다(시스템 기본 동작에 맡김). */
    NONE
}

/** SDK 버전과 활성 여부로 뒤로가기 처리 방식을 정한다. */
internal fun systemBackMode(sdkInt: Int, enabled: Boolean, hasHostActivity: Boolean): SystemBackMode = when {
    !enabled -> SystemBackMode.NONE
    sdkInt >= Build.VERSION_CODES.TIRAMISU ->
        if (hasHostActivity) SystemBackMode.PLATFORM_ON_BACK_INVOKED else SystemBackMode.NONE
    else -> SystemBackMode.LEGACY_BACK_HANDLER
}

/**
 * 같은 물리적 뒤로가기 한 번이 두 번 이상 들어오는 것을 한 번으로 합치는 문.
 *
 * Android 16(API 36)에서는 3버튼 `◁` 한 번이 앱의 뒤로가기 콜백에 두 번 도달한다.
 * `ViewRootImpl.NativePreImeInputStage.doOnBackKeyEvent()`가 KEYCODE_BACK 의 ACTION_UP 에서
 * `topCallback.onBackInvoked()`를 부른 뒤에도 `keyEvent.cancel()`만 하고 이벤트를 다음
 * 입력 단계로 `FORWARD` 하기 때문이다(Android 14·15는 여기서 끝냈고, Android 17은
 * `FINISH_HANDLED`를 돌려준다). 그래서 한 번 누른 `◁`이 콜백을 두 번 부르고, 콜백이
 * "지금 상태를 보고 다음 한 단계"를 정하는 구조에서는 뷰어 닫기(1단계)에 이어
 * 앨범 목록 나가기(2단계)까지 한꺼번에 실행돼 앨범 사진 목록을 통째로 건너뛴다.
 *
 * 마지막으로 처리한 뒤 [minIntervalMs] 안에 또 들어온 뒤로가기는 같은 입력의 중복 도착으로
 * 보고 버린다. 한 번 누른 손가락이 떼어질 때까지(press)의 두 경로(누름·뗌)를 모두 덮는다.
 */
internal class BackPressGate(
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
    private val clockMs: () -> Long = { SystemClock.uptimeMillis() }
) {
    private var lastAcceptedMs: Long? = null

    /** 이번 뒤로가기를 처리할지 정한다. 받아들이면 시각을 기록하고 true. */
    fun tryEnter(): Boolean {
        val now = clockMs()
        val last = lastAcceptedMs
        if (last != null && now - last < minIntervalMs) return false
        lastAcceptedMs = now
        return true
    }

    fun reset() {
        lastAcceptedMs = null
    }

    companion object {
        /** 한 번 누른 `◁`의 두 경로(누름·뗌)가 모두 이 안에 들어온다. */
        const val DEFAULT_MIN_INTERVAL_MS = 400L
    }
}

/** 앱 전체에서 하나만 쓰는 뒤로가기 중복 문. */
internal val systemBackPressGate = BackPressGate()

/**
 * LocalContext에서 실제 Activity를 찾는다(테마 래퍼로 감싸여 있을 수 있다).
 * 뷰어처럼 상태바 아이콘 색을 바꿀 때와, 뒤로가기 콜백을 등록할 때 쓴다.
 */
internal fun findHostActivity(context: Context): Activity? {
    var current: Context? = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * 시스템 뒤로가기 한 번을 [onBack]으로 보낸다. [enabled]가 false면 아무것도 등록하지 않는다.
 *
 * - API 33+ : Activity의 `onBackInvokedDispatcher`에 일반 `OnBackInvokedCallback` 등록(PRIORITY_DEFAULT).
 *   같은 우선순위에서는 나중에 등록한 콜백이 먼저 불리므로, 화면 안쪽(뷰어·편집·백업 작업)에서
 *   등록한 콜백이 바깥 화면의 것을 자연스럽게 덮는다.
 * - API 32 이하 : Compose `BackHandler`(onBackPressed 경로).
 */
@Composable
internal fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { findHostActivity(context) }
    val currentOnBack by rememberUpdatedState(onBack)
    val mode = systemBackMode(Build.VERSION.SDK_INT, enabled, activity != null)
    if (mode == SystemBackMode.LEGACY_BACK_HANDLER) {
        BackHandler(enabled = true, onBack = { invokeBackOnce(onBack) })
        return
    }
    DisposableEffect(activity, mode) {
        if (mode == SystemBackMode.PLATFORM_ON_BACK_INVOKED &&
            activity != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            val dispatcher = activity.onBackInvokedDispatcher
            val mainHandler = Handler(Looper.getMainLooper())
            val decorView = activity.window?.decorView
            // 일반 OnBackInvokedCallback(OnBackAnimationCallback 아님)이라 3버튼 뒤로가기에서도
            // 진행 상태와 상관없이 onBackInvoked()가 불린다.
            val callback = OnBackInvokedCallback {
                // 이 콜백은 플랫폼 입력 단계(NativePreImeInputStage) 안에서 동기 호출된다(API 36 실기기 확인).
                // 여기서 곧바로 상태만 바꾸면 화면이 다음 입력까지 그려지지 않을 수 있으므로,
                // 메인 Looper의 일반 UI 메시지로 넘긴 뒤 그 안에서 상태를 바꾸고
                // 스냅샷 적용 알림과 다음 VSync 무효화를 함께 요청한다.
                val accepted = schedulePlatformBack(
                    gate = systemBackPressGate,
                    post = { block -> mainHandler.post(block) },
                    onBack = currentOnBack,
                    afterStateChange = {
                        Snapshot.sendApplyNotifications()
                        decorView?.postInvalidateOnAnimation()
                    }
                )
                if (!accepted) Log.d("PhotoEditorBack", "중복 뒤로가기 무시(같은 입력이 두 번 도착)")
            }
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            onDispose { dispatcher.unregisterOnBackInvokedCallback(callback) }
        } else {
            onDispose {}
        }
    }
}

/**
 * 플랫폼 뒤로가기 콜백 한 번을 [post](메인 Looper의 다음 UI 메시지)로 넘겨 실행한다.
 *
 * - 중복 문([gate])은 콜백이 불린 그 자리에서 확인하므로 같은 입력의 두 번째 도달은 post조차 되지 않는다.
 * - [onBack]이 끝나면 [afterStateChange]에서 Compose 스냅샷 적용 알림과 다음 VSync 무효화를 요청해,
 *   입력 단계 밖 일반 메시지에서 바꾼 상태가 바로 다음 프레임에 그려지게 한다.
 *
 * @return 이번 뒤로가기를 실행 예약했으면 true, 중복이라 버렸으면 false.
 */
internal fun schedulePlatformBack(
    gate: BackPressGate,
    post: (() -> Unit) -> Unit,
    onBack: () -> Unit,
    afterStateChange: () -> Unit
): Boolean {
    if (!gate.tryEnter()) return false
    post {
        try {
            onBack()
        } finally {
            afterStateChange()
        }
    }
    return true
}

/**
 * 뒤로가기 한 번을 실제로 실행한다(API 32 이하 Compose BackHandler 경로).
 *
 * - 같은 입력이 두 경로로 중복 도착하면 두 번째는 버린다([systemBackPressGate]).
 * - 상태를 바꾼 뒤 곧바로 Compose 스냅샷 적용 알림을 보낸다.
 */
internal fun invokeBackOnce(onBack: () -> Unit, gate: BackPressGate = systemBackPressGate) {
    if (!gate.tryEnter()) {
        Log.d("PhotoEditorBack", "중복 뒤로가기 무시(같은 입력이 두 번 도착)")
        return
    }
    onBack()
    Snapshot.sendApplyNotifications()
}
