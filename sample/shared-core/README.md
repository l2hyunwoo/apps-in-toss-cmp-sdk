# Shared Core

메모 서비스의 데이터 모델, 데이터 조회 API와 저장 계약을 담은 공통 Kotlin 라이브러리입니다. Compose·토스·TDS·브라우저 타입에 의존하지 않습니다.

## 구성

| 타입·함수 | 역할 |
| --- | --- |
| `Note(id, title, body, createdAt)` | 메모 데이터 모델. `createdAt`은 쓴 시각(epoch 밀리초)이며 없어도 됩니다 |
| `NotesRepository.list()` | 메모 목록 조회 계약 |
| `NotesApiClient(getNotesJson)` | 주입받은 suspend 통신 함수의 JSON 응답 해석 |
| `DemoNotesRepository` | 로컬 예제 데이터 제공 |
| `NoteStore(repository, storage)` | 저장한 목록을 읽고, 없으면 `repository`의 목록으로 시작 |
| `dayLabel(at)` | 오늘·어제·요일·날짜 표시 |
| `DraftStorage.read/write` | 기기에 글을 저장하는 계약 |
| `MemoryDraftStorage` | 실행 중 메모리에 보관하는 저장 구현 |
| `BrowserNote`, `decodeNotesResponse(json)` | JS로 내보내는 데이터 타입과 응답 해석 함수 |

`NotesApiClient`를 사용할 때 HTTPS·인증·플랫폼별 통신은 주입한 함수가 담당합니다. JSON 응답은 `id`, `title`, `body` 문자열을 갖는 메모 배열이고 숫자 `createdAt`은 선택입니다. 전송·JSON 해석 오류는 호출자에게 전달합니다. 계정별 데이터 분리와 서버 저장은 서비스가 구현해야 합니다.

`NoteStore`는 메모 목록 전체를 JSON 하나로 저장합니다. 메모마다 본문만 따로 저장하던 이전 버전의 글과 `createdAt`이 없는 메모도 읽습니다. 브라우저 창을 여러 개 열어도 저장할 때 다른 창에서 더하거나 고친 메모와 합칩니다. 같은 메모를 함께 고치면 나중에 저장한 글이 남습니다. 서버에 저장하려면 `NoteStore`를 바꿉니다.

`MemoryDraftStorage`는 앱 재시작 후 데이터를 유지하지 않습니다. 영구 저장이 필요하면 호스트가 `DraftStorage` 구현을 전달합니다. 화면 연결은 [공통 UI](../shared-ui/README.md)를 참고하세요.
