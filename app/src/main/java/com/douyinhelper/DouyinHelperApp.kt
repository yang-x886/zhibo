package com.douyinhelper

import android.app.Application
import android.content.IntentFilter
import com.douyinhelper.accessibility.DouyinAccessibilityService

/**
 * Application 类 —— 全局初始化
 */
class DouyinHelperApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        // 预加载话术库
        com.douyinhelper.data.ReplyLibrary.load(this)
    }

    companion object {
        lateinit var instance: DouyinHelperApp
            private set
    }
}
