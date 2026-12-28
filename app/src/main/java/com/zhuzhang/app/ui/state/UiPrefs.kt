package com.zhuzhang.app.ui.state

import android.content.Context

/**
 * 仅界面层的轻量偏好（施工阶段、流水视图）。
 * 使用独立的 SharedPreferences 文件，不读写账本数据库，也不改动任何既有偏好。
 */
class UiPrefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("zhuzhang_ui", Context.MODE_PRIVATE)

    var constructionStage: Int
        get() = prefs.getInt(KEY_STAGE, 0).coerceIn(0, STAGE_COUNT - 1)
        set(value) {
            prefs.edit().putInt(KEY_STAGE, value.coerceIn(0, STAGE_COUNT - 1)).apply()
        }

    var ledgerStripView: Boolean
        get() = prefs.getBoolean(KEY_STRIP, false)
        set(value) {
            prefs.edit().putBoolean(KEY_STRIP, value).apply()
        }

    companion object {
        const val STAGE_COUNT = 6
        private const val KEY_STAGE = "construction_stage"
        private const val KEY_STRIP = "ledger_strip_view"
    }
}
