package io.github.l2hyunwoo.ait

import kotlinx.serialization.json.*

/** 이전 origin의 웹 저장소를 읽는 공식 `Migration` API다. */
public class MigrationApi internal constructor(
    private val client: AppsInTossClient,
) {
    /**
     * 이전 origin과 현재 origin의 localStorage, IndexedDB, OPFS를 읽는다. 두 `errors` 목록이 모두 비어 있을 때만
     * 이전한다. 일반 JSON이 아닌 레코드는 건너뛰고 그 목록에 보고한다.
     * [Capability.ORIGIN_STORAGE_MIGRATION]이 필요하다.
     */
    public suspend fun getOriginStorage(): OriginStorage {
        val result = client.call("migrationOriginStorage")
        return decode("origin storage") {
            val obj = Json.parseToJsonElement(result).jsonObject
            OriginStorage(obj.getValue("previous").jsonObject.toDump(), obj.getValue("current").jsonObject.toDump())
        }
    }
}

/**
 * 이전 origin과 현재 origin의 저장소 덤프다.
 *
 * @property current 현재 origin의 저장소 덤프.
 * @property previous 이전 origin의 저장소 덤프.
 */
@ConsistentCopyVisibility
public data class OriginStorage internal constructor(
    val previous: OriginStorageDump,
    val current: OriginStorageDump,
)

/**
 * origin 하나의 localStorage, IndexedDB, OPFS 내용이다.
 *
 * @property errors 읽지 못했거나 건너뛴 저장소의 오류 목록.
 * @property indexedDB IndexedDB 데이터베이스 목록.
 * @property localStorage localStorage의 키와 값.
 * @property opfs OPFS의 디렉터리와 파일.
 * @property origin 저장소의 origin.
 */
@ConsistentCopyVisibility
public data class OriginStorageDump internal constructor(
    val origin: String,
    val localStorage: Map<String, String?>,
    val indexedDB: List<IndexedDbDatabase>,
    val opfs: OpfsSnapshot,
    val errors: List<OriginStorageError>,
)

/**
 * IndexedDB 데이터베이스 하나다.
 *
 * @property name 데이터베이스 이름.
 * @property objectStores 데이터베이스의 object store 목록.
 * @property version 데이터베이스 버전.
 */
@ConsistentCopyVisibility
public data class IndexedDbDatabase internal constructor(
    val name: String,
    val version: Long,
    val objectStores: List<IndexedDbObjectStore>,
)

/**
 * [keyPathJson]은 key path(문자열 또는 배열)의 JSON 텍스트이고, out-of-line key이면 null이다.
 *
 * @property autoIncrement key generator 사용 여부.
 * @property indexes object store의 인덱스 목록.
 * @property keyPathJson key path의 JSON 텍스트.
 * @property name object store 이름.
 * @property records object store의 레코드 목록.
 */
@ConsistentCopyVisibility
public data class IndexedDbObjectStore internal constructor(
    val name: String,
    val keyPathJson: String?,
    val autoIncrement: Boolean,
    val indexes: List<IndexedDbIndex>,
    val records: List<IndexedDbRecord>,
)

/**
 * IndexedDB 인덱스 하나다.
 *
 * @property keyPathJson key path(문자열 또는 배열)의 JSON 텍스트.
 * @property multiEntry 인덱스의 `multiEntry` 값.
 * @property name 인덱스 이름.
 * @property unique 인덱스의 `unique` 값.
 */
@ConsistentCopyVisibility
public data class IndexedDbIndex internal constructor(
    val name: String,
    val keyPathJson: String,
    val multiEntry: Boolean,
    val unique: Boolean,
)

/**
 * 키와 값은 JSON 텍스트다. 앱의 타입으로 디코딩한다.
 *
 * @property keyJson 레코드 키의 JSON 텍스트.
 * @property primaryKeyJson 레코드 primary key의 JSON 텍스트.
 * @property valueJson 레코드 값의 JSON 텍스트.
 */
@ConsistentCopyVisibility
public data class IndexedDbRecord internal constructor(
    val keyJson: String,
    val primaryKeyJson: String,
    val valueJson: String,
)

/**
 * OPFS의 디렉터리와 파일 목록이다.
 *
 * @property directories 디렉터리 경로 목록.
 * @property files 파일 목록.
 */
@ConsistentCopyVisibility
public data class OpfsSnapshot internal constructor(
    val directories: List<String>,
    val files: List<OpfsFile>,
)

/**
 * [data]는 base64로 된 파일 내용이다. [lastModified]는 Unix epoch 밀리초다.
 *
 * @property data base64로 된 파일 내용.
 * @property lastModified 마지막 수정 시각.
 * @property path 파일 경로.
 * @property type 공식 응답의 `type` 값.
 */
@ConsistentCopyVisibility
public data class OpfsFile internal constructor(
    val path: String,
    val type: String,
    val lastModified: Long,
    val data: String,
)

/**
 * [storage]는 `localStorage`, `indexedDB`, `opfs` 중 하나다.
 *
 * @property message 오류 메시지.
 * @property storage 오류가 난 저장소.
 */
@ConsistentCopyVisibility
public data class OriginStorageError internal constructor(
    val storage: String,
    val message: String,
)

private fun JsonObject.toDump(): OriginStorageDump {
    val opfs = getValue("opfs").jsonObject
    return OriginStorageDump(
        origin = string("origin"),
        localStorage =
            getValue("localStorage").jsonObject.mapValues { (_, v) ->
                if (v is JsonNull) null else v.jsonPrimitive.also { require(it.isString) }.content
            },
        indexedDB =
            list("indexedDB") { db ->
                IndexedDbDatabase(db.string("name"), db.long("version"), db.list("objectStores") { it.toStore() })
            },
        opfs =
            OpfsSnapshot(
                opfs.getValue("directories").jsonArray.map { it.jsonPrimitive.also { p -> require(p.isString) }.content },
                opfs.list("files") { OpfsFile(it.string("path"), it.string("type"), it.long("lastModified"), it.string("data")) },
            ),
        errors = list("errors") { OriginStorageError(it.string("storage"), it.string("message")) },
    )
}

private fun JsonObject.toStore() =
    IndexedDbObjectStore(
        name = string("name"),
        keyPathJson = getValue("keyPath").takeUnless { it is JsonNull }?.toString(),
        autoIncrement = boolean("autoIncrement"),
        indexes =
            list("indexes") {
                IndexedDbIndex(it.string("name"), it.getValue("keyPath").toString(), it.boolean("multiEntry"), it.boolean("unique"))
            },
        records =
            list("records") {
                IndexedDbRecord(it.getValue("key").toString(), it.getValue("primaryKey").toString(), it.getValue("value").toString())
            },
    )

private fun <T> JsonObject.list(
    key: String,
    item: (JsonObject) -> T,
): List<T> = getValue(key).jsonArray.map { item(it.jsonObject) }

private fun JsonObject.long(key: String): Long = getValue(key).jsonPrimitive.also { require(!it.isString) }.long

private fun JsonObject.boolean(key: String): Boolean = getValue(key).jsonPrimitive.also { require(!it.isString) }.boolean
