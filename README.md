# JackCalc 新手導覽（給 Web 開發者）

這份文件是寫給「會寫網頁、但沒寫過 Android app」的人。內容會盡量用 Web 的概念來對照，讓你知道這個專案在做什麼、程式寫在哪、要改東西時從哪裡下手。

> 另外還有一份 `CLAUDE.md`，那是給 AI 助手看的技術摘要，內容比較精簡。你主要看這份就好。

---

## 1. 先建立觀念：Android app 跟網頁的對照

| Android 的東西 | 用 Web 來想 | 在這個專案的哪裡 |
|---|---|---|
| **Kotlin** | 程式語言，有點像 TypeScript：有型別、有 `null` 檢查、可以寫 lambda | 所有 `.kt` 檔 |
| **Jetpack Compose** | UI 框架，觀念**非常像 React**：用函式描述畫面，狀態一變就自動重畫 | `ui/` 資料夾 |
| `@Composable` 函式 | React 的 function component | `CalculatorScreen()`、`HistoryDialog()` |
| `remember { mutableStateOf(...) }` | `useState` | `showHistory`（歷史視窗開關） |
| `Modifier` | 一串 CSS：大小、padding、背景、邊框、點擊事件都靠它 | 每個 UI 元件都有 |
| `Column` / `Row` / `Box` | `display: flex`（直向 / 橫向）/ `position: relative` 疊放 | 畫面排版 |
| `Modifier.weight(1f)` | `flex: 1` | 按鍵平均分配寬度 |
| **ViewModel** | 像一個 store（Redux / Zustand / Pinia）：放狀態和商業邏輯，畫面只負責顯示 | `CalculatorViewModel.kt` |
| `StateFlow` | 可以被訂閱的狀態（類似 RxJS 的 `BehaviorSubject`，或 store 的 state） | `viewModel.state` |
| `collectAsState()` | 在元件裡訂閱 store，值一變就重畫（類似 `useSelector`） | `CalculatorScreen()` 第一行 |
| **Activity** | app 的「入口頁」，類似 `index.html` + `main.tsx` 裡的 `createRoot().render()` | `MainActivity.kt` |
| `AndroidManifest.xml` | 類似 PWA 的 `manifest.json`：app 名稱、圖示、權限、入口是哪個 Activity | `app/src/main/AndroidManifest.xml` |
| **Gradle** | 建置工具 + 套件管理，類似 `npm` + `webpack/vite` | `build.gradle.kts`、`gradlew` |
| `gradle/libs.versions.toml` | 類似 `package.json` 裡的 dependencies 清單 | 專案根目錄的 `gradle/` |
| `res/` 資源資料夾 | 類似 `public/` 或 `assets/`：圖示、字串、顏色 | `app/src/main/res/` |
| `R.string.xxx`、`R.drawable.xxx` | 自動產生的資源 ID，像 import 一張圖片後拿到的路徑 | 程式中到處都有 |
| **DataStore** | `localStorage`（但是是非同步的） | `HistoryRepository.kt` |
| **coroutine**（`launch`、`suspend`） | `async/await` | ViewModel 讀寫歷史時 |
| **Logcat** | 瀏覽器的 Console | Android Studio 底部的 Logcat 分頁 |
| **adb** | 跟手機溝通的指令工具（安裝、截圖、看 log） | `~/Library/Android/sdk/platform-tools/adb` |
| **APK** | app 的安裝檔，類似打包好的 `dist/` | `app/build/outputs/apk/` |
| **dp / sp** | 像 CSS 的 `px`，但會依螢幕密度縮放；`sp` 用在字級，還會跟著使用者的字體大小設定 | `16.dp`、`40.sp` |

### 最重要的一個觀念：「單向資料流」

跟 React + Redux 一模一樣：

