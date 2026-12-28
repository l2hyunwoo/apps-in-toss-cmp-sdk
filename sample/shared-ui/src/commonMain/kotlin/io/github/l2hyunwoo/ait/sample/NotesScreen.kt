package io.github.l2hyunwoo.ait.sample

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Gutter = 24.dp
private val ListWidth = 360.dp

/** 펼친 메모 위로 목록이 올라와 있다. 메모를 가득 열면 목록은 화면 아래로 내려간다. */
@Composable
internal fun NotesScreen(
    state: NotesState,
    onShare: ((String) -> Unit)?,
    insets: WindowInsets,
    hostNotice: String?,
    headerAction: @Composable () -> Unit,
    hostContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigation = state.navigation
    val lowered by animateFloatAsState(if (navigation.expanded) 1f else 0f, settle())
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(
                ServiceTheme.colors.page,
            ).windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        val wide = maxWidth >= 840.dp
        // 제목 한 줄과 본문 세 줄의 자리. 메모를 바꿔도 아래 목록이 움직이지 않게 높이를 고정한다.
        val leadHeight = with(LocalDensity.current) { (42 + 90).sp.toDp() + 64.dp }.coerceAtMost(maxHeight * .35f)
        OpenNote(
            state = state,
            covered = !wide && lowered == 0f && !navigation.expanded,
            alwaysEditing = wide,
            previewHeight = leadHeight,
            onShare = onShare,
            insets = insets.only(WindowInsetsSides.Bottom),
            notice = if (state.saveFailed) state.notice?.text else hostNotice,
            modifier = if (wide) Modifier.padding(start = ListWidth) else Modifier,
        )
        val travel = constraints.maxHeight - with(LocalDensity.current) { leadHeight.roundToPx() }
        val hidden = navigation.expanded && !wide
        Panel(
            state = state,
            insets = insets.only(WindowInsetsSides.Bottom),
            hostNotice = hostNotice,
            headerAction = headerAction,
            hostContent = hostContent,
            modifier = when {
                wide -> Modifier.width(ListWidth)
                else -> Modifier.padding(top = leadHeight).offset { IntOffset(0, (travel * lowered).toInt()) }
            }.focusProperties { onEnter = { if (hidden) cancelFocusChange() } }
                .focusGroup()
                .then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier),
        )
    }
}

@Composable
private fun Panel(
    state: NotesState,
    insets: WindowInsets,
    hostNotice: String?,
    headerAction: @Composable () -> Unit,
    hostContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ServiceTheme.colors
    val notes = state.notes.orEmpty()
    val empty = notes.isEmpty()
    val background = if (empty) colors.page else colors.panel
    Column(modifier.fillMaxSize().background(background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = Gutter, top = 8.dp, end = 12.dp).heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val notice = state.notice
            Label(
                notice?.text ?: hostNotice ?: if (empty) "" else "메모 ${notes.size}",
                ServiceTheme.type.caption,
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                if (notice == null && hostNotice == null) colors.softInk else colors.ink,
            )
            // 줄은 40dp여도 버튼의 누르는 자리는 48dp가 되게 위아래로 넘친다.
            Box(Modifier.height(40.dp).wrapContentHeight(unbounded = true)) {
                if (notice != null) TextAction(notice.action, notice.onAction, strong = true, small = true) else headerAction()
            }
        }
        val list = rememberLazyListState()
        // 목록은 보던 줄을 붙들고 있어, 맨 위에 새 메모가 들어오면 가려진다. 그리기 전에 맨 위로 맞춘다.
        val first = notes.firstOrNull()?.id
        DisposableEffect(first) {
            if (first == state.open?.id || !list.canScrollBackward) list.requestScrollToItem(0)
            onDispose {}
        }
        Box(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 90.dp)) {
                items(notes, key = { it.id }) { note ->
                    NoteRow(note, selected = note.id == state.open?.id, onClick = {
                        state.select(note)
                    }, modifier = Modifier.animateItem(fadeInSpec = settle(), placementSpec = settle(), fadeOutSpec = settle()))
                }
            }
            val fade = remember(background) { Brush.verticalGradient(0f to background.copy(alpha = 0f), .28f to background) }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(fade)
                    .padding(start = 16.dp, top = 56.dp, end = 16.dp),
            ) {
                if (state.notes != null) NewNoteButton(if (empty) colors.panel else colors.raised, state::create)
            }
        }
        hostContent()
        Spacer(Modifier.windowInsetsBottomHeight(insets.union(WindowInsets(bottom = 16.dp))))
    }
}

@Composable
private fun NoteRow(
    note: Note,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ServiceTheme.colors
    val highlight by animateFloatAsState(if (selected) 1f else 0f, settle())
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .drawBehind {
                val gap = 1.5.dp.toPx()
                drawRoundRect(
                    colors.raised,
                    Offset(0f, gap),
                    Size(size.width, size.height - gap * 2),
                    CornerRadius(12.dp.toPx()),
                    alpha = highlight,
                )
            }.clickable(onClickLabel = "펼치기", onClick = onClick)
            .semantics { this.selected = selected }
            .heightIn(min = 45.dp)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // 제목 없이 본문만 쓴 메모는 본문을 제목 자리에 보인다.
            Label(note.title.ifBlank { note.body.replace('\n', ' ') }, ServiceTheme.type.row, maxLines = 1)
            if (note.title.isNotBlank()) {
                Label(
                    note.body.replace('\n', ' '),
                    ServiceTheme.type.preview,
                    Modifier.weight(1f),
                    colors.softInk,
                    maxLines = 1,
                )
            }
        }
        note.createdAt?.let { Label(dayLabel(it), ServiceTheme.type.caption, color = colors.softInk, maxLines = 1) }
    }
}

@Composable
private fun NewNoteButton(
    background: Color,
    onClick: () -> Unit,
) = Box(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(background)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(vertical = 13.dp),
    Alignment.Center,
) { Label("새 메모", ServiceTheme.type.strongAction) }
