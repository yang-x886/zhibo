package com.douyinhelper.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

class DouyinAccessibilityService : AccessibilityService() {

    companion object {
        const val TAG = "DouyinA11y"
        // 抖音 + 抖音极速版 + 抖音火山版
        val DOUYIN_PKGS = setOf(
            "com.ss.android.ugc.aweme",       // 抖音
            "com.ss.android.ugc.aweme.lite",  // 抖音极速版
            "com.ss.android.ugc.live"         // 抖音火山版
        )
        const val ACTION_NEW_COMMENT = "com.douyinhelper.NEW_COMMENT"
        const val EXTRA_COMMENT_TEXT = "comment_text"
        var isRunning = false; private set
    }

    private val recent = LinkedHashMap<String, Long>()
    private val maxRecent = 100
    private val dedupMs = 5000L
    private var firstEvent = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        Log.e(TAG, "===== 无障碍服务已启动 =====")
        Toast.makeText(this, "AI助手无障碍服务已启动", Toast.LENGTH_LONG).show()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val pkg = event.packageName?.toString() ?: ""
        val type = event.eventType
        val typeName = when (type) {
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> "TEXT_CHANGED"
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "WINDOW_CHANGED"
            AccessibilityEvent.TYPE_VIEW_CLICKED -> "CLICKED"
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> "SCROLLED"
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "WINDOW_STATE"
            else -> "OTHER($type)"
        }

        // 前50个事件全部记录，用于诊断
        if (eventCount < 50) {
            eventCount++
            Log.e(TAG, "[$eventCount] pkg=$pkg type=$typeName texts=${event.text}")
        }

        // 只在抖音/抖音极速版/火山版里处理
        if (pkg !in DOUYIN_PKGS) return

        // 尝试从各种事件中提取文字
        val texts = event.text?.mapNotNull { it?.toString()?.trim() }?.filter { it.length in 2..200 } ?: emptyList()
        for (text in texts) {
            if (looksLikeComment(text)) {
                Log.e(TAG, "✓ 事件文字→评论: $text")
                process(text)
            }
        }

        // 扫描节点树
        try {
            rootInActiveWindow?.let { root ->
                extractComments(root)
                root.recycle()
            }
        } catch (_: Exception) {}
    }

    private var eventCount = 0

    private fun extractComments(node: AccessibilityNodeInfo) {
        val text = node.text?.toString()?.trim() ?: ""
        val id = node.viewIdResourceName ?: ""

        // 匹配评论相关节点
        val isCommentNode = id.contains("comment", ignoreCase = true) ||
                id.contains("chat", ignoreCase = true) ||
                id.contains("msg", ignoreCase = true) ||
                id.contains("message", ignoreCase = true) ||
                id.contains("text", ignoreCase = true)

        if (text.length in 4..180 && looksLikeComment(text)) {
            process(text)
        }

        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { child ->
                extractComments(child)
                child.recycle()
            }
        }
    }

    private fun process(text: String) {
        val now = System.currentTimeMillis()
        synchronized(recent) {
            if (recent[text]?.let { now - it < dedupMs } == true) return
            recent[text] = now
            while (recent.size > maxRecent) {
                val it = recent.entries.iterator()
                if (it.hasNext()) { it.next(); it.remove() }
            }
        }
        Log.i(TAG, "→ 检测到评论: $text")
        val intent = Intent(ACTION_NEW_COMMENT).apply {
            putExtra(EXTRA_COMMENT_TEXT, text)
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    private fun looksLikeComment(text: String): Boolean {
        val t = text.trim()
        if (t.length < 4 || t.length > 200) return false
        if (t.isBlank()) return false

        // ==== 排除已知UI（精确或包含匹配）====
        val blocked = listOf(
            "抖音", "首页", "消息", "发布", "开播", "直播已结束", "直播预告",
            "主播中心", "高光时刻", "更多数据", "观众人数", "新增粉丝",
            "收获音浪", "送礼人数", "点赞次数", "观看粉丝", "评论人数",
            "本场观看", "显示位置", "联系抖音客服", "创作灵感", "选择音乐",
            "更换封面", "开启位置", "所有人可见", "更多功能", "开始视频直播",
            "选择直播话题", "谁可以看", "编辑主页", "我的订单", "观看历史",
            "我的钱包", "稍后再看", "全部功能", "私密作品", "点击开拍",
            "暂时没有更多", "添加年龄", "添加介绍", "抖音号", "新访客",
            "已选中", "试播彩排", "直播间人数上限", "为房间设置",
            "朋友：", "公开：", "部分可见", "不给谁看", "预约领奖",
            "一键领取", "做任务", "金币赚不停", "DOU+", "新手教学",
            "没有截取到", "相机", "视频音乐", "闹钟时钟", "应用商店",
            "个人所得税", "百度网盘", "华为应用市场", "今日头条",
            "红果免费", "自动点击器", "腾讯视频", "百度极速版",
            "直播AI助手", "Keep", "WPS", "中国移动", "美团", "鲨鱼记账",
            "网上国网", "这就是江湖", "星际战甲", "待领", "曝光人数",
            "本场音浪", "本场点赞", "本场观看时长", "万元", "音浪",
            "完成(", "最多支持", "上次圈定", "进入应用", "系统桌面",
            "仅自己或分享用户可见", "1.8万人参与", "X浏览器",
            "烧烤达人", "河马剧场", "红叶影评", "91家纺网", "阿尔巴尼亚"
        )
        for (b in blocked) { if (t.contains(b)) return false }

        // ==== 排除纯数字/符号/英文 ====
        if (!t.any { it in '一'..'鿿' }) return false

        // ==== 排除 "xxx来了" 入场提示 ====
        if (t.contains("来了") && (t.contains("粉丝") || t.contains("·"))) return false

        // ==== 只保留有「：」或「:」格式的对话 ====
        // 真评论格式: "用户名：消息内容"
        if (t.contains("：") || t.contains(": ")) {
            val parts = if (t.contains("：")) t.split("：") else t.split(": ")
            if (parts.size >= 2 && parts[1].trim().length >= 2) return true
        }

        // ==== 兜底：看起来像自然语句（至少8个字,含语气词/标点）====
        if (t.length >= 8 &&
            (t.contains("？") || t.contains("！") || t.contains("吗") ||
             t.contains("呢") || t.contains("吧") || t.contains("啊") ||
             t.contains("哦") || t.contains("哈") || t.contains("呀"))
        ) return true

        return false
    }

    override fun onInterrupt() {
        Log.w(TAG, "无障碍服务被中断")
        isRunning = false
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        Log.i(TAG, "===== 无障碍服务已停止 =====")
    }
}
