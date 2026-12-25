package io.github.l2hyunwoo.ait

import kotlinx.serialization.json.*

/** 기기 권한 상태를 읽고 요청하는 API다. */
public class PermissionsApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** 권한 요청 창을 띄우지 않고 현재 상태를 읽는다. [Capability.PERMISSIONS]가 필요하다. */
    public suspend fun getPermission(permission: Permission): PermissionStatus {
        val result = client.call("permissionGet", permission.payload())
        return decode("permission") { PermissionStatus.decode(Json.parseToJsonElement(result).jsonPrimitive) }
    }

    /** 상태가 정해지지 않았을 때만 권한을 요청한다. [Capability.PERMISSIONS]가 필요하다. */
    public suspend fun requestPermission(permission: Permission): PermissionDialogResult {
        val result = client.call("permissionRequest", permission.payload())
        return decode("permission") { PermissionDialogResult.decode(Json.parseToJsonElement(result).jsonPrimitive) }
    }

    /** 거부된 뒤에 다시 요청한다. [Capability.PERMISSIONS]가 필요하다. */
    public suspend fun openPermissionDialog(permission: Permission): PermissionDialogResult {
        val result = client.call("permissionDialog", permission.payload())
        return decode("permission") { PermissionDialogResult.decode(Json.parseToJsonElement(result).jsonPrimitive) }
    }

    private fun Permission.payload() =
        buildJsonObject {
            put("name", permissionName)
            put("access", access)
        }
}

/** 공식 `{name, access}` 조합이다. */
public enum class Permission(
    internal val permissionName: String,
    internal val access: String,
) {
    CLIPBOARD_READ("clipboard", "read"),
    CLIPBOARD_WRITE("clipboard", "write"),
    CONTACTS_READ("contacts", "read"),
    CONTACTS_WRITE("contacts", "write"),
    PHOTOS_READ("photos", "read"),
    PHOTOS_WRITE("photos", "write"),
    GEOLOCATION("geolocation", "access"),
    CAMERA("camera", "access"),
    MICROPHONE("microphone", "access"),
}

/** 공식 `PermissionStatus` 값이다. */
public enum class PermissionStatus(
    private val wire: String,
) {
    NOT_DETERMINED("notDetermined"),
    DENIED("denied"),
    ALLOWED("allowed"),

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN("unknown"),
    ;

    internal companion object {
        fun decode(value: JsonPrimitive) = entries.decodeOr(UNKNOWN, value.also { require(it.isString) }.content) { it.wire }
    }
}

/** 공식 `PermissionDialogResult` 값이다. */
public enum class PermissionDialogResult {
    ALLOWED,
    DENIED,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN,
    ;

    internal companion object {
        fun decode(value: JsonPrimitive) = entries.decodeOr(UNKNOWN, value.also { require(it.isString) }.content) { it.name.lowercase() }
    }
}

/** 기기 권한이 필요한 API의 결과다. 거부는 예외가 아니라 결과다. */
public sealed interface PermissionResult<out T> {
    /**
     * 권한이 허용되어 API가 결과를 반환했다.
     *
     * @property value API의 결과.
     */
    public data class Granted<T>(
        val value: T,
    ) : PermissionResult<T>

    /** 권한이 거부되었다. */
    public data object Denied : PermissionResult<Nothing>
}

/** bridge 형식 `{permission: "allowed", value}` 또는 `{permission: "denied"}`를 디코딩한다. */
internal fun <T> JsonObject.permissionResult(value: (JsonElement) -> T): PermissionResult<T> =
    when (string("permission")) {
        "allowed" -> PermissionResult.Granted(value(getValue("value")))
        "denied" -> PermissionResult.Denied
        else -> error("Unknown permission result")
    }
