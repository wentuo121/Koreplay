package com.github.tvbox.osc.mobile.ui.component

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * TV 遥控焦点：明显描边 + 轻微放大，并记住上一个焦点。
 * 页面返回时当前焦点节点被销毁，自动把焦点还给进入前那个元素（原位）。
 */
object TvFocusMemory {
    val requesters = LinkedHashMap<Any, FocusRequester>()
    var lastFocused: Any? = null
    var previousFocused: Any? = null

    fun register(key: Any, requester: FocusRequester) { requesters[key] = requester }

    fun restorePrevious() {
        val target = previousFocused?.let { requesters[it] } ?: return
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            runCatching { target.requestFocus() }
        }
    }

    fun focused(key: Any) {
        if (lastFocused != key) {
            previousFocused = lastFocused
            lastFocused = key
        }
    }

    fun disposed(key: Any) {
        requesters.remove(key)
        if (lastFocused == key) {
            val targetKey = previousFocused
            lastFocused = targetKey
            previousFocused = null
            val target = targetKey?.let { requesters[it] }
            if (target != null) {
                // 切页/切页签时新页面会自己拿焦点；等一拍确认没人接管再还焦点，
                // 避免把焦点抢回旧元素（例如点「推荐」却被带进搜索）。
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    if (lastFocused == targetKey) runCatching { target.requestFocus() }
                }, 350)
            }
        } else if (previousFocused == key) {
            previousFocused = null
        }
    }
}

fun Modifier.tvFocusHighlight(shape: Shape = RoundedCornerShape(12.dp)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val key = remember { Any() }
    val requester = remember { FocusRequester() }
    DisposableEffect(key) {
        TvFocusMemory.requesters[key] = requester
        onDispose { TvFocusMemory.disposed(key) }
    }
    this
        .focusRequester(requester)
        .onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) TvFocusMemory.focused(key)
        }
        .graphicsLayer {
            val s = if (focused) 1.04f else 1f
            scaleX = s
            scaleY = s
        }
        .then(
            if (focused) Modifier.border(3.dp, Color(0xFF2E7CF6), shape)
            else Modifier,
        )
}
