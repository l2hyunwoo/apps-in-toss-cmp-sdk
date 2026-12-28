# 이전 가이드

버전을 올릴 때 앱 코드에서 바꿔야 하는 부분입니다. 버전별 전체 변경은 [CHANGELOG](../CHANGELOG.md)에 있습니다.

## 1.0.0 → 1.0.1

SDK를 부르는 코드는 바꾸지 않아도 됩니다. 1.0.0 이하의 생성 CLI로 만든 프로젝트와 직접 SDK를 넣은 프로젝트는 아래 내용을 적용합니다.

### iPhone 앱이 종료되지 않게 하기

1.0.0 이하의 생성 CLI로 만든 iPhone 앱은 켜진 뒤 몇 초 만에 종료됩니다. Compose가 요구하는 `Info.plist` 항목이 없기 때문입니다. iPhone 앱이 없는 프로젝트는 건너뜁니다.

1. Xcode에서 `iosApp/ServiceSample.xcodeproj`를 엽니다.
2. 왼쪽 목록에서 프로젝트를 누르고 **TARGETS**의 **ServiceSample**을 고릅니다.
3. **Info** 탭의 **Custom iOS Target Properties**에서 아무 줄에 마우스를 올리고 **+**를 누릅니다.
4. Key에 `CADisableMinimumFrameDurationOnPhone`을 넣습니다. Type은 **Boolean**, Value는 **YES**로 정합니다.
5. 앱을 다시 실행하고 10초 넘게 켜져 있는지 봅니다.

Xcode가 `Info.plist` 파일을 새로 만들면 함께 커밋합니다.

### `eval` 때문에 반려되지 않게 하기

앱인토스 심사는 문자열을 코드로 실행하는 함수가 `.ait`에 있으면 앱이 쓰지 않아도 반려합니다. Compose 1.13.0으로 만든 웹앱에는 두 가지가 들어갑니다.

- Skiko 로더의 `eval`: 추가 Wasm 파일을 불러올 때 쓰는 코드이며 Compose 1.13.0에는 그런 파일이 없습니다.
- webpack의 `new Function('return this')`: `globalThis`가 없는 브라우저에서만 실행됩니다.

1. 웹 모듈(생성 프로젝트는 `appsInTossApp`)의 `build.gradle.kts` 끝에 붙여 넣습니다.

```kotlin
// 앱인토스 심사는 쓰지 않는 eval도 반려한다. Skiko 0.156.1 로더의 eval은 EM_ASM·EM_JS가 든 추가 Wasm을 불러올 때만 실행되므로,
// 그런 Wasm이 없는지 확인한 뒤 Emscripten의 DYNAMIC_EXECUTION=0 빌드처럼 abort로 바꾼다. eval이 없는 Skiko에서는 바꾸지 않는다.
tasks.matching { it.name == "unpackSkikoRuntimeForJs" || it.name == "unpackSkikoRuntimeForWasmJs" }.configureEach {
    doLast {
        val files = outputs.files.asFileTree.files
        val evalCall = Regex("""\beval\s*\(""")
        files.filter { it.extension == "mjs" }.forEach { loader ->
            val source = loader.readText()
            if (!evalCall.containsMatchIn(source)) return@forEach
            files.filter { it.extension == "wasm" }.forEach { wasm ->
                val content = wasm.readText(Charsets.ISO_8859_1)
                check("__start_em_asm" !in content && "__em_js__" !in content) {
                    "${wasm.name} contains EM_ASM or EM_JS code, so eval in ${loader.name} cannot be removed."
                }
            }
            val patched =
                listOf("ASM_CONSTS[start]=eval(func)", "moduleExports[name]=eval(func)").fold(source) { text, call ->
                    check(text.split(call).size == 2) { "Unexpected Skiko loader: expected one `$call` in ${loader.name}." }
                    text.replace(call, """abort("EM_ASM and EM_JS are not supported")""")
                }
            check(!evalCall.containsMatchIn(patched)) { "Unexpected Skiko loader: unknown eval call in ${loader.name}." }
            loader.writeText(patched)
        }
    }
}
```

2. 같은 모듈에 `webpack.config.d/global-this.js`를 만듭니다.

```js
/* global config */
config.output.environment = { ...config.output.environment, globalThis: true };
```

3. `.ait`를 다시 만듭니다. 생성 프로젝트에서는 `yarn build`를 실행합니다.

4. 결과를 검사합니다. 이 저장소의 [`scripts/check-ait.mjs`](../scripts/check-ait.mjs)를 프로젝트의 `scripts/`에 복사하고 실행합니다. 생성 프로젝트에는 필요한 패키지가 이미 있습니다. 직접 SDK를 넣은 프로젝트에는 `npm install -D typescript@6.0.3`으로 설치합니다. TypeScript 7에는 이 스크립트가 쓰는 API가 없습니다.

```sh
node scripts/check-ait.mjs <appName>.ait
```

