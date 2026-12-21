package com.jack.jackcalc.ui

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

/**
 * 按鍵的觸覺回饋。
 *
 * 系統的 performHapticFeedback 強度由手機廠商決定，部分手機（例如 Samsung）的按鍵振動偏弱，
 * 所以改用 Vibrator 直接播放較明顯的預設效果。需要 VIBRATE 權限（一般權限，安裝時自動授予）。
 *
 * 仍然遵守使用者的系統設定：Android 13 以上以「觸控」用途（USAGE_TOUCH）播放，
 * 系統的觸控振動強度與開關會直接套用；較舊版本則先檢查「觸控回饋」是否開啟。
 */
class Haptics(context: Context) {
    private val appContext = context.applicationContext

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Vibrator::class.java)
        }

    /** 一般按鍵：數字、運算子、括號、%、C、⌫。 */
    fun tap() = play(EFFECT_CLICK, fallbackMs = 20)

    /** 按 = 且計算成功：較重的一下。 */
    fun confirm() = play(EFFECT_HEAVY_CLICK, fallbackMs = 35)

    /** 按 = 但算式有誤（例如除以 0）：兩下短振。 */
    fun reject() = play(EFFECT_DOUBLE_CLICK, fallbackMs = 50)

    private fun play(predefined: Int, fallbackMs: Long) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return

        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(predefined)
        } else {
            VibrationEffect.createOneShot(fallbackMs, VibrationEffect.DEFAULT_AMPLITUDE)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else if (touchFeedbackEnabled()) {
            @Suppress("DEPRECATION")
            v.vibrate(effect)
        }
    }

    @Suppress("DEPRECATION")
    private fun touchFeedbackEnabled() =
        Settings.System.getInt(appContext.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0

    private companion object {
        // 與 VibrationEffect.EFFECT_* 相同的值；直接寫常數，避免在 API 29 以下引用不存在的欄位
        const val EFFECT_CLICK = 0
        const val EFFECT_DOUBLE_CLICK = 1
        const val EFFECT_HEAVY_CLICK = 5
    }
}
