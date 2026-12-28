# CHANGELOG

Kotlin SDK(`io.github.l2hyunwoo:apps-in-toss-sdk`)와 생성 CLI(`create-ait-cmp-app`)는 같은 버전으로 배포합니다. 코드를 바꿔야 하는 변경은 [이전 가이드](docs/MIGRATION.md)에 있습니다.

## 1.0.1

Kotlin SDK의 공개 API는 1.0.0과 같습니다. 이미 만든 프로젝트의 파일은 버전을 올려도 바뀌지 않습니다.

### 수정

- 생성 CLI로 만든 iPhone 앱이 켜진 뒤 몇 초 만에 종료되던 문제를 고쳤습니다. 1.0.0과 그 이전 템플릿에는 Compose가 요구하는 `CADisableMinimumFrameDurationOnPhone` 항목이 `Info.plist`에 없었습니다. 앱인토스 앱과 Android 앱, 웹은 이 문제와 관계없습니다.
- `yarn build`가 만드는 `.ait`에서 문자열을 코드로 실행하는 JS를 없앴습니다. 앱인토스 심사는 앱이 쓰지 않는 `eval`도 반려하는데, 1.0.0-beta01부터 1.0.0까지의 템플릿으로 만든 `.ait`에는 Skiko 로더의 `eval`과 webpack의 `new Function`이 들어 있습니다. 심사 통과를 보장하지는 않습니다.
- `yarn build`가 만든 `.ait`를 검사합니다. 문자열을 코드로 실행하는 JS가 있으면 파일과 위치를 알리고 실패합니다.

