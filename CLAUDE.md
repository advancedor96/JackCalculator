# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 專案現況

JackCalc 是一個 Android 基本計算機 app（package `com.jack.jackcalc`）。功能包括四則運算、括號、`%`（除以 100）、倒退鍵、即時預覽結果、千分位顯示、可移動的游標與貼上，以及永久保存的計算歷史。目前沒有科學計算或 navigation。

## 寫給使用者的說明

使用者是 Web 開發者，沒有 Android 開發經驗。
- 畫面上的文字一律用英文，全部放在 `res/values/strings.xml`；程式碼註解（包括【新手說明】）和文件維持中文。
- `README.md` 是給使用者看的新手導覽，用 Web 概念對照 Android 概念，也說明程式寫在哪、怎麼修改。
- 程式碼中以 `【新手說明】` 開頭的註解也是寫給使用者的。新增或修改功能時：
  - 請維持這類註解，並同步更新。
  - 如果改了專案結構或常見修改的位置，也要更新 `README.md`。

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
  - `calculator/CalculatorViewModel.kt`：負責所有按鍵輸入規則，例如運算子替換、智慧括號、在 `)` 或 `%` 後輸入數字自動補 `×`、按 `=` 後的續算行為。狀態放在 `CalcState`，用 `StateFlow` 對外提供。預覽計算時會自動補上缺少的右括號，並忽略結尾的運算子。建構時需要傳入 `HistoryRepository`，`MainActivity` 透過 `viewModel { ... }` initializer 建立。
    - 算式有游標 `CalcState.cursor`（原始字串中的位置）。所有輸入都經過 `edit { before, after -> }`，規則看的是「游標前後」而不是字串結尾。
    - 智慧括號依游標前後判斷插 `(` 或 `)`：會扣掉游標後已存在、可配對的 `)`；游標在數字中間時，`)` 放到數字（含 `%`）後面、`(` 放到數字前面。
    - `onPaste` 先用 `calculator/PasteNormalizer.kt` 把文字轉成算式（NFKC 全形轉半形、去掉逗號／貨幣／文字、`- * /` 轉成 `− × ÷`），再插入游標位置。
  - `calculator/HistoryRepository.kt`：`DataStoreHistoryRepository` 把整份歷史編成一個字串存進 DataStore Preferences（每筆一行，欄位用 tab 分隔）。`InMemoryHistoryRepository` 給測試和 Compose Preview 用。
  - `calculator/DisplayFormatter.kt`：只在顯示時加千分位逗號。`CalcState` 和歷史紀錄裡的字串都不含逗號。`forDisplay()` 產生主畫面算式文字（逗號 + 換行點），回傳的 `DisplayText` 負責原始位置與顯示位置的游標換算（游標畫在逗號前面）。
  - `ui/CalculatorScreen.kt`：Compose UI，只負責顯示，並把按鍵事件轉給 ViewModel。所有按鍵定義在 `KEY_ROWS`。
- **歷史不需要按 `=`（這是刻意設計，跟一般計算機不同）：**
  - 算式一有預覽結果就新增一筆，之後繼續輸入會即時更新同一筆，由 `CalcState.liveEntryId` 追蹤。
  - 按 C、按 `=`、或從歷史還原之後，這一題就結束，下一題會新增新的一筆。
  - 刪到預覽消失時，會移除這題尚在進行中的那一筆。
  - 點一筆紀錄會把算式和結果還原到主畫面；之後再編輯會成為新的一筆，原紀錄保留不變。
  - 歷史在 ViewModel 的 `init` 從 repository 載入完成前不會寫回，避免用不完整的清單覆蓋已保存的資料。
- 算式字串使用顯示用的符號 `+ − × ÷`（注意 `−` 是 U+2212，不是 ASCII 的 `-`）。這個字串會直接交給 engine 計算；engine 也接受 ASCII 的 `- * /`。負數結果同樣以 `−` 輸出。
- 主畫面顯示區：`AutoSizeText` 的 `cursor` 參數會用 `drawWithContent` 畫出 3dp 寬、每 500ms 閃爍的游標（`CalcAccent` 色）。點一下顯示區會移動游標（點在算式外則移到結尾），剪貼簿有文字時在該行上方跳出「Paste」`Popup`（`focusable = false`，所以選單開著時鍵盤照常可按，算式一改變選單就關閉）。
- 按鍵字重：功能鍵（C、( )、%）粗體，運算子與 = 為 Medium，數字為 Normal，定義在 `KeyStyle`。
- UI 測試用 `testTag` 定位元件：按鍵是 `key_<label>`（例如 `key_+`、`key_00`、`key_backspace`），其他還有 `expression`、`preview`、`paste`（貼上選單）、`history_button`，以及歷史對話框（`ui/HistoryDialog.kt`）的 `history_dialog`、`history_item`、`history_delete`、`history_clear_all`、`history_cancel`。
- 單一 activity：`MainActivity` 呼叫 `enableEdgeToEdge`，並把狀態列固定為深色樣式（因為頂端列是深灰色），再顯示 `CalculatorScreen(vm)`。
- 配色寫死在 `ui/theme/Color.kt` 的 `Calc*` 常數中。`JackCalcTheme` 的 `dynamicColor` 預設為 `false`，畫面不會跟著系統桌布換色。
- 主畫面（顯示區與按鍵）的數字使用 `ui/theme/Type.kt` 的 `CalcNumberStyle`：系統 Roboto 加上 OpenType `tnum`（tabular figures）。
  - 效果是數字等寬，但 `0` 沒有斜線，逗號也維持窄寬度。這是使用者明確要求的樣式，不要換成 Roboto Mono 這類等寬字型。
  - `AutoSizeText` 用 `TextMeasurer` 量出整串排成一行的寬度，再算出放得下的最大字級。
  - 算式顯示時會由 `DisplayFormatter.forDisplay`（與 `withLineBreaks` 相同規則）在運算子後插入零寬空白（U+200B），換行時才不會把數字切斷。UI 測試比對算式文字時要忽略這個字元，參考 `CalculatorScreenTest.assertShown`。
- 按鍵觸覺回饋集中在 `ui/Haptics.kt`。因為系統的 `performHapticFeedback` 在使用者的 Samsung 手機上太弱，這裡改用 `Vibrator` 播放預設效果，需要 manifest 裡的 `VIBRATE` 權限：一般按鍵和 ⌫ 用 `EFFECT_CLICK`，`=` 成功用 `EFFECT_HEAVY_CLICK`，算式錯誤用 `EFFECT_DOUBLE_CLICK`。API 33 以上以 `USAGE_TOUCH` 播放，會遵守系統的觸控振動設定；較舊版本會先檢查 `HAPTIC_FEEDBACK_ENABLED`。
- 圖示（history、backspace、delete）放在 `res/drawable/` 的 vector drawable，沒有引入 material-icons-extended。
- 依賴與 plugin 版本統一由 version catalog `gradle/libs.versions.toml` 管理；新增函式庫時先加在這裡，再於 `app/build.gradle.kts` 以 `libs.xxx` 引用。Repository 集中設定在 `settings.gradle.kts`（`FAIL_ON_PROJECT_REPOS`，不可在 module 內另外宣告）。
- SDK 版本：`minSdk 26`，`compileSdk`／`targetSdk 35`，Java／JVM target 11。Kotlin code style 為 `official`。
