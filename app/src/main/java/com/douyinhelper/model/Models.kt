package com.douyinhelper.model

data class Comment(
    val id: Long = System.currentTimeMillis(),
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class AiReply(
    val commentText: String,
    val replyText: String,
    val source: ReplySource,
    val timestamp: Long = System.currentTimeMillis()
)

enum class ReplySource { AI, KEYWORD, TEMPLATE }

data class ReplyTemplate(
    val id: String,
    val icon: String,
    val title: String,
    val replyText: String
)
