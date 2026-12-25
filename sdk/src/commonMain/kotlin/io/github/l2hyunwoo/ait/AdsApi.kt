package io.github.l2hyunwoo.ait

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*

/** 광고 API다. 공식 3.13 `Ads`처럼 전면 광고와 배너를 이 클래스에서 쓴다. */
public class AdsApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** AdMob용 공식 v2 호환 별칭이다. 공식 SDK 3.13에서 deprecated가 되었다. */
    @Deprecated("Official GoogleAdMob is deprecated. Use loadFullScreenAd and showFullScreenAd; they serve Toss ads and AdMob.")
    public val admob: AdMobApi = AdMobApi(client)

    /** 공식 v2 `TossAds` 호환 별칭이다. 공식 SDK 3.13에서 deprecated가 되었다. */
    @Deprecated("Official TossAds is deprecated. Use initializeBanner, attachBanner, destroyBanner and destroyAllBanners on AdsApi.")
    public val tossAds: TossAdsApi = TossAdsApi(this)

    /** 전면 광고를 미리 불러오고 `loaded` 이벤트 뒤에 반환한다. [Capability.FULL_SCREEN_AD]가 필요하다. */
    public suspend fun loadFullScreenAd(adGroupId: String) {
        client
            .stream(
                "loadFullScreenAd",
                adGroupPayload(adGroupId),
            ).first { decode("full-screen ad load") { it.string("type") } == "loaded" }
    }

    /**
     * 미리 불러온 전면 광고를 보여 준다. [FullScreenAdEvent.Dismissed]나 [FullScreenAdEvent.FailedToShow] 뒤에 완료되고,
     * 수집을 취소하면 공식 콜백을 해제한다. 보상은 [FullScreenAdEvent.UserEarnedReward]에서만 지급한다.
     * [Capability.FULL_SCREEN_AD]가 필요하다.
     */
    public fun showFullScreenAd(adGroupId: String): Flow<FullScreenAdEvent> = client.adEvents("showFullScreenAd", adGroupPayload(adGroupId))

    /** [attachBanner] 전에 배너 SDK를 한 번 초기화한다. [Capability.BANNER_AD]가 필요하다. */
    public suspend fun initializeBanner() {
        client.call("bannerInitialize")
    }

    /**
     * 배너를 붙인다. bridge는 자체 HTML 요소를 [bounds] 위치의 Compose canvas 위에 올리며, 그 요소만
     * 포인터 입력을 받는다. 배너는 [BannerHandle.destroy], 해당 slot의 [destroyBanner], [destroyAllBanners] 또는 [scope]
     * 취소 때까지 유지된다. [onEvent]와 [onError]는 [scope]에서 실행되고, bridge가 실패하면 배너가 끝난다.
     * [Capability.BANNER_AD]가 필요하다.
     */
    public fun attachBanner(
        scope: CoroutineScope,
        adGroupId: String,
        bounds: BannerBounds,
        theme: BannerTheme? = null,
        tone: BannerTone? = null,
        variant: BannerVariant? = null,
        onError: (AppsInTossException) -> Unit = {},
        onEvent: (BannerEvent) -> Unit = {},
    ): BannerHandle {
        requireAdGroupId(adGroupId)
        val payload =
            buildJsonObject {
                put("adGroupId", adGroupId)
                put("bounds", bounds.toJson())
                theme?.let { put("theme", it.value) }
                tone?.let { put("tone", it.value) }
                variant?.let { put("variant", it.value) }
            }
        val handle = BannerHandle(bounds)
        var sent = bounds
        handle.job =
            scope.launch {
                try {
                    // bridge는 응답할 때마다 bounds를 다시 물으므로 여기서는 다음 변경을 기다린다.
                    client
                        .stream("bannerAttach", payload) {
                            handle.bounds
                                .first { it != sent }
                                .also { sent = it }
                                .toJson()
                        }.takeWhile { decode("banner event") { it.string("type") } != "destroyed" }
                        .collect { event -> decode("banner event") { event.toBannerEvent() }?.let(onEvent) }
                } catch (e: AppsInTossException) {
                    onError(e)
                }
            }
        return handle
    }

    /** [BannerEvent]의 [slotId]에 해당하는 배너 slot을 제거한다. [Capability.BANNER_AD]가 필요하다. */
    public suspend fun destroyBanner(slotId: String) {
        require(slotId.isNotEmpty()) { "slotId is required" }
        client.call("bannerDestroy", buildJsonObject { put("slotId", slotId) })
    }

    /** 모든 배너 slot을 제거한다. [Capability.BANNER_AD]가 필요하다. */
    public suspend fun destroyAllBanners() {
        client.call("bannerDestroyAll")
    }
}

