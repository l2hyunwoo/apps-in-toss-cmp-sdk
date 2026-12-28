@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalResourceApi::class, ExperimentalWasmJsInterop::class)

package io.github.l2hyunwoo.ait.sample

import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.github.l2hyunwoo.ait.sample.resources.Pretendard
import io.github.l2hyunwoo.ait.sample.resources.Res
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js
import kotlinx.coroutines.delay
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
        // 글꼴을 받기 전에 그리면 한글이 빈 네모로 보인다. 오래 걸리거나 실패하면 기본 글꼴로 그린다.
        val fonts = FontWeights.map { preloadFont(Res.font.Pretendard, it).value }
        var late by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            delay(10_000)
            late = true
        }
        if (late || fonts.all { it != null }) content()
    }
}

fun prefersReducedMotion(): Boolean = js("matchMedia('(prefers-reduced-motion: reduce)').matches")

/**
 * Compose Multiplatform 1.13.0 웹의 글 입력 결함 세 가지를 막는다. Compose의 숨은 입력칸(`compose-backing-field`)만 건드린다.
 * Compose를 올린 뒤 이 함수 없이도 아래 세 가지가 되면 지운다.
 *
 * 1. "밥⏎안녕"이 그대로 써진다. 마지막 줄이 비면 브라우저는 커서를 줄바꿈 앞에 두어 다음 글자가 윗줄에 붙는다.
 *    iOS 키보드는 한글을 지웠다 다시 넣으며 조합하므로 첫 글자를 쓰는 동안에도 줄이 빈다.
 *    숨은 입력칸의 글 끝에 줄바꿈을 하나 더 두면 비지 않는다. Compose의 글은 바뀌지 않는다.
 * 2. "안녕"의 "녕"을 조합하던 중에 다른 입력칸을 누르면 "안녕"으로 남는다. Compose가 이미 가진 글자를
 *    조합이 끝났다는 이벤트를 받고 또 넣어 "안녕녕"이 된다. 초점을 잃은 입력칸의 이벤트는 버린다.
 * 3. 한글을 조합하던 중에 누른 Enter가 줄을 바꾼다. Compose는 조합이 끝난 프레임의 Enter를 버린다. 조합을 반영한 뒤에 다시 보낸다.
 */
private fun fixTextInput(): Unit = js(
    """{
    // 브라우저가 보낸 이벤트만 다룬다. isTrusted는 브라우저의 compositionend에서도 false일 수 있어 쓰지 않는다.
    var resent = new WeakSet();
    function fieldOf(event) {
        var target = event.composedPath()[0];
        return !resent.has(event) && target.classList && target.classList.contains('compose-backing-field') ? target : null;
    }
    function resend(field, event) {
        resent.add(event);
        field.dispatchEvent(event);
    }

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
    var enterWaits = false;
    function sendEnter(field) {
        var enter = new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true, composed: true, cancelable: true });
        requestAnimationFrame(function () { if (field.isConnected) resend(field, enter); });
    }
    window.addEventListener('compositionend', function (event) {
        var field = fieldOf(event);
        if (!field) return;
        event.stopImmediatePropagation();
        // 초점을 옮기는 코드가 끝난 뒤에 판단한다. 이 이벤트는 초점을 잃기 직전에 온다.
        queueMicrotask(function () {
            var enter = enterWaits;
            enterWaits = false;
            if (!field.isConnected || field.getRootNode().activeElement !== field) return;
            composedAt = performance.now();
            resend(field, new CompositionEvent('compositionend', { data: event.data, bubbles: true, composed: true }));
            if (enter) sendEnter(field);
        });
    }, true);
    window.addEventListener('keydown', function (event) {
        var field = fieldOf(event);
        // 조합을 확정만 하는 Enter는 keyCode가 229이고 줄을 바꾸는 Enter는 13이다.
        if (!field || event.key !== 'Enter' || event.keyCode !== 13) return;
        if (!event.isComposing && performance.now() - composedAt > 50) return;
        event.preventDefault();
        event.stopImmediatePropagation();
        if (event.isComposing) enterWaits = true; else sendEnter(field);
    }, true);
}""",
)
