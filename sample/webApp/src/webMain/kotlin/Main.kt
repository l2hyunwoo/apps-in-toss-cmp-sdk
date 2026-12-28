import androidx.compose.runtime.remember
import io.github.l2hyunwoo.ait.sample.ServiceApp
import io.github.l2hyunwoo.ait.sample.prefersReducedMotion
import io.github.l2hyunwoo.ait.sample.serviceViewport

fun main() = serviceViewport {
    ServiceApp(
        storage = remember { BrowserDraftStorage() },
        reduceMotion = remember { prefersReducedMotion() },
    )
}
