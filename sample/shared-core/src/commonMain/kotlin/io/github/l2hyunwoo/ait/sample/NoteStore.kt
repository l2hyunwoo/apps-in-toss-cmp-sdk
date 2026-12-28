package io.github.l2hyunwoo.ait.sample

private const val NOTES_KEY = "notes"
private const val OPEN_KEY = "open"

/** 메모 목록 전체를 [storage]의 한 칸에 담는다. 서버에 저장하려면 이 클래스를 바꾼다. */
class NoteStore(
    private val repository: NotesRepository,
    private val storage: DraftStorage,
) {
    /** 이 창이 마지막으로 읽거나 쓴 목록. 다른 창에서 바뀐 메모를 가려내는 기준이다. */
    private var base = emptyMap<String, Note>()

    suspend fun load(): List<Note> {
        val notes = stored()
            // 메모마다 본문만 따로 저장하던 버전의 글을 이어받는다.
            ?: repository.list().map { note -> storage.read(note.id)?.let { note.copy(body = it) } ?: note }
        base = notes.associateBy { it.id }
        return notes
    }

    /** 빈 메모를 빼고 저장한다. 다른 창에서 더하거나 고치거나 지운 메모를 합친 목록을 돌려준다. 빈 메모도 제자리에 남긴다. */
    fun save(notes: List<Note>): List<Note> {
        val stored = stored()?.associateBy { it.id }
        val merged = if (stored == null) {
            notes
        } else {
            val added = stored.values.filter { it.id !in base && notes.none { note -> note.id == it.id } }
            added + notes.mapNotNull { if (it == base[it.id]) stored[it.id] else it }
        }
        val written = merged.filterNot { it.isBlank }
        storage.write(NOTES_KEY, encodeNotes(written))
        base = written.associateBy { it.id }
        return merged
    }

    /** 지금 저장돼 있는 메모. 다른 창에서 고쳤을 수 있다. */
    fun find(id: String): Note? = stored()?.find { it.id == id }

    /** 마지막에 펼쳐 둔 메모 */
    fun loadOpenId(): String? = storage.read(OPEN_KEY)

    fun saveOpenId(id: String?) = storage.write(OPEN_KEY, id.orEmpty())

    private fun stored(): List<Note>? = storage.read(NOTES_KEY)?.let(::parseNotes)?.distinctBy { it.id }
}
