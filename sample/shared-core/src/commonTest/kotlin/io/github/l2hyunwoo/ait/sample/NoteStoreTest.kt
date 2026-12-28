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
        storage.write("5", "고쳐 쓴 본문")
        assertEquals("고쳐 쓴 본문", store.load().single { it.id == "5" }.body)
    }

    @Test fun `빈 메모는 저장하지 않는다`() = runTest {
        store.save(listOf(Note("1", " ", ""), Note("2", "남는 메모", "")))
        assertEquals(listOf("2"), store.load().map { it.id })
    }

    @Test fun `마지막에 펼친 메모를 기억한다`() = runTest {
        store.save(listOf(Note("1", "가", ""), Note("2", "나", "")), openId = "2")
        assertEquals("2", store.loadOpenId())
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
    }
}
