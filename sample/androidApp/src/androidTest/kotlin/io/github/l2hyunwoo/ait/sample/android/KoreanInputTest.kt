package io.github.l2hyunwoo.ait.sample.android

import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** 한글 키보드처럼 조합하면서, 키보드가 되읽는 글이 넣은 글과 같은지 본다. 다르면 키보드가 조합을 끊어 "안ㄴㅕㅇ"이 된다. */
class KoreanInputTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var activity: MainActivity

    @Before fun openNewNote() {
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as MainActivity
        instrumentation.waitForIdleSync()
    }

    @After fun close() = activity.finish()

    @Test fun `새_메모의_제목에서_한글_조합이_이어진다`() {
        tapNewNote()
        val keyboard = waitForKeyboard()

        for (text in listOf("ㅇ", "아", "안", "안ㄴ", "안녀", "안녕")) {
            onMain { keyboard.setComposingText(text, 1) }
            instrumentation.waitForIdleSync()
            assertEquals(text, onMain { keyboard.getTextBeforeCursor(20, 0) }.toString())
        }
    }

    private fun tapNewNote() {
        val content = activity.findViewById<View>(android.R.id.content)
        val x = content.width / 2f
        // "새 메모"는 시스템 막대와 여백 바로 위에 있다.
        val y = content.height - content.rootWindowInsets.systemWindowInsetBottom - 40 * content.resources.displayMetrics.density
        val downAt = SystemClock.uptimeMillis()
        for (action in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
            instrumentation.sendPointerSync(android.view.MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, x, y, 0))
        }
    }

    private fun waitForKeyboard(): InputConnection {
        repeat(50) {
            val connection = onMain { find(activity.window.decorView) { it.onCheckIsTextEditor() }?.onCreateInputConnection(EditorInfo()) }
            if (connection != null) return connection
            SystemClock.sleep(100)
        }
        error("입력칸이 열리지 않았다")
    }

    private fun find(
        view: View,
        match: (View) -> Boolean,
    ): View? = if (match(view)) {
        view
    } else {
        (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { find(group.getChildAt(it), match) } }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }
}
