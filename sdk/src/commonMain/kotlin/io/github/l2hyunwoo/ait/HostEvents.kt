package io.github.l2hyunwoo.ait

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive

/**
 * 공식 `SafeArea`가 알려 준 화면 가장자리 여백이다. 각 값은 0 이상이다.
 *
 * @property top 위쪽 여백. 상태바 여백이다.
 * @property left 왼쪽 여백.
 * @property right 오른쪽 여백.
 * @property bottom 아래쪽 여백.
 */
@ConsistentCopyVisibility
public data class SafeAreaInsets internal constructor(
    val top: Double,
    val left: Double,
    val right: Double,
    val bottom: Double,
) {
    /** [SafeAreaInsets]의 상수다. */
    public companion object {
        /** 네 여백이 모두 0이다. 첫 [HostEvent.SafeArea]를 받기 전 초기값으로 쓴다. */
        public val Zero: SafeAreaInsets = SafeAreaInsets(0.0, 0.0, 0.0, 0.0)
    }
}

/** 호스트가 보내는 이벤트다. [AppsInTossClient.events]로 받는다. */
public sealed interface HostEvent {
    /** 시스템 뒤로 가기 이벤트다(공식 `backEvent`). */
    public data object Back : HostEvent

    /** 홈 이동 이벤트다(공식 `homeEvent`). */
    public data object Home : HostEvent

    /**
     * safe-area 여백 값이다. 구독을 시작할 때 현재 값을 한 번 보내고, 바뀔 때마다 다시 보낸다.
     *
     * @property insets 화면 가장자리 여백.
     */
    @ConsistentCopyVisibility
    public data class SafeArea internal constructor(
        val insets: SafeAreaInsets,
    ) : HostEvent
}

internal fun decodeEvent(obj: JsonObject): HostEvent {
    return when (obj.getValue("type").jsonPrimitive.content) {
        "back" -> {
            HostEvent.Back
        }

        "home" -> {
            HostEvent.Home
        }

        "safeArea" -> {
            fun inset(key: String): Double {
                val value = obj.getValue(key).jsonPrimitive
                require(!value.isString)
                return value.double.also { require(it.isFinite() && it >= 0) }
            }
            HostEvent.SafeArea(SafeAreaInsets(inset("top"), inset("left"), inset("right"), inset("bottom")))
        }

        else -> {
            error("Unknown host event")
        }
    }
}
