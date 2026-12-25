package io.github.l2hyunwoo.ait

import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*

/**
 * 인앱 결제다. 모든 지급은 앱 서버가 결정한다. `grant`에서 서버를 호출하고 그 응답을 반환한다.
 * `grant`가 false를 반환하거나 예외를 던지거나 끝나지 않으면(취소 또는 [AppsInTossClient.close]) 호스트는
 * 지급 실패로 기록한다. 이런 주문은 [getPendingOrders]와 [completeProductGrant]로 복구한다.
 */
public class IapApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** 단건 주문 페이지를 연다. 앱 서버가 주문을 지급하면 [grant]가 true를 반환한다. [Capability.IAP]가 필요하다. */
    public suspend fun createOneTimePurchaseOrder(
        sku: String,
        grant: suspend (orderId: String) -> Boolean,
    ): PurchaseResult {
        require(sku.isNotBlank()) { "SKU cannot be blank" }
        return order("iapOneTimeOrder", buildJsonObject { put("sku", sku) }) { grant(it.string("orderId")) }
    }

    /** 구독 주문 페이지를 연다. [offerId]가 null이면 기본 가격을 쓴다. [Capability.IAP_SUBSCRIPTION]가 필요하다. */
    public suspend fun createSubscriptionPurchaseOrder(
        sku: String,
        offerId: String? = null,
        grant: suspend (orderId: String, subscriptionId: String?) -> Boolean,
    ): PurchaseResult {
        require(sku.isNotBlank()) { "SKU cannot be blank" }
        require(offerId == null || offerId.isNotBlank()) { "Offer id cannot be blank" }
        val payload =
            buildJsonObject {
                put("sku", sku)
                put("offerId", offerId)
            }
        return order("iapSubscriptionOrder", payload) { grant(it.string("orderId"), it.optionalString("subscriptionId")) }
    }

    /** [Capability.IAP]가 필요하다. */
    public suspend fun getProductItemList(): List<IapProduct> {
        val result = client.call("iapProducts")
        return decode("product list") {
            Json
                .parseToJsonElement(result)
                .jsonObject
                .getValue("products")
                .jsonArray
                .map { it.jsonObject.toProduct() }
        }
    }

    /** 결제는 됐지만 아직 지급 완료를 보고하지 않은 주문이다. [Capability.IAP]가 필요하다. */
    public suspend fun getPendingOrders(): List<PendingOrder> {
        val result = client.call("iapPendingOrders")
        return decode("pending orders") {
            Json.parseToJsonElement(result).jsonObject.getValue("orders").jsonArray.map {
                val obj = it.jsonObject
                PendingOrder(obj.string("orderId"), obj.string("sku"), obj.string("paymentCompletedDate"))
            }
        }
    }

    /** 이전 페이지의 [CompletedOrRefundedOrders.nextKey]를 [key]로 넘긴다. null이면 첫 페이지를 읽는다. [Capability.IAP]가 필요하다. */
    public suspend fun getCompletedOrRefundedOrders(key: String? = null): CompletedOrRefundedOrders {
        require(key == null || key.isNotBlank()) { "Page key cannot be blank" }
        val result = client.call("iapCompletedOrders", buildJsonObject { put("key", key) })
        return decode("completed orders") {
            val obj = Json.parseToJsonElement(result).jsonObject
            CompletedOrRefundedOrders(
                hasNext = obj.getValue("hasNext").jsonPrimitive.boolean,
                nextKey = obj.optionalString("nextKey"),
                orders =
                    obj.getValue("orders").jsonArray.map {
                        val order = it.jsonObject
                        CompletedOrRefundedOrder(
                            order.string("orderId"),
                            order.string("sku"),
                            OrderStatus.entries.decodeOr(OrderStatus.UNKNOWN, order.string("status")),
                            order.string("date"),
                        )
                    },
            )
        }
    }

    /** 앱 서버가 [orderId]를 지급했음을 보고하고 호스트의 결과를 반환한다. [Capability.IAP]가 필요하다. */
    public suspend fun completeProductGrant(orderId: String): Boolean {
        require(orderId.isNotBlank()) { "Order id cannot be blank" }
        val result = client.call("iapCompleteGrant", buildJsonObject { put("orderId", orderId) })
        return decode("grant completion") { Json.parseToJsonElement(result).jsonPrimitive.boolean }
    }

    /** [Capability.IAP_SUBSCRIPTION]가 필요하다. */
    public suspend fun getSubscriptionInfo(orderId: String): SubscriptionInfo {
        require(orderId.isNotBlank()) { "Order id cannot be blank" }
        val result = client.call("iapSubscriptionInfo", buildJsonObject { put("orderId", orderId) })
        return decode("subscription info") {
            val obj =
                Json
                    .parseToJsonElement(result)
                    .jsonObject
                    .getValue("subscription")
                    .jsonObject
            SubscriptionInfo(
                catalogId = obj.getValue("catalogId").jsonPrimitive.long,
                status = obj.string("status"),
                expiresAt = obj.optionalString("expiresAt"),
                isAutoRenew = obj.getValue("isAutoRenew").jsonPrimitive.boolean,
                gracePeriodExpiresAt = obj.optionalString("gracePeriodExpiresAt"),
                isAccessible = obj.getValue("isAccessible").jsonPrimitive.boolean,
            )
        }
    }

    private suspend fun order(
        method: String,
        payload: JsonObject,
        grant: suspend (JsonObject) -> Boolean,
    ): PurchaseResult {
        val event = client.stream(method, payload) { JsonPrimitive(grant(it)) }.first()
        return decode("purchase order") {
            when (event.string("type")) {
                "success" -> PurchaseResult.Success(event.getValue("data").jsonObject.toOrder())
                "error" -> PurchaseResult.Failure(PurchaseError.valueOf(event.string("code")))
                else -> error("Unknown order event")
            }
        }
    }
}

