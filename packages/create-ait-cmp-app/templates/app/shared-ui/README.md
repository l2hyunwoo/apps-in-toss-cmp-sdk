# Shared UI

메모를 읽고 쓰는 화면을 Compose Multiplatform으로 제공하는 라이브러리입니다. 앱인토스·Android·iOS·독립 웹에서 같은 화면을 사용할 수 있습니다.

## 화면

마지막에 연 메모가 위에 펼쳐져 있고 나머지는 아래 목록에 있습니다. 메모를 누르면 목록이 내려가고 글을 이어 쓸 수 있습니다. 가로가 840dp 이상이면 목록과 메모를 나란히 둡니다.

## 내 앱으로 바꿀 곳

| 파일 | 하는 일 |
| --- | --- |
| `Theme.kt` | 색, 글자, 누름 표시, 움직임. 앱의 느낌은 여기서 바꿉니다 |
| `NotesState.kt` | 메모 만들기·고치기·지우기·되돌리기·저장 |
| `NotesScreen.kt` | 화면 배치와 목록 |
| `OpenNote.kt` | 펼친 메모와 편집 |
| `ServiceApp.kt` | 저장소, 상태, 화면을 잇는 시작점 |

데이터 모델과 저장은 [공통 core](../shared-core/README.md)에 있습니다. 기본 조회 구현은 데모 데이터를 반환하고 기본 저장은 메모리를 사용합니다.

## 호스트가 넘기는 것

`ServiceApp`에 `storage`(저장), `onShare`(공유), `insets`(시스템 막대에 가린 자리), `reduceMotion`(움직임 줄이기 설정)을 넘깁니다. `headerAction`과 `hostContent`에는 로그인 버튼이나 배너 광고 같은 호스트 전용 UI를 넣습니다. 뒤로 가기는 `ServiceNavigation.back()`으로 연결합니다.

웹에서는 `ComposeViewport` 대신 `serviceViewport`로 띄웁니다. 키보드에 가린 높이를 받고, 글꼴을 받은 뒤에 그리고, Compose 웹의 한글 입력 결함을 막습니다.

글은 멈춘 뒤 0.4초가 지나거나 `완료`를 누를 때 자동으로 저장합니다.

## 디자인

Compose Foundation과 [Pretendard](https://github.com/orioncactus/pretendard) 글꼴로 만들었습니다. Material·토스·TDS 의존성은 없습니다. 한글 폰트를 리소스에 포함하며 [폰트 라이선스](src/commonMain/composeResources/files/Pretendard-OFL.txt)를 함께 배포합니다.
