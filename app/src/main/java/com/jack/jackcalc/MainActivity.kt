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

/**
 * 【新手說明】app 的入口，類似網頁的 index.html + main.tsx。
 *
 * - Activity 是 Android 的「一個畫面容器」。這個 app 只有一個 Activity。
 * - AndroidManifest.xml 裡宣告了它是 LAUNCHER，所以點桌面圖示時，系統會建立它。
 * - 系統建立後會呼叫 onCreate()，我們在這裡決定要顯示什麼。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 讓 app 畫面延伸到狀態列（時間、電量那一列）後面v。
        // 頂端列是深色，所以指定狀態列一律用白色圖示，不然會看不清楚。
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))

        // setContent { ... } 相當於 React 的 root.render(<App />)：
        // 從這裡開始，畫面完全由 Compose（@Composable 函式）負責。
        setContent {
            // JackCalcTheme 類似  React  的 <ThemeProvider>，提供顏色和字型給底下所有元件。
            JackCalcTheme {
                // 建立（或取回）ViewModel。
                // 手機旋轉螢幕時 Activity 會被重建，但 viewModel { } 會拿回同一個 ViewModel，
                // 所以算式不會因為旋轉而消失。
                // DataStoreHistoryRepository 負責把歷史紀錄存到手機上（類似 localStorage）。
                val vm = viewModel { CalculatorViewModel(DataStoreHistoryRepository(applicationContext)) }

                // 顯示主畫面，並把 ViewModel 傳進去（像把 store 當 props 傳給 <App />）。
                CalculatorScreen(vm)
            }
        }
    }
}
