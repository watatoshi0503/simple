package com.example.simple.ui.app

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * index.html（生産管理システム）と同じ配色・書体。
 */
object Chanel {
    val Black = Color(0xFF0A0A0A)
    val Gold = Color(0xFFC5A059)
    val White = Color(0xFFFFFFFF)
    val OffWhite = Color(0xFFF9F9F9)
    val BorderLight = Color(0xFFE5E5E5)
    val TextMain = Color(0xFF1A1A1A)
    val TextMuted = Color(0xFF737373)
    val Danger = Color(0xFFB91C1C)
    val PageBackground = Color(0xFF121212)
    val Zebra = Color(0xFFFAFAFA)
    val AutoCell = Color(0xFFF4F4F4)
    val Placeholder = Color(0xFF999999)
    val InputFocusBare = Color(0xFFFDFBF7)

    // 'Bodoni MT', 'Didot', 'Times New Roman', 'Meiryo', serif 相当
    val Font: FontFamily = FontFamily.Serif
}

/** ステータスバー/ナビバーのアイコン色。暗い背景の画面では false、明るい背景の画面では true。 */
@Composable
fun SystemBarIcons(darkIcons: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            var ctx = view.context
            while (ctx is ContextWrapper && ctx !is Activity) {
                ctx = ctx.baseContext
            }
            val window = (ctx as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = darkIcons
            controller.isAppearanceLightNavigationBars = darkIcons
        }
    }
}

/**
 * 黒背景の中央に白い .container（最大幅960、最小高さ600、padding 40）を置く、
 * HTMLの全画面共通レイアウト。
 * 左上の「戻る」・右下のアクションボタンは .container 基準の絶対配置。
 */
@Composable
fun ScreenFrame(
    onBack: (() -> Unit)? = null,
    backLabel: String = "戻る",
    bottomRight: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    SystemBarIcons(darkIcons = true)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Chanel.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .fillMaxWidth()
                    .background(Chanel.White)
                    .defaultMinSize(minHeight = 540.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    content = content
                )

                if (onBack != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        SubButton(text = backLabel, onClick = onBack)
                    }
                }

                if (bottomRight != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        bottomRight()
                    }
                }
            }
        }
    }
}

/** h2。bottomGap は次の要素との実際の間隔(HTMLのマージン相殺後の値)。 */
@Composable
fun ScreenTitle(text: String, bottomGap: Dp = 35.dp) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = bottomGap),
        color = Chanel.Black,
        fontFamily = Chanel.Font,
        fontSize = 26.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 3.sp,
        textAlign = TextAlign.Center
    )
}

/** .frame-box */
@Composable
fun ColumnScope.FrameBox(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .background(Chanel.OffWhite)
            .border(1.dp, Chanel.Black)
            .padding(40.dp),
        content = content
    )
}

/** .complete-box（登録完了画面） */
@Composable
fun ColumnScope.CompleteBox(text: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .padding(top = 40.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .background(Chanel.OffWhite)
            .border(1.dp, Chanel.Black)
            .padding(start = 30.dp, end = 30.dp, top = 80.dp, bottom = 50.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(bottom = 40.dp),
            color = Chanel.Black,
            fontFamily = Chanel.Font,
            fontSize = 22.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center
        )
        ActionButton(text = "戻る", onClick = onBack)
    }
}

/** label + input の .form-group */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    password: Boolean = false,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 22.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(bottom = 8.dp),
            color = Chanel.TextMuted,
            fontFamily = Chanel.Font,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        ChanelTextField(
            value = value,
            onValueChange = onValueChange,
            password = password,
            placeholder = placeholder,
            keyboardType = keyboardType,
            imeAction = imeAction,
            keyboardActions = keyboardActions
        )
    }
}

/**
 * input。password=true のときは右端に目のアイコン（表示切替）が付く。
 * bare=true は表のセル内に置く枠なしタイプ(.table-input)。
 */
