package com.douyinhelper.data

import android.content.Context
import android.content.SharedPreferences

/**
 * 统一偏好管理
 */
class PrefsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("douyin_helper_prefs", Context.MODE_PRIVATE)

    // ==== API Key ====
    var apiKey: String
        get() = prefs.getString("api_key", "") ?: ""
        set(value) = prefs.edit().putString("api_key", value).apply()

    // ==== 自定义回复模板 JSON ====
    var replyTemplatesJson: String
        get() = prefs.getString("reply_templates", "") ?: ""
        set(value) = prefs.edit().putString("reply_templates", value).apply()

    // ==== 上次选择的科目 ====
    var lastSubject: String
        get() = prefs.getString("last_subject", "综合") ?: "综合"
        set(value) = prefs.edit().putString("last_subject", value).apply()

    // ==== 上次选择的年级 ====
    var lastGrade: String
        get() = prefs.getString("last_grade", "5-9年级") ?: "5-9年级"
        set(value) = prefs.edit().putString("last_grade", value).apply()

    // ==== 悬浮窗透明度（0-100） ====
    var overlayAlpha: Int
        get() = prefs.getInt("overlay_alpha", 85)
        set(value) = prefs.edit().putInt("overlay_alpha", value).apply()

    // ==== 悬浮窗文字大小（sp） ====
    var overlayTextSize: Int
        get() = prefs.getInt("overlay_text_size", 18)
        set(value) = prefs.edit().putInt("overlay_text_size", value).apply()

    // ==== 直播历史（JSON 数组） ====
    var historyJson: String
        get() = prefs.getString("history_json", "[]") ?: "[]"
        set(value) = prefs.edit().putString("history_json", value).apply()

    // ==== 是否首次启动 ====
    var isFirstLaunch: Boolean
        get() = prefs.getBoolean("first_launch", true)
        set(value) = prefs.edit().putBoolean("first_launch", value).apply()
}
