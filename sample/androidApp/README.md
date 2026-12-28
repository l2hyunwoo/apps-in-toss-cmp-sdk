# Android 메모 앱

[공통 UI](../shared-ui/README.md)의 `ServiceApp()`을 Android Activity에서 실행하는 앱입니다. 토스 SDK·TDS·토스 mock을 설치하지 않습니다.

## Android 연결

메모를 SharedPreferences에 저장하고, 공유 버튼은 Android 공유 선택창을 엽니다. 메모를 가득 열었을 때 시스템 뒤로 가기를 하면 목록이 다시 올라오고, 목록에서는 Activity 종료 동작을 따릅니다. Activity 재생성 시 펼친 메모를 복원합니다.

계정별 분리·암호화·서버 동기화는 포함하지 않습니다. 앱 데이터를 삭제하면 저장한 메모도 삭제됩니다.

## 실행

JDK 17과 Android SDK 37.1을 준비하고 프로젝트 루트에서 빌드합니다.

```sh
./gradlew :sample:androidApp:assembleDebug
```

한글 조합이 끊기지 않는지는 기기나 에뮬레이터를 연결하고 확인합니다.

```sh
./gradlew :sample:androidApp:connectedDebugAndroidTest
```

Android Studio에서 프로젝트 루트를 열고 Android 7.0(API 24) 이상 기기에 실행합니다. 시작점은 [MainActivity](src/main/kotlin/io/github/l2hyunwoo/ait/sample/android/MainActivity.kt)입니다.