```
使用者按按鍵
   │
   ▼
畫面呼叫 viewModel.onDigit('7')         ← 類似 dispatch(action)
   │
   ▼
ViewModel 算出新的 CalcState，寫進 _state ← 類似 reducer 回傳新 state
   │
   ▼
畫面透過 collectAsState() 收到新狀態     ← 類似 useSelector
   │
   ▼
Compose 自動重畫有變的部分                ← 類似 React re-render
```

畫面（`ui/`）**從不自己算數學**，只把「使用者按了什麼」告訴 ViewModel；ViewModel **從不碰 UI**，只負責更新狀態。這樣邏輯可以單獨寫測試，不需要開手機。

---

## 2. 專案結構：程式寫在哪

只列你需要知道的檔案，其他多半是 Android Studio 自動產生的設定。

```
JackCalc/
├── README.md                     ← 你正在看的這份
├── CLAUDE.md                     ← 給 AI 助手看的摘要
├── build.gradle.kts              ← 最外層建置設定（很少需要改）
├── settings.gradle.kts           ← 專案有哪些模組、去哪下載套件
├── gradle/libs.versions.toml     ← ★ 套件與版本清單（像 package.json）
├── gradlew                       ← Gradle 執行檔（像 npx），指令都用它跑
└── app/
    ├── build.gradle.kts          ← ★ app 的建置設定：SDK 版本、要用哪些套件
    └── src/
        ├── main/                         ← 正式程式碼
        │   ├── AndroidManifest.xml       ← ★ app 宣告：名稱、圖示、權限、入口
        │   ├── java/com/jack/jackcalc/
        │   │   ├── MainActivity.kt       ← ★ 入口：啟動時顯示計算機畫面
        │   │   ├── calculator/           ← 「邏輯層」，不含任何畫面
        │   │   │   ├── CalculatorEngine.kt     算式解析與計算（純函式）
        │   │   │   ├── CalculatorViewModel.kt  ★ 按鍵規則、狀態、歷史紀錄
        │   │   │   ├── HistoryRepository.kt    歷史紀錄存到手機（像 localStorage）
        │   │   │   ├── DisplayFormatter.kt     千分位逗號、換行點、游標位置換算
        │   │   │   └── PasteNormalizer.kt      把貼上的文字轉成算式（去逗號、全形轉半形…）
        │   │   └── ui/                   ← 「畫面層」
        │   │       ├── CalculatorScreen.kt     ★ 主畫面：頂端列、顯示區、按鍵
        │   │       ├── HistoryDialog.kt        歷史紀錄對話框
        │   │       ├── Haptics.kt              按鍵振動
        │   │       └── theme/                  顏色、字型（像 CSS 變數 / design tokens）
        │   │           ├── Color.kt
        │   │           ├── Theme.kt
        │   │           └── Type.kt
        │   └── res/                      ← 資源（像 public/）
        │       ├── values/strings.xml    ← 介面上的文字（英文，例如 "History"、"Cancel"）
        │       ├── drawable/             ← 向量圖示（XML 格式，像 SVG）
        │       └── mipmap-anydpi/        ← app 啟動圖示的設定
        ├── test/                         ← 單元測試（在電腦上跑，像 Jest）
        └── androidTest/                  ← UI 測試（要在手機或模擬器上跑，像 Playwright）
```

> 為什麼路徑那麼深（`java/com/jack/jackcalc/`）？這是 Java 的慣例：資料夾要跟 `package` 名稱一致。即使寫的是 Kotlin，也沿用這個結構。

### 每個檔案在做什麼（照資料流向）