`No dynamic code execution`이 나오면 `eval`과 `new Function`처럼 문자열을 실행하는 알려진 형태가 JS에 없다는 뜻입니다. `Function`을 다른 변수에 담아 부르는 것 같은 우회 형태는 찾지 못합니다. 앱에 넣은 다른 라이브러리가 `eval`을 쓰면 파일 이름과 위치가 나옵니다.

`skiko.wasm`에는 `child.eval(...)` 같은 문자열이 남습니다. Skia의 셰이더 언어(SkSL)가 쓰는 함수 이름이며 JavaScript로 실행되지 않습니다. 심사가 이 문자열을 어떻게 다루는지는 확인하지 못했습니다.

Skiko 0.156.2와 0.158.0에는 이 `eval`이 없습니다. 이런 버전을 쓰는 Compose로 올린 뒤에는 1번을 지워도 됩니다. 남겨 두어도 아무것도 바꾸지 않습니다.

## 1.0.0-alpha05 → 1.0.0-beta01

beta01부터 [호환성 정책](../README.md#호환성-정책)을 적용합니다. alpha06·alpha07에서 추가된 API는 기존 코드를 바꾸지 않습니다. 아래 항목만 확인하면 됩니다.

### Kotlin 2.5.0 이상

SDK의 JS·Wasm 라이브러리는 Kotlin 2.5.0으로 빌드됩니다. 이전 Kotlin 컴파일러는 이 라이브러리를 읽지 못하므로 프로젝트의 Kotlin을 2.5.0 이상으로 올립니다.

생성 CLI로 만든 프로젝트는 `gradle/libs.versions.toml`에서 다음을 바꿉니다.

```toml
kotlin = "2.5.0"
compose = "1.13.0"
material3 = "1.13.0"
```

Android 앱 모듈이 있으면 androidx Compose 1.13이 Android API 37.1 이상으로 컴파일하도록 요구합니다. Android SDK Platform 37.1을 설치하고 `compileSdk`에 minor 버전을 지정합니다.

```kotlin
android {
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
}
```

### 새로 생긴 `UNKNOWN` 값

공식 SDK가 이 SDK가 모르는 상태 값을 돌려주면, 이전에는 `AppsInTossException(ErrorCode.INVALID_RESPONSE)`로 실패했습니다. 이제는 다음 값으로 전달합니다.

- enum `UNKNOWN`: `DeviceOs`, `OperationalEnvironment`, `AppUpdateDialogResult`, `LeaderboardSubmitResult`, `NotificationAgreementResult`, `OrderStatus`, `IapProductType`, `RenewalCycle`, `IapOfferType`, `AccessLocation`, `AlbumItemType`, `PermissionStatus`, `PermissionDialogResult`, `DeclaredAgeRangeStatus`
- `GameProfile.Unknown(statusCode)`

이 타입을 `else` 없는 `when`으로 처리했다면 새 분기를 추가해야 컴파일됩니다. `AlbumItemType.UNKNOWN`은 응답에만 오며, `media.getAlbumItems(types = ...)`에 넣으면 `IllegalArgumentException`이 발생합니다.

### 응답 타입은 생성·`copy`할 수 없음

공식 응답을 담는 `data class`(예: `HingeState`, `IapProduct`, `Location`, `PurchaseOrder`)의 생성자와 `copy`가 `internal`이 됐습니다. 속성 읽기, 구조 분해, `equals`는 그대로입니다.

테스트에서 응답 값이 필요하면 `AppsInTossTransport`를 가짜로 구현해 JSON 응답을 돌려주고, `AppsInTossClient(transport)`로 클라이언트를 만듭니다. 앱이 값을 넣는 `BannerBounds`, `NavigationBarBackground.Color`, `PermissionResult.Granted`는 계속 생성할 수 있습니다.

### `AppsInTossTransport` 직접 구현에 opt-in 필요

`AppsInTossTransport`를 직접 구현하는 클래스나 객체에 opt-in을 붙입니다. `AppsInTossClient`를 쓰기만 하는 코드는 바꾸지 않아도 됩니다.

```kotlin
@OptIn(AppsInTossTransportApi::class)
class FakeTransport : AppsInTossTransport { ... }
```

이후 버전에서 transport에 멤버가 추가되면 직접 구현한 코드를 고쳐야 할 수 있습니다.

## 1.0.0-alpha04 → 1.0.0-alpha05

| 이전 | 현재 |
| --- | --- |
| `requestTossLogin()` | `auth.login()` |
| `getAnonymousKey()` | `user.getAnonymousKey()` |
| `shareText(text)` | `share.sendMessage(text)` |
| `closeScreen()` | `screen.close()` |
| `generateHaptic(type)` | `device.triggerHaptic(type)` |
| `getStorageItem`·`setStorageItem`·`removeStorageItem` | `storage.getItem`·`setItem`·`removeItem` |
| `getGameProfile()` | `game.getUserProfile()` |
| `submitLeaderboardScore(score)`, `openLeaderboard()` | `game.setLeaderboardScore(score)`, `game.openLeaderboard()` |

`AppsInTossTransport`는 `call`과 `stream` 두 메서드로 바뀌었습니다. 직접 구현한 transport가 있으면 두 메서드로 옮겨야 합니다.
