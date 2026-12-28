package io.github.l2hyunwoo.ait.sample

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate

/**
 * 메모 앱. 마지막에 연 메모를 위에 펼쳐 두고 나머지를 아래 목록에 둔다.
 *
 * @param insets 상태 표시줄처럼 호스트가 가린 자리. 키보드는 따로 계산한다.
 * @param hostNotice 공유 실패처럼 호스트가 알릴 말
 * @param headerAction 목록 머리 오른쪽에 놓을 호스트 전용 버튼
 * @param hostContent 목록 아래에 놓을 호스트 전용 내용(예: 배너 광고)
 */
@Composable
fun ServiceApp(
    modifier: Modifier = Modifier,
    navigation: ServiceNavigation = remember { ServiceNavigation() },
    storage: DraftStorage = remember { MemoryDraftStorage() },
    repository: NotesRepository = remember { DemoNotesRepository() },
    onShare: ((String) -> Unit)? = null,
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceMotion: Boolean = false,
    insets: WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
    hostNotice: String? = null,
    headerAction: @Composable () -> Unit = {},
    hostContent: @Composable () -> Unit = {},
) {
    val state = remember(repository, storage, navigation) { NotesState(NoteStore(repository, storage), navigation) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(state, attempt) { state.load(onRetry = { attempt++ }) }
    // 쉬지 않고 써도 0.4초마다 저장한다.
    LaunchedEffect(state) {
        snapshotFlow { state.notes to navigation.openId }.conflate().collect {
            state.save()
            delay(400)
        }
    }
    DisposableEffect(state) { onDispose { state.save() } }
    LaunchedEffect(navigation.expanded) { if (!navigation.expanded) state.finish() }

    ServiceTheme(darkTheme, reduceMotion) {
        NotesScreen(state, onShare, insets, hostNotice, headerAction, hostContent, modifier)
    }
}
