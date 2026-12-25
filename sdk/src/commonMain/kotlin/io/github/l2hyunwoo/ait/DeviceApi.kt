package io.github.l2hyunwoo.ait

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.*

/** 햅틱·기기 정보·URL 열기·폴더블 디스플레이·코드 스캐너·모션 센서 API다. */
public class DeviceApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** [Capability.HAPTIC]가 필요하다. */
    public suspend fun triggerHaptic(type: HapticType) {
        client.call("haptic", buildJsonObject { put("type", type.wire) })
    }

    /** `ko-KR` 같은 사용자 locale이다. [Capability.DEVICE_INFO]가 필요하다. */
    public suspend fun locale(): String = value("locale")

    /** [Capability.DEVICE_INFO]가 필요하다. */
    public suspend fun os(): DeviceOs {
        val os = value("os")
        return decode("device os") { DeviceOs.entries.decodeOr(DeviceOs.UNKNOWN, os) { it.wire } }
    }

    /** [url]을 기기의 기본 브라우저나 맞는 앱에서 연다. [Capability.OPEN_URL]가 필요하다. */
    public suspend fun openURL(url: String) {
        require(url.isNotBlank()) { "URL cannot be blank" }
        client.call("openURL", buildJsonObject { put("url", url) })
    }

    /**
     * 폴더블 디스플레이인지와 조회한 순간의 힌지 상태를 읽는다. 상태 변화는 [hingeStates]로 받는다.
     * 토스앱 Android 5.283.0, iOS 5.282.0 이상에서 쓸 수 있다. [Capability.FOLDABLE_DISPLAY]가 필요하다.
     */
    public suspend fun getFoldableDisplayInfo(): FoldableDisplayInfo {
        val result = client.call("foldableDisplayInfo")
        return decode("foldable display info") {
            val obj = Json.parseToJsonElement(result).jsonObject
            FoldableDisplayInfo(obj.boolean("isFoldableDisplay"), obj.getValue("hingeState").jsonObject.hingeState())
        }
    }

    /**
     * 힌지 상태를 받을 때마다 내보낸다. 수집을 시작하면 현재 상태가 먼저 오고, 그 뒤에는 바뀔 때마다 온다.
     * 힌지를 감지할 수 없는 기기에서는 [HingeState.available]이 false인 값이 한 번만 온다.
     * 수집하는 동안만 구독하고, 수집이 끝나면 구독을 해제한다. 구독 오류는 [AppsInTossException]으로 끝난다.
     * 토스앱 Android 5.283.0, iOS 5.282.0 이상에서 쓸 수 있다. [Capability.HINGE_STATE]가 필요하다.
     */
    public fun hingeStates(): Flow<HingeState> = client.stream("hingeStates").map { decode("hinge state") { it.hingeState() } }

    /**
     * QR 코드나 바코드를 읽는다. [source]가 [ScanSource.CAMERA]면 카메라로, [ScanSource.ALBUM]이면 앨범 이미지에서 읽는다.
     * 한 번 호출하면 코드 하나를 반환하고 스캔 화면이 닫힌다.
     * 토스앱 Android·iOS 5.287.0 이상에서 쓸 수 있다. [Capability.CODE_SCANNER]가 필요하다.
     */
    public suspend fun openScanner(source: ScanSource = ScanSource.CAMERA): ScanResult {
        val result = client.call("openScanner", buildJsonObject { put("source", source.wire) })
        return decode("scan result") {
            val obj = Json.parseToJsonElement(result).jsonObject
            val type =
                obj
                    .getValue("type")
                    .jsonPrimitive
                    .also { require(it.isString) }
                    .content
            ScanResult(
                obj
                    .getValue("value")
                    .jsonPrimitive
                    .also {
                        require(it.isString)
                    }.content,
                ScanCodeType.entries.decodeOr(ScanCodeType.UNKNOWN, type),
            )
        }
    }

    /**
     * 자이로스코프 값(rad/s)을 [frequencyHz]마다 내보낸다. null이면 공식 기본값 10Hz를 쓴다.
     * 수집하는 동안만 구독한다. 토스앱 Android·iOS 5.287.0 이상에서 쓸 수 있다. [Capability.GYROSCOPE]가 필요하다.
     */
    public fun gyroscope(frequencyHz: Int? = null): Flow<MotionReading> = motion("gyroscope", frequencyHz)

    /**
     * 중력 가속도 값(m/s²)을 [frequencyHz]마다 내보낸다. null이면 공식 기본값 10Hz를 쓴다.
     * 수집하는 동안만 구독한다. 토스앱 Android·iOS 5.287.0 이상에서 쓸 수 있다. [Capability.GRAVITY]가 필요하다.
     */
    public fun gravity(frequencyHz: Int? = null): Flow<MotionReading> = motion("gravity", frequencyHz)

    private fun motion(
        method: String,
        frequencyHz: Int?,
    ): Flow<MotionReading> {
        require(frequencyHz == null || frequencyHz in 1..60) { "frequencyHz must be from 1 to 60" }
        return client.stream(method, buildJsonObject { frequencyHz?.let { put("frequency", it) } }).map {
            decode("$method reading") {
                MotionReading(
                    it.number("x"),
                    it.number("y"),
                    it.number("z"),
                    it
                        .getValue("timestamp")
                        .jsonPrimitive
                        .also { p ->
                            require(!p.isString)
                        }.double
                        .toLong(),
                )
            }
        }
    }

    private fun JsonObject.number(key: String): Double = getValue(key).jsonPrimitive.also { require(!it.isString) }.double

    private fun JsonObject.hingeState(): HingeState {
        val angle = getValue("angle")
        val status = getValue("status").jsonPrimitive.also { require(it.isString) }.content
        return HingeState(
            available = boolean("available"),
            angleRadians = if (angle is JsonNull) null else angle.jsonPrimitive.also { require(!it.isString) }.double,
            // 공식 타입에 없는 값은 판별할 수 없는 상태로 본다.
            status = HingeStatus.entries.firstOrNull { it.wire == status } ?: HingeStatus.UNKNOWN,
        )
    }

    private fun JsonObject.boolean(key: String): Boolean = getValue(key).jsonPrimitive.also { require(!it.isString) }.boolean

    private suspend fun value(name: String): String {
        val result = client.call("deviceValue", buildJsonObject { put("name", name) })
        return decode("device $name") {
            Json
                .parseToJsonElement(result)
                .jsonPrimitive
                .also { require(it.isString) }
                .content
        }
    }
}

