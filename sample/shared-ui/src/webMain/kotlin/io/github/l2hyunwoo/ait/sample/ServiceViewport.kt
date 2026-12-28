@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalResourceApi::class, ExperimentalWasmJsInterop::class)

package io.github.l2hyunwoo.ait.sample

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.github.l2hyunwoo.ait.sample.resources.Pretendard
import io.github.l2hyunwoo.ait.sample.resources.Res
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont

/** 웹 페이지의 `compose-root`에 화면을 띄운다. 앱인토스와 독립 웹이 함께 쓴다. */
fun serviceViewport(content: @Composable () -> Unit) {
    fixTextInput()
    ComposeViewport(
        viewportContainerId = "compose-root",
        // 켜야 키보드가 가린 높이를 WindowInsets.ime로 받는다.
        configure = { enableBrowserWindowInsets = true },
    ) {
        // 글꼴을 받기 전에 그리면 한글이 빈 네모로 보인다.
        val fonts = FontWeights.map { preloadFont(Res.font.Pretendard, it).value }
        if (fonts.all { it != null }) content()
    }
}

fun prefersReducedMotion(): Boolean = js("matchMedia('(prefers-reduced-motion: reduce)').matches")

/**
 * Compose Multiplatform 1.13.0 웹의 글 입력 결함 두 가지를 막는다.
 * Compose를 올린 뒤 이 함수 없이도 여러 줄 입력칸에 "밥⏎안녕"이 그대로 써지면 지운다.
 *
 * 1. 마지막 줄이 비면 브라우저는 커서를 줄바꿈 앞에 두어 다음 글자가 윗줄에 붙는다. iOS 키보드는 한글을 지웠다 다시 넣으며 조합하므로
 *    첫 글자를 쓰는 동안에도 줄이 빈다. 숨은 입력칸의 글 끝에 줄바꿈을 하나 더 두면 비지 않는다. Compose의 글은 바뀌지 않는다.
 * 2. 한글 조합을 끝내며 들어온 Enter는 Compose가 버린다. 조합이 반영된 다음 프레임에 다시 보낸다.
 */
private fun fixTextInput(): Unit = js(
    """{
    var padded = new WeakSet();
    var setBaseAndExtent = Selection.prototype.setBaseAndExtent;
    Selection.prototype.setBaseAndExtent = function (anchor, start, focus, end) {
        var field = focus.parentNode;
        if (field && field.classList && field.classList.contains('compose-backing-field') && focus.data && focus.data.indexOf('\n') >= 0 && !padded.has(focus)) {
            focus.appendData('\n');
            padded.add(focus);
        }
        return setBaseAndExtent.call(this, anchor, start, focus, end);
    };
    var composedAt = -1000;
    var waiting = null;
    function sendEnter(field) {
        var enter = new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true, composed: true, cancelable: true });
        requestAnimationFrame(function () { requestAnimationFrame(function () { field.dispatchEvent(enter); }); });
    }
    window.addEventListener('compositionend', function () {
        composedAt = performance.now();
        if (waiting) sendEnter(waiting);
        waiting = null;
    }, true);
    window.addEventListener('keydown', function (event) {
        // 조합을 확정만 하는 Enter는 keyCode가 229이고 줄을 바꾸는 Enter는 13이다.
        if (event.key !== 'Enter' || event.keyCode !== 13 || !event.isTrusted) return;
        if (!event.isComposing && performance.now() - composedAt > 50) return;
        event.preventDefault();
        event.stopImmediatePropagation();
        if (event.isComposing) waiting = event.composedPath()[0]; else sendEnter(event.composedPath()[0]);
    }, true);
}""",
)