private fun JsonObject.optionalString(key: String): String? = this[key]?.takeUnless { it is JsonNull }?.let { string(key) }

private fun JsonObject.toOrder() =
    PurchaseOrder(
        orderId = string("orderId"),
        displayName = string("displayName"),
        displayAmount = string("displayAmount"),
        amount = getValue("amount").jsonPrimitive.double,
        currency = string("currency"),
        fraction = getValue("fraction").jsonPrimitive.int,
        miniAppIconUrl = optionalString("miniAppIconUrl"),
    )

private fun JsonObject.toProduct(): IapProduct {
    val type = IapProductType.entries.decodeOr(IapProductType.UNKNOWN, string("type"))
    return IapProduct(
        sku = string("sku"),
        type = type,
        displayName = string("displayName"),
        displayAmount = string("displayAmount"),
        iconUrl = string("iconUrl"),
        description = string("description"),
        renewalCycle =
            if (type ==
                IapProductType.SUBSCRIPTION
            ) {
                RenewalCycle.entries.decodeOr(RenewalCycle.UNKNOWN, string("renewalCycle"))
            } else {
                null
            },
        offers =
            this["offers"]
                ?.takeUnless { it is JsonNull }
                ?.jsonArray
                ?.map {
                    val offer = it.jsonObject
                    val offerType = IapOfferType.entries.decodeOr(IapOfferType.UNKNOWN, offer.string("type"))
                    val displayAmount =
                        when (offerType) {
                            IapOfferType.FREE_TRIAL -> null
                            IapOfferType.UNKNOWN -> offer.optionalString("displayAmount")
                            else -> offer.string("displayAmount")
                        }
                    IapOffer(offerType, offer.string("offerId"), offer.string("period"), displayAmount)
                }.orEmpty(),
    )
}

/** 주문 흐름의 결과다. */
public sealed interface PurchaseResult {
    /**
     * 주문이 성공했다.
     *
     * @property order 공식 성공 이벤트의 주문 정보.
     */
    @ConsistentCopyVisibility
    public data class Success internal constructor(
        val order: PurchaseOrder,
    ) : PurchaseResult

    /**
     * 주문이 실패했다.
     *
     * @property error 공식 주문 오류 코드.
     */
    @ConsistentCopyVisibility
    public data class Failure internal constructor(
        val error: PurchaseError,
    ) : PurchaseResult
}

/** 문서화된 주문 오류 코드다. [PRODUCT_NOT_GRANTED_BY_PARTNER]는 지급이 false이거나 실패한 뒤에 온다. */
public enum class PurchaseError {
    INVALID_PRODUCT_ID,
    PAYMENT_PENDING,
    NETWORK_ERROR,
    INVALID_USER_ENVIRONMENT,
    ITEM_ALREADY_OWNED,
    APP_MARKET_VERIFICATION_FAILED,
    TOSS_SERVER_VERIFICATION_FAILED,
    INTERNAL_ERROR,
    KOREAN_ACCOUNT_ONLY,
    USER_CANCELED,
    PRODUCT_NOT_GRANTED_BY_PARTNER,
}

/**
 * 성공한 주문 정보다.
 *
 * @property orderId 주문 ID.
 * @property displayName 공식 응답의 `displayName` 값.
 * @property displayAmount 공식 응답의 `displayAmount` 값.
 * @property amount 공식 응답의 `amount` 값.
 * @property currency 공식 응답의 `currency` 값.
 * @property fraction 공식 응답의 `fraction` 값.
 * @property miniAppIconUrl 공식 응답의 `miniAppIconUrl` 값. 값이 없으면 null이다.
 */
@ConsistentCopyVisibility
public data class PurchaseOrder internal constructor(
    val orderId: String,
    val displayName: String,
    val displayAmount: String,
    val amount: Double,
    val currency: String,
    val fraction: Int,
    val miniAppIconUrl: String?,
)

