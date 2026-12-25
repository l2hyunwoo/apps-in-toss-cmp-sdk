package io.github.l2hyunwoo.ait

/** 미니앱 리뷰 요청 API다. */
public class ReviewApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** 사용자에게 미니앱 리뷰를 요청한다. [Capability.REVIEW]가 필요하다. */
    public suspend fun request() {
        client.call("reviewRequest")
    }
}
