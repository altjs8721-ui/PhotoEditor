package com.photoeditor.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
        BackHandler(enabled = true, onBack = onBack)
        return
    }
    DisposableEffect(activity, mode) {
        if (mode == SystemBackMode.PLATFORM_ON_BACK_INVOKED &&
            activity != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            val dispatcher = activity.onBackInvokedDispatcher
            // 일반 OnBackInvokedCallback(OnBackAnimationCallback 아님)이라 3버튼 뒤로가기에서도
            // 진행 상태와 상관없이 onBackInvoked()가 불린다.
            val callback = OnBackInvokedCallback { currentOnBack() }
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            onDispose { dispatcher.unregisterOnBackInvokedCallback(callback) }
        } else {
            onDispose {}
        }
    }
}