/** AdMob용 공식 v2 호환 별칭이다. [AdsApi.loadFullScreenAd]와 [AdsApi.showFullScreenAd]를 우선 쓴다. */
public class AdMobApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** AdMob 광고를 미리 불러오고 `loaded` 이벤트 뒤에 반환한다. [Capability.ADMOB]가 필요하다. */
    public suspend fun loadAppsInTossAdMob(
        adGroupId: String,
        referrer: String? = null,
    ): AdMobLoadResult {
        val payload = JsonObject(adGroupPayload(adGroupId) + ("referrer" to JsonPrimitive(referrer)))
        val event = client.stream("admobLoad", payload).first { decode("AdMob load") { it.string("type") } == "loaded" }
        return decode("AdMob load") {
            val data = event.getValue("data").jsonObject
            val info = data.getValue("responseInfo").jsonObject
            AdMobLoadResult(
                adGroupId = data.string("adGroupId"),
                adUnitId = data.string("adUnitId"),
                responseInfo =
                    AdMobResponseInfo(
                        adNetworkInfoArray = info.getValue("adNetworkInfoArray").jsonArray.map { it.jsonObject.toAdNetworkInfo() },
                        loadedAdNetworkInfo =
                            info
                                .getValue(
                                    "loadedAdNetworkInfo",
                                ).let { if (it is JsonNull) null else it.jsonObject.toAdNetworkInfo() },
                        responseId = info.optionalString("responseId"),
                    ),
            )
        }
    }

    /** 미리 불러온 AdMob 광고를 보여 준다. 완료 규칙은 [AdsApi.showFullScreenAd]와 같다. [Capability.ADMOB]가 필요하다. */
    public fun showAppsInTossAdMob(adGroupId: String): Flow<FullScreenAdEvent> = client.adEvents("admobShow", adGroupPayload(adGroupId))

    /** [Capability.ADMOB]가 필요하다. */
    public suspend fun isAppsInTossAdMobLoaded(adGroupId: String): Boolean {
        val result = client.call("admobLoaded", adGroupPayload(adGroupId))
        return decode("AdMob loaded") {
            Json
                .parseToJsonElement(result)
                .jsonPrimitive
                .also { require(!it.isString) }
                .boolean
        }
    }
}

/** 공식 v2 `TossAds` 호환 별칭이다. [AdsApi]의 배너 메서드와 같은 동작을 한다. */
public class TossAdsApi internal constructor(
    private val ads: AdsApi,
) {
    /** [AdsApi.initializeBanner]와 같다. */
    public suspend fun initialize(): Unit = ads.initializeBanner()

    /** [AdsApi.attachBanner]와 같다. */
    public fun attachBanner(
        scope: CoroutineScope,
        adGroupId: String,
        bounds: BannerBounds,
        theme: BannerTheme? = null,
        tone: BannerTone? = null,
        variant: BannerVariant? = null,
        onError: (AppsInTossException) -> Unit = {},
        onEvent: (BannerEvent) -> Unit = {},
    ): BannerHandle = ads.attachBanner(scope, adGroupId, bounds, theme, tone, variant, onError, onEvent)

    /** [AdsApi.destroyBanner]와 같다. */
    public suspend fun destroy(slotId: String): Unit = ads.destroyBanner(slotId)

    /** [AdsApi.destroyAllBanners]와 같다. */
    public suspend fun destroyAll(): Unit = ads.destroyAllBanners()
}

