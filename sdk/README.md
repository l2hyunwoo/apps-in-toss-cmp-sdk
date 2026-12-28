# Kotlin SDK

앱인토스 기능을 Kotlin JS와 Wasm에서 호출하는 라이브러리입니다. 안에서는 공식 웹 SDK `@apps-in-toss/web-framework`를 호출합니다. 이 SDK는 커뮤니티 SDK입니다.

처음 시작한다면 [create-ait-cmp-app](../packages/create-ait-cmp-app/README.md)으로 프로젝트를 만드세요. 아래 설정이 모두 들어 있습니다.

## 기존 프로젝트에 넣기

JS와 Wasm 타깃이 있는 Compose Multiplatform 프로젝트에 넣는 방법입니다. Kotlin 2.5.0 이상, Node 24 이상, JDK 17이 필요합니다. SDK를 Kotlin 2.5.0으로 빌드했기 때문에 그보다 낮은 컴파일러는 이 라이브러리를 읽지 못합니다.

예제의 웹 모듈 이름은 `composeApp`입니다. 모듈 이름이 다르면 경로와 명령에서 바꿔 쓰세요.

### 1. 의존성을 추가합니다

웹 모듈의 `build.gradle.kts`에 SDK를 넣습니다. SDK는 Maven Central에 있습니다. `prepareAppsInTossBridge` 태스크는 SDK에 들어 있는 JS 브리지를 `build/ait-cmp-sdk`에 풉니다. 브리지는 Kotlin 코드와 공식 웹 SDK를 이어 주는 스크립트입니다.

```kotlin
kotlin {
    sourceSets {
        webMain.dependencies {
            implementation("io.github.l2hyunwoo:apps-in-toss-sdk:1.0.0")
        }
    }
}

val appsInTossBridge = configurations.create("appsInTossBridge")
dependencies {
    add(appsInTossBridge.name, "io.github.l2hyunwoo:apps-in-toss-sdk:1.0.0:web-resources@jar")
}
tasks.register<Sync>("prepareAppsInTossBridge") {
    from({ appsInTossBridge.map { zipTree(it) } })
    into(layout.buildDirectory.dir("ait-cmp-sdk"))
}
```

`implementation`과 `web-resources`의 버전은 항상 같아야 합니다.

### 2. 브리지를 스크립트 하나로 묶습니다

프로젝트 루트에 공식 웹 SDK와 esbuild를 설치합니다. `package.json`이 없으면 먼저 `npm init -y`로 만드세요.

```sh
npm install @apps-in-toss/web-framework@3.13.0 esbuild
```

이제 브리지를 풀고, 스크립트 하나로 묶어 웹 리소스 폴더에 넣습니다.

```sh
./gradlew :composeApp:prepareAppsInTossBridge
npx esbuild composeApp/build/ait-cmp-sdk/ait-cmp-bridge/index.mjs \
  --bundle --minify --outfile=composeApp/src/webMain/resources/ait-bridge.js
```

SDK나 `@apps-in-toss/web-framework`의 버전을 올릴 때마다 이 두 명령을 다시 실행하세요.

### 3. 앱보다 먼저 브리지를 불러옵니다

`composeApp/src/webMain/resources/index.html`의 `<head>`에 다음 줄을 넣습니다. 앱 스크립트보다 먼저 실행돼야 합니다.

```html
<script src="ait-bridge.js"></script>
```

### 4. 브라우저에서 확인합니다

일반 브라우저에서는 앱인토스 기능을 하나도 쓸 수 없습니다. 개발할 때는 `index.mjs` 대신 `mock.mjs`를 묶어 가짜 응답을 받으세요.

```sh
npx esbuild composeApp/build/ait-cmp-sdk/ait-cmp-bridge/mock.mjs \
  --bundle --outfile=composeApp/src/webMain/resources/ait-bridge.js
./gradlew :composeApp:jsBrowserDevelopmentRun
```

### 5. `.ait` 파일을 만듭니다

