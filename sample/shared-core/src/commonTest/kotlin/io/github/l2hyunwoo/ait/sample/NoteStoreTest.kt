package io.github.l2hyunwoo.ait.sample

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class NoteStoreTest {
    private val storage = MemoryDraftStorage()
    private val store = NoteStore(DemoNotesRepository(now = 0), storage)

    @Test fun `저장한 목록을 다시 읽는다`() = runTest {
        val notes = listOf(Note("1", "제목", "본문", createdAt = 5))
        store.save(notes)
        assertEquals(notes, store.load())
    }

    @Test fun `날짜가 없던 때에 저장한 목록도 읽는다`() = runTest {
        storage.write("notes", """[{"id":"1","title":"예전 메모","body":"내용"}]""")
        assertNull(store.load().single().createdAt)
    }

    @Test fun `메모마다 따로 저장하던 본문을 이어받는다`() = runTest {
        val repository = object : NotesRepository {
            override suspend fun list() = listOf(Note("welcome", "제목", "처음 본문"))
        }
        storage.write("welcome", "고쳐 쓴 본문")
        assertEquals("고쳐 쓴 본문", NoteStore(repository, storage).load().single().body)
    }

    @Test fun `빈 메모는 저장하지 않는다`() = runTest {
        store.save(listOf(Note("1", " ", ""), Note("2", "남는 메모", "")))
        assertEquals(listOf("2"), store.load().map { it.id })
    }

    @Test fun `쓰다가 비운 메모는 목록에서 자리를 지킨다`() = runTest {
        val notes = listOf(Note("1", "가", ""), Note("2", "나", ""))
        store.save(notes)
        val cleared = store.save(listOf(notes[0], notes[1].copy(title = "")))
        assertEquals(listOf("1", "2"), cleared.map { it.id })
        assertEquals(listOf("1"), store.load().map { it.id })
    }

    @Test fun `같은 메모가 두 번 저장돼 있으면 하나만 읽는다`() = runTest {
        storage.write("notes", """[{"id":"1","title":"가","body":""},{"id":"1","title":"가","body":""}]""")
        assertEquals(listOf("1"), store.load().map { it.id })
    }

    @Test fun `마지막에 펼친 메모를 기억한다`() = runTest {
        store.saveOpenId("2")
        assertEquals("2", store.loadOpenId())
    }

    @Test fun `다른 창에서 더하고 고치고 지운 메모를 덮어쓰지 않는다`() = runTest {
        val (a, b, c) = listOf(Note("a", "가", ""), Note("b", "나", ""), Note("c", "다", ""))
        store.save(listOf(a, b, c))
        val other = NoteStore(DemoNotesRepository(), storage)
        other.load()
        other.save(listOf(Note("d", "새 메모", ""), a.copy(body = "다른 창"), c))

        val merged = store.save(listOf(a, b, c.copy(body = "이 창")))

        assertEquals(listOf("d", "a", "c"), merged.map { it.id })
        assertEquals(listOf("", "다른 창", "이 창"), merged.map { it.body })
        assertEquals(merged, store.load())
    }

    @Test fun `지운 메모는 되살아나지 않는다`() = runTest {
        store.save(emptyList())
        assertEquals(emptyList(), store.load())
    }
}

class DayLabelTest {
    private val hour = 3_600_000L
    private val monday = 1_798_416_000_000 // 2026-12-28 00:00 UTC

    private fun label(
        at: Long,
        now: Long,
    ) = dayLabel(at, now) { 9 * hour }

    @Test fun `기기 시간대의 자정에서 날이 바뀐다`() {
        assertEquals("오늘", label(monday - 9 * hour, monday))
        assertEquals("어제", label(monday - 9 * hour - 1, monday))
    }

    @Test fun `엿새 전까지는 요일로 적는다`() {
        assertEquals("토요일", label(monday - 48 * hour, monday))
        assertEquals("화요일", label(monday - 6 * 24 * hour, monday))
    }

    @Test fun `그보다 오래되면 월과 일로 적는다`() {
        assertEquals("12월 21일", label(monday - 7 * 24 * hour, monday))
        assertEquals("2025년 12월 28일", label(monday - 365 * 24 * hour, monday))
    }
}