/** 기기 운영체제다. */
public enum class DeviceOs(
    internal val wire: String,
) {
    IOS("ios"),
    ANDROID("android"),

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN("unknown"),
}

/** [DeviceApi.triggerHaptic]에 넘기는 공식 햅틱 종류다. */
public enum class HapticType(
    internal val wire: String,
) {
    TICK_WEAK("tickWeak"),
    TAP("tap"),
    TICK_MEDIUM("tickMedium"),
    SOFT_MEDIUM("softMedium"),
    BASIC_WEAK("basicWeak"),
    BASIC_MEDIUM("basicMedium"),
    SUCCESS("success"),
    ERROR("error"),
    WIGGLE("wiggle"),
    CONFETTI("confetti"),
}

/** [DeviceApi.getFoldableDisplayInfo]의 결과다. */
@ConsistentCopyVisibility
public data class FoldableDisplayInfo internal constructor(
    /** 폴더블 디스플레이를 감지하면 true다. */
    val isFoldableDisplay: Boolean,
    /** 조회 시점의 힌지 상태다. */
    val hingeState: HingeState,
)

/** 힌지 각도와 기기가 접힌 정도다. */
@ConsistentCopyVisibility
public data class HingeState internal constructor(
    /** 힌지 상태를 감지할 수 있으면 true다. */
    val available: Boolean,
    /** 힌지 각도(라디안)다. 알 수 없으면 null이다. */
    val angleRadians: Double?,
    /** 기기가 접힌 정도다. */
    val status: HingeStatus,
)

/** 기기가 접힌 정도다. */
public enum class HingeStatus(
    internal val wire: String,
) {
    /** 판별할 수 없다. */
    UNKNOWN("unknown"),

    /** 완전히 접혀 있다. */
    CLOSED("closed"),

    /** 일부만 펼쳐져 있다. */
    PARTIALLY_OPEN("partiallyOpen"),

    /** 완전히 펼쳐져 있다. */
    FULLY_OPEN("fullyOpen"),
}

/** [DeviceApi.openScanner]가 코드를 읽을 곳이다. */
public enum class ScanSource(
    internal val wire: String,
) {
    /** 카메라로 읽는다. */
    CAMERA("camera"),

    /** 앨범 이미지에서 읽는다. */
    ALBUM("album"),
}

/** [DeviceApi.openScanner]의 결과다. */
@ConsistentCopyVisibility
public data class ScanResult internal constructor(
    /** 코드에 담긴 문자열이다. */
    val value: String,
    /** 읽은 코드 형식이다. */
    val type: ScanCodeType,
)

/** 스캐너가 읽은 코드 형식이다. */
public enum class ScanCodeType {
    QR_CODE,
    DATA_MATRIX,
    PDF_417,
    AZTEC,
    EAN_13,
    EAN_8,
    UPC_A,
    UPC_E,
    CODE_128,
    CODE_39,
    CODE_93,
    ITF,
    CODABAR,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 형식을 추가하면 받을 수 있다. */
    UNKNOWN,
}

/** [DeviceApi.gyroscope]와 [DeviceApi.gravity]의 측정값이다. */
@ConsistentCopyVisibility
public data class MotionReading internal constructor(
    /** x축 값이다. */
    val x: Double,
    /** y축 값이다. */
    val y: Double,
    /** z축 값이다. */
    val z: Double,
    /** 측정 시각(Unix 밀리초)이다. */
    val timestamp: Long,
)