/** [AdsApi.attachBanner]로 붙인 배너다. 호스트 UI 스레드에서 호출한다. */
public class BannerHandle internal constructor(
    initial: BannerBounds,
) {
    internal val bounds = MutableStateFlow(initial)
    internal var job: Job? = null

    /** 배너 요소를 옮긴다. [Capability.BANNER_AD]가 필요하다. */
    public fun updateBounds(bounds: BannerBounds) {
        this.bounds.value = bounds
    }

    /** 배너를 제거하고 그 요소를 DOM에서 뺀다. [Capability.BANNER_AD]가 필요하다. */
    public fun destroy() {
        job?.cancel()
    }
}

/**
 * viewport 왼쪽 위 모서리 기준의 배너 위치(CSS px)다. 웹에서는 Compose dp가 CSS px와 같다.
 *
 * @property left 배너 왼쪽 가장자리의 x 좌표.
 * @property top 배너 위쪽 가장자리의 y 좌표.
 * @property width 배너 너비. 음수가 아니어야 한다.
 * @property height 배너 높이. 음수가 아니어야 한다.
 */
public data class BannerBounds(
    val left: Double,
    val top: Double,
    val width: Double,
    val height: Double,
) {
    init {
        require(
            listOf(left, top, width, height).all {
                it.isFinite()
            } && width >= 0 && height >= 0,
        ) { "Bounds must be finite with non-negative size" }
    }
}

/** 배너 테마다. 공식 `attachBanner`의 `theme` 옵션으로 전달한다. */
public enum class BannerTheme(
    internal val value: String,
) {
    AUTO("auto"),
    LIGHT("light"),
    DARK("dark"),
}

/** 배너 톤이다. 공식 `attachBanner`의 `tone` 옵션으로 전달한다. */
public enum class BannerTone(
    internal val value: String,
) {
    BLACK_AND_WHITE("blackAndWhite"),
    GREY("grey"),
}

/** 배너 형태다. 공식 `attachBanner`의 `variant` 옵션으로 전달한다. */
public enum class BannerVariant(
    internal val value: String,
) {
    CARD("card"),
    EXPANDED("expanded"),
}

/** [AdsApi.attachBanner]로 붙인 배너의 slot 이벤트다. 공식 배너 콜백을 옮긴다. */
public sealed interface BannerEvent {
    /** 배너 slot ID다. [AdsApi.destroyBanner]에 넘긴다. */
    public val slotId: String

    /** 광고 그룹 ID다. */
    public val adGroupId: String

    /**
     * 공식 `onAdRendered` 콜백에서 온 이벤트다.
     *
     * @property slotId 배너 slot ID.
     * @property adGroupId 광고 그룹 ID.
     * @property creativeId 공식 `adMetadata.creativeId` 값.
     * @property requestId 공식 `adMetadata.requestId` 값.
     */
    @ConsistentCopyVisibility
    public data class Rendered internal constructor(
        override val slotId: String,
        override val adGroupId: String,
        val creativeId: String,
        val requestId: String,
    ) : BannerEvent

    /**
     * 공식 `onAdViewable` 콜백에서 온 이벤트다.
     *
     * @property slotId 배너 slot ID.
     * @property adGroupId 광고 그룹 ID.
     * @property creativeId 공식 `adMetadata.creativeId` 값.
     * @property requestId 공식 `adMetadata.requestId` 값.
     */
    @ConsistentCopyVisibility
    public data class Viewable internal constructor(
        override val slotId: String,
        override val adGroupId: String,
        val creativeId: String,
        val requestId: String,
    ) : BannerEvent

