# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 專案現況

JackCalc 是一個 Android 基本計算機 app（package `com.jack.jackcalc`）。功能包括四則運算、括號、`%`（除以 100）、倒退鍵、即時預覽結果，以及計算歷史。歷史只存在記憶體，關掉 app 就會清空。目前沒有科學計算、navigation 或資料持久化。此目錄目前不是 git repository。

## 常用指令

在專案根目錄用 Gradle wrapper 執行（Gradle 8.10.2、AGP 8.8.1、Kotlin 2.0.0）：

```bash
./gradlew assembleDebug                 # 建置 debug APK
./gradlew installDebug                  # 安裝到已連線的裝置或模擬器
./gradlew test                          # JVM 單元測試（app/src/test）
./gradlew connectedAndroidTest          # instrumented test（app/src/androidTest），需要裝置或模擬器
./gradlew lint                          # Android lint

# 只跑單一測試類別或方法
./gradlew :app:testDebugUnitTest --tests "com.jack.jackcalc.calculator.CalculatorEngineTest"
./gradlew :app:testDebugUnitTest --tests "com.jack.jackcalc.calculator.CalculatorViewModelTest.smartParentheses"
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jack.jackcalc.ui.CalculatorScreenTest
```

`local.properties` 存放本機 SDK 路徑，每台電腦不同，不要提交或修改成固定值。

## 架構

- 只有一個 `:app` module，UI 完全使用 Jetpack Compose + Material 3（Compose BOM `2024.04.01`）。沒有 XML layout；`res/values/themes.xml` 只提供視窗主題 `Theme.JackCalc`。
- 分成三層：
  - `calculator/CalculatorEngine.kt`：純 Kotlin，可以直接在 JVM 上做單元測試。用 tokenizer 加 recursive descent parser 計算算式，全程使用 `BigDecimal`（`MathContext(15)`），錯誤時丟出 `CalcException`。`format()` 會去掉尾端多餘的 0，並且不使用科學記號。
  - `calculator/CalculatorViewModel.kt`：負責所有按鍵輸入規則，例如運算子替換、智慧括號、在 `)` 或 `%` 後輸入數字自動補 `×`、按 `=` 後的續算行為。狀態放在 `CalcState`，用 `StateFlow` 對外提供。預覽計算時會自動補上缺少的右括號，並忽略結尾的運算子。
  - `ui/CalculatorScreen.kt`：Compose UI，只負責顯示，並把按鍵事件轉給 ViewModel。所有按鍵定義在 `KEY_ROWS`。
- 算式字串使用顯示用的符號 `+ − × ÷`（注意 `−` 是 U+2212，不是 ASCII 的 `-`）。這個字串會直接交給 engine 計算；engine 也接受 ASCII 的 `- * /`。負數結果同樣以 `−` 輸出。
- UI 測試用 `testTag` 定位元件：按鍵是 `key_<label>`（例如 `key_+`、`key_00`、`key_backspace`），其他還有 `expression`、`preview`、`history_button`。
- 單一 activity：`MainActivity` 呼叫 `enableEdgeToEdge`，並把狀態列固定為深色樣式（因為頂端列是深灰色），再顯示 `CalculatorScreen()`。
- 配色寫死在 `ui/theme/Color.kt` 的 `Calc*` 常數中。`JackCalcTheme` 的 `dynamicColor` 預設為 `false`，畫面不會跟著系統桌布換色。
- 圖示（history、backspace）放在 `res/drawable/` 的 vector drawable，沒有引入 material-icons-extended。
- 依賴與 plugin 版本統一由 version catalog `gradle/libs.versions.toml` 管理；新增函式庫時先加在這裡，再於 `app/build.gradle.kts` 以 `libs.xxx` 引用。Repository 集中設定在 `settings.gradle.kts`（`FAIL_ON_PROJECT_REPOS`，不可在 module 內另外宣告）。
- SDK 版本：`minSdk 26`，`compileSdk`／`targetSdk 35`，Java／JVM target 11。Kotlin code style 為 `official`。
