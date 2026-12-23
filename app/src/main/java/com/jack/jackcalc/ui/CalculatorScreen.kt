package com.jack.jackcalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jack.jackcalc.R
import com.jack.jackcalc.calculator.CalcState
import com.jack.jackcalc.calculator.CalculatorViewModel
import com.jack.jackcalc.calculator.DisplayFormatter
import com.jack.jackcalc.calculator.InMemoryHistoryRepository
import com.jack.jackcalc.ui.theme.CalcAccent
import com.jack.jackcalc.ui.theme.CalcBackground
import com.jack.jackcalc.ui.theme.CalcDigitText
import com.jack.jackcalc.ui.theme.CalcKey
import com.jack.jackcalc.ui.theme.CalcKeyBorder
import com.jack.jackcalc.ui.theme.CalcNumberStyle
import com.jack.jackcalc.ui.theme.CalcPreviewText
import com.jack.jackcalc.ui.theme.CalcTopBar
import com.jack.jackcalc.ui.theme.JackCalcTheme
import kotlinx.coroutines.delay

/*
 * 【新手說明】這個檔案是計算機的主畫面，用 Jetpack Compose 寫成。
 *
 * Compose 的觀念跟 React 幾乎一樣：
 * - 標了 @Composable 的函式 = React 的 function component，回傳的不是 JSX，而是直接「呼叫」子元件。
 * - Column = 直向的 flex（flex-direction: column），Row = 橫向的 flex，Box = 疊在一起（position: relative）。
 * - Modifier = 一串 CSS：.fillMaxWidth() 像 width: 100%，.padding(8.dp) 像 padding: 8px，
 *   .background(...) 像 background-color，.clickable { } 像 onClick。順序有意義，會由外往內套用。
 * - dp / sp 是 Android 的長度單位：dp 像 CSS px（會依螢幕密度縮放），sp 用在字級（也會跟著系統字體大小）。
 *
 * 畫面結構：
 *   CalculatorScreen
 *   ├── TopAppBar（標題「JackCalc」+ 右上角歷史按鈕）
 *   ├── Display（算式 + 閃爍游標、預覽結果、⌫；點一下算式可以移動游標、貼上）
 *   └── Keypad（4×5 個 KeyButton）
 */

/** 各類按鍵的字級與粗細：功能鍵（C、()、%）較小但用粗體，運算子（÷×−+）較大。 */
private enum class KeyStyle(val fontSize: TextUnit, val fontWeight: FontWeight) {
    Digit(40.sp, FontWeight.Normal),
    Function(32.sp, FontWeight.Bold),
    Operator(50.sp, FontWeight.Medium),
    Equals(40.sp, FontWeight.Medium),
}

/**
 * 一顆按鍵的設定。
 * label 是按鍵上顯示的文字；tag 用於 UI 測試（key_<tag>），預設與 label 相同。
 * action 是按下時要呼叫 ViewModel 的哪個函式（像 onClick 要 dispatch 的 action）。
 */
private data class Key(
    val label: String,
    val style: KeyStyle,
    val tag: String = label,
    val action: (CalculatorViewModel) -> Unit,
)

/**
 * 【新手說明】整個鍵盤的排列，一個內層 list 就是一列（由上到下），像一份設定檔。
 * 想調整按鍵位置或新增按鍵，改這裡就好；畫面會照這個陣列自動排出來（見下方 Keypad）。
 * `{ it.onClear() }` 是 lambda，`it` 代表傳進來的 ViewModel，像 (vm) => vm.onClear()。
 */
