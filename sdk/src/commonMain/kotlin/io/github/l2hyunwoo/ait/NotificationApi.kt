package io.github.l2hyunwoo.ait

import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*

/** 알림(스마트 메시지) 수신 동의 API다. */
public class NotificationApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** 콘솔 스마트 메시지 [templateCode]의 동의 화면을 보여 준다. [Capability.NOTIFICATION_AGREEMENT]가 필요하다. */
    public suspend fun requestAgreement(templateCode: String): NotificationAgreementResult {
        require(templateCode.isNotBlank()) { "Template code cannot be blank" }
        val event = client.stream("notificationAgreement", buildJsonObject { put("templateCode", templateCode) }).first()
        return decode("notification agreement") {
            when (event.string("type")) {
                "newAgreement" -> NotificationAgreementResult.NEW_AGREEMENT
                "alreadyAgreed" -> NotificationAgreementResult.ALREADY_AGREED
                "agreementRejected" -> NotificationAgreementResult.AGREEMENT_REJECTED
                else -> NotificationAgreementResult.UNKNOWN
            }
        }
    }
}

/** [NotificationApi.requestAgreement]의 결과로, 공식 `newAgreement`·`alreadyAgreed`·`agreementRejected`에 대응한다. */
public enum class NotificationAgreementResult {
    NEW_AGREEMENT,
    ALREADY_AGREED,
    AGREEMENT_REJECTED,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN,
}
