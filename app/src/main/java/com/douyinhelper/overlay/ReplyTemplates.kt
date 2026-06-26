package com.douyinhelper.overlay

import com.douyinhelper.model.ReplyTemplate

/**
 * 常用回复模板管理
 *
 * 预设直播间最常被问到的几类问题的回复模板。
 * 点一下复制到剪贴板，在抖音粘贴发送即可。
 * 用户可以在设置中自定义模板内容。
 */
object ReplyTemplates {

    /** 默认模板列表 */
    val defaults: List<ReplyTemplate> = listOf(
        ReplyTemplate(
            id = "price",
            icon = "💰",
            title = "价格咨询",
            replyText = "每个孩子情况不同，费用是根据年级和科目来定制的。建议到店了解后给您具体方案，地址在南京桥北金象城~"
        ),
        ReplyTemplate(
            id = "address",
            icon = "📍",
            title = "地址在哪",
            replyText = "我们在南京桥北金象城，交通很方便，停车也方便。导航直接搜金象城就能到~"
        ),
        ReplyTemplate(
            id = "signup",
            icon = "📝",
            title = "怎么报名",
            replyText = "想了解的家长可以先关注我，或者直接来金象城找老师当面聊，做个免费测评，看看孩子适合什么方案~"
        ),
        ReplyTemplate(
            id = "grade",
            icon = "🎒",
            title = "几年级适合",
            replyText = "我们覆盖5到9年级，小学初中都有。语文数学英语物理化学全科辅导，小班和一对一都有~"
        ),
        ReplyTemplate(
            id = "effect",
            icon = "📈",
            title = "效果怎么样",
            replyText = "每个孩子基础不一样，我们看重的是学习习惯和能力的培养。建议带孩子来店里做个免费测评，老师会给出具体的建议~"
        ),
        ReplyTemplate(
            id = "trial",
            icon = "🎁",
            title = "有试听课吗",
            replyText = "可以带孩子来金象城体验一下，看看我们老师的教学风格适不适合孩子。到店也可以看看我们的教材和讲义~"
        ),
        ReplyTemplate(
            id = "schedule",
            icon = "📅",
            title = "上课时间",
            replyText = "时间很灵活，周中周末都有，根据孩子的空余时间来安排。具体可以到店后跟老师沟通~"
        ),
        ReplyTemplate(
            id = "thanks",
            icon = "❤️",
            title = "感谢关注",
            replyText = "谢谢关注！觉得有用的话点个赞，方便以后找到我。想了解更多可以来金象城找老师当面聊~"
        ),
    )

    /**
     * 加载模板（从 SharedPreferences 合并自定义模板）
     * @param savedJson 用户在设置中保存的自定义模板 JSON
     * @return 合并后的模板列表
     */
    fun load(savedJson: String?): List<ReplyTemplate> {
        if (savedJson.isNullOrBlank()) return defaults
        return try {
            val gson = com.google.gson.Gson()
            val custom = gson.fromJson(savedJson, Array<ReplyTemplate>::class.java).toList()
            if (custom.isEmpty()) defaults else custom
        } catch (_: Exception) {
            defaults
        }
    }

    /** 将模板列表序列化为 JSON 用于存储 */
    fun toJson(templates: List<ReplyTemplate>): String {
        return com.google.gson.Gson().toJson(templates)
    }
}
