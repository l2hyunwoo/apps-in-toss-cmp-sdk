package io.github.l2hyunwoo.ait

import kotlin.test.*
import kotlinx.coroutines.test.runTest

/** 공식 SDK가 새 문자열 값을 추가해도 예외 없이 대체값으로 받는지 확인한다. */
class FutureValueTest {
    private val t = FakeTransport()
    private val c = AppsInTossClient(t)

    @Test fun `미래값 - 기기·환경 값은 UNKNOWN이다`() =
        runTest {
            t.reply = "\"futureValue\""
            assertEquals(DeviceOs.UNKNOWN, c.device.os())
            assertEquals(OperationalEnvironment.UNKNOWN, c.environment.environment())
            assertEquals(AppUpdateDialogResult.UNKNOWN, c.environment.openAppUpdateDialog())
        }

    @Test fun `미래값 - 게임 프로필은 Unknown, 리더보드는 UNKNOWN이다`() =
        runTest {
            t.reply = """{"statusCode":"FUTURE_STATUS"}"""
            assertEquals(GameProfile.Unknown("FUTURE_STATUS"), c.game.getUserProfile())
            assertEquals(LeaderboardSubmitResult.UNKNOWN, c.game.setLeaderboardScore(1.0))
        }

    @Test fun `미래값 - 알림 동의 결과는 UNKNOWN이다`() =
        runTest {
            t.streamStarted = { t.onEvent("""{"type":"futureEvent"}""") }
            assertEquals(NotificationAgreementResult.UNKNOWN, c.notification.requestAgreement("t"))
        }

    @Test fun `미래값 - 인앱 결제 상품·주문 값은 UNKNOWN이다`() =
        runTest {
            t.reply = """{"products":[
            {"sku":"a","type":"FUTURE_TYPE","displayName":"","displayAmount":"","iconUrl":"","description":""},
            {"sku":"b","type":"SUBSCRIPTION","displayName":"","displayAmount":"","iconUrl":"","description":"","renewalCycle":"DAILY",
             "offers":[{"type":"FUTURE_OFFER","offerId":"o","period":"P1D"}]}]}"""
            val (future, subscription) = c.iap.getProductItemList()
            assertEquals(IapProductType.UNKNOWN, future.type)
            assertEquals(RenewalCycle.UNKNOWN, subscription.renewalCycle)
            assertEquals(IapOffer(IapOfferType.UNKNOWN, "o", "P1D", null), subscription.offers.single())
            t.reply = """{"hasNext":false,"orders":[{"orderId":"o1","sku":"a","status":"futureStatus","date":"d"}]}"""
            assertEquals(
                OrderStatus.UNKNOWN,
                c.iap
                    .getCompletedOrRefundedOrders()
                    .orders
                    .single()
                    .status,
            )
        }

    @Test fun `미래값 - 위치 정밀도와 앨범 항목 종류는 UNKNOWN이다`() =
        runTest {
            t.reply =
                """
                {"permission":"allowed","value":{"accessLocation":"FUTURE","timestamp":0,"coords":{
                  "latitude":0,"longitude":0,"altitude":0,"accuracy":0,"altitudeAccuracy":0,"heading":0}}}
                """.trimIndent()
            assertEquals(AccessLocation.UNKNOWN, (c.location.getLocation(Accuracy.HIGH) as PermissionResult.Granted).value.accessLocation)
            t.reply = """{"permission":"allowed","value":[{"id":"a","dataUri":"d","type":"AUDIO"}]}"""
            assertEquals(AlbumItemType.UNKNOWN, (c.media.getAlbumItems() as PermissionResult.Granted).value.single().type)
        }

    @Test fun `미래값 UNKNOWN은 앨범 요청 종류로 쓸 수 없다`() =
        runTest {
            assertFailsWith<IllegalArgumentException> { c.media.getAlbumItems(types = setOf(AlbumItemType.UNKNOWN)) }
            assertTrue(t.calls.isEmpty())
        }

    @Test fun `미래값 - 권한 상태와 다이얼로그 결과는 UNKNOWN이다`() =
        runTest {
            t.reply = "\"unknown\""
            assertEquals(PermissionStatus.UNKNOWN, c.permissions.getPermission(Permission.CAMERA))
            assertEquals(PermissionDialogResult.UNKNOWN, c.permissions.requestPermission(Permission.CAMERA))
            assertEquals(PermissionDialogResult.UNKNOWN, c.permissions.openPermissionDialog(Permission.CAMERA))
        }

    @Test fun `미래값 - 신고 연령대 상태는 UNKNOWN이다`() =
        runTest {
            t.reply = """{"status":"FUTURE_STATUS","activeParentalControls":[]}"""
            assertEquals(DeclaredAgeRangeStatus.UNKNOWN, c.user.getDeclaredAgeRange(listOf(14)).status)
        }
}