1. **`MainActivity.kt`**：app 打開時第一個執行的地方。它建立 ViewModel，然後把 `CalculatorScreen` 放到畫面上。類似 `main.tsx` 裡 `render(<App />)`。
2. **`ui/CalculatorScreen.kt`**：主畫面。上方是顯示區（算式 + 閃爍游標 + 預覽結果 + ⌫），下方是 4×5 的按鍵。按鍵的排列定義在 `KEY_ROWS` 這個陣列裡，像一份設定檔。點一下算式可以移動游標，並跳出「Paste」選單。長按 ⌫ 會連續刪除，開始連刪前的等待時間和刪除速度是檔案裡的 `BACKSPACE_REPEAT_DELAY`、`BACKSPACE_REPEAT_INTERVAL`。
3. **`calculator/CalculatorViewModel.kt`**：計算機的「大腦」。每個按鍵對應一個函式（`onDigit`、`onOperator`、`onEquals`…），決定按下後算式要變成什麼。輸入都插在游標的位置（`CalcState.cursor`），像網頁 `<input>` 的 `selectionStart`。也負責「不用按 = 就自動存入歷史」的邏輯。
4. **`calculator/CalculatorEngine.kt`**：把 `"2+3×4"` 這種字串算成 `14`。完全不知道 Android 的存在，是純粹的計算函式。
5. **`calculator/HistoryRepository.kt`**：把歷史紀錄存進手機、下次打開時讀回來。
6. **`ui/HistoryDialog.kt`**：按右上角時鐘圖示後跳出來的歷史清單。

---

## 3. 怎麼跑起來

### 用 Android Studio（推薦）

1. 用 Android Studio 打開 `JackCalc` 資料夾，等右下角的 Gradle Sync 跑完（第一次會下載很多東西）。
2. 上方的裝置選單選模擬器（`Pixel_8_API_35`）或你用 USB 接著的手機。
3. 按綠色 ▶ **Run**。

改完程式後再按一次 ▶ 就會重新安裝。

### 用終端機

```bash
./gradlew installDebug        # 編譯並安裝到所有連著的裝置（像 npm run build + 部署）
./gradlew test                # 跑單元測試（像 npm test）
./gradlew connectedAndroidTest # 跑 UI 測試，需要模擬器或手機
./gradlew assembleDebug       # 只打包 APK，不安裝
```

### 不跑 app 也能看畫面：Preview

打開 `CalculatorScreen.kt` 或 `HistoryDialog.kt`，切到右上角的 **Split** 檢視，就能看到 `@Preview` 標記的函式的預覽圖。改 UI 時最快的回饋方式，像 Storybook。

### 用手機測試

- **USB**：手機開啟「開發人員選項 → USB 偵錯」，接上線，手機跳出授權視窗時按允許。
- 用 `adb devices` 確認有看到手機。
- 振動只能在真的手機上感覺到，模擬器不會振動。

### 打包 APK（不上架、自己裝或傳給朋友）

Android Studio 選單 **Build → Build App Bundle(s) / APK(s) → Build APK(s)**，產出在 `app/build/outputs/apk/debug/JackCalc-debug.apk`。把這個檔案傳到手機上點開就能安裝（第一次要允許「安裝不明來源的應用程式」）。

---

## 4. 常見的修改：要改哪裡

| 我想要… | 去改這裡 |
|---|---|
| 改按鍵的排列、新增一個按鍵 | `ui/CalculatorScreen.kt` 的 `KEY_ROWS`，按下後要做什麼則在 `CalculatorViewModel.kt` 加函式 |
| 改按鍵的字大小或粗細 | `ui/CalculatorScreen.kt` 的 `KeyStyle`（每一類按鍵一個字級、一個字重） |
| 改游標的粗細、顏色、閃爍速度 | `ui/CalculatorScreen.kt` 的 `CURSOR_WIDTH`、`AutoSizeText` 裡的 `drawRect` 與 `delay(500)` |
| 改「( )」鍵判斷括號的規則 | `CalculatorViewModel.kt` 的 `onParenthesis()` |
| 改貼上時怎麼轉換文字 | `calculator/PasteNormalizer.kt` |
| 改顏色 | `ui/theme/Color.kt` 的 `Calc*` 常數（像改 CSS 變數） |
| 改介面上的中文字 | `res/values/strings.xml` |
| 改按下某個鍵的行為（例如 `%` 的算法） | `calculator/CalculatorViewModel.kt`（輸入規則）或 `CalculatorEngine.kt`（計算本身） |
| 改歷史紀錄的畫面 | `ui/HistoryDialog.kt` |
| 改什麼時候存入歷史 | `CalculatorViewModel.kt` 的 `syncLiveEntry()` |
| 改振動強弱 | `ui/Haptics.kt` |
| 改 app 名稱 | `res/values/strings.xml` 的 `app_name` |
| 改 app 圖示 | `res/drawable/ic_launcher_*.xml`（三個向量圖檔），或在 Android Studio 對 `res` 按右鍵 → **New → Image Asset** |
| 加新的套件（library） | 先加到 `gradle/libs.versions.toml`，再到 `app/build.gradle.kts` 的 `dependencies` 引用，然後按 Android Studio 上方的 **Sync Now** |
| 需要新的權限（例如網路） | `AndroidManifest.xml` 加 `<uses-permission>` |