private val KEY_ROWS: List<List<Key>> = listOf(
    listOf(
        Key("C", KeyStyle.Function) { it.onClear() },
        Key("( )", KeyStyle.Function, tag = "()") { it.onParenthesis() },
        Key("%", KeyStyle.Function) { it.onPercent() },
        Key("÷", KeyStyle.Operator) { it.onOperator('÷') },
    ),
    listOf(digit('7'), digit('8'), digit('9'), Key("×", KeyStyle.Operator) { it.onOperator('×') }),
    listOf(digit('4'), digit('5'), digit('6'), Key("−", KeyStyle.Operator) { it.onOperator('−') }),
    listOf(digit('1'), digit('2'), digit('3'), Key("+", KeyStyle.Operator) { it.onOperator('+') }),
    listOf(
        digit('0'),
        Key("00", KeyStyle.Digit) { it.onDoubleZero() },
        Key(".", KeyStyle.Digit) { it.onDot() },
        Key("=", KeyStyle.Equals) { it.onEquals() },
    ),
)

/** 建立數字鍵的小工具，避免 0–9 每顆都寫一長串。 */
private fun digit(d: Char) = Key(d.toString(), KeyStyle.Digit) { it.onDigit(d) }

/**
 * 主畫面。資料流跟 React + Redux 一樣是單向的：
 * 按鍵 → 呼叫 viewModel 的函式 → ViewModel 更新 state → 這裡收到新的 state → 自動重畫。
 */
@OptIn(ExperimentalMaterial3Api::class) // TopAppBar 在這個版本還標記為「實驗性 API」，需要明確同意才能用
@Composable
fun CalculatorScreen(viewModel: CalculatorViewModel) {
    // 訂閱 ViewModel 的狀態（像 useSelector）。state 一變，這個函式就會重新執行、畫面跟著更新。
    // `by` 讓我們直接寫 state.expression，而不用寫 state.value.expression。
    val state by viewModel.state.collectAsState()

    // LocalContext 是 Android 的 Context（存取系統服務用），這裡拿來建立振動控制器。
    val context = LocalContext.current
    // remember { } 像 useMemo / useRef：只在第一次建立，之後重畫都沿用同一個物件。
    val haptics = remember { Haptics(context) }

    // 歷史視窗開或關。這是「只跟畫面有關」的狀態，所以放在這裡而不是 ViewModel。
    // remember { mutableStateOf(false) } 就是 Compose 版的 useState(false)。
    var showHistory by remember { mutableStateOf(false) }

    // Scaffold 是 Material Design 的頁面骨架：負責擺放頂端列和內容區，並算好要避開系統列的空間。
    Scaffold(
        containerColor = CalcBackground,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { showHistory = true }, modifier = Modifier.testTag("history_button")) {
                        Icon(
                            painter = painterResource(R.drawable.ic_history),
                            contentDescription = stringResource(R.string.history),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CalcTopBar,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        },
    ) { innerPadding ->
        // innerPadding 是 Scaffold 算出來的「被頂端列、狀態列佔掉的空間」，要套用才不會被蓋住。
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // weight 像 CSS 的 flex-grow：顯示區佔 0.75 份、鍵盤佔 1.25 份的剩餘高度。
            Display(
                state,
                onBackspace = {
                    viewModel.onBackspace()
                    haptics.tap()
                },
                onCursorMove = viewModel::onCursorMove,
                onPaste = {
                    viewModel.onPaste(it)
                    haptics.tap()
                },
                modifier = Modifier.weight(0.75f),
            )
            Keypad(
                onKey = { key ->
                    key.action(viewModel)
                    when {
                        // 狀態是同步更新的，按下 = 後可以立刻知道是否算出錯誤
                        key.style == KeyStyle.Equals && viewModel.state.value.error -> haptics.reject()
                        key.style == KeyStyle.Equals -> haptics.confirm()
                        else -> haptics.tap()
                    }
                },
                modifier = Modifier.weight(1.25f),
            )
        }
    }

    // 條件渲染，像 React 的 {showHistory && <HistoryDialog />}
    if (showHistory) {
        HistoryDialog(
            history = state.history,
            onSelect = {
                viewModel.onHistorySelected(it)
                showHistory = false
            },
            onDelete = viewModel::onDeleteHistoryItem,
            onClearAll = viewModel::onClearHistory,
            onDismiss = { showHistory = false },
        )
    }
}

