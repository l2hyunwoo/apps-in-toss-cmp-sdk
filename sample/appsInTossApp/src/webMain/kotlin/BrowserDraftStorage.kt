import io.github.l2hyunwoo.ait.sample.DraftStorage
import kotlinx.browser.window

class BrowserDraftStorage : DraftStorage {
    override fun read(id: String): String? = access { window.localStorage.getItem("cmp-note-$id") }

    override fun write(
        id: String,
        body: String,
    ) {
        access { window.localStorage.setItem("cmp-note-$id", body) }
    }

    /** 저장 공간이 차거나 막히면 브라우저가 던지는 오류는 Exception이 아니어서 바꿔 던진다. */
    private fun <T> access(block: () -> T): T = try {
        block()
    } catch (e: Throwable) {
        throw IllegalStateException("localStorage를 쓸 수 없다", e)
    }
}
