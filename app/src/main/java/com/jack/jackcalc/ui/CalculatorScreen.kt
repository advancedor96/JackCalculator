package com.jack.jackcalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jack.jackcalc.R
import com.jack.jackcalc.calculator.CalcState
import com.jack.jackcalc.calculator.CalculatorViewModel
import com.jack.jackcalc.calculator.HistoryItem
import com.jack.jackcalc.ui.theme.CalcAccent
import com.jack.jackcalc.ui.theme.CalcBackground
import com.jack.jackcalc.ui.theme.CalcDigitText
import com.jack.jackcalc.ui.theme.CalcKey
import com.jack.jackcalc.ui.theme.CalcKeyBorder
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
fun CalculatorScreen(viewModel: CalculatorViewModel = viewModel()) {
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
        ModalBottomSheet(onDismissRequest = { showHistory = false }, containerColor = CalcKey) {
            HistorySheet(
                history = state.history,
                onSelect = {
                    viewModel.onHistorySelected(it)
                    showHistory = false
                },
                onClear = viewModel::onClearHistory,
            )
        }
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
            val len = state.expression.length
            Text(
                text = state.expression,
                fontSize = when {
                    len <= 10 -> 48.sp
                    len <= 16 -> 36.sp
                    else -> 28.sp
                },
                lineHeight = if (len <= 10) 56.sp else 40.sp,
                color = CalcDigitText,
                textAlign = TextAlign.End,
                maxLines = 4,
                modifier = Modifier.testTag("expression"),
            )
            Text(
                text = if (state.error) stringResource(R.string.error) else state.preview,
                fontSize = 24.sp,
                color = if (state.error) Color(0xFFD32F2F) else CalcPreviewText,
                textAlign = TextAlign.End,
                maxLines = 1,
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
            fontSize = 34.sp,
            fontWeight = if (key.style == KeyStyle.Digit) FontWeight.Normal else FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
private fun HistorySheet(history: List<HistoryItem>, onSelect: (HistoryItem) -> Unit, onClear: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.history), fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClear, enabled = history.isNotEmpty()) {
                Text(stringResource(R.string.clear), color = CalcAccent)
            }
        }
        if (history.isEmpty()) {
            Text(
                stringResource(R.string.history_empty),
                color = CalcPreviewText,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            LazyColumn {
                items(history) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(item) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(item.expression, color = CalcPreviewText, fontSize = 18.sp)
                        Text("= ${item.result}", color = CalcDigitText, fontSize = 24.sp)
                    }
                    HorizontalDivider(color = CalcBackground)
                }
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun CalculatorScreenPreview() {
    JackCalcTheme {
        CalculatorScreen()
    }
}
