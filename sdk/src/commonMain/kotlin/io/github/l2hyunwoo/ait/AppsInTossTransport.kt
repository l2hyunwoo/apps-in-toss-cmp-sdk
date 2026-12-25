package io.github.l2hyunwoo.ait

/**
 * 호스트 bridge 계약이다. payload와 결과는 JSON 문자열이고, 각 함수는 전달을 멈추는 cleanup을 반환한다.
 * cleanup은 여러 번 호출해도 안전해야 한다.
 */
@SubclassOptInRequired(AppsInTossTransportApi::class)
public interface AppsInTossTransport {
    /** 이 transport가 연결된 호스트다. */
    public val host: RuntimeHost

    /** [capability]를 쓸 수 있으면 true다. 기본 구현은 [RuntimeHost.BROWSER]가 아니면 true를 반환한다. */
    public fun supports(capability: Capability): Boolean = host != RuntimeHost.BROWSER

    /** 일회성 요청을 실행한다. [success]와 [failure] 중 정확히 하나만 호출된다. */
    public fun call(
        method: String,
        payload: String,
        success: (String) -> Unit,
        failure: (String) -> Unit,
    ): () -> Unit

    /**
     * 이벤트 stream을 연다. `replyId`가 있는 이벤트는 호스트 질문이며
     * `call("reply", {"replyId": ..., "value": ...})`로 답한다.
     */
    public fun stream(
        method: String,
        payload: String,
        onEvent: (String) -> Unit,
        failure: (String) -> Unit,
    ): () -> Unit
}

/**
 * [AppsInTossTransport]를 직접 구현할 때 붙인다. 테스트용 가짜 transport가 주 용도다.
 * 이 SDK는 transport에 멤버를 추가할 수 있으며, 그때 직접 구현한 코드는 고쳐야 한다. 호출하는 쪽에는 필요 없다.
 */
@RequiresOptIn
@MustBeDocumented
public annotation class AppsInTossTransportApi
