# Apps in Toss CMP SDK

앱인토스 웹앱을 Compose Multiplatform(CMP)으로 만드는 SDK입니다. 토스 로그인, 저장소, 공유, 결제 같은 앱인토스 기능을 Kotlin에서 호출합니다. 이렇게 만든 화면과 로직은 Android·iOS 앱이나 독립 웹에서도 쓸 수 있습니다.

이 SDK는 커뮤니티 SDK입니다.

https://github.com/user-attachments/assets/0f6154cf-2d6f-4b77-93df-fb61fbe6e047

## 시작하기

Node 24 이상, Corepack, JDK 17이 필요합니다. Node 25부터는 Corepack이 들어 있지 않으니 먼저 `npm install -g corepack`으로 설치하세요.

```sh
corepack enable
yarn dlx create-ait-cmp-app my-app
cd my-app
yarn dev
```

`yarn dlx`를 실행하면 만들 앱의 종류와 Kotlin 패키지, 앱인토스 콘솔에 등록한 appName, 표시 이름을 차례로 묻습니다. 앱 종류는 앱인토스가 기본이고 Android, iOS, 독립 웹을 더할 수 있습니다. 아직 정하지 않았다면 Enter를 눌러 기본값을 쓰고, 마지막 질문에는 `y`를 입력하세요.

`yarn dev`를 실행하고 터미널에 주소가 나오면 브라우저에서 `http://127.0.0.1:8080`을 여세요. 메모 앱 예제가 나옵니다. 토스앱이 없어도 볼 수 있도록 앱인토스 기능은 가짜 응답(mock)을 돌려줍니다. 처음 실행할 때는 Gradle과 라이브러리를 내려받느라 시간이 걸립니다. 코드를 고친 뒤에는 `yarn dev`를 다시 실행해야 바뀐 화면이 보입니다.

토스앱에 올릴 때는 먼저 `apps-in-toss.config.ts`의 appName과 권한이 콘솔에 등록한 내용과 같은지 확인하세요. 그다음 `yarn build`를 실행하면 `<appName>.ait` 파일이 생깁니다. 이 파일을 앱인토스 콘솔에 올리면 됩니다. 가짜 응답 대신 실제 브리지로 실행하는 `yarn dev:toss`를 비롯한 나머지 명령은 만든 프로젝트의 `docs/development.md`에 있습니다.

