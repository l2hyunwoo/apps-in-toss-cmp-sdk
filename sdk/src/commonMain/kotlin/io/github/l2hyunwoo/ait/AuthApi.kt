package io.github.l2hyunwoo.ait

import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.*

/** 토스 로그인·연동 확인·토스 인증서 서명 API다. */
public class AuthApi internal constructor(
    private val client: AppsInTossClient,
) {
    private val loginMutex = Mutex()

    /** [Capability.TOSS_LOGIN]가 필요하다. 다른 로그인이 진행 중이면 [ErrorCode.IN_PROGRESS]로 실패한다. */
    public suspend fun login(): TossLoginAuthorization {
        client.checkAvailable()
        if (!loginMutex.tryLock()) throw AppsInTossException(ErrorCode.IN_PROGRESS, "A login is already in progress")
        try {
            val result = client.call("login")
            return decode("login") {
                val obj = Json.parseToJsonElement(result).jsonObject
                val code = obj.string("authorizationCode")
                val referrer = obj.string("referrer")
                require(code.isNotBlank() && referrer in setOf("DEFAULT", "SANDBOX"))
                TossLoginAuthorization(code, referrer)
            }
        } finally {
            loginMutex.unlock()
        }
    }

    /** 사용자가 토스 로그인을 연동했는지 반환한다. [Capability.TOSS_LOGIN_INTEGRATION]가 필요하다. */
    public suspend fun isIntegrated(): Boolean {
        val result = client.call("isIntegrated")
        return decode("login integration") { Json.parseToJsonElement(result).jsonPrimitive.boolean }
    }

    /** 토스 인증서로 거래 [txId]에 서명한다. [Capability.TOSS_SIGN]가 필요하다. */
    public suspend fun sign(txId: String) {
        require(txId.isNotBlank()) { "txId cannot be blank" }
        client.call("sign", buildJsonObject { put("txId", txId) })
    }
}

/**
 * [AuthApi.login]의 결과다. 두 값은 서버로 전달해 교환한다.
 *
 * @property authorizationCode 토스 로그인 인가 코드.
 * @property referrer 공식 `referrer` 값. `DEFAULT` 또는 `SANDBOX`다.
 */
@ConsistentCopyVisibility
public data class TossLoginAuthorization internal constructor(
    val authorizationCode: String,
    val referrer: String,
)
