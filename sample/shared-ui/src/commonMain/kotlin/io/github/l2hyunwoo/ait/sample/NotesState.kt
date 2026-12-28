package io.github.l2hyunwoo.ait.sample

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException

/** 어느 메모를 어떻게 보고 있는지. 호스트의 뒤로 가기와 상태 복원이 이 값을 쓴다. */
@Stable
class ServiceNavigation(
    openId: String? = null,
    expanded: Boolean = false,
) {
    /** 위에 펼쳐 둔 메모 */
    var openId by mutableStateOf(openId)

    /** 목록을 내리고 메모를 화면 가득 연 상태 */
    var expanded by mutableStateOf(expanded)

    fun back(): Boolean = expanded.also { expanded = false }
}

/** 한 줄 알림. 다음 행동을 할 때까지 남아 있다. */
class Notice(
    val text: String,
    val action: String,
    val onAction: () -> Unit,
)

/** 메모를 읽고 고치고 저장한다. 화면을 그리는 코드는 없다. */
@Stable
class NotesState(
    private val store: NoteStore,
    val navigation: ServiceNavigation,
) {
    /** null이면 아직 읽지 못했다. 이때 저장하면 기존 메모를 덮어쓰므로 아무것도 하지 않는다. */
    var notes by mutableStateOf<List<Note>?>(null)
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set

    val open: Note? get() = notes?.run { find { it.id == navigation.openId } ?: firstOrNull() }

    private var saved: Pair<List<Note>, String?>? = null
    private var previousId: String? = null
    private var saveFailed = false

    /** 메모를 열자마자 키보드를 올릴지 */
    var writeOnOpen = false
        private set

    suspend fun load(onRetry: () -> Unit) {
        if (notes != null) return
        try {
            val loaded = store.load()
            if (navigation.openId == null) navigation.openId = store.loadOpenId()
            notes = loaded
            saved = loaded to navigation.openId
            notice = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            notice = Notice("메모를 불러오지 못했어요", "다시 시도", onRetry)
        }
    }

    fun save() {
        val current = (notes ?: return) to navigation.openId
        if (current == saved) return
        try {
            store.save(current.first, current.second)
            saved = current
            if (saveFailed) notice = null
            saveFailed = false
        } catch (_: Exception) {
            saveFailed = true
            notice = Notice("저장하지 못했어요", "다시 시도", ::save)
        }
    }

    fun select(note: Note) {
        if (note.id == navigation.openId) return
        finish()
        navigation.openId = note.id
        if (!saveFailed) notice = null
    }

    fun expand(write: Boolean) {
        writeOnOpen = write
        navigation.expanded = true
    }

    fun create() {
        finish()
        val current = notes ?: return
        previousId = open?.id
        val note = Note(((current.maxOfOrNull { it.id.toLongOrNull() ?: 0 } ?: 0) + 1).toString(), "", "", currentTimeMillis())
        notes = listOf(note) + current
        navigation.openId = note.id
        if (!saveFailed) notice = null
        expand(write = true)
    }

    fun change(note: Note) {
        notes = notes?.map { if (it.id == note.id) note else it }
    }

    /** 다 쓴 메모를 저장한다. 아무것도 쓰지 않은 새 메모는 남기지 않는다. */
    fun finish() {
        val blank = notes?.filter { it.isBlank }.orEmpty()
        if (blank.isNotEmpty()) {
            notes = notes?.minus(blank)
            if (blank.any { it.id == navigation.openId }) navigation.openId = previousId
        }
        save()
    }

    fun delete(note: Note) {
        val current = notes ?: return
        val index = current.indexOf(note)
        notes = current - note
        navigation.openId = notes?.run { getOrNull(index) ?: lastOrNull() }?.id
        navigation.expanded = false
        save()
        if (note.isBlank || saveFailed) return
        notice = Notice("메모를 지웠어요", "되돌리기") {
            notes = notes?.toMutableList()?.apply { add(index.coerceAtMost(size), note) }
            select(note)
            save()
        }
    }
}
