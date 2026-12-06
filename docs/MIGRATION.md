# 이전 가이드

버전을 올릴 때 앱 코드에서 바꿔야 하는 부분입니다. 버전별 전체 변경은 [CHANGELOG](../CHANGELOG.md)에 있습니다.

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
