package com.minhwa.studio.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * 화면을 가득 채우는 어두운 창. 떠 있는 동안 폰의 뒤로·홈 버튼 줄을 숨긴다(화면 끝을 쓸어 올리면 잠깐 나온다).
 *
 * [content]가 받는 여백은 그 버튼이 다시 나와도 겹치지 않는 자리다. 창 안에서는 여백 값을 못 받는 폰이 있어
 * 창을 띄운 화면에서 재고, 숨긴 동안에도 같은 값을 써서 화면이 출렁이지 않는다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullScreenDialog(onDismiss: () -> Unit, content: @Composable (PaddingValues) -> Unit) {
    val bars = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout).asPaddingValues()
    Dialog(
        onDismiss,
        DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        DisposableEffect(view) {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    isAppearanceLightStatusBars = false
                    hide(WindowInsetsCompat.Type.navigationBars())
                }
            }
            onDispose {}
        }
        content(bars)
    }
}
