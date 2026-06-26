package com.douyinhelper.engine

import com.douyinhelper.data.SensitiveWords
import com.douyinhelper.model.AiReply
import com.douyinhelper.model.Comment
import com.douyinhelper.model.ReplySource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AiReplyEngine(
    private val aiClient: AiClient? = null,
    private val library: com.douyinhelper.data.ReplyLibrary = com.douyinhelper.data.ReplyLibrary
) {

    private val _latestReply = MutableStateFlow<AiReply?>(null)
    val latestReply: StateFlow<AiReply?> = _latestReply.asStateFlow()

    companion object {
        val KEYWORDS: Map<String, String> = mapOf(
            "多少钱" to "每个孩子情况不一样哈，费用得看了才知道。有空来金象城坐坐，我给孩子做个测评，再给具体方案~",
            "价格" to "这个不好一口报哈。得看孩子几年级、哪科弱，来店里我帮你分析一下再定~",
            "地址" to "桥北金象城，好找得很，停车也方便，导航直接搜金象城就到啦~",
            "在哪" to "就桥北金象城！交通方便，到了找我就行~",
            "报名" to "不用急着报名哈，先带孩子来金象城看看，做个免费测评，觉得合适再说~",
            "几年级" to "5到9年级都有的，语数英物化全科。小班一对一都行，看孩子适合哪种~",
            "试听" to "可以呀！带孩子来金象城体验一下，看看我们老师上课他喜不喜欢~",
            "效果" to "说再多不如来看看哈。每个孩子情况不一样，来店里我给孩子做个测评，心里就有数了~",
            "上课时间" to "灵活得很，周中周末都行，根据你和孩子的时间来排。来店里咱细聊~",
            "怎么学" to "每个孩子底子不同嘛，得先看看情况。来金象城做个免费测评，我帮你定个靠谱计划~",
        )
    }

    suspend fun reply(comment: Comment): AiReply {
        // 第1层：关键词秒回
        val text = comment.text.lowercase().trim()
        for ((kw, reply) in KEYWORDS) {
            if (text.contains(kw.lowercase())) {
                return finish(AiReply(comment.text, SensitiveWords.quickFilter(reply), ReplySource.KEYWORD))
            }
        }
        // 第2层：AI 生成
        if (aiClient != null) {
            // 从话术库匹配相关范例
            val examples = library.formatExamples(comment.text)
            val prompt = """
直播间有个家长问："${comment.text}"

你是金象城开补习班8年的王老师。回他一句话。

${examples}

要求：
- 先接住话头，表示理解
- 短句，每句不超过15字
- 大白话，像邻居唠嗑
- 自然地提金象城，别硬推
- 20-50字，别啰嗦
- 模仿范例的自然风格
- 直接输出回复
""".trimIndent()
            val result = aiClient.chat(prompt, maxTokens = 150, temperature = 0.7)
            if (result.isSuccess) {
                return finish(AiReply(comment.text, SensitiveWords.quickFilter(result.getOrDefault("")), ReplySource.AI))
            }
        }
        // 第3层：兜底
        return finish(AiReply(comment.text, "谢谢这位家长哈～想多了解的话，来桥北金象城找我当面聊，给孩子做个免费测评~", ReplySource.TEMPLATE))
    }

    fun templateReply(tpl: com.douyinhelper.model.ReplyTemplate): AiReply {
        return finish(AiReply(tpl.title, SensitiveWords.quickFilter(tpl.replyText), ReplySource.TEMPLATE))
    }

    private fun finish(reply: AiReply): AiReply {
        _latestReply.value = reply
        return reply
    }
}
