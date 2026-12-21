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

private enum class KeyStyle { Digit, Function, Equals }

private data class Key(val label: String, val style: KeyStyle, val action: (CalculatorViewModel) -> Unit)

private val KEY_ROWS: List<List<Key>> = listOf(
    listOf(
        Key("C", KeyStyle.Function) { it.onClear() },
        Key("()", KeyStyle.Function) { it.onParenthesis() },
        Key("%", KeyStyle.Function) { it.onPercent() },
        Key("÷", KeyStyle.Function) { it.onOperator('÷') },
    ),
    listOf(digit('7'), digit('8'), digit('9'), Key("×", KeyStyle.Function) { it.onOperator('×') }),
    listOf(digit('4'), digit('5'), digit('6'), Key("−", KeyStyle.Function) { it.onOperator('−') }),
    listOf(digit('1'), digit('2'), digit('3'), Key("+", KeyStyle.Function) { it.onOperator('+') }),
    listOf(
        digit('0'),
        Key("00", KeyStyle.Digit) { it.onDoubleZero() },
        Key(".", KeyStyle.Digit) { it.onDot() },
        Key("=", KeyStyle.Equals) { it.onEquals() },
    ),
)

private fun digit(d: Char) = Key(d.toString(), KeyStyle.Digit) { it.onDigit(d) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(viewModel: CalculatorViewModel) {
    val state by viewModel.state.collectAsState()
    var showHistory by remember { mutableStateOf(false) }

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Display(state, onBackspace = viewModel::onBackspace, modifier = Modifier.weight(0.75f))
            Keypad(onKey = { it.action(viewModel) }, modifier = Modifier.weight(1.25f))
        }
    }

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
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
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

@Composable
private fun KeyButton(key: Key, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    val (bg, fg) = when (key.style) {
        KeyStyle.Digit -> CalcKey to CalcDigitText
        KeyStyle.Function -> CalcKey to CalcAccent
        KeyStyle.Equals -> CalcAccent to Color.White
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg, shape)
            .border(1.dp, if (key.style == KeyStyle.Equals) CalcAccent else CalcKeyBorder, shape)
            .clickable(onClick = onClick)
            .testTag("key_${key.label}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = key.label,
            style = CalcNumberStyle,
            fontSize = 40.sp,
            fontWeight = if (key.style == KeyStyle.Digit) FontWeight.Normal else FontWeight.Medium,
            color = fg,
        )
    }
}

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun CalculatorScreenPreview() {
    JackCalcTheme {
        CalculatorScreen(viewModel { CalculatorViewModel(InMemoryHistoryRepository()) })
    }
}
