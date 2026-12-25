# Apps in Toss CMP SDK

Compose Multiplatform(CMP)으로 앱인토스 웹앱을 만들고, 서비스가 성장하면 필요한 화면과 API를 Android·iOS 앱이나 독립 웹서비스에 재사용하는 SDK입니다.

앱인토스 전용 기능은 호스트에 두고, 서비스 로직과 공통 화면은 별도 모듈로 구성합니다. 전체 앱을 한 번에 옮기거나 모든 화면을 공유할 필요 없이, 서비스에 필요한 부분부터 가져갈 수 있습니다.

## 제공하는 기능

- **Kotlin JS/Wasm SDK:** 토스 로그인, 익명 사용자 키, 텍스트 공유, 화면 닫기, 뒤로 가기·홈 이벤트, 안전 영역을 Kotlin API로 제공합니다.
- **SDK 내부 JS 브리지:** 공식 앱인토스 웹 SDK를 연결합니다. Kotlin SDK와 연결 계약을 분리해 공식 SDK의 특정 패치 버전에 대한 의존을 줄입니다.
- **생성 CLI:** 대화형 `create-ait-cmp-app`으로 앱인토스 전용 프로젝트를 만들고 Android·iOS·독립 웹 타깃을 선택할 수 있습니다.
- **공유 예제:** 메모 목록·상세 화면과 데이터 조회·저장 계약을 각 호스트에서 사용하는 예제를 제공합니다.

## 구성

| 구성 요소 | 설명 |
| --- | --- |
| [Kotlin SDK](sdk/README.md) | 앱인토스 기능을 호출하는 Kotlin API |
| [생성 CLI](packages/create-ait-cmp-app/README.md) | 프로젝트 생성 도구 |
| [공통 core](sample/shared-core/README.md) | 데이터 모델·API 클라이언트·저장 계약 |
| [공통 UI](sample/shared-ui/README.md) | 재사용 가능한 Compose 화면 |
| [앱인토스 앱](sample/appsInTossApp/README.md) | 토스 기능을 연결한 웹앱 예제 |
| [독립 웹 앱](sample/webApp/README.md) | 토스 의존성 없이 공통 화면을 사용하는 예제 |
| [Android 앱](sample/androidApp/README.md) | 공통 화면을 실행하는 Android 호스트 |
| [iOS 앱](sample/iosApp/README.md) | 공통 화면을 실행하는 iOS 호스트 |

## 현재 제공 범위

Kotlin SDK는 JS·Wasm에서 앱인토스 기능을 제공합니다. Android·iOS 예제에서는 공통 화면과 서비스 로직을 재사용합니다.

토스가 제공하는 공식 SDK가 아닌 커뮤니티 SDK입니다.

공통 UI는 Compose Material 3을 사용합니다. TDS 패키지·폰트·에셋은 포함하지 않으며, TDS가 필요한 화면은 사용 조건을 확인한 뒤 앱인토스 호스트에 한정해야 합니다. 예제의 한글 폰트는 SIL Open Font License의 Noto Sans KR입니다.

실제 토스앱의 인증·WebView 동작·검수는 별도 검증이 필요합니다.

## 호환성 정책

### 단계별 약속