프로젝트 루트에 `apps-in-toss.config.ts`를 만들고 `appName`을 콘솔에 등록한 이름으로 바꿉니다. 카메라나 위치처럼 권한이 필요한 기능을 쓴다면 콘솔에 등록한 권한을 `permissions`에도 적으세요.

```ts
import { defineConfig } from '@apps-in-toss/web-framework/config';

export default defineConfig({
  appName: 'my-app',
  permissions: [],
  webBundleDir: 'composeApp/build/dist/composeWebCompatibility/productionExecutable',
});
```

2번의 명령으로 `index.mjs`를 다시 묶은 다음 빌드합니다. 가짜 브리지를 묶은 채로 빌드하면 토스앱에서 앱인토스 기능이 동작하지 않습니다.

```sh
./gradlew :composeApp:composeCompatibilityBrowserDistribution
npx ait build
```

프로젝트 루트에 `<appName>.ait` 파일이 생깁니다.

Compose 1.13.0으로 만든 `.ait`는 `eval` 때문에 심사에서 반려될 수 있습니다. 올리기 전에 [`eval`을 없애는 방법](../docs/MIGRATION.md#eval-때문에-반려되지-않게-하기)을 적용하세요.

## 첫 기능 호출하기

다음은 공유 버튼 하나가 있는 앱입니다.

```kotlin
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.github.l2hyunwoo.ait.AppsInTossClient
import io.github.l2hyunwoo.ait.AppsInTossException
import io.github.l2hyunwoo.ait.Capability
import io.github.l2hyunwoo.ait.createAppsInTossClient
import kotlinx.coroutines.launch

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(viewportContainerId = "compose-root") {
        val client = remember { createAppsInTossClient() }
        DisposableEffect(client) {
            onDispose { client.close() }
        }
        ShareButton(client)
    }
}

@Composable
fun ShareButton(client: AppsInTossClient) {
    val scope = rememberCoroutineScope()
    Button(
        enabled = client.supports(Capability.SHARE),
        onClick = {
            scope.launch {
                try {
                    client.share.sendMessage("같이 볼래요?")
                } catch (e: AppsInTossException) {
                    println("공유하지 못했습니다: ${e.code}")
                }
            }
        },
    ) {
        Text("공유하기")
    }
}
```

`compose-root`는 `index.html`에서 화면을 그릴 요소의 `id`입니다.

- **클라이언트는 `ComposeViewport`마다 하나만 만드세요.** 만든 클라이언트를 각 화면에 넘기고, `ComposeViewport`가 사라질 때 `close()`로 닫습니다. 기능을 호출하는 코드와 `close()`는 모두 UI 스레드에서 실행해야 합니다.
- **호출하기 전에 `supports()`로 확인하세요.** 토스앱 버전이나 실행 환경에 따라 쓸 수 없는 기능이 있습니다. 지원하지 않는 기능을 호출하면 `ErrorCode.UNSUPPORTED`로 실패합니다.
- **지금 어디에서 실행 중인지는 `client.host`로 알 수 있습니다.** 값은 토스앱이면 `APPS_IN_TOSS`, 앱인토스 샌드박스면 `SANDBOX`, 가짜 브리지면 `MOCK`, 일반 브라우저면 `BROWSER`입니다.

로그인, 뒤로 가기, 배너 광고까지 연결한 코드는 [예제 앱](../sample/appsInTossApp/src/webMain/kotlin/Main.kt)에서 볼 수 있습니다.

## 뒤로 가기, 홈, 안전 영역

`client.events`는 뒤로 가기, 홈, 안전 영역 이벤트를 전하는 `Flow`이며 `HOST_EVENTS`가 필요합니다.

`HostEvent.SafeArea`의 `top`은 상태바 여백입니다. 기본값인 불투명 내비게이션 바를 쓴다면 WebView가 이미 그 아래에서 시작하므로 아래쪽과 좌우 값만 적용하세요. `top`까지 적용하면 화면 위에 빈 띠가 생깁니다.

## 실패를 다루기

요청을 처리하지 못하면 `AppsInTossException`을 던집니다. `code`를 보고 원인을 구분하세요.

결제 실패나 권한 거부처럼 공식 문서에 정해진 결과는 예외가 아니라 반환값으로 받습니다. 예를 들어 인앱 결제가 실패하거나 취소되면 `PurchaseResult.Failure`를 받으므로 `catch`만으로는 알 수 없습니다.

| `ErrorCode` | 원인 |
| --- | --- |
| `UNSUPPORTED` | 앱인토스 밖에서 호출했거나, 토스앱 버전이 그 기능을 지원하지 않음 |
| `PERMISSION_DENIED` | 토스앱이 권한 거부를 알림 |
| `USER_CANCELLED` | 토스앱이 사용자 취소를 알림 |
| `TIMEOUT` | 제한 시간(기본 60초) 안에 응답이 오지 않음. PDF 뷰어, 알림 동의, 광고 로드, 인앱 결제 주문에는 제한 시간이 없음 |
| `HOST_UNAVAILABLE` | 클라이언트를 닫았거나 토스앱과 연결할 수 없음 |
| `INVALID_RESPONSE` | 응답이나 이벤트를 해석하지 못함 |
| `IN_PROGRESS` | 로그인하는 중에 로그인을 또 요청함 |
| `SDK_FAILURE` | 그 밖의 오류. 원본 오류에 민감한 내용이 있을 수 있어 내용은 전하지 않음 |

- 코루틴을 취소하거나 제한 시간이 지나면 늦게 온 결과는 버립니다. 하지만 이미 열린 로그인이나 결제, 송금 화면은 닫히지 않습니다. 그래서 토스페이나 송금에서 `TIMEOUT`이 나도 실패했다고 단정하지 말고 서버에서 결과를 확인하세요.
- 공식 SDK가 송금 오류를 알리면 `code`는 `SDK_FAILURE`이고, 공식 오류 코드는 `reason`에 들어 있습니다. 값은 `TransferErrorReasons`와 비교하세요.
- 콘솔에서 리더보드를 설정하지 않았다면 `game.setLeaderboardScore()`가 예외 대신 `LEADERBOARD_NOT_FOUND`를 반환합니다.

## 서버에서 꼭 확인할 것

앱에서 받은 결과만 믿고 돈이나 보상을 지급하면 안 됩니다.

- **로그인:** `client.auth.login()`이 주는 인가 코드는 서비스의 서버에서 교환해야 합니다. 익명 키는 사용자를 인증했다는 증거가 아닙니다.
- **인앱 결제:** `iap.createOneTimePurchaseOrder`와 `iap.createSubscriptionPurchaseOrder`는 상품을 지급해도 되는지 `grant` 람다로 묻습니다. 서버에서 결제를 확인한 뒤에만 `true`를 반환하세요. 예외가 나거나 취소되거나 클라이언트가 닫히면 `false`로 처리합니다.
- **지급하지 못한 주문:** `iap.getPendingOrders()`로 찾아서 지급한 뒤 `iap.completeProductGrant()`로 마무리합니다.
- **토스페이와 프로모션:** `tossPay`와 `promotion.grantReward`의 결과도 서버에서 다시 확인합니다.
- **송금:** 송금 화면이 돌려준 `success`는 송금이 끝났다는 뜻이 아닙니다. 최종 상태는 `transfer.getResult()`나 서버에서 확인하세요.

공식 SDK 3.0.1의 `IAP.getCompletedOrRefundedOrders`는 페이지 키를 무시하고 언제나 첫 페이지를 돌려줍니다. 이 버전에서 `hasNext`가 참인 동안 반복하면 끝나지 않으므로 반복 횟수를 제한하세요.

## API 목록

메서드 이름은 공식 웹 SDK와 같습니다. 인자와 결과를 자세히 알고 싶으면 [공식 SDK 레퍼런스](https://developers-apps-in-toss.toss.im/documentation/sdk/domains-api.md)에서 같은 이름을 찾아보세요.

| 기능 | 메서드 | 필요한 `Capability` |
| --- | --- | --- |
| `client.auth` 토스 로그인·서명 | `client.auth.login()` | `TOSS_LOGIN` |
|  | `client.auth.isIntegrated()` | `TOSS_LOGIN_INTEGRATION` |
|  | `client.auth.sign()` | `TOSS_SIGN` |
| `client.user` 익명 키·동의 데이터·연령대 | `client.user.getAnonymousKey()` | `USER_ID` |
|  | `client.user.createAnonymousKeyAuthCode()` | `USER_KEY_AUTH_CODE` |
|  | `client.user.getConsentedData()` | `CONSENTED_DATA` |
|  | `client.user.getDeclaredAgeRange()` | `DECLARED_AGE_RANGE` |
| `client.share` 공유 메시지·링크 | `client.share.sendMessage()` | `SHARE` |
|  | `client.share.createLink()` | `SHARE_LINK` |
| `client.screen` 화면 닫기·켜짐 유지·캡처 방지·방향·밝기 | `client.screen.close()` | `CLOSE` |
|  | `client.screen.setAwakeMode()` | `SCREEN_AWAKE` |
|  | `client.screen.setSecure()` | `SECURE_SCREEN` |
|  | `client.screen.setIosSwipeBack()` | `IOS_SWIPE_BACK` |
|  | `client.screen.setOrientation()` | `ORIENTATION` |
|  | `client.screen.setBrightness()` | `SCREEN_BRIGHTNESS` |
|  | `client.screen.getBrightness()` | `SCREEN_BRIGHTNESS` |
| `client.navigationBar` 내비게이션 바 설정·액세서리 버튼 | `client.navigationBar.setOptions()` | `NAVIGATION_BAR` |
|  | `client.navigationBar.addAccessoryButton()` | `NAVIGATION_BAR_ACCESSORY_BUTTON` |
|  | `client.navigationBar.removeAccessoryButton()` | `NAVIGATION_BAR_ACCESSORY_BUTTON` |
|  | `client.navigationBar.accessoryButtonClicks()` | `NAVIGATION_BAR_ACCESSORY_BUTTON` |
| `client.storage` 토스앱 로컬 저장소 | `client.storage.getItem()` | `STORAGE` |
|  | `client.storage.getItems()` | `STORAGE_BATCH` |
|  | `client.storage.setItem()` | `STORAGE` |
|  | `client.storage.setItems()` | `STORAGE_BATCH` |
|  | `client.storage.removeItem()` | `STORAGE` |
|  | `client.storage.clearItems()` | `STORAGE` |
| `client.device` 햅틱·언어·OS·외부 URL·폴더블·코드 스캐너·모션 센서 | `client.device.triggerHaptic()` | `HAPTIC` |
|  | `client.device.locale()` | `DEVICE_INFO` |
|  | `client.device.os()` | `DEVICE_INFO` |
|  | `client.device.openURL()` | `OPEN_URL` |
|  | `client.device.getFoldableDisplayInfo()` | `FOLDABLE_DISPLAY` |
|  | `client.device.hingeStates()` | `HINGE_STATE` |
|  | `client.device.openScanner()` | `CODE_SCANNER` |
|  | `client.device.gyroscope()` | `GYROSCOPE` |
|  | `client.device.gravity()` | `GRAVITY` |
| `client.media` 사진·앨범·카메라 | `client.media.getPhotos()` | `PHOTOS` |
|  | `client.media.getAlbumItems()` | `ALBUM` |
|  | `client.media.openCamera()` | `CAMERA` |
| `client.contacts` 연락처 | `client.contacts.getContacts()` | `CONTACTS` |
| `client.location` 현재 위치·위치 구독 | `client.location.getLocation()` | `LOCATION` |
|  | `client.location.subscribeLocation()` | `LOCATION_UPDATES` |
| `client.permissions` 권한 조회·요청 | `client.permissions.getPermission()` | `PERMISSIONS` |
|  | `client.permissions.requestPermission()` | `PERMISSIONS` |
|  | `client.permissions.openPermissionDialog()` | `PERMISSIONS` |
| `client.clipboard` 클립보드 | `client.clipboard.getText()` | `CLIPBOARD` |
|  | `client.clipboard.setText()` | `CLIPBOARD` |
| `client.environment` 기기·배포·앱 버전·네트워크·서버 시간·업데이트 안내 | `client.environment.deviceId()` | `ENVIRONMENT_INFO` |
|  | `client.environment.groupId()` | `ENVIRONMENT_INFO` |
|  | `client.environment.environment()` | `ENVIRONMENT_INFO` |
|  | `client.environment.tossAppVersion()` | `ENVIRONMENT_INFO` |
|  | `client.environment.deploymentId()` | `ENVIRONMENT_INFO` |
|  | `client.environment.initialURL()` | `ENVIRONMENT_INFO` |
|  | `client.environment.getNetworkStatus()` | `NETWORK_STATUS` |
|  | `client.environment.getServerTime()` | `SERVER_TIME` |
|  | `client.environment.isMinVersionSupported()` | `ENVIRONMENT_INFO` |
|  | `client.environment.openAppUpdateDialog()` | `APP_UPDATE_DIALOG` |
|  | `client.environment.getAppsInTossGlobals()` | `APPS_IN_TOSS_GLOBALS` |
| `client.game` 게임센터 프로필·리더보드 | `client.game.getUserProfile()` | `GAME_PROFILE` |
|  | `client.game.setLeaderboardScore()` | `LEADERBOARD` |
|  | `client.game.openLeaderboard()` | `LEADERBOARD` |
|  | `client.game.subscribeInfoOverlayHidden()` | `GAME_INFO_OVERLAY` |
| `client.iap` 인앱 결제 | `client.iap.createOneTimePurchaseOrder()` | `IAP` |
|  | `client.iap.createSubscriptionPurchaseOrder()` | `IAP_SUBSCRIPTION` |
|  | `client.iap.getProductItemList()` | `IAP` |
|  | `client.iap.getPendingOrders()` | `IAP` |
|  | `client.iap.getCompletedOrRefundedOrders()` | `IAP` |
|  | `client.iap.completeProductGrant()` | `IAP` |
|  | `client.iap.getSubscriptionInfo()` | `IAP_SUBSCRIPTION` |
| `client.tossPay` 토스페이 | `client.tossPay.authorize()` | `TOSS_PAY` |
|  | `client.tossPay.authorizeSubscription()` | `TOSS_PAY_SUBSCRIPTION` |
| `client.transfer` 토스 송금 | `client.transfer.request()` | `TRANSFER` |
|  | `client.transfer.getResult()` | `TRANSFER` |
| `client.ads` 전면 광고·AdMob·배너 | `client.ads.loadFullScreenAd()` | `FULL_SCREEN_AD` |
|  | `client.ads.showFullScreenAd()` | `FULL_SCREEN_AD` |
|  | `client.ads.initializeBanner()` | `BANNER_AD` |
|  | `client.ads.attachBanner()` | `BANNER_AD` |
|  | `client.ads.destroyBanner()` | `BANNER_AD` |
|  | `client.ads.destroyAllBanners()` | `BANNER_AD` |
|  | `client.ads.admob.*` (deprecated) | `ADMOB` |
|  | `client.ads.tossAds.*` (deprecated) | `BANNER_AD` |
| `client.promotion` 프로모션 리워드 | `client.promotion.grantReward()` | `PROMOTION_REWARD` |
| `client.analytics` 로그 기록 | `client.analytics.log()` | `ANALYTICS` |
|  | `client.analytics.screen()` | `ANALYTICS` |
|  | `client.analytics.impression()` | `ANALYTICS` |
|  | `client.analytics.click()` | `ANALYTICS` |
| `client.review` 리뷰 요청 | `client.review.request()` | `REVIEW` |
| `client.notification` 알림 동의 | `client.notification.requestAgreement()` | `NOTIFICATION_AGREEMENT` |
| `client.file` PDF 보기·파일 저장 | `client.file.openPDFViewer()` | `PDF_VIEWER` |
|  | `client.file.saveBase64()` | `SAVE_FILE` |
| `client.migration` origin 저장소 이전 | `client.migration.getOriginStorage()` | `ORIGIN_STORAGE_MIGRATION` |

### 호출 방식

- **결과가 한 번 오는 API는 `suspend` 함수입니다.** 사용자가 닫을 때까지 끝나지 않는 `file.openPDFViewer`와 `notification.requestAgreement`, 광고 로드도 마찬가지입니다. 알림 동의와 광고 로드, 인앱 결제 주문은 코루틴을 취소하면 공식 SDK의 정리 함수도 호출합니다. 나머지는 취소한 뒤에 온 결과를 버리기만 합니다.
- **이벤트가 여러 번 오는 API는 cold `Flow`입니다.** `client.events`, `location.subscribeLocation`, `device.hingeStates` 등이 그렇습니다. 수집을 취소하면 구독도 해제됩니다. `ads.showFullScreenAd`는 광고가 닫히거나 표시에 실패하면 스스로 끝납니다.
- **권한이 필요한 API는 `PermissionResult`를 반환합니다.** `media`, `contacts`, `location`, `clipboard`에서 `Granted`나 `Denied`를 받습니다. 권한이 이미 거부된 상태라면 공식 함수를 호출하지 않습니다. `media.getAlbumItems`만 예외로, 공식 함수를 호출한 뒤 거부된 것을 확인하면 `Denied`를 반환합니다.
- **`when`에는 모르는 값도 넣으세요.** 공식 SDK가 더 새 버전이면 enum의 `UNKNOWN`이나 `GameProfile.Unknown`을 받을 수 있습니다. minor 버전에서 enum 값이나 `sealed` 하위 타입이 늘기도 하므로 `else`가 없는 `when`은 버전을 올린 뒤 컴파일 오류가 날 수 있습니다. 새로 생긴 값은 CHANGELOG에 적습니다.
- **이미지와 파일은 base64 문자열입니다.** 공식 SDK가 준 값을 그대로 전달합니다.
- **배너 광고는 Compose 화면 위에 놓이는 HTML 요소입니다.** `ads.attachBanner`에 CSS px로 위치를 넘기고, 화면이 움직이면 반환된 `BannerHandle`의 `updateBounds()`로 옮깁니다. 다 쓰면 `destroy()`로 없애세요. 요소에는 `data-ait-banner` 속성이 붙습니다.

### 테스트에서 응답 바꾸기

`HingeState`, `IapProduct` 같은 응답 타입은 앱에서 만들거나 `copy`할 수 없습니다. 공식 응답에 필드가 늘면 minor 버전에서 속성을 추가하기 때문입니다. 테스트에서는 `@OptIn(AppsInTossTransportApi::class)`를 붙여 `AppsInTossTransport`를 직접 구현하고 `AppsInTossClient(transport)`에 넘기세요. 이 인터페이스에는 나중에 멤버가 추가될 수 있습니다.

SDK의 JVM 타깃은 계약 테스트용이라 JVM에서 앱인토스 기능이 동작하지는 않습니다.

### 넣지 않은 공식 API

공식 SDK에서 deprecated가 된 API와 호환용 별칭은 넣지 않았으니 대신 쓰라고 안내하는 API를 쓰세요. 전부터 있던 `ads.admob`과 `ads.tossAds`만 deprecated로 표시해 남겨 두었습니다. 공식 레퍼런스에 없는 `partner`, `tdsEvent`, `Viral`, `Promotion.openContactsInvite`, `onVisibilityChangedByTransparentServiceWeb`, `TossPay.checkoutPayment`, `TossPay.requestTossPayPaysBilling`도 없습니다. 공식 API를 어떻게 나눴는지는 [커버리지 매니페스트](test/coverage)에서 모두 볼 수 있습니다.

## 버전 올리기

버전마다 고칠 코드는 [이전 가이드](../docs/MIGRATION.md)에, 어떤 변경이 언제 들어가는지는 [호환성 정책](../README.md#호환성-정책)에 있습니다.
