package io.github.l2hyunwoo.ait.sample

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** @property createdAt 쓴 시각(epoch 밀리초). 날짜를 담지 않던 때에 저장한 메모는 null이다. */
@Serializable
data class Note(
    val id: String,
    val title: String,
    val body: String,
    val createdAt: Long? = null,
)

val Note.isBlank: Boolean get() = title.isBlank() && body.isBlank()

/** 공유할 때 보내는 글 */
val Note.text: String get() = listOf(title, body).filter { it.isNotBlank() }.joinToString("\n")

interface NotesRepository {
    suspend fun list(): List<Note>
}

// HTTPS, 인증, 플랫폼별 네트워킹은 transport가 맡는다.
class NotesApiClient(
    private val getNotesJson: suspend () -> String,
) : NotesRepository {
    override suspend fun list(): List<Note> = parseNotes(getNotesJson())
}

class DemoNotesRepository(
    private val now: Long = currentTimeMillis(),
) : NotesRepository {
    override suspend fun list() = listOf(
        note("10", 0, "엄마 생신 1월 9일", "케이크는 고구마로. 초는 큰 것 여섯 개."),
        note("9", 0, "장보기", "대파, 두부 두 모, 달걀, 들기름. 세제는 있음."),
        note("8", 0, "우산 챙기기"),
        note("7", 1, "좋은 질문은 오래 남는다"),
        note("6", 1, "세탁소에서 코트 찾기", "목요일까지. 저녁 여덟 시에 문 닫음."),
        note("5", 2, "제주 숙소", "체크인은 네 시, 열쇠는 우체통 안. 마당에 고양이가 있으니 문을 꼭 닫을 것."),
        note("4", 2, "보일러 소리 물어보기"),
        note("3", 5, "회의에서 나온 말", "기능보다 먼저, 망설이는 이유를 찾자."),
        note("2", 5, "동네 산책길", "천변 끝까지 왕복 사십 분. 오는 길에 빵집."),
        note("1", 7, "읽다 만 책", "백사십 쪽부터. 도서관 반납은 다음 주 화요일."),
    )

    private fun note(
        id: String,
        daysAgo: Int,
        title: String,
        body: String = "",
    ) = Note(id, title, body, now - daysAgo * DAY_MILLIS)
}

interface DraftStorage {
    fun read(id: String): String?

    fun write(
        id: String,
        body: String,
    )
}

class MemoryDraftStorage : DraftStorage {
    private val drafts = mutableMapOf<String, String>()

    override fun read(id: String) = drafts[id]

    override fun write(
        id: String,
        body: String,
    ) {
        drafts[id] = body
    }
}

fun parseNotes(json: String): List<Note> = Json.decodeFromString(json)

fun encodeNotes(notes: List<Note>): String = Json.encodeToString(notes)