| 단계 | 버전 | 약속 |
| --- | --- | --- |
| alpha | `1.0.0-alphaNN` | 없음. 공개 API가 바뀔 수 있습니다. |
| beta | `1.0.0-betaNN` | Kotlin SDK의 소스·바이너리 호환을 지킵니다. 공개 API는 아래 deprecation 절차로만 바꾸거나 제거합니다. 공개 API를 추가할 수 있습니다. |
| rc | `1.0.0-rcNN` | beta와 같고, 공개 API도 추가하지 않습니다. |
| stable | `1.0.0` 이후 | [Semantic Versioning](https://semver.org/lang/ko/)을 따릅니다. 1.x 안에서는 공개 API를 제거하지 않습니다. |

바이너리 호환은 CI의 JVM·JS·Wasm ABI 검사(`sdk/api/`)로 확인합니다. SDK를 쓰는 프로젝트는 Kotlin 2.5.0 이상이 필요합니다.

다음은 호환 약속에 포함되지 않습니다.

- `@RequiresOptIn` 표식이 붙은 API. `@OptIn(AppsInTossTransportApi::class)`로 `AppsInTossTransport`를 직접 구현하는 코드가 여기에 해당합니다. transport에는 멤버가 추가될 수 있습니다.
- SDK 내부 JS 브리지의 메서드 이름과 JSON 형식. Kotlin SDK와 같은 버전으로만 함께 씁니다.
- 생성 CLI가 만드는 프로젝트 템플릿. 이미 생성한 프로젝트는 바뀌지 않습니다.

### deprecation 절차

beta부터 공개 API를 제거하거나 이름·시그니처를 바꿀 때는 다음 순서를 따릅니다.

1. 대체 API와 함께 기존 API에 `@Deprecated(level = WARNING, replaceWith = ...)`를 붙여 배포합니다.
2. 다음 릴리스에서 `level = ERROR`로 올립니다.
3. 1.0.0 전에는 그다음 릴리스부터 제거할 수 있습니다. 1.0.0 이후에는 2.0에서만 제거합니다.

공식 SDK가 API를 deprecated로 바꾸면 다음 minor 릴리스에서 같은 대체 API를 안내하는 `@Deprecated(WARNING)`를 붙입니다. 공식 SDK에서 API가 실제로 제거되면 Kotlin 메서드는 남기고, capability는 `false`, 호출은 `ErrorCode.UNSUPPORTED`가 됩니다.

### 늘어날 수 있는 값

- 공식 SDK의 상태·결과를 담는 enum과 `sealed` 타입에는 minor 릴리스에서 값이나 하위 타입이 추가될 수 있습니다. 추가한 값은 CHANGELOG에 적습니다. 이런 타입을 `else` 없는 `when`으로 처리하면 업데이트 후 컴파일 오류가 날 수 있습니다.
- 이 SDK보다 새 공식 SDK가 모르는 값을 돌려주면 예외 대신 enum의 `UNKNOWN`이나 `GameProfile.Unknown`으로 전달합니다.
- 공식 응답을 담는 타입(`HingeState`, `IapProduct` 등)은 앱에서 생성하거나 `copy`할 수 없습니다. 공식 응답에 필드가 늘면 minor 릴리스에서 속성을 추가합니다.

### 지원하는 공식 SDK 버전

`@apps-in-toss/web-framework` 3.0.1부터 현재 고정 버전(3.13.0)까지 CI에서 확인합니다. 3.0.1에 없는 API는 `ErrorCode.UNSUPPORTED`로 실패하고, 해당 capability는 `false`입니다. 실제 사용 가능 여부는 공식 `isSupported()`와 토스앱 버전에 따릅니다.

- 고정 버전은 새 공식 버전을 확인한 뒤 올립니다.
- 최소 버전은 minor 릴리스에서만 올리고, 한 릴리스 전에 릴리스 노트로 알립니다.

### 공식 SDK 새 버전 대응

매주 공식 SDK `latest`의 export와 공식 레퍼런스 색인을 저장된 목록과 비교하고, 차이가 있으면 `official-sdk-update` 이슈를 엽니다.

- 새 공식 API는 minor 릴리스에서 연결합니다.
- 공식 SDK의 동작 변경으로 기존 API가 깨지면 patch 릴리스에서 고칩니다.

변경 내역은 [CHANGELOG](CHANGELOG.md)에, 버전 사이의 코드 변경 방법은 [이전 가이드](docs/MIGRATION.md)에 있습니다.

## SDK 변경 검증

공개 선언에는 가시성, 필요한 반환 타입, KDoc을 둡니다. CI는 Kotlin 린트·JVM 테스트와 JS·Wasm 컴파일, 세 타깃의 ABI 검사, Dokka의 KDoc 누락 검사를 실행합니다.

```bash
./gradlew spotlessCheck :sdk:jvmTest :sample:shared-core:jvmTest :sdk:compileKotlinJs :sdk:compileKotlinWasmJs :sdk:checkKotlinAbi :sdk:dokkaGenerate
```

공개 API를 의도적으로 바꿀 때는 `./gradlew :sdk:updateKotlinAbi`로 `sdk/api/`의 기준 덤프를 갱신하고, 소스와 덤프의 변경을 함께 검토합니다. 덤프 갱신 자체가 호환성을 보장하지는 않습니다. ABI 검사는 Kotlin Gradle 플러그인의 실험 기능을 사용합니다.

## 라이선스

코드는 [MIT](LICENSE), 예제 폰트는 [SIL Open Font License](licenses/NotoSansKR-OFL.txt)를 따릅니다.
