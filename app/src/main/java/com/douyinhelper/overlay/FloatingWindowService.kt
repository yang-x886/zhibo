package com.douyinhelper.overlay

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat
import com.douyinhelper.MainActivity

class FloatingWindowService : Service() {

    companion object {
        const val ACTION_SHOW_REPLY = "com.douyinhelper.SHOW_REPLY"
        const val EXTRA_COMMENT = "comment"
        const val EXTRA_REPLY = "reply"
        const val EXTRA_SOURCE = "source"
        var isRunning = false; private set
    }

    private lateinit var wm: WindowManager
    private lateinit var root: ViewGroup
    private lateinit var contentCard: LinearLayout
    private lateinit var headerBar: LinearLayout
    private lateinit var replyText: TextView
    private lateinit var commentText: TextView
    private lateinit var phaseText: TextView
    private lateinit var expandedContent: LinearLayout
    private var params: WindowManager.LayoutParams? = null
    private var isExpanded = false
    private var cardAlpha = 200 // 0-255

    // 拖动
    private var dx = 0f; private var dy = 0f
    private var ix = 0; private var iy = 0
    private var dragging = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (i?.action == ACTION_SHOW_REPLY) {
                showReply(
                    i.getStringExtra(EXTRA_COMMENT) ?: "",
                    i.getStringExtra(EXTRA_REPLY) ?: "",
                    i.getStringExtra(EXTRA_SOURCE) ?: "AI"
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        cardAlpha = getSharedPreferences("douyin_helper_prefs", MODE_PRIVATE).getInt("overlay_alpha", 200)
        createNotifChannel()
        buildViews()
        registerReceiver(receiver, IntentFilter(ACTION_SHOW_REPLY), RECEIVER_NOT_EXPORTED)
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(1001, makeNotif())
        addToWindow()
        return START_STICKY
    }

    override fun onBind(i: Intent?) = null

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        try { wm.removeView(root) } catch (_: Exception) {}
    }

    // ═══════════════════ UI ═══════════════════