    /**
     * 공식 `onAdClicked` 콜백에서 온 이벤트다.
     *
     * @property slotId 배너 slot ID.
     * @property adGroupId 광고 그룹 ID.
     * @property creativeId 공식 `adMetadata.creativeId` 값.
     * @property requestId 공식 `adMetadata.requestId` 값.
     */
    @ConsistentCopyVisibility
    public data class Clicked internal constructor(
        override val slotId: String,
        override val adGroupId: String,
        val creativeId: String,
        val requestId: String,
    ) : BannerEvent

    /**
     * 공식 `onAdImpression` 콜백에서 온 이벤트다.
     *
     * @property slotId 배너 slot ID.
     * @property adGroupId 광고 그룹 ID.
     * @property creativeId 공식 `adMetadata.creativeId` 값.
     * @property requestId 공식 `adMetadata.requestId` 값.
     */
    @ConsistentCopyVisibility
    public data class Impression internal constructor(
        override val slotId: String,
        override val adGroupId: String,
        val creativeId: String,
        val requestId: String,
    ) : BannerEvent

    /**
     * 공식 `onAdFailedToRender` 콜백에서 온 이벤트다.
     *
     * @property slotId 배너 slot ID.
     * @property adGroupId 광고 그룹 ID.
     * @property errorCode 공식 `error.code` 값. bridge는 오류 메시지를 넘기지 않는다.
     */
    @ConsistentCopyVisibility
    public data class FailedToRender internal constructor(
        override val slotId: String,
        override val adGroupId: String,
        val errorCode: Int,
    ) : BannerEvent

    /**
     * 공식 `onNoFill` 콜백에서 온 이벤트다.
     *
     * @property slotId 배너 slot ID.
     * @property adGroupId 광고 그룹 ID.
     */
    @ConsistentCopyVisibility
    public data class NoFill internal constructor(
        override val slotId: String,
        override val adGroupId: String,
    ) : BannerEvent
}

/** 전면 광고 표시 이벤트다. */
public sealed interface FullScreenAdEvent {
    /** 공식 `requested` 이벤트다. */
    public data object Requested : FullScreenAdEvent

    /** 공식 `show` 이벤트다. */
    public data object Show : FullScreenAdEvent

    /** 공식 `impression` 이벤트다. */
    public data object Impression : FullScreenAdEvent

    /** 공식 `clicked` 이벤트다. */
    public data object Clicked : FullScreenAdEvent

    /** 공식 `dismissed` 이벤트다. 이 이벤트 뒤에 흐름이 끝난다. */
    public data object Dismissed : FullScreenAdEvent

    /** 공식 `failedToShow` 이벤트다. 이 이벤트 뒤에 흐름이 끝난다. */
    public data object FailedToShow : FullScreenAdEvent

    /**
     * 공식 `userEarnedReward` 이벤트다. 보상은 이 이벤트에서만 지급한다.
     *
     * @property unitType 공식 `data.unitType` 값.
     * @property unitAmount 공식 `data.unitAmount` 값.
     */
    @ConsistentCopyVisibility
    public data class UserEarnedReward internal constructor(
        val unitType: String,
        val unitAmount: Double,
    ) : FullScreenAdEvent
}

/**
 * [AdMobApi.loadAppsInTossAdMob]의 결과다.
 *
 * @property adGroupId 광고 그룹 ID.
 * @property adUnitId 공식 응답의 `adUnitId` 값.
 * @property responseInfo 광고 로드 응답 정보.
 */
@ConsistentCopyVisibility
public data class AdMobLoadResult internal constructor(
    val adGroupId: String,
    val adUnitId: String,
    val responseInfo: AdMobResponseInfo,
)

/**
 * 광고 로드 응답 정보다.
 *
 * @property adNetworkInfoArray 공식 응답의 `adNetworkInfoArray` 값.
 * @property loadedAdNetworkInfo 공식 응답의 `loadedAdNetworkInfo` 값. 값이 없으면 null이다.
 * @property responseId 공식 응답의 `responseId` 값. 값이 없으면 null이다.
 */
@ConsistentCopyVisibility
public data class AdMobResponseInfo internal constructor(
    val adNetworkInfoArray: List<AdNetworkInfo>,
    val loadedAdNetworkInfo: AdNetworkInfo?,
    val responseId: String?,
)