@Composable
fun ChanelTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    readOnly: Boolean = false,
    bare: Boolean = false,
    bold: Boolean = false
) {
    var visible by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    val visualTransformation =
        if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None
    val effectiveKeyboard = if (password) KeyboardType.Password else keyboardType

    val textStyle = TextStyle(
        color = if (bold) Chanel.TextMain else Chanel.Black,
        fontFamily = Chanel.Font,
        fontSize = 15.sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = TextAlign.Start
    )

    val frameModifier = if (bare) {
        Modifier
            .fillMaxWidth()
            .background(if (focused) Chanel.InputFocusBare else Color.Transparent)
    } else {
        val borderColor = if (focused) Chanel.Gold else Chanel.BorderLight
        Modifier
            .fillMaxWidth()
            .background(Chanel.White)
            .border(1.dp, borderColor)
            .padding(1.dp)
            .border(1.dp, if (focused) Chanel.Gold else Color.Transparent)
    }

    val textPadding = if (bare) {
        PaddingValues(6.dp)
    } else {
        PaddingValues(start = 12.dp, top = 12.dp, bottom = 12.dp, end = if (password) 40.dp else 12.dp)
    }

    Box(modifier = modifier.then(frameModifier)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .padding(textPadding),
            textStyle = textStyle,
            singleLine = true,
            readOnly = readOnly,
            cursorBrush = SolidColor(Chanel.Black),
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = effectiveKeyboard, imeAction = imeAction),
            keyboardActions = keyboardActions,
            decorationBox = { inner ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (bare) Alignment.Center else Alignment.CenterStart
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            color = Chanel.Placeholder,
                            fontFamily = Chanel.Font,
                            fontSize = 13.sp
                        )
                    }
                    inner()
                }
            }
        )

        if (password) {
            EyeButton(
                onClick = { visible = !visible },
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

@Composable
private fun EyeButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        EyeIcon()
    }
}

/** HTMLの目のSVG(viewBox 24x16)と同じ形 */
@Composable
private fun EyeIcon() {
    Canvas(modifier = Modifier.size(width = 20.dp, height = 14.dp)) {
        val s = min(size.width / 24f, size.height / 16f)
        val dy = (size.height - 16f * s) / 2f
        val color = Color(0xFF737373)
        val stroke = Stroke(width = 1.8f * s)

        fun x(v: Float) = v * s
        fun y(v: Float) = v * s + dy

        val outline = Path().apply {
            moveTo(x(1f), y(8f))
            cubicTo(x(4f), y(2.5f), x(9f), y(1f), x(12f), y(1f))
            cubicTo(x(15f), y(1f), x(20f), y(2.5f), x(23f), y(8f))
            cubicTo(x(20f), y(13.5f), x(15f), y(15f), x(12f), y(15f))
            cubicTo(x(9f), y(15f), x(4f), y(13.5f), x(1f), y(8f))
            close()
        }
        drawPath(outline, color, style = stroke)
        drawCircle(color, radius = 3.5f * s, center = Offset(x(12f), y(8f)), style = stroke)
        drawCircle(color, radius = 1.2f * s, center = Offset(x(12f), y(8f)))
    }
}

/** .action-btn（黒塗り。押している間はゴールド） */
@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 180.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val background = if (pressed) Chanel.Gold else Chanel.Black
    val foreground = if (pressed) Chanel.Black else Chanel.White

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = minWidth)
            .background(background)
            .border(1.dp, background)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = foreground,
            fontFamily = Chanel.Font,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 3.sp,
            textAlign = TextAlign.Center
        )
    }
}

/** .sub-btn（白地。押している間は黒） */
@Composable
fun SubButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val background = if (pressed) Chanel.Black else Chanel.White
    val foreground = if (pressed) Chanel.White else Chanel.Black

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 110.dp)
            .background(background)
            .border(1.dp, Chanel.Black)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = foreground,
            fontFamily = Chanel.Font,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center
        )
    }
}

/** .link-btn */
@Composable
fun LinkButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Chanel.Black,
            fontFamily = Chanel.Font,
            fontSize = 12.sp,
            letterSpacing = 1.sp,
            textDecoration = TextDecoration.Underline
        )
    }
}

/** .error-msg（空文字なら何も出さない） */
@Composable
fun ErrorMessage(message: String) {
    if (message.isEmpty()) return
    Text(
        text = message,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 15.dp),
        color = Chanel.Danger,
        fontFamily = Chanel.Font,
        fontSize = 13.sp,
        letterSpacing = 1.sp,
        textAlign = TextAlign.Center
    )
}

/** .btn-box（ボタンを中央寄せ、上マージン30） */
@Composable
fun ButtonBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 30.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** .choice-container（カードを中央に並べ、足りなければ折り返す） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceContainer(
    topGap: Dp,
    content: @Composable () -> Unit
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topGap, bottom = 50.dp),
        horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(30.dp)
    ) {
        content()
    }
}