/**
 * 上方的顯示區：算式（大字 + 閃爍游標）、預覽結果（灰色小字）、⌫ 按鈕。
 *
 * 點一下算式區：把游標移到點的位置（點在算式以外的空白處則移到最後面），
 * 剪貼簿有文字時，同時在手指上方跳出「貼上」選單。
 */
@Composable
private fun Display(
    state: CalcState,
    onBackspace: () -> Unit,
    onCursorMove: (Int) -> Unit,
    onPaste: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(4.dp)
    // 【新手說明】剪貼簿，像瀏覽器的 navigator.clipboard。
    val clipboard = LocalClipboardManager.current
    // 「貼上」選單要顯示在哪裡（相對於算式區左上角）；null 表示選單關閉。
    var pasteMenuAt by remember { mutableStateOf<IntOffset?>(null) }
    // 顯示用文字（含逗號與換行點）與原始算式位置的換算，見 DisplayFormatter.forDisplay。
    val display = remember(state.expression) { DisplayFormatter.forDisplay(state.expression) }
    // 點擊時需要知道「算式文字排版的結果」和「它在畫面上的位置」，才能算出點到第幾個字。
    var exprLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var exprCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var areaCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val slop = with(LocalDensity.current) { 16.dp.toPx() }

    // 算式一改變（按了任何鍵），就把貼上選單關掉。
    LaunchedEffect(state.expression) { pasteMenuAt = null }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CalcKey, shape)
            .border(1.dp, CalcKeyBorder, shape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { areaCoords = it }
                // pointerInput + detectTapGestures 像 addEventListener('click')，但拿得到點擊座標。
                .pointerInput(display) {
                    detectTapGestures { tap ->
                        val layout = exprLayout
                        val area = areaCoords
                        val text = exprCoords
                        var target = state.expression.length
                        // 選單預設在手指上方；點在算式上時改放在那一行文字的上方，才不會蓋住數字
                        var menuY = tap.y
                        if (layout != null && area != null && text != null) {
                            // 把點擊座標從「整個區域」換算成「算式文字」自己的座標
                            val p = text.localPositionOf(area, tap)
                            val inside = p.x in -slop..(text.size.width + slop) &&
                                p.y in -slop..(text.size.height + slop)
                            if (inside) {
                                val offset = layout.getOffsetForPosition(p)
                                target = display.toRaw(offset)
                                val lineTop = layout.getLineTop(layout.getLineForOffset(offset))
                                menuY = area.localPositionOf(text, Offset(0f, lineTop)).y
                            }
                        }
                        onCursorMove(target)
                        pasteMenuAt = if (clipboard.hasText()) IntOffset(tap.x.toInt(), menuY.toInt()) else null
                    }
                },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.End,
        ) {
            // 顯示前才加上千分位逗號和換行點；state 裡存的算式本身沒有逗號。
            AutoSizeText(
                text = display.text,
                maxSize = 52.sp,
                minSize = 32.sp,
                maxLines = 4,
                color = CalcDigitText,
                cursor = display.toDisplay(state.cursor),
                onTextLayout = { exprLayout = it },
                modifier = Modifier
                    .testTag("expression")
                    .onGloballyPositioned { exprCoords = it },
            )
            AutoSizeText(
                text = if (state.error) stringResource(R.string.error) else DisplayFormatter.withGrouping(state.preview),
                maxSize = 32.sp,
                minSize = 20.sp,
                maxLines = 1,
                color = if (state.error) Color(0xFFD32F2F) else CalcPreviewText,
                modifier = Modifier.testTag("preview"),
            )
            pasteMenuAt?.let { at ->
                PasteMenu(
                    anchor = at,
                    onPaste = {
                        pasteMenuAt = null
                        clipboard.getText()?.text?.let(onPaste)
                    },
                    onDismiss = { pasteMenuAt = null },
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            // 長按 ⌫ 連續刪除：按住超過 BACKSPACE_REPEAT_DELAY 後，每 BACKSPACE_REPEAT_INTERVAL 刪一個字。
            // 【新手說明】interactionSource 像是按鈕的事件來源，collectIsPressedAsState 把「是否按住中」
            // 變成一個 state（像 React 裡監聽 pointerdown / pointerup 存進 useState）。
            // LaunchedEffect(pressed) 會在 pressed 改變時重跑；放開時舊的迴圈會自動被取消，像 useEffect 的 cleanup。
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            // 已經連續刪除過，放開時就不要再多刪一次（onClick 在放開時才觸發）。
            var repeated by remember { mutableStateOf(false) }
            val currentOnBackspace by rememberUpdatedState(onBackspace)
            LaunchedEffect(pressed) {
                if (!pressed) return@LaunchedEffect
                repeated = false
                delay(BACKSPACE_REPEAT_DELAY)
                while (true) {
                    repeated = true
                    currentOnBackspace()
                    delay(BACKSPACE_REPEAT_INTERVAL)
                }
            }
            IconButton(
                onClick = { if (!repeated) onBackspace() },
                interactionSource = interaction,
                modifier = Modifier.testTag("key_backspace"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_backspace),
                    contentDescription = stringResource(R.string.backspace),
                    tint = CalcAccent,
                )
            }
        }
    }
}

