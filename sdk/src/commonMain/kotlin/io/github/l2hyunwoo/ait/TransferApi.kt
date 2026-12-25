package io.github.l2hyunwoo.ait

import kotlinx.serialization.json.*

/**
 * 토스 송금 화면을 연다. 송금 승인과 결과 판단은 앱 서버의 책임이다.
 *
 * 공식 송금 오류는 [ErrorCode.SDK_FAILURE]로 실패하고, [AppsInTossException.reason]에 [TransferErrorReasons]의 값이 들어간다.
 */
public class TransferApi internal constructor(
    private val client: AppsInTossClient,
) {
    /**
     * 송금 화면을 연다. [Capability.TRANSFER]가 필요하다.
     *
     * 앱인토스 콘솔에서 송금 기능 승인을 받아야 한다. 승인 전에는 [AppsInTossException.reason]이 [TransferErrorReasons.FEATURE_NOT_APPROVED]다.
     *
     * 결과는 사용자가 화면을 끝까지 진행했는지만 알려 준다. 최종 상태는 [getResult]나 앱 서버에서 확인한다.
     *
     * @param amount 원 단위 금액. 양수여야 하며, null이면 사용자가 화면에서 입력한다.
     * @param deposit 입금 계좌. null이면 사용자가 화면에서 고른다.
     */
    public suspend fun request(
        amount: Long? = null,
        deposit: TransferDeposit? = null,
    ): TransferRequestResult {
        require(amount == null || amount in 1..MAX_SAFE_INTEGER) { "Amount must be a positive safe integer" }
        val result =
            client.call(
                "transferRequest",
                buildJsonObject {
                    amount?.let { put("amount", it) }
                    deposit?.let {
                        put("depositBankCode", it.bankCode)
                        put("depositAccountNo", it.accountNo)
                    }
                },
            )
        return decode("Transfer") {
            val obj = Json.parseToJsonElement(result).jsonObject
            TransferRequestResult(obj.getValue("success").jsonPrimitive.boolean, obj.string("transferId"))
        }
    }

    /** [transferId] 송금의 현재 상태를 조회한다. 지연 이체 추적과 화면 재진입 복구에 쓴다. [Capability.TRANSFER]가 필요하다. */
    public suspend fun getResult(transferId: String): TransferResult {
        require(transferId.isNotBlank()) { "Transfer ID cannot be blank" }
        val result = client.call("transferResult", buildJsonObject { put("transferId", transferId) })
        return decode("Transfer") {
            val obj = Json.parseToJsonElement(result).jsonObject
            TransferResult(
                transferId = obj.string("transferId"),
                status = TransferStatus.entries.decodeOr(TransferStatus.UNKNOWN, obj.string("status")),
                amount = obj.optional("amount")?.also { require(!it.isString) }?.long,
                completedAt = obj.optional("completedAt")?.also { require(it.isString) }?.content,
                expiredAt = obj.string("expiredAt"),
            )
        }
    }

    private fun JsonObject.optional(key: String): JsonPrimitive? = get(key)?.takeUnless { it is JsonNull }?.jsonPrimitive

    private companion object {
        // JS number로 정확히 표현되는 최대 정수다.
        const val MAX_SAFE_INTEGER = 9_007_199_254_740_991L
    }
}

/**
 * 송금받을 계좌다. 계좌번호는 로그나 오류 메시지에 남기지 않는다.
 *
 * @property bankCode 은행 코드. [TransferBankCodes]의 값을 쓴다.
 * @property accountNo 계좌번호.
 */
public class TransferDeposit(
    public val bankCode: Int,
    public val accountNo: String,
) {
    init {
        require(bankCode >= 0) { "Bank code cannot be negative" }
        require(accountNo.isNotBlank()) { "Account number cannot be blank" }
    }
}

/**
 * 송금 화면의 결과다.
 *
 * @property success 사용자가 송금 화면을 끝까지 진행하면 true, 취소하거나 화면을 닫으면 false다. 송금 완료를 뜻하지 않는다.
 * @property transferId 송금 ID. [success]가 false여도 들어 있으며 [TransferApi.getResult]에 쓴다.
 */
@ConsistentCopyVisibility
public data class TransferRequestResult internal constructor(
    val success: Boolean,
    val transferId: String,
)

/**
 * 송금의 현재 상태다. 시각은 시간대 없는 한국 시간(KST) 문자열이다.
 *
 * @property transferId 송금 ID.
 * @property status 송금 상태.
 * @property amount 확정된 원 단위 금액. 확정 전이면 null이다.
 * @property completedAt 종결 시각. 종결 전이면 null이다.
 * @property expiredAt 이 시각까지 송금하지 않으면 [TransferStatus.EXPIRED]가 된다.
 */
@ConsistentCopyVisibility
public data class TransferResult internal constructor(
    val transferId: String,
    val status: TransferStatus,
    val amount: Long?,
    val completedAt: String?,
    val expiredAt: String,
)

/** 송금 상태다. 취소 상태는 없으며, 송금 화면에서 나간 거래는 [RESERVED]로 남았다가 만료되면 [EXPIRED]가 된다. */
public enum class TransferStatus {
    /** 송금 전이다. */
    RESERVED,

