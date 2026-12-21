package com.jack.jackcalc

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jack.jackcalc.calculator.CalculatorViewModel
import com.jack.jackcalc.calculator.DataStoreHistoryRepository
import com.jack.jackcalc.ui.CalculatorScreen
import com.jack.jackcalc.ui.theme.JackCalcTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 頂端列是深色，狀態列一律使用白色圖示
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            JackCalcTheme {
                val vm = viewModel { CalculatorViewModel(DataStoreHistoryRepository(applicationContext)) }
                CalculatorScreen(vm)
            }
        }
    }
}
