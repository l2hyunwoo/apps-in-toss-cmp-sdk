import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.l2hyunwoo.ait.*
import io.github.l2hyunwoo.ait.sample.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun main() {
    serviceViewport {
        val client = remember { createAppsInTossClient() }
        val scope = rememberCoroutineScope()
        val navigation = remember { ServiceNavigation() }
        val storage = remember { BrowserDraftStorage() }
        var status by remember { mutableStateOf<String?>(null) }
        var login by remember { mutableStateOf("토스로 로그인") }
        var insets by remember { mutableStateOf(SafeAreaInsets.Zero) }
        DisposableEffect(client) { onDispose { client.close() } }
        LaunchedEffect(client) {
            if (client.host != RuntimeHost.BROWSER) {
                try {
                    client.events.collect { event ->
                        when (event) {
                            is HostEvent.SafeArea -> insets = event.insets
                            HostEvent.Back -> if (!navigation.back()) client.screen.close()
                            HostEvent.Home -> navigation.expanded = false
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    status = "호스트 이벤트를 연결하지 못했어요."
                }
            }
        }
        LaunchedEffect(status) {
            delay(5_000)
            status = null
        }
        ServiceApp(
            navigation = navigation,
            storage = storage,
            // 비게임 출시 가이드가 미니앱을 라이트 모드로 만들라고 한다.
            darkTheme = false,
            reduceMotion = remember { prefersReducedMotion() },
            // 불투명한 토스 내비게이션 바가 이미 WebView 위에 있으므로 status bar 상단 inset을 더하면 빈 띠가 생긴다.
            insets = WindowInsets(left = insets.left.dp, right = insets.right.dp, bottom = insets.bottom.dp),
            hostNotice = status,
            onShare = { text ->
                scope.launch {
                    status = try {
                        client.share.sendMessage(text)
                        null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        "공유하지 못했어요."
                    }
                }
            },
            headerAction = {
                if (client.supports(Capability.TOSS_LOGIN)) {
                    TextAction(login, {
                        scope.launch {
                            login = try {
                                // 받은 인가 코드는 서비스 서버에서 토큰으로 바꿔야 로그인이 끝난다.
                                client.auth.login()
                                "인가 코드를 받았어요"
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: AppsInTossException) {
                                "로그인하지 못했어요: ${e.code}"
                            }
                        }
                    }, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, small = true)
                }
            },
            hostContent = {
                // mock 호스트는 광고 그룹 ID 없이도 자리표시 배너를 그린다.
                val bannerAdGroupId = BANNER_AD_GROUP_ID.ifEmpty { if (client.host == RuntimeHost.MOCK) "mock-banner" else "" }
                if (bannerAdGroupId.isNotEmpty() && client.supports(Capability.BANNER_AD)) {
                    BannerSlot(client, bannerAdGroupId) { status = it }
                }
            },
        )
    }
}

// 앱인토스 콘솔에서 만든 배너 광고 그룹 ID를 넣으면 토스앱에서도 배너를 붙인다.
private const val BANNER_AD_GROUP_ID = ""

// 배너는 bridge가 Compose canvas 위에 올리는 HTML 요소라, 이 자리의 위치를 CSS px로 알려 준다.
@Composable
private fun BannerSlot(
    client: AppsInTossClient,
    adGroupId: String,
    onStatus: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    var ready by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf<BannerBounds?>(null) }
    val currentOnStatus by rememberUpdatedState(onStatus)
    LaunchedEffect(client) {
        try {
            client.ads.initializeBanner()
            ready = true
        } catch (e: AppsInTossException) {
            currentOnStatus("배너를 초기화하지 못했어요: ${e.code}")
        }
    }
    val current = bounds
    if (ready && current != null) {
        val handle = remember { client.ads.attachBanner(scope, adGroupId, current, onError = { onStatus("배너를 붙이지 못했어요: ${it.code}") }) }
        LaunchedEffect(current) { handle.updateBounds(current) }
        DisposableEffect(handle) { onDispose { handle.destroy() } }
    }
    Box(
        Modifier.padding(top = 12.dp).fillMaxWidth().height(96.dp).onGloballyPositioned { layout ->
            val position = layout.positionInWindow()
            bounds = BannerBounds(
                position.x / density.toDouble(),
                position.y / density.toDouble(),
                layout.size.width / density.toDouble(),
                layout.size.height / density.toDouble(),
            )
        },
    )
}
