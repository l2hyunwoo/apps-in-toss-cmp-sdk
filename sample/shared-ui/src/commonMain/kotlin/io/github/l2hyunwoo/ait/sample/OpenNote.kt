package io.github.l2hyunwoo.ait.sample

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** 위에 펼쳐 둔 메모. 목록에 가렸으면([covered]) [previewHeight]만큼만 보이고, 가득 열면 전체를 읽고 고친다. */
@Composable
internal fun OpenNote(
    state: NotesState,
    covered: Boolean,
    alwaysEditing: Boolean,
    previewHeight: Dp,
    onShare: ((String) -> Unit)?,
    insets: WindowInsets,
    notice: String?,
    modifier: Modifier = Modifier,
) {
    if (state.notes == null) return
    val still = ServiceTheme.reduceMotion
    AnimatedContent(
        state.open,
        modifier.fillMaxSize(),
        transitionSpec = {
            val enter = fadeIn(tween(if (still) 0 else 260, if (still) 0 else 80))
            (if (still) enter else enter + slideInVertically(tween(320, 80, LinearOutSlowInEasing)) { it / 60 }) togetherWith
                fadeOut(tween(if (still) 0 else 80))
        },
        contentKey = { it?.id },
    ) { note ->
        // 목록이 다 올라올 때까지 편집 화면을 그대로 두어야 글이 튀지 않는다. 방금 바꿔 연 메모는 미리보기부터 보인다.
        var editing by remember { mutableStateOf(false) }
        if (covered) {
            editing = false
        } else if (alwaysEditing || (state.navigation.expanded && note?.id == state.open?.id)) {
            editing = true
        }
        Box(Modifier.fillMaxSize()) {
            when {
                note == null -> EmptyNote(state::create)
                editing -> NoteEditor(note, state, onShare, insets, notice)
                else -> NotePreview(note, previewHeight, onOpen = state::expand)
            }
        }
    }
}

private val Page = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 24.dp)

@Composable
private fun EmptyNote(onCreate: () -> Unit) = Box(Modifier.fillMaxSize().clickable(null, null, onClick = onCreate).padding(24.dp)) {
    Label("첫 메모를 적어 보세요", ServiceTheme.type.title, color = ServiceTheme.colors.softInk)
}

@Composable
private fun NotePreview(
    note: Note,
    height: Dp,
    onOpen: (write: Boolean) -> Unit,
) {
    val type = ServiceTheme.type
    // 잘린 글은 먼저 읽게 두고, 다 보이는 글은 바로 이어 쓰게 한다.
    var titleCut by remember { mutableStateOf(false) }
    var bodyCut by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clickable(null, null, onClickLabel = "읽고 고치기") {
                onOpen(!titleCut && !bodyCut)
            }.then(Page)
            .padding(top = 24.dp, bottom = 8.dp),
    ) {
        if (note.title.isNotBlank()) {
            Label(
                note.title,
                type.title,
                Modifier.padding(bottom = 10.dp).semantics { heading() },
                maxLines = 2,
                onLayout = { titleCut = it.hasVisualOverflow },
            )
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val lines = with(LocalDensity.current) { (maxHeight / type.body.lineHeight.toDp()).toInt() }
            if (lines > 0) {
                Label(note.body, type.body, maxLines = lines, onLayout = { bodyCut = it.hasVisualOverflow })
            } else {
                bodyCut = note.body.isNotBlank()
            }
        }
    }
}

@Composable
private fun NoteEditor(
    note: Note,
    state: NotesState,
    onShare: ((String) -> Unit)?,
    insets: WindowInsets,
    notice: String?,
) {
    val titleFocus = remember { FocusRequester() }
    val bodyFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    // 넓은 화면에서는 목록 옆의 메모를 바로 눌러 쓰기 시작한다.
    val expandOnFocus = Modifier.onFocusChanged { if (it.isFocused) state.expand(write = false) }
    val title = rememberTextFieldState(note.title)
    val body = rememberTextFieldState(note.body)

    LaunchedEffect(state.navigation.expanded) {
        if (!state.navigation.expanded) {
            focusManager.clearFocus()
            scroll.animateScrollTo(0)
        } else if (state.writeOnOpen) {
            (if (note.isBlank) titleFocus else bodyFocus).requestFocus()
        }
    }

    LaunchedEffect(title, body) {
        snapshotFlow { note.copy(title = title.text.toString(), body = body.text.toString()) }.collect { changed ->
            // 여러 줄을 제목에 붙여 넣으면 둘째 줄부터는 본문이다.
            val lines = changed.title.split('\n', limit = 2)
            if (lines.size == 1) return@collect state.change(changed)
            title.setTextAndPlaceCursorAtEnd(lines[0])
            body.edit { insert(0, if (length > 0 && lines[1].isNotEmpty()) lines[1] + "\n" else lines[1]) }
            bodyFocus.requestFocus()
        }
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(insets.union(WindowInsets.ime))) {
        Column(
            Modifier
                .weight(1f)
                .fadeBottom(ServiceTheme.colors.page)
                .verticalScroll(scroll)
                .then(Page)
                .padding(top = 24.dp, bottom = 24.dp),
        ) {
            // 키를 처리하는 도중에 입력칸을 옮기면 안드로이드 크롬이 키보드를 내린다.
            val moveToBody: () -> Unit = {
                scope.launch {
                    withFrameNanos {}
                    bodyFocus.requestFocus()
                }
            }
            val toBody = Modifier.onPreviewKeyEvent { event ->
                (event.key == Key.Enter).also { if (it && event.type == KeyEventType.KeyDown) moveToBody() }
            }
            Field(
                title,
                "제목",
                ServiceTheme.type.title,
                Modifier.focusRequester(titleFocus).then(expandOnFocus).then(toBody),
                ImeAction.Next,
            ) { moveToBody() }
            Spacer(Modifier.height(10.dp))
            Field(body, "내용", ServiceTheme.type.body, Modifier.heightIn(min = 240.dp).focusRequester(bodyFocus).then(expandOnFocus))
        }
        notice?.let { Label(it, ServiceTheme.type.caption, Page) }
        Row(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!note.isBlank) {
                if (onShare != null) TextAction("공유", { onShare(note.text) })
                TextAction("지우기", { state.delete(note) })
            }
            Spacer(Modifier.weight(1f))
            TextAction("완료", { state.navigation.expanded = false }, strong = true)
        }
    }
}

/** 이어지는 글이 아래 버튼 줄에 붙어 보이지 않게 끝을 흐린다. */
private fun Modifier.fadeBottom(background: Color) = drawWithContent {
    drawContent()
    val top = size.height - 24.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background), top, size.height), Offset(0f, top))
}

@Composable
private fun Field(
    state: TextFieldState,
    name: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: KeyboardActionHandler? = null,
) = BasicTextField(
    state,
    modifier.fillMaxWidth().semantics { contentDescription = name },
    textStyle = style.copy(color = ServiceTheme.colors.ink),
    keyboardOptions = KeyboardOptions(imeAction = imeAction),
    onKeyboardAction = onImeAction,
    cursorBrush = SolidColor(ServiceTheme.colors.ink),
    decorator = { field ->
        Box {
            if (state.text.isEmpty()) Label(name, style, color = ServiceTheme.colors.softInk)
            field()
        }
    },
)
