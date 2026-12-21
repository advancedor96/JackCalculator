package com.jack.jackcalc.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Set of Material typography styles to start with
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
    /* Other default text styles to override
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
    */
)
/**
 * 【新手說明】TextStyle 像一組 CSS 文字樣式（font-family、font-size…）。
 * fontFeatureSettings = "tnum" 等同 CSS 的 font-variant-numeric: tabular-nums。
 *
 * 計算機主畫面的數字樣式：系統 Roboto 加上 tabular figures（OpenType `tnum`）。
 * 0–9 寬度一致，輸入時數字不會左右跳動；0 沒有斜線；逗號、小數點維持原本的窄寬度。
 */
val CalcNumberStyle = TextStyle(fontFamily = FontFamily.Default, fontFeatureSettings = "tnum")
