package io.github.l2hyunwoo.ait

import kotlin.test.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class DeviceApiTest {
    private val transport = FakeTransport()
    private val device = AppsInTossClient(transport).device

    @Test fun `기기 값과 openURL은 payload를 보내고 디코딩한다`() =
        runTest {
            transport.reply = "\"ko-KR\""
            assertEquals("ko-KR", device.locale())
            transport.reply = "\"ios\""
            assertEquals(DeviceOs.IOS, device.os())
            transport.reply = "null"
            device.openURL("https://toss.im")
            assertEquals(
                listOf(
                    "deviceValue" to """{"name":"locale"}""",
                    "deviceValue" to """{"name":"os"}""",
                    "openURL" to """{"url":"https://toss.im"}""",
                ),
                transport.calls,
            )
        }

    @Test fun `형식이 잘못된 값은 INVALID_RESPONSE다`() =
        runTest {
            transport.reply = "1"
            assertEquals(ErrorCode.INVALID_RESPONSE, assertFailsWith<AppsInTossException> { device.os() }.code)
            transport.reply = "1"
            assertEquals(ErrorCode.INVALID_RESPONSE, assertFailsWith<AppsInTossException> { device.locale() }.code)
        }

    @Test fun `빈 URL을 거부한다`() =
        runTest {
            assertFailsWith<IllegalArgumentException> { device.openURL(" ") }
            assertTrue(transport.calls.isEmpty())
        }

    @Test fun `폴더블 정보와 힌지 상태를 디코딩한다`() =
        runTest {
            transport.reply = """{"isFoldableDisplay":true,"hingeState":{"available":true,"angle":1.57,"status":"partiallyOpen"}}"""
            assertEquals(FoldableDisplayInfo(true, HingeState(true, 1.57, HingeStatus.PARTIALLY_OPEN)), device.getFoldableDisplayInfo())
            transport.reply = """{"isFoldableDisplay":false,"hingeState":{"available":false,"angle":null,"status":"folding"}}"""
            assertEquals(FoldableDisplayInfo(false, HingeState(false, null, HingeStatus.UNKNOWN)), device.getFoldableDisplayInfo())
            assertEquals(listOf("foldableDisplayInfo" to "{}", "foldableDisplayInfo" to "{}"), transport.calls)
        }

    @Test fun `형식이 잘못된 힌지 상태는 INVALID_RESPONSE다`() =
        runTest {
            for (reply in listOf(
                """{"isFoldableDisplay":true,"hingeState":{"available":"yes","angle":null,"status":"closed"}}""",
                """{"isFoldableDisplay":true,"hingeState":{"available":true,"angle":"90","status":"closed"}}""",
                """{"isFoldableDisplay":true,"hingeState":{"available":true,"angle":null,"status":1}}""",
                """{"isFoldableDisplay":true}""",
            )) {
                transport.reply = reply
                assertEquals(
                    ErrorCode.INVALID_RESPONSE,
                    assertFailsWith<AppsInTossException>(reply) { device.getFoldableDisplayInfo() }.code,
                )
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `힌지 상태를 받고 오류로 끝나며 구독을 한 번 해제한다`() =
        runTest {
            val states = mutableListOf<HingeState>()
            val result = async { runCatching { device.hingeStates().collect { states += it } }.exceptionOrNull() }
            runCurrent()
            assertEquals("hingeStates" to "{}", transport.streams.single())
            transport.onEvent("""{"available":true,"angle":0.5,"status":"closed"}""")
            transport.onEvent("""{"available":true,"angle":3.14,"status":"fullyOpen"}""")
            runCurrent()
            transport.streamFailure("""{"code":"SDK_FAILURE"}""")
            val error = result.await()
            assertIs<AppsInTossException>(error)
            assertEquals(ErrorCode.SDK_FAILURE, error.code)
            assertEquals(listOf(HingeState(true, 0.5, HingeStatus.CLOSED), HingeState(true, 3.14, HingeStatus.FULLY_OPEN)), states)
            assertEquals(1, transport.cleaned)
        }

    @Test fun `힌지 상태를 하나만 받으면 구독을 한 번 해제한다`() =
        runTest {
            val t = FakeTransport().apply { streamStarted = { onEvent("""{"available":false,"angle":null,"status":"unknown"}""") } }
            assertEquals(HingeState(false, null, HingeStatus.UNKNOWN), AppsInTossClient(t).device.hingeStates().first())
            assertEquals(1, t.cleaned)
        }

    @Test fun `힌지 상태를 지원하지 않으면 구독이 UNSUPPORTED로 끝난다`() =
        runTest {
            val t = FakeTransport().apply { streamStarted = { streamFailure("""{"code":"UNSUPPORTED"}""") } }
            val error = assertFailsWith<AppsInTossException> { AppsInTossClient(t).device.hingeStates().toList() }
            assertEquals(ErrorCode.UNSUPPORTED, error.code)
            assertEquals(1, t.cleaned)
        }

    @Test fun `스캐너는 출처를 보내고 모르는 코드 형식은 UNKNOWN이다`() =
        runTest {
            val t = FakeTransport().apply { reply = """{"value":"https://toss.im","type":"QR_CODE"}""" }
            val c = AppsInTossClient(t)
            assertEquals(ScanResult("https://toss.im", ScanCodeType.QR_CODE), c.device.openScanner(ScanSource.ALBUM))
            assertEquals("openScanner" to """{"source":"album"}""", t.calls.last())
            t.reply = """{"value":"x","type":"MAXICODE"}"""
            assertEquals(ScanCodeType.UNKNOWN, c.device.openScanner().type)
            assertEquals("openScanner" to """{"source":"camera"}""", t.calls.last())
            t.reply = """{"value":1,"type":"QR_CODE"}"""
            assertEquals(ErrorCode.INVALID_RESPONSE, assertFailsWith<AppsInTossException> { c.device.openScanner() }.code)
        }

    @Test fun `모션 센서는 주기를 검증하고 측정값을 디코딩한다`() =
        runTest {
            val t = FakeTransport().apply { streamStarted = { onEvent("""{"x":0.1,"y":-0.2,"z":9.8,"timestamp":1767225600000}""") } }
            val c = AppsInTossClient(t)
            assertEquals(MotionReading(0.1, -0.2, 9.8, 1767225600000), c.device.gravity(30).first())
            assertEquals("gravity" to """{"frequency":30}""", t.streams.last())
            c.device.gyroscope().first()
            assertEquals("gyroscope" to "{}", t.streams.last())
            assertEquals(2, t.cleaned)
            assertFailsWith<IllegalArgumentException> { c.device.gyroscope(0) }
            assertFailsWith<IllegalArgumentException> { c.device.gravity(61) }
        }
}