이미 Compose 웹 프로젝트가 있다면 [기존 프로젝트에 넣는 방법](sdk/README.md#기존-프로젝트에-넣기)을 보세요.

## Kotlin에서 앱인토스 기능 호출하기

```kotlin
val client = createAppsInTossClient()

if (client.supports(Capability.SHARE)) {
    client.share.sendMessage("같이 볼래요?") // suspend 함수
}
```

로그인, 결제와 송금, 광고, 저장소, 카메라와 위치, 게임 리더보드, 알림 동의 같은 공식 웹 SDK의 기능을 쓸 수 있습니다. 전체 목록과 필요한 조건은 [Kotlin SDK 문서](sdk/README.md)에 있습니다.

## 화면을 다른 앱에서도 쓰기

토스 로그인처럼 앱인토스에서만 쓰는 코드는 `appsInTossApp`에 두고, 화면과 서비스 로직은 `shared-ui`와 `shared-core`에 둡니다. Android나 iOS 앱에서는 이 가운데 필요한 화면과 로직만 골라 쓰면 됩니다. 앱 전체를 한 번에 옮기지 않아도 됩니다.

이 저장소의 예제도 같은 구조입니다.

| 폴더 | 들어 있는 것 |
| --- | --- |
| [shared-core](sample/shared-core/README.md) | 데이터 모델, API 클라이언트, 저장소 인터페이스 |
| [shared-ui](sample/shared-ui/README.md) | 메모를 읽고 쓰는 화면 |
| [appsInTossApp](sample/appsInTossApp/README.md) | 토스 기능을 연결한 앱인토스 웹앱 |
| [webApp](sample/webApp/README.md) | 토스 기능 없이 같은 화면을 쓰는 독립 웹 |
| [androidApp](sample/androidApp/README.md) | 같은 화면을 쓰는 Android 앱 |
| [iosApp](sample/iosApp/README.md) | 같은 화면을 쓰는 iOS 앱 |

프로젝트를 만드는 도구는 [create-ait-cmp-app](packages/create-ait-cmp-app/README.md)입니다.

## 쓰기 전에 알아 둘 것

- 앱인토스 기능은 JS와 Wasm에서만 동작합니다. Android와 iOS에서는 화면과 서비스 로직만 함께 씁니다.
- 프로젝트의 Kotlin 버전이 2.5.0 이상이어야 합니다.
- 토스 디자인 시스템(TDS)의 패키지, 폰트, 에셋은 들어 있지 않습니다. 예제 화면은 Compose Foundation과 Pretendard로 만들었습니다. TDS가 필요하면 사용 조건을 확인하고 앱인토스 앱에서만 쓰세요.
- 토스앱 안에서 로그인과 WebView가 제대로 동작하는지, 검수를 통과하는지는 따로 확인해야 합니다.

## 호환성 정책

### 단계별 약속

| 단계 | 버전 | 약속 |
| --- | --- | --- |
| alpha | `1.0.0-alphaNN` | 호환성을 약속하지 않습니다. 공개 API가 바뀔 수 있습니다. |
| beta | `1.0.0-betaNN` | Kotlin SDK의 소스와 바이너리 호환을 지킵니다. 공개 API를 추가할 수 있지만, 바꾸거나 제거할 때는 아래 deprecation 절차를 따릅니다. |
| rc | `1.0.0-rcNN` | beta의 약속을 그대로 지키고, 공개 API도 더는 추가하지 않습니다. |
| stable | `1.0.0` 이후 | [Semantic Versioning](https://semver.org/lang/ko/)을 따릅니다. 1.x 안에서는 공개 API를 제거하지 않습니다. |

바이너리 호환이 깨지지 않았는지는 CI에서 JVM, JS, Wasm의 ABI를 `sdk/api/`의 기준과 비교해 확인합니다.

다음은 약속하지 않습니다.

- `@RequiresOptIn` 표식이 붙은 API. `@OptIn(AppsInTossTransportApi::class)`로 `AppsInTossTransport`를 직접 구현하는 코드가 여기에 해당하며, 이 인터페이스에는 멤버가 추가될 수 있습니다.
- SDK 내부 JS 브리지의 메서드 이름과 JSON 형식. 브리지는 항상 Kotlin SDK와 같은 버전을 써야 합니다.
- 생성 CLI가 만드는 프로젝트 템플릿. 템플릿이 바뀌어도 이미 만든 프로젝트는 그대로입니다.

### deprecation 절차

beta부터 공개 API를 제거하거나 이름·시그니처를 바꿀 때는 다음 순서를 따릅니다.

1. 대체 API와 함께 기존 API에 `@Deprecated(level = WARNING, replaceWith = ...)`를 붙여 배포합니다.
2. 다음 릴리스에서 `level = ERROR`로 올립니다.
3. 1.0.0 전에는 그다음 릴리스부터 제거할 수 있습니다. 1.0.0 이후에는 2.0에서만 제거합니다.

공식 SDK가 API를 deprecated로 바꾸면 다음 minor 릴리스에서 같은 대체 API를 안내하는 `@Deprecated(WARNING)`를 붙입니다. 공식 SDK에서 API가 실제로 제거되면 Kotlin 메서드는 남기고, capability는 `false`, 호출은 `ErrorCode.UNSUPPORTED`가 됩니다.

### 늘어날 수 있는 값

- 공식 SDK의 상태·결과를 담는 enum과 `sealed` 타입에는 minor 릴리스에서 값이나 하위 타입이 추가될 수 있습니다. 추가한 값은 CHANGELOG에 적습니다. 그래서 이런 타입을 `else` 없는 `when`으로 처리하면 SDK 버전을 올린 뒤 컴파일 오류가 날 수 있습니다.
- 공식 SDK가 더 새 버전이어서 이 SDK가 모르는 값을 돌려주면, 예외를 던지지 않고 enum의 `UNKNOWN`이나 `GameProfile.Unknown`으로 전달합니다.
- 공식 응답을 담는 타입(`HingeState`, `IapProduct` 등)은 앱에서 만들거나 `copy`할 수 없습니다. 공식 응답에 필드가 늘면 minor 릴리스에서 속성을 추가하기 때문입니다.

### 지원하는 공식 SDK 버전

`@apps-in-toss/web-framework` 3.0.1부터 현재 고정 버전(3.13.0)까지 지원하며, CI에서는 이 범위의 양 끝 버전으로 확인합니다. 3.0.1에 없는 API를 그 버전에서 호출하면 `ErrorCode.UNSUPPORTED`로 실패하고 그 API의 capability는 `false`입니다. 공식 SDK에 있는 API라도 실제로 쓸 수 있는지는 공식 `isSupported()`와 토스앱 버전에 따라 다릅니다.

- 고정 버전은 새 공식 버전을 확인한 뒤 올립니다.
- 최소 버전은 minor 릴리스에서만 올리고, 한 릴리스 전에 릴리스 노트로 알립니다.

### 공식 SDK 새 버전 대응

CI가 매주 공식 SDK `latest`의 export와 공식 레퍼런스 색인을 저장해 둔 목록과 비교하고, 다른 점이 있으면 `official-sdk-update` 이슈를 엽니다.

- 새 공식 API는 minor 릴리스에서 연결합니다.
- 공식 SDK의 동작 변경으로 기존 API가 깨지면 patch 릴리스에서 고칩니다.

버전마다 바뀐 것은 [CHANGELOG](CHANGELOG.md)에, 버전을 올릴 때 코드에서 고칠 것은 [이전 가이드](docs/MIGRATION.md)에 있습니다.

## 이 저장소를 고칠 때

공개 선언에는 가시성과 KDoc을 적고, 필요한 곳에는 반환 타입도 적습니다. 고친 뒤에는 아래 명령으로 CI의 Kotlin SDK 검사를 먼저 돌려 보세요. Kotlin 린트와 JVM 테스트, JS·Wasm 컴파일, 세 타깃의 ABI 검사, Dokka의 KDoc 누락 검사가 들어 있습니다. JS를 고쳤다면 `yarn lint:js`와 `yarn test`도 실행하세요.

```bash
./gradlew spotlessCheck :sdk:jvmTest :sample:shared-core:jvmTest :sdk:compileKotlinJs :sdk:compileKotlinWasmJs :sdk:checkKotlinAbi :sdk:dokkaGenerate
```

공개 API를 일부러 바꿨다면 `./gradlew :sdk:updateKotlinAbi`로 `sdk/api/`의 기준 덤프를 갱신하고, 소스와 덤프의 변경을 함께 검토하세요. 덤프를 갱신했다고 호환성이 지켜지는 것은 아닙니다. ABI 검사는 Kotlin Gradle 플러그인의 실험 기능을 씁니다.

## 라이선스

코드는 [MIT](LICENSE), 예제에 넣은 Pretendard 폰트는 [SIL Open Font License](licenses/Pretendard-OFL.txt)를 따릅니다.