/** 長按 ⌫ 多久之後開始連續刪除（毫秒）。 */
private const val BACKSPACE_REPEAT_DELAY = 400L

/** 連續刪除時，每刪一個字的間隔（毫秒）。數字越小刪得越快。 */
private const val BACKSPACE_REPEAT_INTERVAL = 60L

/**
 * 點擊位置上方的「貼上」小選單（像網頁上自己做的 context menu）。
 *
 * 【新手說明】Popup 會浮在其他畫面上面，不佔版面空間，像 position: fixed 的浮層。
 * focusable = false：選單開著時，鍵盤一樣可以按；點選單以外的地方會呼叫 onDismiss 關閉它。
 */
@Composable
private fun PasteMenu(anchor: IntOffset, onPaste: () -> Unit, onDismiss: () -> Unit) {
    val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
    Popup(
        popupPositionProvider = AboveTapPosition(anchor, gap),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = CalcTopBar,
            shadowElevation = 6.dp,
        ) {
            Text(
                text = stringResource(R.string.paste),
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier
                    .clickable(onClick = onPaste)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("paste"),
            )
        }
    }
}

/** 把選單放在點擊位置的正上方（水平置中）；上方空間不夠時改放在下方，並且不超出螢幕左右邊緣。 */
private class AboveTapPosition(private val tap: IntOffset, private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.left + tap.x - popupContentSize.width / 2)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val above = anchorBounds.top + tap.y - popupContentSize.height - gap
        val y = if (above >= 0) above else anchorBounds.top + tap.y + gap
        return IntOffset(x, y)
    }
}

/**
 * 自動縮放文字：先以 maxSize 量出整串排成一行的寬度，再等比例縮小到放得進可用寬度
 * （介於 minSize 與 maxSize）。縮到 minSize 仍放不下時才換行。
 *
 * cursor 不是 null 時，在文字的第 cursor 個字元前面畫一條會閃爍的粗游標。
 */
