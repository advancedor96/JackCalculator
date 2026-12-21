// 【新手說明】app 模組的建置設定，用 Kotlin 寫（.kts），作用類似 package.json + vite.config。
// 改完這個檔案後，Android Studio 上方會出現「Sync Now」，要按一下讓設定生效。

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.jack.jackcalc"   // 程式碼的 package 名稱，自動產生的 R 類別也在這裡
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jack.jackcalc"   // app 在手機上的唯一 ID，發布後不要再改，改了會被當成另一個 app
        minSdk = 26        // 最低支援 Android 8.0（API 26），比這舊的手機無法安裝
        targetSdk = 35     // 針對 Android 15 的行為設計與測試
        versionCode = 1    // 內部版本號（整數），每次發布新版要 +1，手機靠它判斷能不能更新
        versionName = "1.0" // 給人看的版本號

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
}

// 打包出來的 APK 檔名前綴：會產生 JackCalc-debug.apk、JackCalc-release.apk（預設是 app-debug.apk）
base.archivesName = "JackCalc"

// 用到的套件。libs.xxx 對應到 gradle/libs.versions.toml 裡的定義（版本統一在那裡管理）。
// implementation = 正式程式碼用；testImplementation = 單元測試用；
// androidTestImplementation = UI 測試用；debugImplementation = 只有 debug 版才包含（例如預覽工具）。
dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}