package io.github.l2hyunwoo.ait.sample

private const val NOTES_KEY = "notes"
private const val OPEN_KEY = "open"

/** 메모 목록 전체를 [storage]의 한 칸에 담는다. 서버에 저장하려면 이 클래스를 바꾼다. */
class NoteStore(
    private val repository: NotesRepository,
    private val storage: DraftStorage,
) {
    suspend fun load(): List<Note> = storage.read(NOTES_KEY)?.let(::parseNotes)
        // 메모마다 본문만 따로 저장하던 버전의 글을 이어받는다.
        ?: repository.list().map { note -> storage.read(note.id)?.let { note.copy(body = it) } ?: note }

    /** 마지막에 펼쳐 둔 메모 */
    fun loadOpenId(): String? = storage.read(OPEN_KEY)

    fun save(
        notes: List<Note>,
        openId: String? = null,
    ) {
        storage.write(NOTES_KEY, encodeNotes(notes.filterNot { it.isBlank }))
        storage.write(OPEN_KEY, openId.orEmpty())
    }
}
