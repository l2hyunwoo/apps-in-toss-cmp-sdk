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

    private var saved: List<Note>? = null
    private var savedOpenId: String? = null
    private var previousId: String? = null

    var saveFailed by mutableStateOf(false)
        private set

    /** 메모를 열자마자 키보드를 올릴지 */
    var writeOnOpen = false
        private set

    suspend fun load(onRetry: () -> Unit) {
        if (notes != null) return
        try {
            val loaded = store.load()
            savedOpenId = store.loadOpenId()
            // 저장되지 않은 새 메모를 열어 둔 채 화면이 다시 만들어지면 목록부터 보인다.
            if (loaded.none { it.id == navigation.openId }) {
                navigation.openId = savedOpenId
                navigation.expanded = false
            }
            notes = loaded
            saved = loaded
            keepOpen()
            notice = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            notice = Notice("메모를 불러오지 못했어요", "다시 시도", onRetry)
        }
    }

    /** 펼친 메모가 목록에 없으면 첫 메모를 펼친다. 정해 두지 않으면 다른 창이 더한 메모로 바뀐다. */
    private fun keepOpen() {
        val current = notes ?: return
        if (current.any { it.id == navigation.openId }) return
        navigation.openId = current.firstOrNull()?.id
        navigation.expanded = false
    }

    fun save() {
        val current = notes ?: return
        try {
            if (current != saved) {
                notes = store.save(current)
                saved = notes
                keepOpen()
            }
            if (saveFailed) notice = null
            saveFailed = false
        } catch (_: Exception) {
            saveFailed = true
            notice = Notice("저장하지 못했어요", "다시 시도", ::save)
            return
        }
        if (navigation.openId == savedOpenId) return
        try {
            store.saveOpenId(navigation.openId)
            savedOpenId = navigation.openId
        } catch (_: Exception) {
            // 글은 저장됐다. 다시 켰을 때 펼칠 메모만 달라지므로 알리지 않고 다음 저장 때 다시 해 본다.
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
        // 여러 창에서 만들어도 겹치지 않게 시각을 id로 쓴다.
        val now = currentTimeMillis()
        val note = Note(now.toString(), "", "", now)
        notes = listOf(note) + current
        navigation.openId = note.id
        if (!saveFailed) notice = null
        expand(write = true)
    }

    fun change(note: Note) {
        notes = notes?.map { if (it.id == note.id) note else it }
    }

    /** 다 쓴 메모를 저장한다. 제목과 본문이 모두 빈 메모는 남기지 않는다. */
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
        val index = current.indexOfFirst { it.id == note.id }
        if (index < 0) return
        notes = current.filter { it.id != note.id }
        navigation.openId = notes?.run { getOrNull(index) ?: lastOrNull() }?.id
        navigation.expanded = false
        save()
        if (note.isBlank || saveFailed) return
        notice = Notice("메모를 지웠어요", "되돌리기") {
            // 다른 창에서 고쳐 이미 되살아난 메모는 지울 때의 글로 덮지 않는다.
            val restored = runCatching { store.find(note.id) }.getOrNull() ?: note
            notes = notes?.run { if (any { it.id == note.id }) this else take(index) + restored + drop(index) }
            select(note)
            save()
        }
    }
}
