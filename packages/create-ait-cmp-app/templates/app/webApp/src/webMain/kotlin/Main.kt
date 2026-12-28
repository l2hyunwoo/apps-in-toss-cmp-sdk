import androidx.compose.runtime.remember
import __PACKAGE_NAME__.ServiceApp
import __PACKAGE_NAME__.prefersReducedMotion
import __PACKAGE_NAME__.serviceViewport

fun main() = serviceViewport {
    ServiceApp(
        storage = remember { BrowserDraftStorage() },
        reduceMotion = remember { prefersReducedMotion() },
    )
}