改完記得跑 `./gradlew test`，確認沒有弄壞既有的計算規則。

---

## 5. Kotlin 速成：看得懂這個專案需要的語法

```kotlin
val a = 1            // const（不能重新指定）
var b = 2            // let（可以重新指定）
val name: String? = null   // ? 表示可以是 null，像 TS 的 string | null
name?.length         // optional chaining，跟 JS 一樣
name ?: "預設值"      // 像 JS 的 ??

fun add(x: Int, y: Int): Int = x + y   // 函式

data class CalcState(val expression: String = "")   // 像一個 TS interface + 不可變物件
state.copy(expression = "1+1")        // 像 { ...state, expression: "1+1" }

listOf(1, 2, 3).map { it * 2 }         // it 是 lambda 的預設參數名，像 (it) => it * 2

when (x) {                             // 像 switch，但更強大，而且可以回傳值
    1 -> "one"
    else -> "other"
}

"$name 你好"                           // 字串模板，像 JS 的 `${name} 你好`
```

幾個常見的關鍵字：
- `private`：只有這個檔案（或這個 class）裡面能用，像沒有 `export`。
- `object Xxx`：單例物件，像一個直接 `export const Xxx = {...}` 的模組。
- `companion object`：class 的靜態成員，像 JS class 的 `static`。
- `suspend fun`：非同步函式，像 `async function`。
- `by`：委派，例如 `val state by ...collectAsState()` 讓你直接用 `state` 而不用 `.value`。

---

## 6. 測試

| 種類 | 位置 | 怎麼跑 | 測什麼 |
|---|---|---|---|
| 單元測試 | `app/src/test/` | `./gradlew test` | 計算是否正確、按鍵規則、歷史紀錄、千分位 |
| UI 測試 | `app/src/androidTest/` | `./gradlew connectedAndroidTest` | 實際點按鍵後畫面顯示是否正確 |

只跑某一個測試：

```bash
./gradlew :app:testDebugUnitTest --tests "com.jack.jackcalc.calculator.CalculatorEngineTest"
```

在 Android Studio 裡，也可以直接點測試函式左邊的綠色 ▶ 單獨執行。

---

## 7. 遇到問題時

- **Gradle Sync 失敗**：先試選單 **File → Sync Project with Gradle Files**；還是不行就 **File → Invalidate Caches → Restart**。
- **想看 log（像 console.log）**：程式中寫 `android.util.Log.d("JackCalc", "訊息")`，然後在 Android Studio 底部的 **Logcat** 分頁搜尋 `JackCalc`。
- **app 閃退**：Logcat 會出現紅色的錯誤（stack trace），從最上面幾行找到是哪個檔案哪一行。
- **手機上看到的還是舊圖示**：桌面會快取圖示，把 app 解除安裝再重新安裝。
- **`local.properties` 不要 commit**：它記錄的是你電腦上 Android SDK 的路徑，每台電腦不同（`.gitignore` 已經排除）。
