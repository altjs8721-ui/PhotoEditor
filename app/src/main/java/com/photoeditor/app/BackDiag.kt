package com.photoeditor.app

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 임시 진단(pe diag1, 기준 커밋 2cb4625): 사진 뷰어 뒤로가기 두 단계 튐을 실기기 화면에서
 * 그대로 관측하기 위한 전역 버퍼와 오버레이. 뒤로가기 동작 자체는 전혀 바꾸지 않고
 * 기록만 남긴다.
 */
internal object BackDiagLog {
    private val baseMs = SystemClock.uptimeMillis()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 최신순, 최대 8줄. */
    val lines = mutableStateListOf<String>()

    fun add(source: String, detail: String = "") {
        val t = SystemClock.uptimeMillis() - baseMs
        val mm = t / 60000
        val ss = (t % 60000) / 1000
        val ms = t % 1000
        val time = "%02d:%02d.%03d".format(mm, ss, ms)
        val thread = Thread.currentThread().name
        val line = buildString {
            append('[').append(time).append("] ").append(source).append(' ').append(thread)
            if (detail.isNotEmpty()) append(' ').append(detail)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) push(line)
        else mainHandler.post { push(line) }
    }

    private fun push(line: String) {
        lines.add(0, line)
        while (lines.size > 8) lines.removeAt(lines.size - 1)
    }
}

/** 오버레이 고정 줄에 표시할 현재 상태. PhotoEditorApp이 매 갱신마다 채운다. */
internal object BackDiagState {
    var screen by mutableStateOf("home")
    var viewer by mutableStateOf(false)
    var editor by mutableStateOf(false)
    var sel by mutableIntStateOf(0)
}

/** 화면 맨 위(상태바 아래)에 반투명 오버레이로 진단 버퍼를 그린다. 터치/클릭을 받지 않는다. */
@Composable
internal fun BackDiagOverlay() {
    val lines = BackDiagLog.lines
    val screen = BackDiagState.screen
    val viewer = BackDiagState.viewer
    val editor = BackDiagState.editor
    val sel = BackDiagState.sel
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "PE diag1 (2cb4625) API=${Build.VERSION.SDK_INT} | scr=$screen | vwr=$viewer | ed=$editor | sel=$sel",
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontFamily = FontFamily.Monospace
            )
            lines.forEach { line ->
                Text(
                    text = line,
                    color = Color.White,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
