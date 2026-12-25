package io.github.l2hyunwoo.ait

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*

/** UI 호스트마다 client를 하나씩 둔다. 메서드와 close()는 호스트 UI 스레드에서 호출한다. */
public class AppsInTossClient(
    private val transport: AppsInTossTransport,
    private val timeoutMillis: Long = 60_000,
) {
    init {
        require(timeoutMillis > 0)
    }

    /** client가 연결된 호스트다. */
    public val host: RuntimeHost get() = transport.host
    private var closed = false
    private val pending = mutableSetOf<() -> Unit>()

    /** 현재 호스트에서 [capability]를 쓸 수 있으면 true다. [close] 뒤에는 false다. */
    public fun supports(capability: Capability): Boolean = !closed && transport.supports(capability)

    /** 토스 로그인·서명 API다. */
    public val auth: AuthApi = AuthApi(this)

    /** 익명 키·동의 데이터·연령대 API다. */
    public val user: UserApi = UserApi(this)

    /** 공유 메시지·링크 API다. */
    public val share: ShareApi = ShareApi(this)

    /** 화면 닫기·켜짐 유지·캡처 방지·방향 API다. */
    public val screen: ScreenApi = ScreenApi(this)

    /** 내비게이션 바 API다. */
    public val navigationBar: NavigationBarApi = NavigationBarApi(this)

    /** 토스앱 로컬 저장소 API다. */
    public val storage: StorageApi = StorageApi(this)

    /** 햅틱·언어·OS·외부 URL·폴더블 API다. */
    public val device: DeviceApi = DeviceApi(this)

    /** 사진·앨범·카메라 API다. */
    public val media: MediaApi = MediaApi(this)

    /** 연락처 API다. */
    public val contacts: ContactsApi = ContactsApi(this)

    /** 현재 위치·위치 구독 API다. */
    public val location: LocationApi = LocationApi(this)

    /** 권한 조회·요청 API다. */
    public val permissions: PermissionsApi = PermissionsApi(this)

    /** 클립보드 API다. */
    public val clipboard: ClipboardApi = ClipboardApi(this)

    /** 실행 환경 API다. */
    public val environment: EnvironmentApi = EnvironmentApi(this)

    /** 게임센터 프로필·리더보드 API다. */
    public val game: GameApi = GameApi(this)

    /** 인앱 결제 API다. */
    public val iap: IapApi = IapApi(this)

    /** 토스페이 API다. */
    public val tossPay: TossPayApi = TossPayApi(this)

    /** 토스 송금 API다. */
    public val transfer: TransferApi = TransferApi(this)

    /** 전면 광고·AdMob·배너 API다. */
    public val ads: AdsApi = AdsApi(this)

    /** 프로모션 리워드 API다. */
    public val promotion: PromotionApi = PromotionApi(this)

    /** 로그 기록 API다. */
    public val analytics: AnalyticsApi = AnalyticsApi(this)

    /** 리뷰 요청 API다. */
    public val review: ReviewApi = ReviewApi(this)

    /** 알림 동의 API다. */
    public val notification: NotificationApi = NotificationApi(this)

    /** 파일(PDF 보기·저장) API다. */
    public val file: FileApi = FileApi(this)

    /** origin 저장소 이전 API다. */
    public val migration: MigrationApi = MigrationApi(this)

    /** 뒤로 가기, 홈, safe-area 이벤트다. [Capability.HOST_EVENTS]가 필요하다. */
    public val events: Flow<HostEvent> =
        stream("hostEvents").map { event ->
            decode("host event") { decodeEvent(event) }
        }

    /**
     * client를 닫는다. 진행 중인 요청과 stream은 [ErrorCode.HOST_UNAVAILABLE]로 끝나고, 이후 요청도 같은 코드로 실패한다.
     * 여러 번 호출해도 된다.
     */
    public fun close() {
        if (closed) return
        closed = true
        pending.toList().forEach { it() }
        pending.clear()
    }

    internal fun checkAvailable() {
        if (closed) throw AppsInTossException(ErrorCode.HOST_UNAVAILABLE, "Client closed")
        if (host == RuntimeHost.BROWSER) throw AppsInTossException(ErrorCode.UNSUPPORTED, "Apps in Toss host is unavailable")
    }

    /** 일회성 bridge 요청을 보내고 원본 JSON 결과를 반환한다. */
    internal suspend fun call(
        method: String,
        payload: JsonObject = EMPTY_PAYLOAD,
    ): String = awaitResponse { success, failure -> transport.call(method, payload.toString(), success, failure) }

    /**
     * bridge stream을 연다. 호스트 질문(`replyId`가 있는 이벤트)은 [answer]로 전달하고, 응답에 실패하면
     * `null`로 회신한다. bridge는 이 값을 공식 기본값으로 처리한다.
     */
    internal fun stream(
        method: String,
        payload: JsonObject = EMPTY_PAYLOAD,
        answer: suspend (JsonObject) -> JsonElement = { JsonNull },
    ): Flow<JsonObject> =
        callbackFlow {
            checkAvailable()
            val cleanup =
                transport.stream(method, payload.toString(), { raw ->
                    val event =
                        try {
                            Json.parseToJsonElement(raw).jsonObject
                        } catch (_: Exception) {
                            close(AppsInTossException(ErrorCode.INVALID_RESPONSE, "Invalid $method event"))
                            return@stream
                        }
                    val replyId = (event["replyId"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                    if (replyId == null) {
                        trySend(event)
                    } else {
                        launch {
                            val value =
                                try {
                                    answer(event)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    JsonNull
                                }
                            runCatching {
                                call(
                                    "reply",
                                    buildJsonObject {
                                        put("replyId", replyId)
                                        put("value", value)
                                    },
                                )
                            }
                        }
                    }
                }, { close(decodeError(it)) })
            val stop: () -> Unit = { close(AppsInTossException(ErrorCode.HOST_UNAVAILABLE, "Client closed")) }
            pending += stop
            awaitClose {
                pending -= stop
                cleanup()
            }
        }

    private suspend fun awaitResponse(start: ((String) -> Unit, (String) -> Unit) -> (() -> Unit)): String {
        checkAvailable()
        try {
            return withTimeoutOrNull(timeoutMillis) {
                suspendCancellableCoroutine { continuation ->
                    var cleanup: (() -> Unit)? = null
                    var completed = false
                    lateinit var stop: () -> Unit
                    val finish: () -> Unit = {
                        pending -= stop
                        completed = true
                        val release = cleanup
                        cleanup = null
                        release?.invoke()
                    }
                    stop = {
                        if (continuation.isActive) {
                            finish()
                            continuation.resumeWithException(AppsInTossException(ErrorCode.HOST_UNAVAILABLE, "Client closed"))
                        }
                    }
                    pending += stop
                    continuation.invokeOnCancellation { finish() }
                    try {
                        cleanup =
                            start({ value ->
                                if (continuation.isActive) {
                                    finish()
                                    continuation.resume(value)
                                }
                            }, { error ->
                                if (continuation.isActive) {
                                    finish()
                                    continuation.resumeWithException(decodeError(error))
                                }
                            })
                        if (completed || !continuation.isActive) finish()
                    } catch (e: Exception) {
                        finish()
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }
                }
            } ?: throw AppsInTossException(ErrorCode.TIMEOUT, "Host request timed out; host UI may still be open")
        } catch (e: CancellationException) {
            throw e
        }
    }
}

internal val EMPTY_PAYLOAD = JsonObject(emptyMap())

/** 모든 디코딩 실패를 [ErrorCode.INVALID_RESPONSE]로 바꾼다. */
internal inline fun <T> decode(
    name: String,
    block: () -> T,
): T =
    try {
        block()
    } catch (_: Exception) {
        throw AppsInTossException(ErrorCode.INVALID_RESPONSE, "Invalid $name response")
    }

/** 공식 문자열 값은 버전마다 늘 수 있으므로 모르는 값은 예외 대신 [unknown]으로 받는다. */
internal fun <E : Enum<E>> Iterable<E>.decodeOr(
    unknown: E,
    value: String,
    wire: (E) -> String = { it.name },
): E = firstOrNull { it != unknown && wire(it) == value } ?: unknown

internal fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.also { require(it.isString) }.content
