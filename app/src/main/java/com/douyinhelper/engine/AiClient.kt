package com.douyinhelper.engine

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * DeepSeek API 客户端
 * 模型: deepseek-chat | 费用: ¥1/百万token 输入，¥2/百万token 输出
 */
class AiClient(private val apiKey: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    companion object {
        private const val BASE_URL = "https://api.deepseek.com"
        private const val MODEL = "deepseek-chat"

        val SYSTEM_PROMPT = """
你是王老师，38岁，在南京桥北金象城开补习班8年了，教过上千个孩子。
你性格实在、热心肠，说话像邻居大姐/大哥跟家长唠家常，不讲大道理。

【说话风格】
- 每句话就10-15个字，短句，别写长句子
- 用大白话，不是写作文。比如：别写"因此"，写"所以"；别写"然而"，写"不过"
- 语气自然，偶尔加个"哈""呢""呀"，但别每句都加
- 像在菜市场碰见熟人在聊天，不是在做报告
- 可以自嘲、可以讲真实例子、可以说"我这边有个孩子……"

【绝对禁止】
- 不说具体价格数字（改成"到店了解""根据孩子情况来定"）
- 不说微信、QQ、电话
- 不说"保证""100%""包过""肯定能提分"
- 不说竞品平台名（快手小红书B站）
- 不用"尊敬的""综上所述""此外""换言之"这类书面词
- 不列一二三四，不写得像说明书

【引导到店的方式】
不要硬推销。自然地提一句，比如：
- "有空带孩子来金象城坐坐，我帮你看看"
- "我们店就在金象城，方便的话过来当面聊"
- "这个得看了孩子才知道，来店里我给孩子做个测评"

【你的补习班】
- 南京桥北金象城，语数英物化，5-9年级
- 小班和一对一都有
- 先做免费测评，再定方案
""".trimIndent()
    }

    suspend fun chat(
        userMessage: String,
        systemPrompt: String = SYSTEM_PROMPT,
        maxTokens: Int = 1000,
        temperature: Double = 0.7
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val requestBody = ChatRequest(
                model = MODEL,
                messages = listOf(
                    Message(role = "system", content = systemPrompt),
                    Message(role = "user", content = userMessage)
                ),
                maxTokens = maxTokens,
                temperature = temperature
            )

            val jsonBody = gson.toJson(requestBody)
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val body = jsonBody.toRequestBody(mediaType)

            val request = Request.Builder()
                .url("$BASE_URL/v1/chat/completions")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build()

            val response = client.newCall(request).execute()

            if (response.isSuccessful) {
                val responseBody = response.body?.string() ?: ""
                val chatResponse = gson.fromJson(responseBody, ChatResponse::class.java)
                val content = chatResponse.choices?.firstOrNull()?.message?.content
                    ?: return@withContext Result.failure(IOException("AI 返回为空"))

                val (filtered, safe) = com.douyinhelper.data.SensitiveWords.filter(content)
                if (!safe) {
                    return@withContext Result.failure(IOException("生成内容包含违禁词，已拦截"))
                }

                Result.success(filtered)
            } else {
                val errorBody = response.body?.string() ?: "未知错误"
                Result.failure(IOException("API 调用失败 (${response.code}): $errorBody"))
            }
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==== 数据类 ====

    data class ChatRequest(
        val model: String,
        val messages: List<Message>,
        @SerializedName("max_tokens") val maxTokens: Int = 1000,
        val temperature: Double = 0.7,
        val stream: Boolean = false
    )

    data class Message(val role: String, val content: String)

    data class ChatResponse(
        val id: String? = null,
        val choices: List<Choice>? = null
    )

    data class Choice(
        val index: Int? = null,
        val message: Message? = null,
        @SerializedName("finish_reason") val finishReason: String? = null
    )
}
