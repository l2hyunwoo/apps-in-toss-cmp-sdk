package io.github.l2hyunwoo.ait

import kotlinx.serialization.json.*

/** 실행 환경·네트워크·서버 시간·앱 버전 API다. */
public class EnvironmentApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** [Capability.ENVIRONMENT_INFO]가 필요하다. */
    public suspend fun deviceId(): String = value("deviceId")

    /** [Capability.ENVIRONMENT_INFO]가 필요하다. */
    public suspend fun groupId(): String = value("groupId")

    /** [Capability.ENVIRONMENT_INFO]가 필요하다. */
    public suspend fun environment(): OperationalEnvironment {
        val environment = value("environment")
        return decode("environment") { OperationalEnvironment.entries.decodeOr(OperationalEnvironment.UNKNOWN, environment) { it.wire } }
    }

    /** [Capability.ENVIRONMENT_INFO]가 필요하다. */
    public suspend fun tossAppVersion(): String = value("tossAppVersion")

    /** 현재 배포 ID다. 개발 중에는 `local`이다. [Capability.ENVIRONMENT_INFO]가 필요하다. */
    public suspend fun deploymentId(): String = value("deploymentId")

    /** 앱을 연 scheme URL이다. 이후 이동은 반영하지 않는다. [Capability.ENVIRONMENT_INFO]가 필요하다. */
    public suspend fun initialURL(): String = value("initialURL")

    /** 배포 ID와 콘솔에 등록한 브랜드 정보다. [Capability.APPS_IN_TOSS_GLOBALS]가 필요하다. */
    public suspend fun getAppsInTossGlobals(): AppsInTossGlobals {
        val result = client.call("appsInTossGlobals")
        return decode("apps in toss globals") {
            val obj = Json.parseToJsonElement(result).jsonObject

            fun text(key: String) =
                obj
                    .getValue(key)
                    .jsonPrimitive
                    .also { require(it.isString) }
                    .content
            AppsInTossGlobals(text("deploymentId"), text("brandDisplayName"), text("brandIcon"), text("brandPrimaryColor"))
        }
    }

    /** [Capability.NETWORK_STATUS]가 필요하다. */
    public suspend fun getNetworkStatus(): NetworkStatus {
        val result = client.call("networkStatus")
        return decode("network status") {
            val wire =
                Json
                    .parseToJsonElement(result)
                    .jsonPrimitive
                    .also { require(it.isString) }
                    .content
            // 공식 wire 타입은 열린 문자열이므로 알 수 없는 값도 그대로 쓸 수 있다.
            NetworkStatus.entries.firstOrNull { it.wire == wire } ?: NetworkStatus.UNKNOWN
        }
    }

    /** 기기 시계가 아닌 토스 서버 시간(Unix 밀리초)이다. 호스트가 주지 않으면 null이다. [Capability.SERVER_TIME]가 필요하다. */
    public suspend fun getServerTime(): Long? {
        val result = client.call("serverTime")
        return decode("server time") {
            val value = Json.parseToJsonElement(result)
            if (value is JsonNull) null else value.jsonPrimitive.also { require(!it.isString) }.long
        }
    }

    /**
     * 토스 앱 버전이 현재 플랫폼의 최소 버전 이상이면 true다. 각 버전은
     * `major.minor.patch`, `always`, `never` 중 하나이고, sandbox는 항상 true를 반환한다. [Capability.ENVIRONMENT_INFO]가 필요하다.
     */
    public suspend fun isMinVersionSupported(
        android: String,
        ios: String,
    ): Boolean {
        require(VERSION.matches(android) && VERSION.matches(ios)) { "Version must be major.minor.patch, always or never" }
        val result =
            client.call(
                "isMinVersionSupported",
                buildJsonObject {
                    put("android", android)
                    put("ios", ios)
                },
            )
        return decode("min version") {
            Json
                .parseToJsonElement(result)
                .jsonPrimitive
                .also { require(!it.isString) }
                .boolean
        }
    }

    /**
     * 토스 앱 업데이트를 안내하는 다이얼로그를 띄운다. 사용자가 업데이트를 누르면 스토어의 토스 앱 화면으로 이동한다.
     * null 인자는 공식 기본값을 쓴다. [closeOnDimmerClick]은 바깥 영역을 눌러 닫을 수 있는지다.
     * [Capability.APP_UPDATE_DIALOG]가 필요하다.
     */
    public suspend fun openAppUpdateDialog(
        title: String? = null,
        description: String? = null,
        closeOnDimmerClick: Boolean? = null,
    ): AppUpdateDialogResult {
        val payload =
            buildJsonObject {
                title?.let { put("title", it) }
                description?.let { put("description", it) }
                closeOnDimmerClick?.let { put("closeOnDimmerClick", it) }
            }
        val result = client.call("appUpdateDialog", payload)
        return decode("app update dialog") {
            val wire =
                Json
                    .parseToJsonElement(result)
                    .jsonPrimitive
                    .also { require(it.isString) }
                    .content
            AppUpdateDialogResult.entries.decodeOr(AppUpdateDialogResult.UNKNOWN, wire) { it.name.lowercase() }
        }
    }

    private suspend fun value(name: String): String {
        val result = client.call("environmentValue", buildJsonObject { put("name", name) })
        return decode("environment $name") {
            Json
                .parseToJsonElement(result)
                .jsonPrimitive
                .also { require(it.isString) }
                .content
        }
    }

    private companion object {
        val VERSION = Regex("""\d+\.\d+\.\d+|always|never""")
    }
}

/** 미니앱이 실행 중인 공식 운영 환경이다. */
public enum class OperationalEnvironment(
    internal val wire: String,
) {
    TOSS("toss"),
    SANDBOX("sandbox"),

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN("unknown"),
}

/** [EnvironmentApi.getNetworkStatus]가 반환하는 네트워크 연결 상태다. */
public enum class NetworkStatus(
    internal val wire: String,
) {
    OFFLINE("OFFLINE"),
    WIFI("WIFI"),
    CELLULAR_2G("2G"),
    CELLULAR_3G("3G"),
    CELLULAR_4G("4G"),
    CELLULAR_5G("5G"),

    /** 세대 정보가 없는 iOS 셀룰러다. */
    WWAN("WWAN"),
    UNKNOWN("UNKNOWN"),
}

/** [EnvironmentApi.openAppUpdateDialog]의 결과다. */
public enum class AppUpdateDialogResult {
    /** 업데이트를 눌러 스토어로 이동했다. */
    UPDATE,

    /** 다이얼로그를 닫았다. */
    CLOSE,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN,
}

/** [EnvironmentApi.getAppsInTossGlobals]의 결과다. */
@ConsistentCopyVisibility
public data class AppsInTossGlobals internal constructor(
    /** 현재 배포 ID다. 개발 중에는 `local`이다. */
    val deploymentId: String,
    /** 콘솔에 등록한 브랜드 표시 이름이다. */
    val brandDisplayName: String,
    /** 브랜드 아이콘 URL이다. */
    val brandIcon: String,
    /** 브랜드 기본 색상이다. 예: `#3182F6`. */
    val brandPrimaryColor: String,
)