/**
 * 광고를 채운 네트워크 정보다.
 *
 * @property adNetworkClassName 광고 네트워크 어댑터 클래스 이름.
 * @property adSourceId 광고 소스 ID.
 * @property adSourceInstanceId 광고 소스 인스턴스 ID.
 * @property adSourceInstanceName 광고 소스 인스턴스 이름.
 * @property adSourceName 광고 소스 이름.
 */
@ConsistentCopyVisibility
public data class AdNetworkInfo internal constructor(
    val adSourceId: String,
    val adSourceName: String,
    val adSourceInstanceId: String,
    val adSourceInstanceName: String,
    val adNetworkClassName: String?,
)

private fun requireAdGroupId(adGroupId: String) = require(adGroupId.isNotBlank()) { "adGroupId is required" }

private fun adGroupPayload(adGroupId: String): JsonObject {
    requireAdGroupId(adGroupId)
    return buildJsonObject { put("adGroupId", adGroupId) }
}

private fun AppsInTossClient.adEvents(
    method: String,
    payload: JsonObject,
): Flow<FullScreenAdEvent> =
    stream(method, payload)
        .mapNotNull { decode("ad event") { it.toAdEvent() } }
        .transformWhile {
            emit(it)
            it != FullScreenAdEvent.Dismissed && it != FullScreenAdEvent.FailedToShow
        }

// 기존 광고 흐름이 계속 동작하도록 새 SDK의 알 수 없는 이벤트 타입은 건너뛴다.
private fun JsonObject.toAdEvent(): FullScreenAdEvent? =
    when (string("type")) {
        "requested" -> {
            FullScreenAdEvent.Requested
        }

        "show" -> {
            FullScreenAdEvent.Show
        }

        "impression" -> {
            FullScreenAdEvent.Impression
        }

        "clicked" -> {
            FullScreenAdEvent.Clicked
        }

        "dismissed" -> {
            FullScreenAdEvent.Dismissed
        }

        "failedToShow" -> {
            FullScreenAdEvent.FailedToShow
        }

        "userEarnedReward" -> {
            getValue("data").jsonObject.let {
                FullScreenAdEvent.UserEarnedReward(
                    it.string("unitType"),
                    it
                        .getValue("unitAmount")
                        .jsonPrimitive
                        .also { amount ->
                            require(!amount.isString)
                        }.double,
                )
            }
        }

        else -> {
            null
        }
    }

private fun JsonObject.toBannerEvent(): BannerEvent? {
    val slotId = string("slotId")
    val adGroupId = string("adGroupId")
    return when (string("type")) {
        "rendered" -> BannerEvent.Rendered(slotId, adGroupId, string("creativeId"), string("requestId"))
        "viewable" -> BannerEvent.Viewable(slotId, adGroupId, string("creativeId"), string("requestId"))
        "clicked" -> BannerEvent.Clicked(slotId, adGroupId, string("creativeId"), string("requestId"))
        "impression" -> BannerEvent.Impression(slotId, adGroupId, string("creativeId"), string("requestId"))
        "failedToRender" -> BannerEvent.FailedToRender(slotId, adGroupId, getValue("code").jsonPrimitive.also { require(!it.isString) }.int)
        "noFill" -> BannerEvent.NoFill(slotId, adGroupId)
        else -> null
    }
}

private fun JsonObject.toAdNetworkInfo() =
    AdNetworkInfo(
        adSourceId = string("adSourceId"),
        adSourceName = string("adSourceName"),
        adSourceInstanceId = string("adSourceInstanceId"),
        adSourceInstanceName = string("adSourceInstanceName"),
        adNetworkClassName = optionalString("adNetworkClassName"),
    )

private fun JsonObject.optionalString(key: String): String? = if (getValue(key) is JsonNull) null else string(key)

private fun BannerBounds.toJson() =
    buildJsonObject {
        put("left", left)
        put("top", top)
        put("width", width)
        put("height", height)
    }