이미 만든 프로젝트에는 이 수정이 저절로 적용되지 않습니다. [이전 가이드](docs/MIGRATION.md#100--101)를 따라 직접 고칩니다.

### 생성 CLI

- 메모 화면을 새로 만들었습니다. 새 메모, 지우기와 되돌리기, 자동 저장, 날짜, 어두운 화면이 생겼습니다. 앱인토스 앱은 늘 밝은 화면입니다.
- 화면이 Compose Material 3 대신 Compose Foundation을 씁니다. Material 3이 필요하면 의존성을 직접 추가합니다.
- 글꼴이 Noto Sans KR에서 Pretendard로 바뀌었습니다.
- Compose 웹에서 한글을 쓰다가 입력칸을 옮기면 마지막 글자가 두 번 들어가고, 줄을 바꾼 뒤 쓴 글자가 윗줄에 붙던 문제를 예제에서 막았습니다.

## 1.0.0

첫 정식 버전입니다. Kotlin SDK의 공개 API는 1.0.0-beta05와 같고, 기존 코드는 바꾸지 않아도 됩니다. 이 버전부터 [Semantic Versioning](https://semver.org/lang/ko/)을 따르며, 1.x 안에서는 공개 API를 제거하지 않습니다. 자세한 약속은 [호환성 정책](README.md#호환성-정책)에 있습니다.

### 생성 CLI

- `yarn dlx create-ait-cmp-app`이 정식 버전을 설치합니다. `@beta`를 붙이지 않아도 됩니다.

## 1.0.0-beta05

### 추가

- 공식 `@apps-in-toss/web-framework` 3.13.0을 반영했습니다.
- `device.openScanner(source)`: QR 코드·바코드 스캔. 결과는 `ScanResult(value, type)`이고, 모르는 코드 형식은 `ScanCodeType.UNKNOWN`입니다.
- `device.gyroscope(frequencyHz?)`, `device.gravity(frequencyHz?)`: `Flow<MotionReading>`. 주기는 1~60Hz이고 생략하면 공식 기본값 10Hz입니다.
- `screen.setBrightness(brightness)`, `screen.getBrightness()`: 화면 밝기(0.0~1.0).
- `environment.getAppsInTossGlobals()`: 배포 ID와 브랜드 정보.
- `ads.initializeBanner()`, `ads.attachBanner()`, `ads.destroyBanner()`, `ads.destroyAllBanners()`: 공식 `Ads` 배너 API.
- capability `CODE_SCANNER`, `GYROSCOPE`, `GRAVITY`, `SCREEN_BRIGHTNESS`, `APPS_IN_TOSS_GLOBALS`. 앞의 네 기능은 토스앱 Android·iOS 5.287.0 이상에서 쓸 수 있습니다.

### deprecated

- `ads.tossAds`: 공식 `TossAds`가 deprecated가 되었습니다. `AdsApi`의 배너 메서드를 씁니다. 동작은 같습니다.
- `ads.admob`: 공식 `GoogleAdMob`이 deprecated가 되었습니다. 토스 광고와 AdMob을 함께 다루는 `ads.loadFullScreenAd()`, `ads.showFullScreenAd()`를 씁니다.

### 변경

- bridge가 공식 3.13의 `Ads`, `Environment` 경로를 먼저 쓰고, 이전 공식 버전에서는 기존 경로를 씁니다.

### 생성 CLI

- 생성 프로젝트가 `@apps-in-toss/web-framework` 3.13.0을 씁니다.
- 샘플 배너가 `ads.attachBanner()`를 씁니다.
- 생성 프로젝트의 CI가 Gradle 플러그인을 먼저 내려받고, 네트워크 오류로 실패하면 최대 3번 시도합니다.
- 생성 프로젝트가 Kotlin 린트·포맷을 Spotless로 실행합니다. `./gradlew spotlessCheck`로 검사하고 `./gradlew spotlessApply`로 고칩니다. 기존 `ktlintCheck`, `ktlintFormat` 태스크는 없어졌습니다.
- 코드 스타일이 ktlint `ktlint_official`(줄 길이 140)로 바뀌고, Compose 규칙(compose-rules)을 검사합니다. `@Composable`은 함수 위 줄에, `@Inject`는 클래스 이름·`constructor`와 같은 줄에 둡니다. 여러 줄 식은 `val x = remember {`처럼 `=`와 같은 줄에서 시작합니다.
- 샘플의 `ServiceApp`이 `modifier` 매개변수를 받습니다.

## 1.0.0-beta04

### 추가

- `SafeAreaInsets.Zero`: 첫 안전 영역 이벤트를 받기 전 초기값으로 쓸 수 있는 0 여백.

### 생성 CLI

- `appsInTossApp`이 안전 영역 초기값으로 `SafeAreaInsets.Zero`를 씁니다.

## 1.0.0-beta03

생성 CLI의 템플릿만 고친 patch 릴리스입니다. Kotlin SDK의 공개 API는 바뀌지 않았습니다.

### 생성 CLI

- 1.0.0-beta01·beta02로 만든 프로젝트의 `appsInTossApp`이 컴파일되지 않던 문제를 고쳤습니다. 템플릿이 앱에서 만들 수 없게 바뀐 `SafeAreaInsets` 생성자를 불렀습니다. 이미 만든 프로젝트는 `appsInTossApp/src/webMain/kotlin/Main.kt`에서 `mutableStateOf(SafeAreaInsets(0.0, 0.0, 0.0, 0.0))`를 `mutableStateOf<SafeAreaInsets?>(null)`로 바꾸고, `insets.bottom` 등을 `(insets?.bottom ?: 0.0)`으로 바꿉니다.
- 생성 프로젝트에서 `./gradlew build`가 `shared-ui`의 Compose UI 테스트 구성 검사(`checkComposeUiTestConfigurationForJs`)로 실패하던 문제를 고쳤습니다. 이미 만든 프로젝트는 `shared-ui/build.gradle.kts` 끝에 `tasks.matching { it.name.startsWith("checkComposeUiTestConfigurationFor") }.configureEach { enabled = false }`를 더합니다. 웹 UI 테스트를 추가할 때는 대신 웹 타깃에 `binaries.executable()`을 둡니다.
- 생성 프로젝트의 CI가 `appsInTossApp`의 JS·Wasm 컴파일을 확인합니다.
- 생성 프로젝트의 `appsInTossApp`에 배너 광고 배치 예시를 넣었습니다. `BANNER_AD_GROUP_ID`에 콘솔의 광고 그룹 ID를 넣으면 토스앱에서도 배너를 붙이고, 비어 있으면 mock 호스트에서만 자리표시 배너를 그립니다.

## 1.0.0-beta02

### 추가

- `transfer.request(amount?, deposit?)`, `transfer.getResult(transferId)`: 토스 송금. 토스앱 Android·iOS 5.277.0 이상에서 쓸 수 있습니다. capability `TRANSFER`.
- `TransferBankCodes`(공식 `Transfer.bankCodes`의 기관 코드 44개), `TransferErrorReasons`.
- `AppsInTossException.reason`: 공식 SDK의 도메인 오류 코드. 송금 오류는 `ErrorCode.SDK_FAILURE`와 함께 이 값에 공식 코드를 담습니다.

## 1.0.0-beta01

첫 beta 릴리스입니다. 이 버전부터 [호환성 정책](README.md#호환성-정책)에 따라 Kotlin SDK의 소스·바이너리 호환을 지킵니다.

### 호환되지 않는 변경

- SDK를 쓰는 프로젝트에 Kotlin 2.5.0 이상이 필요합니다. SDK는 Kotlin 2.5.0, Compose Multiplatform 1.13.0으로 빌드됩니다.
- 공식 응답을 담는 `data class` 48개의 생성자와 `copy`가 `internal`이 됐습니다. 이후 속성을 추가해도 바이너리 호환이 유지됩니다.
- `AppsInTossTransport`를 직접 구현하려면 `@OptIn(AppsInTossTransportApi::class)`가 필요합니다.
- 상태 enum 14개에 `UNKNOWN`, `GameProfile`에 `Unknown(statusCode)`를 추가했습니다.

### 변경

- 공식 SDK가 이 SDK가 모르는 상태 값을 돌려주면 `INVALID_RESPONSE`로 실패하지 않고 `UNKNOWN`·`Unknown`으로 전달합니다.

### 생성 CLI

- 생성 프로젝트가 Kotlin 2.5.0, Compose Multiplatform 1.13.0을 쓰고, Android 앱 모듈은 Android API 37.1로 컴파일합니다.

## 1.0.0-alpha07

### 추가

- 공식 `@apps-in-toss/web-framework` 3.12.1을 반영했습니다.
- `device.getFoldableDisplayInfo()`, `device.hingeStates(): Flow<HingeState>`: 폴더블 디스플레이와 힌지 상태. 토스앱 Android 5.283.0, iOS 5.282.0 이상에서 쓸 수 있습니다.
- `environment.openAppUpdateDialog(title?, description?, closeOnDimmerClick?)`: 토스앱 업데이트 다이얼로그.
- capability `FOLDABLE_DISPLAY`, `HINGE_STATE`, `APP_UPDATE_DIALOG`.

## 1.0.0-alpha06

### 추가

- 공식 `@apps-in-toss/web-framework` 3.10.0을 반영했습니다.
- `navigationBar.addAccessoryButton(accessibilityLabel, iconName)`, `removeAccessoryButton()`, `accessoryButtonClicks(): Flow<Unit>`: 내비게이션 바 액세서리 버튼. capability `NAVIGATION_BAR_ACCESSORY_BUTTON`.
- SDK 빌드에 `explicitApi()`와 JVM·JS·Wasm ABI 검사를 적용했습니다. 공개 API는 바뀌지 않았습니다.

### 생성 CLI

- `apps-in-toss.config.ts` 템플릿에서 공식 SDK가 deprecated로 바꾼 `brand`를 뺐습니다. 생략하면 공식 SDK의 기본 색을 씁니다.

## 1.0.0-alpha05 이전

Git 태그 `v1.0.0-alpha01`~`v1.0.0-alpha05`를 참고합니다.