/** 인앱 상품 유형이다. */
public enum class IapProductType {
    CONSUMABLE,
    NON_CONSUMABLE,
    SUBSCRIPTION,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN,
}

/** 구독 상품의 갱신 주기다. */
public enum class RenewalCycle {
    WEEKLY,
    MONTHLY,
    YEARLY,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN,
}

/** 구독 상품 오퍼의 유형이다. */
public enum class IapOfferType {
    FREE_TRIAL,
    NEW_SUBSCRIPTION,
    RETURNING,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN,
}

/**
 * [renewalCycle]은 [IapProductType.SUBSCRIPTION]에서만 값이 있다.
 *
 * @property sku 상품 SKU.
 * @property type 상품 유형.
 * @property displayName 공식 응답의 `displayName` 값.
 * @property displayAmount 공식 응답의 `displayAmount` 값.
 * @property iconUrl 공식 응답의 `iconUrl` 값.
 * @property description 공식 응답의 `description` 값.
 * @property renewalCycle 구독 갱신 주기. 구독 상품이 아니면 null이다.
 * @property offers 구독 상품의 오퍼 목록. 공식 응답에 오퍼가 없으면 빈 목록이다.
 */
@ConsistentCopyVisibility
public data class IapProduct internal constructor(
    val sku: String,
    val type: IapProductType,
    val displayName: String,
    val displayAmount: String,
    val iconUrl: String,
    val description: String,
    val renewalCycle: RenewalCycle?,
    val offers: List<IapOffer>,
)

/**
 * [IapOfferType.FREE_TRIAL]에서는 [displayAmount]가 null이다.
 *
 * @property type 오퍼 유형.
 * @property offerId 오퍼 ID. [IapApi.createSubscriptionPurchaseOrder]의 `offerId`로 넘긴다.
 * @property period 공식 응답의 `period` 값.
 * @property displayAmount 공식 응답의 `displayAmount` 값.
 */
@ConsistentCopyVisibility
public data class IapOffer internal constructor(
    val type: IapOfferType,
    val offerId: String,
    val period: String,
    val displayAmount: String?,
)

/**
 * 결제는 됐지만 아직 지급 완료를 보고하지 않은 주문이다.
 *
 * @property orderId 주문 ID.
 * @property sku 상품 SKU.
 * @property paymentCompletedDate 공식 응답의 `paymentCompletedDate` 값.
 */
@ConsistentCopyVisibility
public data class PendingOrder internal constructor(
    val orderId: String,
    val sku: String,
    val paymentCompletedDate: String,
)

/** 완료·환불 주문의 상태다. */
public enum class OrderStatus {
    COMPLETED,
    REFUNDED,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN,
}

/**
 * 완료되거나 환불된 주문이다.
 *
 * @property orderId 주문 ID.
 * @property sku 상품 SKU.
 * @property status 주문 상태.
 * @property date 공식 응답의 `date` 값.
 */
@ConsistentCopyVisibility
public data class CompletedOrRefundedOrder internal constructor(
    val orderId: String,
    val sku: String,
    val status: OrderStatus,
    val date: String,
)

/**
 * 완료·환불 주문 목록의 한 페이지다.
 *
 * @property hasNext 다음 페이지가 있으면 true다.
 * @property nextKey 다음 페이지를 읽을 때 [IapApi.getCompletedOrRefundedOrders]에 넘기는 키. 값이 없으면 null이다.
 * @property orders 이 페이지의 주문 목록.
 */
@ConsistentCopyVisibility
public data class CompletedOrRefundedOrders internal constructor(
    val hasNext: Boolean,
    val nextKey: String?,
    val orders: List<CompletedOrRefundedOrder>,
)

/**
 * 공식 타입이 문서에 없는 값도 허용하므로 [status]는 문자열로 둔다.
 *
 * @property catalogId 공식 응답의 `catalogId` 값.
 * @property status 구독 상태. 공식 타입에 정의된 값은 `ACTIVE`, `EXPIRED`, `IN_GRACE_PERIOD`, `ON_HOLD`, `PAUSED`, `REVOKED`다.
 * @property expiresAt 공식 응답의 `expiresAt` 값. 값이 없으면 null이다.
 * @property isAutoRenew 공식 응답의 `isAutoRenew` 값.
 * @property gracePeriodExpiresAt 공식 응답의 `gracePeriodExpiresAt` 값. 값이 없으면 null이다.
 * @property isAccessible 공식 응답의 `isAccessible` 값.
 */
@ConsistentCopyVisibility
public data class SubscriptionInfo internal constructor(
    val catalogId: Long,
    val status: String,
    val expiresAt: String?,
    val isAutoRenew: Boolean,
    val gracePeriodExpiresAt: String?,
    val isAccessible: Boolean,
)