@Composable
private fun AutoSizeText(
    text: String,
    maxSize: TextUnit,
    minSize: TextUnit,
    maxLines: Int,
    color: Color,
    modifier: Modifier = Modifier,
    cursor: Int? = null,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // 游標閃爍：每 500 毫秒切換一次顯示／隱藏。
    // LaunchedEffect 像 useEffect：游標位置或文字一改變就重新開始計時，所以輸入時游標會先保持亮著。
    var cursorOn by remember { mutableStateOf(true) }
    if (cursor != null) {
        LaunchedEffect(cursor, text) {
            cursorOn = true
            while (true) {
                delay(500)
                cursorOn = !cursorOn
            }
        }
    }
    val cursorWidth = with(LocalDensity.current) { CURSOR_WIDTH.toPx() }
    // TextMeasurer 可以在真正畫出來之前，先量出一段文字會有多寬。
    val measurer = rememberTextMeasurer()
    // BoxWithConstraints 讓我們知道「這個區塊有多寬」（constraints.maxWidth，單位是像素）。
    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        // density 用來在 sp / dp 和實際像素之間換算。
        val density = LocalDensity.current
        val fontSize = with(density) {
            val maxPx = maxSize.toPx()
            val minPx = minSize.toPx()
            val oneLine = text.replace(DisplayFormatter.BREAK.toString(), "")
            val widthAtMax = if (oneLine.isEmpty()) 0 else measurer.measure(
                oneLine,
                style = CalcNumberStyle.copy(fontSize = maxSize),
                softWrap = false,
                maxLines = 1,
            ).size.width
            // 留 3% 餘裕，避免邊界情況被換行
            val fitPx = if (widthAtMax == 0) maxPx else maxPx * constraints.maxWidth * 0.97f / widthAtMax
            fitPx.coerceIn(minPx, maxPx).toSp()
        }
        Text(
            text = text,
            style = CalcNumberStyle,
            fontSize = fontSize,
            lineHeight = fontSize * 1.2f,
            color = color,
            textAlign = TextAlign.End,
            maxLines = maxLines,
            onTextLayout = {
                layout = it
                onTextLayout(it)
            },
            // drawWithContent：先畫原本的文字，再在上面畫游標（像 canvas 疊一層）。
            modifier = modifier.drawWithContent {
                drawContent()
                val l = layout
                if (cursor != null && cursorOn && l != null) {
                    val rect = l.getCursorRect(cursor.coerceIn(0, l.layoutInput.text.length))
                    drawRect(
                        color = CalcAccent,
                        topLeft = Offset(rect.left - cursorWidth / 2, rect.top),
                        size = Size(cursorWidth, rect.height),
                    )
                }
            },
        )
    }
}

/** 游標粗細。 */
private val CURSOR_WIDTH = 3.dp

/** 下方鍵盤：照 KEY_ROWS 一列一列排出按鍵，每顆按鍵平均分配寬高。 */
@Composable
private fun Keypad(onKey: (Key) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        KEY_ROWS.forEach { row ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEach { key ->
                    KeyButton(key, onClick = { onKey(key) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** 單一顆按鍵：依照種類決定背景色和文字色，按下時呼叫 onClick。 */
@Composable
private fun KeyButton(key: Key, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    // 解構賦值，像 JS 的 const [bg, fg] = ...；`a to b` 會建立一個 (a, b) 的配對。
    val (bg, fg) = when (key.style) {
        KeyStyle.Digit -> CalcKey to CalcDigitText
        KeyStyle.Function, KeyStyle.Operator -> CalcKey to CalcAccent
        KeyStyle.Equals -> CalcAccent to Color.White
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg, shape)
            .border(1.dp, if (key.style == KeyStyle.Equals) CalcAccent else CalcKeyBorder, shape)
            .clickable(onClick = onClick)      // 讓整塊區域可以點，並有按下的水波紋效果
            .testTag("key_${key.tag}"),        // 給 UI 測試找元素用，像 data-testid
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = key.label,
            style = CalcNumberStyle,
            fontSize = key.style.fontSize,
            fontWeight = key.style.fontWeight,
            color = fg,
        )
    }
}

/**
 * 【新手說明】@Preview 讓 Android Studio 不用開模擬器就能預覽畫面（像 Storybook）。
 * 打開這個檔案，切到右上角的 Split / Design 檢視就看得到。
 * 預覽時用 InMemoryHistoryRepository（存在記憶體），避免碰到真正的手機儲存空間。
 */
@Preview(showBackground = true, heightDp = 780)
@Composable
private fun CalculatorScreenPreview() {
    JackCalcTheme {
        CalculatorScreen(viewModel { CalculatorViewModel(InMemoryHistoryRepository()) })
    }
}
