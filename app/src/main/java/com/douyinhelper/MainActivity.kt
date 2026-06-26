package com.douyinhelper

import android.content.*
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.douyinhelper.accessibility.DouyinAccessibilityService
import com.douyinhelper.data.PrefsManager
import com.douyinhelper.data.SensitiveWords
import com.douyinhelper.engine.AiClient
import com.douyinhelper.engine.AiReplyEngine
import com.douyinhelper.model.Comment
import com.douyinhelper.overlay.FloatingWindowService
import com.douyinhelper.overlay.ReplyTemplates
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = PrefsManager(this)

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()

            var apiKey by remember { mutableStateOf(prefs.apiKey) }
            var isRunning by remember { mutableStateOf(FloatingWindowService.isRunning) }
            var statusText by remember { mutableStateOf("") }

            val aiClient = remember(apiKey) { if (apiKey.isNotBlank()) AiClient(apiKey) else null }
            val engine = remember(aiClient) { AiReplyEngine(aiClient) }

            // 检查权限
            val a11yOk = remember { mutableStateOf(checkA11y()) }
            val overlayOk = remember { mutableStateOf(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(context) else true
            ) }
            LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(2000); a11yOk.value = checkA11y(); overlayOk.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(context) else true } }

            // 评论监听
            DisposableEffect(context) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(c: Context?, i: Intent?) {
                        val text = i?.getStringExtra(DouyinAccessibilityService.EXTRA_COMMENT_TEXT) ?: return
                        scope.launch {
                            val reply = engine.reply(Comment(text = text))
                            val intent = Intent(FloatingWindowService.ACTION_SHOW_REPLY).apply {
                                putExtra(FloatingWindowService.EXTRA_COMMENT, reply.commentText)
                                putExtra(FloatingWindowService.EXTRA_REPLY, reply.replyText)
                                putExtra(FloatingWindowService.EXTRA_SOURCE, reply.source.name)
                                setPackage(packageName)
                            }
                            sendBroadcast(intent)
                        }
                    }
                }
                val filter = IntentFilter(DouyinAccessibilityService.ACTION_NEW_COMMENT)
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                onDispose { try { context.unregisterReceiver(receiver) } catch (_: Exception) {} }
            }

            // 快捷模板点击监听
            DisposableEffect(context) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(c: Context?, i: Intent?) {
                        val tplId = i?.getStringExtra("template_id") ?: return
                        val tpl = ReplyTemplates.load(prefs.replyTemplatesJson).find { it.id == tplId } ?: return
                        val reply = engine.templateReply(tpl)
                        val intent = Intent(FloatingWindowService.ACTION_SHOW_REPLY).apply {
                            putExtra(FloatingWindowService.EXTRA_COMMENT, reply.commentText)
                            putExtra(FloatingWindowService.EXTRA_REPLY, reply.replyText)
                            putExtra(FloatingWindowService.EXTRA_SOURCE, reply.source.name)
                            setPackage(packageName)
                        }
                        sendBroadcast(intent)
                    }
                }
                context.registerReceiver(receiver, IntentFilter("com.douyinhelper.TEMPLATE_CLICK"), Context.RECEIVER_NOT_EXPORTED)
                onDispose { try { context.unregisterReceiver(receiver) } catch (_: Exception) {} }
            }

            // UI
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(
                    Modifier.fillMaxSize().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("🎙️ 直播AI回复助手", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))

                    // API Key
                    OutlinedTextField(value = apiKey, onValueChange = { apiKey = it; prefs.apiKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("DeepSeek API Key") }, singleLine = true)
                    Spacer(Modifier.height(12.dp))

                    // 权限状态
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)), shape = RoundedCornerShape(10.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (overlayOk.value) "✅" else "❌", fontSize = 16.sp)
                                Text(" 悬浮窗权限", fontSize = 14.sp, modifier = Modifier.weight(1f))
                                if (!overlayOk.value) TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) }) { Text("去开启") }
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (a11yOk.value) "✅" else "❌", fontSize = 16.sp)
                                Text(" 无障碍服务", fontSize = 14.sp, modifier = Modifier.weight(1f))
                                if (!a11yOk.value) TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("去开启") }
                            }
                        }
                    }
                    // 透明度调节
                    Text("悬浮窗透明度", fontSize = 13.sp, color = Color.Gray)
                    var alpha by remember { mutableIntStateOf(200) }
                    Slider(
                        value = alpha.toFloat(),
                        onValueChange = { alpha = it.toInt(); prefs.overlayAlpha = alpha },
                        valueRange = 80f..255f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))

                    // 开/关按钮
                    Button(
                        onClick = {
                            if (apiKey.isBlank()) { Toast.makeText(context, "请先填入API Key", Toast.LENGTH_SHORT).show(); return@Button }
                            if (!overlayOk.value) { Toast.makeText(context, "请先开启悬浮窗权限", Toast.LENGTH_SHORT).show(); return@Button }
                            if (!a11yOk.value) { Toast.makeText(context, "请先开启无障碍服务", Toast.LENGTH_SHORT).show(); return@Button }
                            if (isRunning) {
                                context.stopService(Intent(context, FloatingWindowService::class.java))
                                isRunning = false; statusText = "已停止"
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(Intent(context, FloatingWindowService::class.java))
                                else context.startService(Intent(context, FloatingWindowService::class.java))
                                isRunning = true; statusText = "运行中 — 切到抖音开播吧"
                            }
                        },
                        Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (isRunning) Color.Gray else Color(0xFFE53935)),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(if (isRunning) "⏹ 停止" else "🔴 开始", fontSize = 18.sp) }
                    Spacer(Modifier.height(8.dp))
                    if (statusText.isNotBlank()) Text(statusText, fontSize = 13.sp, color = Color.Gray)
                }
            }
        }
    }

    private fun checkA11y(): Boolean {
        val full = "$packageName/.accessibility.DouyinAccessibilityService"
        val alt = "$packageName/$packageName.accessibility.DouyinAccessibilityService"
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        android.util.Log.e("A11yCheck", "实际启用的服务: '$enabled'")
        android.util.Log.e("A11yCheck", "查找: '$full' 或 '$alt'")
        val ok = enabled.contains(full) || enabled.contains(alt)
        android.util.Log.e("A11yCheck", "结果: $ok")
        return ok
    }
}
