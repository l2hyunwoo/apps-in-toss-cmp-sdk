@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package __PACKAGE_NAME__

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.insert
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import __PACKAGE_NAME__.resources.Pretendard
import __PACKAGE_NAME__.resources.Res
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.Font

// 색, 글자, 누름 표시, 움직임을 정한다. 내 앱의 느낌으로 바꿀 때 이 파일부터 고친다.

@Immutable
class ServiceColors(
    /** 펼친 메모가 놓인 면 */
    val page: Color,
    /** 목록이 놓인 면 */
    val panel: Color,
    /** 목록 위의 버튼과 고른 줄 */
    val raised: Color,
    val ink: Color,
    val softInk: Color,
)

private val LightColors = ServiceColors(
    page = Color.White,
    panel = Color(0xFFF1F2F4),
    raised = Color.White,
    ink = Color(0xFF101216),
    softInk = Color(0xFF5A606B),
)

private val DarkColors = ServiceColors(
    page = Color(0xFF1D1E22),
    panel = Color(0xFF121316),
    raised = Color(0xFF2A2C31),
    ink = Color(0xFFEFF0F2),
    softInk = Color(0xFFA4A9B2),
)

@Immutable
class ServiceType(
    family: FontFamily,
) {
    val title = style(family, 31, 42, FontWeight.Bold, -.035f)
    val body = style(family, 18, 30, FontWeight.Normal, -.012f)
    val row = style(family, 17, 26, FontWeight.Medium, -.015f)
    val preview = style(family, 15, 26, FontWeight.Normal, -.015f)
    val caption = style(family, 14, 26, FontWeight.Normal, 0f)
    val action = style(family, 16, 24, FontWeight.Normal, 0f)
    val strongAction = style(family, 17, 26, FontWeight.SemiBold, -.01f)
}

// 한글은 글자 상자가 꽉 차 보이므로 큰 글자일수록 자간을 좁힌다.
private fun style(
    family: FontFamily,
    size: Int,
    line: Int,
    weight: FontWeight,
    spacing: Float,
) = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = spacing.em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

internal val FontWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

private val LocalColors = staticCompositionLocalOf { LightColors }
private val LocalType = staticCompositionLocalOf<ServiceType> { error("ServiceTheme 안에서 쓴다") }
private val LocalReduceMotion = staticCompositionLocalOf { false }

object ServiceTheme {
    val colors @Composable get() = LocalColors.current
    val type @Composable get() = LocalType.current
    val reduceMotion @Composable get() = LocalReduceMotion.current
}

@Composable
fun ServiceTheme(
    dark: Boolean,
    reduceMotion: Boolean,
    content: @Composable () -> Unit,
) {
    val family = FontFamily(
        FontWeights.map { Font(Res.font.Pretendard, it) },
    )
    val colors = if (dark) DarkColors else LightColors
    CompositionLocalProvider(
        LocalColors provides colors,
        LocalType provides remember(family) { ServiceType(family) },
        LocalReduceMotion provides reduceMotion,
        LocalIndication provides remember(colors) { PressShade(colors.ink) },
        content = content,
    )
}

/** 튕기지 않고 0.4초쯤에 멈춘다. */
@Composable
fun <T> settle(): FiniteAnimationSpec<T> = if (ServiceTheme.reduceMotion) snap() else spring(stiffness = 278f)

@Composable
fun Label(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = ServiceTheme.colors.ink,
    maxLines: Int = Int.MAX_VALUE,
    keepWords: Boolean = false,
    onLayout: (TextLayoutResult) -> Unit = {},
) = BasicText(
    if (keepWords) text.keepWords() else text,
    // 이음표가 든 글 대신 원래 글을 화면 낭독기에 알린다.
    if (keepWords) modifier.semantics { this.text = AnnotatedString(text) } else modifier,
    style.copy(color = color),
    onTextLayout = onLayout,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

/** 배경이 없는 글자 버튼. 누르는 자리는 48dp다. */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    small: Boolean = false,
) = Label(
    text,
    (if (small) ServiceTheme.type.caption else ServiceTheme.type.action).copy(
        fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal,
    ),
    modifier
        .clip(RoundedCornerShape(12.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp)
        .widthIn(min = 48.dp)
        .wrapContentSize()
        .padding(horizontal = 12.dp),
    if (strong) ServiceTheme.colors.ink else ServiceTheme.colors.softInk,
)

/** 누르는 동안 옅게 어두워진다. */
private data class PressShade(
    private val color: Color,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): Node = Node(interactionSource, color)

    class Node(
        private val source: InteractionSource,
        private val color: Color,
    ) : Modifier.Node(),
        DrawModifierNode {
        private var pressed = false

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    pressed = it is PressInteraction.Press
                    invalidateDraw()
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (pressed) drawRect(color.copy(alpha = .06f))
        }
    }
}

/** 한글은 낱말 가운데서도 줄이 바뀌므로, 보이지 않는 이음표를 넣어 낱말 단위로만 바뀌게 한다. */
private fun joinsWord(
    text: CharSequence,
    index: Int,
): Boolean {
    val (before, after) = text[index - 1] to text[index]
    return !before.isWhitespace() && !after.isWhitespace() && (before.isHangul() || after.isHangul())
}

private fun Char.isHangul() = this in '가'..'힣' || this in 'ㄱ'..'ㅣ'

private const val WORD_JOINER = "\u2060"

/** 입력칸에서 보이는 글에만 이음표를 넣는다. 저장되는 글은 그대로다. */
internal val KeepWords = OutputTransformation {
    val text = asCharSequence().toString()
    if (text.length > KEEP_WORDS_LIMIT) return@OutputTransformation
    for (index in text.lastIndex downTo 1) if (joinsWord(text, index)) insert(index, WORD_JOINER)
}

/** 이음표를 넣는 시간은 글 길이의 제곱으로 는다. 이보다 긴 글은 글자 단위로 줄을 바꿔 입력이 느려지지 않게 한다. */
private const val KEEP_WORDS_LIMIT = 2000

private fun String.keepWords(): String {
    if (length > KEEP_WORDS_LIMIT) return this
    return buildString {
        this@keepWords.forEachIndexed { index, char ->
            if (index > 0 && joinsWord(this@keepWords, index)) append(WORD_JOINER)
            append(char)
        }
    }
}
