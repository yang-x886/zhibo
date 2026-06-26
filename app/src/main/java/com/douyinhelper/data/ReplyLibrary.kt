package com.douyinhelper.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream
import kotlin.random.Random

/**
 * 话术库 — 分类检索 + 随机抽取
 *
 * 评论 → 关键词匹配分类 → 随机抽取范例 → 注入 Prompt → AI 生成
 */
object ReplyLibrary {

    // 分类 → 话术列表
    private val library = mutableMapOf<String, MutableList<String>>()

    // 关键词 → 分类映射
    private val keywords = mapOf(
        // 价格
        "多少钱" to "price", "价格" to "price", "费用" to "price", "收费" to "price",
        "怎么收" to "price", "学费" to "price", "贵" to "price", "便宜" to "price",
        "优惠" to "price", "划算" to "price", "价" to "price",
        // 地址
        "地址" to "address", "在哪" to "address", "哪里" to "address",
        "位置" to "address", "怎么去" to "address", "哪里" to "address",
        "怎么走" to "address", "好找" to "address", "停车" to "address",
        "几楼" to "address", "三楼" to "address",
        // 效果
        "效果" to "effect", "有用" to "effect", "管用" to "effect",
        "提分" to "effect", "进步" to "effect", "变化" to "effect",
        "真的" to "effect", "靠谱" to "effect", "吹牛" to "effect",
        "骗" to "effect", "真的假的" to "effect", "行不行" to "effect",
        // 科目/年级
        "几年级" to "grade", "年级" to "grade", "科目" to "grade",
        "英语" to "grade", "数学" to "grade", "语文" to "grade",
        "物理" to "grade", "化学" to "grade", "全科" to "grade",
        "初中" to "grade", "小学" to "grade", "基础" to "grade",
        // 试听/报名
        "试听" to "trial", "体验" to "trial", "报名" to "trial",
        "怎么报" to "trial", "流程" to "trial", "怎么上课" to "trial",
        // 师资
        "老师" to "teacher", "谁教" to "teacher", "资格" to "teacher",
        "经验" to "teacher", "名师" to "teacher",
        // 时间
        "时间" to "schedule", "几点" to "schedule", "周末" to "schedule",
        "什么时候" to "schedule", "怎么安排" to "schedule",
        // 互动
        "欢迎" to "greeting", "来了" to "greeting", "关注" to "greeting",
        "谢谢" to "greeting", "感谢" to "greeting", "哈喽" to "greeting",
    )

    /** 根据评论内容匹配最相关的话术范例 */
    fun match(comment: String, count: Int = 3): List<String> {
        val text = comment.lowercase().trim()
        // 1. 关键词匹配分类
        val matchedCategories = mutableSetOf<String>()
        for ((kw, cat) in keywords) {
            if (text.contains(kw.lowercase())) {
                matchedCategories.add(cat)
            }
        }
        // 2. 没匹配到 → 用默认兜底分类
        if (matchedCategories.isEmpty()) {
            matchedCategories.add("greeting")
        }
        // 3. 从匹配的分类中随机抽取范例
        val candidates = mutableListOf<String>()
        for (cat in matchedCategories) {
            library[cat]?.let { candidates.addAll(it) }
        }
        if (candidates.isEmpty()) {
            library["greeting"]?.let { candidates.addAll(it) }
        }
        // 4. 随机抽取 count 条
        return if (candidates.size <= count) candidates
        else List(count) { candidates[Random.nextInt(candidates.size)] }.distinct()
    }

    /** 从 assets 加载话术库 JSON */
    fun load(context: Context) {
        if (library.isNotEmpty()) return
        try {
            val input = context.assets.open("reply_library.json.gz")
            val reader = BufferedReader(InputStreamReader(GZIPInputStream(input)))
            val json = reader.readText()
            reader.close()
            val obj = JSONObject(json)
            for (key in obj.keys()) {
                val arr = obj.getJSONArray(key)
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    list.add(arr.getString(i))
                }
                library[key] = list
            }
        } catch (e: Exception) {
            // 内置默认话术
            loadDefaults()
        }
    }

    /** 获取匹配范例并格式化为 Prompt 片段 */
    fun formatExamples(comment: String): String {
        val examples = match(comment, 3)
        if (examples.isEmpty()) return ""
        return "参考以下回复风格：\n" + examples.joinToString("\n") { "例：$it" }
    }

    // ==== 内置默认话术（打包失败时的兜底）====

    private fun loadDefaults() {
        library.clear()
        library["price"] = mutableListOf(
            "每个孩子情况不一样哈，费用得当面看了才知道。有空来金象城坐坐，我给孩子做个免费测评~",
            "不好一口报价呢，得看孩子几年级、哪科弱，来店里我帮你分析分析~",
            "费用因人而异哈，带孩子来金象城，我免费给做个测评再定方案~",
        )
        library["address"] = mutableListOf(
            "桥北金象城！好找得很，导航直接搜金象城，到了找我就行~",
            "金象城三楼哈，电梯上来就能看到。你哪天方便？",
            "桥北金象城，停车方便，导航一搜就到~",
        )
        library["effect"] = mutableListOf(
            "效果我不吹牛哈。你带孩子来做个测评，对症下药才是关键~",
            "每个孩子底子不一样，我不敢保证什么。但我认真教，孩子认真学，肯定有进步~",
            "你来金象城看看就知道了，咱们教室墙上都是孩子的进步记录~",
        )
        library["grade"] = mutableListOf(
            "5到9年级都有的哈，语数英物化全科~",
            "小班和一对一都有，看你孩子适合哪种。来金象城我帮你分析~",
        )
        library["trial"] = mutableListOf(
            "可以试听！带孩子来金象城，看看老师上课他喜不喜欢~",
            "不用急着报名，先来做个测评，觉得合适再说~",
        )
        library["teacher"] = mutableListOf(
            "咱们老师都是实打实教了好多年的，经验丰富得很~",
            "每科都有专门的老师，不是一个人全教。来金象城我介绍给你认识~",
        )
        library["schedule"] = mutableListOf(
            "时间灵活，周中周末都行。来金象城咱们当面排~",
            "周末人多哈，提前跟我说，我给你留时间段~",
        )
        library["greeting"] = mutableListOf(
            "欢迎新来的家长哈～有问题打在公屏上~",
            "谢谢关注！有啥想问的直接说~",
            "哈喽哈喽，点个关注不迷路~",
        )
    }
}
