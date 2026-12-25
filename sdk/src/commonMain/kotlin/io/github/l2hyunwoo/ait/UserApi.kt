package io.github.l2hyunwoo.ait

import kotlinx.serialization.json.*

/** 사용자 키와 동의 데이터를 다루는 공식 `User` API다. */
public class UserApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** 익명 사용자 키 해시를 반환한다. [Capability.USER_ID]가 필요하다. */
    public suspend fun getAnonymousKey(): String {
        val result = client.call("anonymousKey")
        return decode("user key") {
            val obj = Json.parseToJsonElement(result).jsonObject
            require(obj.string("type") == "HASH")
            obj.string("hash").also { require(it.isNotBlank()) }
        }
    }

    /** 서버가 익명 키로 교환할 일회용 코드를 발급한다. [Capability.USER_KEY_AUTH_CODE]가 필요하다. */
    public suspend fun createAnonymousKeyAuthCode(): AnonymousKeyAuthCode {
        val result = client.call("anonymousKeyAuthCode")
        return decode("anonymous key auth code") {
            val obj = Json.parseToJsonElement(result).jsonObject
            AnonymousKeyAuthCode(obj.string("code").also { require(it.isNotBlank()) }, obj.getValue("expiresIn").jsonPrimitive.int)
        }
    }

    /**
     * [consentedUserDataKey]로 등록한 데이터 묶음을 요청하고, 동의가 필요하면 약관을 보여 준다.
     * [Capability.CONSENTED_DATA]가 필요하다.
     */
    public suspend fun getConsentedData(
        consentedUserDataKey: String,
        shouldRequestAgreementWhenUserDeclined: Boolean? = null,
    ): ConsentedDataResult {
        require(consentedUserDataKey.isNotBlank()) { "consentedUserDataKey cannot be blank" }
        val payload =
            buildJsonObject {
                put("consentedUserDataKey", consentedUserDataKey)
                shouldRequestAgreementWhenUserDeclined?.let { put("shouldRequestAgreementWhenUserDeclined", it) }
            }
        val result = client.call("consentedData", payload)
        return decode("consented data") {
            val obj = Json.parseToJsonElement(result).jsonObject
            val data = obj["data"]
            if (data != null) {
                ConsentedDataResult.Consented(
                    data.jsonObject.mapValues { (_, value) ->
                        value.jsonPrimitive.also { require(it.isString) }.content
                    },
                )
            } else {
                ConsentedDataResult.Failed(ConsentedDataError.valueOf(obj.string("errorCode")))
            }
        }
    }

    /** [ageGates]에 대한 iOS 신고 연령대를 읽는다. [Capability.DECLARED_AGE_RANGE]가 필요하다. */
    public suspend fun getDeclaredAgeRange(ageGates: List<Int>): DeclaredAgeRange {
        val result = client.call("declaredAgeRange", buildJsonObject { putJsonArray("ageGates") { ageGates.forEach { add(it) } } })
        return decode("declared age range") {
            val obj = Json.parseToJsonElement(result).jsonObject
            DeclaredAgeRange(
                status = DeclaredAgeRangeStatus.entries.decodeOr(DeclaredAgeRangeStatus.UNKNOWN, obj.string("status")),
                lowerBound = obj.optional("lowerBound")?.int,
                upperBound = obj.optional("upperBound")?.int,
                ageRangeDeclaration = obj.optional("ageRangeDeclaration")?.also { require(it.isString) }?.content,
                activeParentalControls =
                    obj.getValue("activeParentalControls").jsonArray.map {
                        it.jsonPrimitive
                            .also { p ->
                                require(p.isString)
                            }.content
                    },
                isEligibleForAgeFeatures = obj.optional("isEligibleForAgeFeatures")?.boolean,
                errorCode = obj.optional("errorCode")?.also { require(it.isString) }?.content,
            )
        }
    }

    private fun JsonObject.optional(key: String): JsonPrimitive? = get(key)?.takeUnless { it is JsonNull }?.jsonPrimitive
}

/**
 * [expiresIn]초가 지나기 전에 [code]를 서버로 보낸다. 한 번만 쓸 수 있다.
 *
 * @property code 익명 키로 교환할 일회용 코드.
 * @property expiresIn 코드의 유효 시간(초).
 */
@ConsistentCopyVisibility
public data class AnonymousKeyAuthCode internal constructor(
    val code: String,
    val expiresIn: Int,
)

/** [UserApi.getConsentedData]의 결과다. */
public sealed interface ConsentedDataResult {
    /**
     * 키는 `USER_NAME` 같은 공식 `ConsentedUserDataKey` 이름이다. 값이 없는 항목은 빠진다.
     *
     * @property data 동의 데이터의 키와 값.
     */
    @ConsistentCopyVisibility
    public data class Consented internal constructor(
        val data: Map<String, String>,
    ) : ConsentedDataResult

    /**
     * 데이터를 받지 못했다.
     *
     * @property code 공식 오류 코드.
     */
    @ConsistentCopyVisibility
    public data class Failed internal constructor(
        val code: ConsentedDataError,
    ) : ConsentedDataResult
}

/** 공식 `GetConsentedUserDataErrorCode` 값이다. */
public enum class ConsentedDataError {
    USER_DECLINED,
    UNAVAILABLE,
    TERMS_NOT_SET,
    INVALID_REQUEST,
    CANCELED,
    CONSENTED_USER_DATA_AGREEMENT_FAILED,
    CONSENTED_USER_DATA_INVALID_DATA,
}

/**
 * iOS 신고 연령대 조회 결과다.
 *
 * @property activeParentalControls 공식 응답의 `activeParentalControls` 값.
 * @property ageRangeDeclaration 공식 응답의 `ageRangeDeclaration` 값.
 * @property errorCode 공식 응답의 `errorCode` 값.
 * @property isEligibleForAgeFeatures 공식 응답의 `isEligibleForAgeFeatures` 값.
 * @property lowerBound 연령대의 하한. 응답에 없으면 null이다.
 * @property status 조회 상태.
 * @property upperBound 연령대의 상한. 응답에 없으면 null이다.
 */
@ConsistentCopyVisibility
public data class DeclaredAgeRange internal constructor(
    val status: DeclaredAgeRangeStatus,
    val lowerBound: Int?,
    val upperBound: Int?,
    val ageRangeDeclaration: String?,
    val activeParentalControls: List<String>,
    val isEligibleForAgeFeatures: Boolean?,
    val errorCode: String?,
)

/** 공식 `DeclaredAgeRange.status` 값이다. */
public enum class DeclaredAgeRangeStatus {
    SHARING,
    DECLINED_SHARING,
    UNSUPPORTED_OS,
    NOT_AVAILABLE,
    INVALID_REQUEST,
    FAILED,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN,
}
