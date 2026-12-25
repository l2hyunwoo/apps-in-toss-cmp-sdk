package io.github.l2hyunwoo.ait

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** [AppsInTossException]의 실패 종류다. */
public enum class ErrorCode {
    /** 앱인토스 호스트 밖에서 호출했거나, 현재 호스트·토스앱 버전이 기능을 지원하지 않는다. */
    UNSUPPORTED,

    /** 호스트가 `PERMISSION_DENIED` 코드로 실패를 알렸다. */
    PERMISSION_DENIED,

    /** 호스트가 `USER_CANCELLED` 코드로 실패를 알렸다. */
    USER_CANCELLED,

    /** 일회성 요청이 제한 시간 안에 끝나지 않았다. 호스트 UI는 아직 열려 있을 수 있다. */
    TIMEOUT,

    /** client가 닫혔거나 호스트를 쓸 수 없다. */
    HOST_UNAVAILABLE,

    /** 호스트 응답이나 이벤트를 해석할 수 없다. */
    INVALID_RESPONSE,

    /** 그 밖의 호스트 오류다. 원본 오류 내용은 노출하지 않는다. */
    SDK_FAILURE,

    /** 같은 요청이 이미 진행 중이다. */
    IN_PROGRESS,
}

/**
 * 앱인토스 요청이 실패하면 던진다.
 *
 * @property code 실패 종류.
 * @property reason 공식 SDK의 도메인 오류 코드. 예: [TransferErrorReasons]. 없으면 null이다.
 */
public class AppsInTossException(
    public val code: ErrorCode,
    message: String,
    public val reason: String?,
) : Exception(message) {
    /** [reason] 없이 만든다. */
    public constructor(code: ErrorCode, message: String) : this(code, message, null)
}

internal fun decodeError(raw: String): AppsInTossException {
    val obj = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
    val code = obj?.get("code")?.jsonPrimitive?.content
    val known = ErrorCode.entries.firstOrNull { it.name == code } ?: ErrorCode.SDK_FAILURE
    val reason = (obj?.get("reason") as? JsonPrimitive)?.takeIf { it.isString }?.content
    return AppsInTossException(known, "Apps in Toss request failed ($known)", reason)
}
