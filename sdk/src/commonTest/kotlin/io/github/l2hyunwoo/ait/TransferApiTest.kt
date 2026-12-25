package io.github.l2hyunwoo.ait

import kotlin.test.*
import kotlinx.coroutines.async
import kotlinx.coroutines.test.*

class TransferApiTest {
    @Test fun `송금 요청은 넘긴 금액과 입금 계좌만 보내고 결과를 디코딩한다`() =
        runTest {
            val t = FakeTransport()
            val c = AppsInTossClient(t)
            t.reply = """{"success":false,"transferId":"tr"}"""
            assertEquals(TransferRequestResult(false, "tr"), c.transfer.request())
            assertEquals("transferRequest" to "{}", t.calls.last())
            c.transfer.request(1000, TransferDeposit(TransferBankCodes.KAKAOBANK, "3333"))
            assertEquals("transferRequest" to """{"amount":1000,"depositBankCode":90,"depositAccountNo":"3333"}""", t.calls.last())
            c.transfer.request(deposit = TransferDeposit(999, "1"))
            assertEquals("transferRequest" to """{"depositBankCode":999,"depositAccountNo":"1"}""", t.calls.last())
        }

    @Test fun `송금 요청은 잘못된 입력을 보내지 않는다`() =
        runTest {
            val t = FakeTransport()
            val c = AppsInTossClient(t)
            assertFailsWith<IllegalArgumentException> { c.transfer.request(0) }
            assertFailsWith<IllegalArgumentException> { c.transfer.request(9_007_199_254_740_992L) }
            assertFailsWith<IllegalArgumentException> { TransferDeposit(-1, "1") }
            assertFailsWith<IllegalArgumentException> { TransferDeposit(92, " ") }
            assertFailsWith<IllegalArgumentException> { c.transfer.getResult("") }
            assertTrue(t.calls.isEmpty())
        }

    @Test fun `송금 결과는 상태와 null 값을 디코딩하고 모르는 상태는 UNKNOWN이다`() =
        runTest {
            val t = FakeTransport()
            val c = AppsInTossClient(t)
            t.reply =
                """
                {"transferId":"tr","status":"SUCCESS","amount":1000,
                  "completedAt":"2026-12-06T10:00:00","expiredAt":"2026-12-06T10:10:00"}
                """.trimIndent()
            assertEquals(
                TransferResult("tr", TransferStatus.SUCCESS, 1000, "2026-12-06T10:00:00", "2026-12-06T10:10:00"),
                c.transfer.getResult("tr"),
            )
            assertEquals("transferResult" to """{"transferId":"tr"}""", t.calls.last())
            t.reply = """{"transferId":"tr","status":"CANCELLED","amount":null,"completedAt":null,"expiredAt":"2026-12-06T10:10:00"}"""
            assertEquals(TransferResult("tr", TransferStatus.UNKNOWN, null, null, "2026-12-06T10:10:00"), c.transfer.getResult("tr"))
        }

    @Test fun `송금 결과는 잘못된 응답을 INVALID_RESPONSE로 실패한다`() =
        runTest {
            val t = FakeTransport()
            val c = AppsInTossClient(t)
            for (reply in listOf(
                """{"transferId":"tr","status":"SUCCESS","amount":"1000","completedAt":null,"expiredAt":"x"}""",
                """{"transferId":"tr","status":"SUCCESS","amount":null,"completedAt":1,"expiredAt":"x"}""",
                """{"transferId":"tr","status":"SUCCESS","amount":null,"completedAt":null}""",
            )) {
                t.reply = reply
                assertEquals(ErrorCode.INVALID_RESPONSE, assertFailsWith<AppsInTossException> { c.transfer.getResult("tr") }.code)
            }
            t.reply = """{"success":true}"""
            assertEquals(ErrorCode.INVALID_RESPONSE, assertFailsWith<AppsInTossException> { c.transfer.request() }.code)
        }

    @Test fun `송금 오류는 SDK_FAILURE와 공식 reason을 전달한다`() =
        runTest {
            val t = FakeTransport()
            val c = AppsInTossClient(t)
            t.reply = null
            val request = async { runCatching { c.transfer.request() }.exceptionOrNull() as AppsInTossException }
            testScheduler.runCurrent()
            t.failure("""{"code":"SDK_FAILURE","reason":"ISSUE_REJECTED"}""")
            val error = request.await()
            assertEquals(ErrorCode.SDK_FAILURE, error.code)
            assertEquals(TransferErrorReasons.ISSUE_REJECTED, error.reason)
        }

    @Test fun `reason이 문자열이 아니면 null이다`() {
        assertNull(decodeError("""{"code":"SDK_FAILURE","reason":1}""").reason)
        assertNull(decodeError("""{"code":"UNSUPPORTED"}""").reason)
        assertNull(decodeError("not json").reason)
    }
}