    /** 지연 이체를 처리하고 있다. */
    PENDING,

    /** 송금을 마쳤다. */
    SUCCESS,

    /** 송금에 실패했다. */
    FAILED,

    /** 송금이 만료됐다. */
    EXPIRED,

    /** 이 SDK가 모르는 상태다. 송금 완료로 처리하지 말고 앱 서버에서 확인한다. */
    UNKNOWN,
}

/** 공식 송금 오류 코드다. [AppsInTossException.reason]과 비교한다. */
public object TransferErrorReasons {
    /** 송금 ID에 해당하는 송금이 없다. */
    public const val TRANSFER_NOT_FOUND: String = "TRANSFER_NOT_FOUND"

    /** 송금 서비스를 일시적으로 쓸 수 없다. */
    public const val SERVICE_UNAVAILABLE: String = "SERVICE_UNAVAILABLE"

    /** 앱이 송금 기능 승인을 받지 않았다. */
    public const val FEATURE_NOT_APPROVED: String = "FEATURE_NOT_APPROVED"

    /** 요청 값이 잘못됐다. */
    public const val INVALID_PARAMS: String = "INVALID_PARAMS"

    /** 송금 발급이 거절됐다. */
    public const val ISSUE_REJECTED: String = "ISSUE_REJECTED"

    /** 그 밖의 송금 오류다. */
    public const val UNKNOWN_ERROR: String = "UNKNOWN_ERROR"
}

/** 공식 `Transfer.bankCodes`의 금융결제원 기관 코드다. [TransferDeposit.bankCode]에 쓴다. 유효성은 송금 시점에 판정된다. */
public object TransferBankCodes {
    /** 토스뱅크 */
    public const val TOSSBANK: Int = 92

    /** 카카오뱅크 */
    public const val KAKAOBANK: Int = 90

    /** 케이뱅크 */
    public const val KBANK: Int = 89

    /** KB국민은행 */
    public const val KOOKMIN: Int = 4

    /** 신한은행 */
    public const val SHINHAN: Int = 88

    /** 우리은행 */
    public const val WOORI: Int = 20

    /** 하나은행 */
    public const val HANA: Int = 81

    /** IBK기업은행 */
    public const val IBK: Int = 3

    /** KDB산업은행 */
    public const val KDBBANK: Int = 2

    /** NH농협은행 */
    public const val NONGHYEOP: Int = 11

    /** 농축협 */
    public const val LOCALNONGHYEOP: Int = 12

    /** SC제일은행 */
    public const val SC: Int = 23

    /** 씨티은행 */
    public const val CITI: Int = 27

    /** iM뱅크 */
    public const val IMBANK: Int = 31

    /** 부산은행 */
    public const val BUSANBANK: Int = 32

    /** 경남은행 */
    public const val KYONGNAMBANK: Int = 39

    /** 광주은행 */
    public const val GWANGJUBANK: Int = 34

    /** 전북은행 */
    public const val JEONBUKBANK: Int = 37

    /** 제주은행 */
    public const val JEJUBANK: Int = 35

    /** 수협은행 */
    public const val SUHYEOP: Int = 7

    /** 우체국 */
    public const val POST: Int = 71

    /** 새마을금고 */
    public const val SAEMAUL: Int = 45

    /** 신협 */
    public const val SHINHYEOP: Int = 48

    /** 저축은행 */
    public const val SAVINGBANK: Int = 50

    /** 산림조합 */
    public const val SANLIM: Int = 64

    /** 토스증권 */
    public const val TOSS_SECURITIES: Int = 271

    /** 미래에셋증권 */
    public const val MIRAE_ASSET_SECURITIES: Int = 238

    /** 삼성증권 */
    public const val SAMSUNG_SECURITIES: Int = 240

    /** 한국투자증권 */
    public const val KOREA_INVESTMENT_AND_SECURITIES: Int = 243

    /** NH투자증권 */
    public const val NH_INVESTMENT_AND_SECURITIES: Int = 247

    /** 키움증권 */
    public const val KIWOOM_SECURITIES: Int = 264

    /** KB증권 */
    public const val KB_SECURITIES: Int = 218

    /** 신한투자증권 */
    public const val SHINHAN_SECURITIES: Int = 278

    /** 하나증권 */
    public const val HANA_SECURITIES: Int = 270

    /** 대신증권 */
    public const val DAISHIN_SECURITIES: Int = 267

    /** 메리츠증권 */
    public const val MERITZ_SECURITIES: Int = 287

    /** 교보증권 */
    public const val KYOBO_SECURITIES: Int = 261

    /** 한화투자증권 */
    public const val HANWHA_INVESTMENT_AND_SECURITIES: Int = 269

    /** SK증권 */
    public const val SK_SECURITIES: Int = 266

    /** 유안타증권 */
    public const val YUANTA_SECURITIES: Int = 209

    /** 유진투자증권 */
    public const val EUGENE_INVESTMENT_AND_SECURITIES: Int = 280

    /** DB증권 */
    public const val DB_SECURITIES: Int = 279

    /** 신영증권 */
    public const val SHINYOUNG_SECURITIES: Int = 291

    /** 카카오페이증권 */
    public const val KAKAOPAY_SECURITIES: Int = 288
}
