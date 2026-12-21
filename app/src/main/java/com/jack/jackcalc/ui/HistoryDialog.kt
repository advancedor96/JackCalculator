package com.jack.jackcalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jack.jackcalc.R
import com.jack.jackcalc.calculator.DisplayFormatter
import com.jack.jackcalc.calculator.HistoryItem
import com.jack.jackcalc.ui.theme.CalcAccent
import com.jack.jackcalc.ui.theme.CalcBackground
import com.jack.jackcalc.ui.theme.CalcDigitText
import com.jack.jackcalc.ui.theme.CalcKey
import com.jack.jackcalc.ui.theme.CalcKeyBorder
import com.jack.jackcalc.ui.theme.CalcPreviewText
import com.jack.jackcalc.ui.theme.CalcTopBar
import com.jack.jackcalc.ui.theme.JackCalcTheme

/**
 * 【新手說明】這個元件本身不存任何資料，只透過參數（像 React 的 props）拿到歷史清單，
 * 使用者的操作則透過 onSelect / onDelete 等 callback 往上通知，由 CalculatorScreen 轉給 ViewModel。
 * 這就是 React 常說的「受控元件 / lifting state up」。
 *
 * 歷史紀錄對話框：深色標題列（右側清除全部）、可捲動清單、底部取消按鈕。
 * 每筆左側是刪除鈕；點該筆會把算式和結果還原到主畫面。
 */
@Composable
fun HistoryDialog(
    history: List<HistoryItem>,
    onSelect: (HistoryItem) -> Unit,
    onDelete: (HistoryItem) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    // 「確定要清除全部嗎？」確認視窗的開關，像 useState(false)。
    var confirmClear by remember { mutableStateOf(false) }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(2.dp),
            color = CalcBackground,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = maxHeight)
                .testTag("history_dialog"),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CalcTopBar)
                        .padding(start = 24.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.history),
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { confirmClear = true },
                        enabled = history.isNotEmpty(),
                        modifier = Modifier.testTag("history_clear_all"),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_delete),
                            contentDescription = stringResource(R.string.history_clear_all),
                            tint = if (history.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.4f),
                        )
                    }
                }

                if (history.isEmpty()) {
                    Text(
                        stringResource(R.string.history_empty),
                        color = CalcPreviewText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CalcKey)
                            .padding(vertical = 48.dp),
                    )
                } else {
                    // LazyColumn 是「只畫出看得到的項目」的清單，像前端的虛擬捲動（react-window）。
                    // items(history, key = { it.id }) 相當於 history.map(item => <Row key={item.id} />)。
                    LazyColumn(modifier = Modifier.weight(1f, fill = false).background(CalcKey)) {
                        items(history, key = { it.id }) { item ->
                            HistoryRow(item, onClick = { onSelect(item) }, onDelete = { onDelete(item) })
                            HorizontalDivider(color = CalcKeyBorder)
                        }
                    }
                }

                Box(modifier = Modifier.padding(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = CalcKey,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onDismiss)
                            .testTag("history_cancel"),
                    ) {
                        Text(
                            stringResource(R.string.cancel),
                            fontSize = 18.sp,
                            color = CalcDigitText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 14.dp),
                        )
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            text = { Text(stringResource(R.string.history_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = { onClearAll(); confirmClear = false }) {
                    Text(stringResource(R.string.clear), color = CalcAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.cancel), color = CalcAccent)
                }
            },
            containerColor = CalcKey,
        )
    }
}

@Composable
private fun HistoryRow(item: HistoryItem, onClick: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 24.dp, top = 12.dp, bottom = 12.dp)
            .testTag("history_item"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onDelete, modifier = Modifier.testTag("history_delete")) {
            Icon(
                painterResource(R.drawable.ic_delete),
                contentDescription = stringResource(R.string.history_delete_item),
                tint = Color(0xFF9E9E9E),
            )
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                DisplayFormatter.withGrouping(item.expression),
                fontSize = 22.sp,
                color = CalcDigitText,
                textAlign = TextAlign.End,
            )
            Text(
                DisplayFormatter.withGrouping(item.result),
                fontSize = 24.sp,
                color = CalcAccent,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun HistoryDialogPreview() {
    JackCalcTheme {
        HistoryDialog(
            history = listOf(
                HistoryItem("1", "8×6", "48"),
                HistoryItem("2", "46500+3000+500", "50000"),
                HistoryItem("3", "31−7", "24"),
            ),
            onSelect = {}, onDelete = {}, onClearAll = {}, onDismiss = {},
        )
    }
}
