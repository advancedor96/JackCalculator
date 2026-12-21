package com.jack.jackcalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 *   ├── Display（算式、預覽結果、⌫）
 *   └── Keypad（4×5 個 KeyButton）
 */

/** 各類按鍵的字級：功能鍵（C、()、%）較小，運算子（÷×−+）較大。 */
private enum class KeyStyle(val fontSize: TextUnit) {
    Digit(40.sp),
    Function(32.sp),
    Operator(50.sp),
    Equals(40.sp),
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

/** 上方的顯示區：算式（大字）、預覽結果（灰色小字）、⌫ 按鈕。 */
@Composable
private fun Display(state: CalcState, onBackspace: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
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
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.End,
        ) {
            // 顯示前才加上千分位逗號和換行點；state 裡存的算式本身沒有逗號。
            AutoSizeText(
                text = DisplayFormatter.withLineBreaks(DisplayFormatter.withGrouping(state.expression)),
                maxSize = 64.sp,
                minSize = 32.sp,
                maxLines = 4,
                color = CalcDigitText,
                modifier = Modifier.testTag("expression"),
            )
            AutoSizeText(
                text = if (state.error) stringResource(R.string.error) else DisplayFormatter.withGrouping(state.preview),
                maxSize = 32.sp,
                minSize = 20.sp,
                maxLines = 1,
                color = if (state.error) Color(0xFFD32F2F) else CalcPreviewText,
                modifier = Modifier.testTag("preview"),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = onBackspace, modifier = Modifier.testTag("key_backspace")) {
                Icon(
                    painter = painterResource(R.drawable.ic_backspace),
                    contentDescription = stringResource(R.string.backspace),
                    tint = CalcAccent,
                )
            }
        }
    }
}

/**
 * 自動縮放文字：先以 maxSize 量出整串排成一行的寬度，再等比例縮小到放得進可用寬度
 * （介於 minSize 與 maxSize）。縮到 minSize 仍放不下時才換行。
 */
@Composable
private fun AutoSizeText(
    text: String,
    maxSize: TextUnit,
    minSize: TextUnit,
    maxLines: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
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
            modifier = modifier,
        )
    }
}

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
            fontWeight = if (key.style == KeyStyle.Digit) FontWeight.Normal else FontWeight.Medium,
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