    private fun buildViews() {
        root = FrameLayout(this)

        contentCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(14))
            background = GradientDrawable().apply {
                setColor(alphaColor(Color.parseColor("#1A1A2E"), cardAlpha))
                cornerRadius = dp(14).toFloat()
            }
        }

        // ── 标题栏（可拖动区域 + 折叠/展开）──
        headerBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFD700")); cornerRadius = dp(3).toFloat()
            }
        }
        headerBar.addView(dot)
        phaseText = tv("💬 AI助手", 13f, Color.parseColor("#FFD700")).apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        headerBar.addView(phaseText)
        headerBar.addView(tv(if (isExpanded) "▲" else "▼", 11f, Color.parseColor("#66FFFFFF")).apply {
            setPadding(dp(8), 0, 0, 0)
        })
        contentCard.addView(headerBar)

        // ── 回复内容区 ──
        commentText = tv("", 12f, Color.parseColor("#90CAF9")).apply { visibility = View.GONE }
        contentCard.addView(commentText)

        replyText = tv("等待评论中...", 20f, Color.WHITE).apply {
            setLineSpacing(dp(5).toFloat(), 1f)
            setPadding(0, dp(4), 0, 0)
        }
        contentCard.addView(replyText)

        // ── 展开区（快捷模板 + 按钮）──
        expandedContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        expandedContent.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(1)).apply {
                topMargin = dp(8); bottomMargin = dp(6)
            }
            setBackgroundColor(Color.parseColor("#33FFFFFF"))
        })

        expandedContent.addView(tv("📋 快捷回复", 11f, Color.parseColor("#99FFFFFF")))
        expandedContent.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(MATCH, dp(4)) })

        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ReplyTemplates.load(null).chunked(3).forEach { row ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(3) }
            }
            row.forEach { tpl ->
                r.addView(chip("${tpl.icon} ${tpl.title}") {
                    sendBroadcast(Intent("com.douyinhelper.TEMPLATE_CLICK").apply {
                        putExtra("template_id", tpl.id); setPackage(packageName)
                    })
                })
            }
            grid.addView(r)
        }
        expandedContent.addView(grid)
        expandedContent.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(MATCH, dp(8)) })

        val btns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        }
        btns.addView(actBtn("📋 复制") {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("reply", replyText.text.toString()))
            Toast.makeText(this, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
        })
        btns.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(8), 0) })
        btns.addView(actBtn("▲ 收起") { toggle() })
        expandedContent.addView(btns)

        contentCard.addView(expandedContent)
        root.addView(contentCard)

        // 拖动：headerBar 作为拖拽把手
        headerBar.setOnTouchListener(dragListener)
    }

    private fun toggle() {
        isExpanded = !isExpanded
        expandedContent.visibility = if (isExpanded) View.VISIBLE else View.GONE
        // 更新箭头
        (headerBar.getChildAt(2) as? TextView)?.text = if (isExpanded) "▲" else "▼"
        try { wm.updateViewLayout(root, params) } catch (_: Exception) {}
    }

    private fun showReply(comment: String, reply: String, source: String) {
        if (comment.isNotBlank()) {
            commentText.visibility = View.VISIBLE
            commentText.text = "📩 $comment"
        }
        replyText.text = reply
        phaseText.text = if (source == "KEYWORD") "⚡ 秒回" else "🤖 AI回复"
        if (!isExpanded) toggle()
    }

    // ═══════════════════ 窗口 ═══════════════════

    private fun addToWindow() {
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            width = (resources.displayMetrics.widthPixels * 0.9).toInt()
        }
        wm.addView(root, params)
    }

    // ═══════════════════ 拖动 ═══════════════════

    private val dragListener = View.OnTouchListener { v, e ->
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                dx = e.rawX; dy = e.rawY
                ix = params!!.x; iy = params!!.y
                dragging = false
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val mx = e.rawX - dx; val my = e.rawY - dy
                if (Math.abs(mx) > 5 || Math.abs(my) > 5) dragging = true
                if (dragging) {
                    params!!.x = ix + mx.toInt()
                    params!!.y = iy - my.toInt()
                    try { wm.updateViewLayout(root, params) } catch (_: Exception) {}
                }
                true
            }
            MotionEvent.ACTION_UP -> {
                if (!dragging) { v.performClick(); toggle() }
                true
            }
            else -> false
        }
    }

    // ═══════════════════ 辅助方法 ═══════════════════

    private fun tv(t: String, s: Float, c: Int) = TextView(this).apply {
        text = t; textSize = s; setTextColor(c)
    }

    private fun actBtn(label: String, action: () -> Unit) = TextView(this).apply {
        text = label; textSize = 13f
        setTextColor(Color.parseColor("#80DEEA"))
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(8), dp(16), dp(8))
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#18FFFFFF")); cornerRadius = dp(14).toFloat()
        }
        setOnClickListener { action() }
    }

    private fun chip(label: String, action: () -> Unit) = TextView(this).apply {
        text = label; textSize = 11f
        setTextColor(Color.parseColor("#80DEEA"))
        gravity = Gravity.CENTER
        setPadding(dp(7), dp(5), dp(7), dp(5))
        layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(3) }
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#1800E5FF")); cornerRadius = dp(5).toFloat()
        }
        setOnClickListener { action() }
    }

    private fun alphaColor(color: Int, alpha: Int): Int {
        return android.graphics.Color.argb(
            alpha.coerceIn(0, 255),
            android.graphics.Color.red(color),
            android.graphics.Color.green(color),
            android.graphics.Color.blue(color)
        )
    }

    private fun createNotifChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(
                    NotificationChannel("fw", "AI助手", NotificationManager.IMPORTANCE_LOW)
                        .apply { setShowBadge(false) })
    }

    private fun makeNotif() = NotificationCompat.Builder(this, "fw")
        .setContentTitle("AI回复助手运行中")
        .setContentText("抖音有新评论时会自动显示回复")
        .setSmallIcon(android.R.drawable.ic_menu_edit)
        .setOngoing(true)
        .setContentIntent(PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .build()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
}