/** .choice-card */
@Composable
fun ChoiceCard(text: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val background = if (pressed) Chanel.Black else Chanel.White
    val foreground = if (pressed) Chanel.White else Chanel.Black

    Box(
        modifier = Modifier
            .offset(y = if (pressed) (-2).dp else 0.dp)
            .size(width = 230.dp, height = 140.dp)
            .background(background)
            .border(1.dp, Chanel.Black)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = foreground,
            fontFamily = Chanel.Font,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center
        )
    }
}

// ---------------------------------------------------------------------------
// 表
// ---------------------------------------------------------------------------

/** 表の列定義。width が null の列は残り幅を等分する。 */
data class TableColumn(
    val title: String,
    val width: Dp? = null,
    /** 番号列のように太字＋薄い背景で表示する */
    val emphasized: Boolean = false
)

private val RowMinHeight = 62.dp

@Composable
fun RowScope.TableCell(
    width: Dp?,
    background: Color,
    lineColor: Color,
    leftLine: Boolean,
    content: @Composable () -> Unit
) {
    val widthModifier = if (width != null) Modifier.width(width) else Modifier.weight(1f)
    Box(
        modifier = widthModifier
            .fillMaxHeight()
            .defaultMinSize(minHeight = RowMinHeight)
            .background(background)
            .drawBehind {
                val w = 1.dp.toPx()
                // 右線・下線(・必要なら左線)
                drawRect(lineColor, Offset(size.width - w, 0f), Size(w, size.height))
                drawRect(lineColor, Offset(0f, size.height - w), Size(size.width, w))
                if (leftLine) {
                    drawRect(lineColor, Offset.Zero, Size(w, size.height))
                }
            }
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun TableHeaderRow(columns: List<TableColumn>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        columns.forEach { col ->
            TableCell(
                width = col.width,
                background = Chanel.Black,
                lineColor = Chanel.Black,
                leftLine = false
            ) {
                Text(
                    text = col.title,
                    color = Chanel.White,
                    fontFamily = Chanel.Font,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun TableBodyRow(
    columns: List<TableColumn>,
    cells: List<String>,
    index: Int,
    leftLine: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        columns.forEachIndexed { i, col ->
            val zebra = if (index % 2 == 0) Chanel.Zebra else Chanel.White
            TableCell(
                width = col.width,
                background = if (col.emphasized) Chanel.Zebra else zebra,
                lineColor = Chanel.BorderLight,
                leftLine = leftLine && i == 0
            ) {
                Text(
                    text = cells.getOrElse(i) { "" },
                    color = Chanel.TextMain,
                    fontFamily = Chanel.Font,
                    fontSize = 14.sp,
                    fontWeight = if (col.emphasized) FontWeight.Medium else FontWeight.Normal,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * .scroll-view-container
 * ヘッダー固定でスクロールできる表 + 右側のつまみ付きスクロールバー（ドラッグ可）。
 */
@Composable
fun ColumnScope.ScrollTable(
    columns: List<TableColumn>,
    rows: List<List<String>>
) {
    val scrollState = rememberScrollState()

    Row(
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .widthIn(max = 820.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(15.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(max = 302.dp)
                .background(Chanel.White)
                .border(1.dp, Chanel.Black)
                .padding(1.dp)
        ) {
            TableHeaderRow(columns)
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(scrollState)
            ) {
                rows.forEachIndexed { index, cells ->
                    TableBodyRow(columns = columns, cells = cells, index = index)
                }
            }
        }

        ScrollBarTrack(scrollState)
    }
}

@Composable
private fun ScrollBarTrack(scrollState: ScrollState) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }

    val minTopPx = with(density) { 5.dp.toPx() }          // 枠1 + 余白4
    val maxTopPx = with(density) { (1 + 298 - 50 - 4).dp.toPx() }
    val rangePx = maxTopPx - minTopPx

    val thumbTop = if (scrollState.maxValue > 0) {
        minTopPx + scrollState.value.toFloat() / scrollState.maxValue * rangePx
    } else {
        minTopPx
    }

    Box(
        modifier = Modifier
            .size(width = 24.dp, height = 300.dp)
            .background(Chanel.OffWhite)
            .border(1.dp, Chanel.Black)
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(4.dp.roundToPx(), thumbTop.roundToInt()) }
                .size(width = 16.dp, height = 50.dp)
                .background(if (dragging) Chanel.Gold else Chanel.Black)
                .pointerInput(scrollState) {
                    detectVerticalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false }
                    ) { change, dragAmount ->
                        change.consume()
                        if (scrollState.maxValue > 0 && rangePx > 0f) {
                            scope.launch {
                                scrollState.scrollBy(dragAmount / rangePx * scrollState.maxValue)
                            }
                        }
                    }
                }
        )
    }
}
