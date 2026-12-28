package com.personal.workbench.domain

import com.personal.workbench.data.WhitelistEntryEntity

/**
 * QQ / 微信通知白名单匹配。
 * 规则：通知标题包含关键词（忽略大小写）即命中；
 * 标题为通用名（如「QQ」「微信」）或为空时，退回用正文里的发送者名再匹配一次。
 * 只使用通知标题 / 正文前缀，不读取聊天内容。
 */
object ReminderMatcher {

    private val genericTitles = setOf(
        "qq", "qq消息", "qq 消息", "手机qq", "qq hd",
        "微信", "微信消息", "wechat"
    )

    fun match(title: String?, text: String?, entries: List<WhitelistEntryEntity>): WhitelistEntryEntity? =
        match(listOfNotNull(title), text, entries)

    /**
     * 微信 / QQ 的 MessagingStyle 通知可能把联系人名放在 EXTRA_TITLE、
     * EXTRA_CONVERSATION_TITLE 或 EXTRA_SUB_TEXT 里，因此允许一次传入多个候选标题，任一命中即可。
     */
    fun match(titles: List<String>, text: String?, entries: List<WhitelistEntryEntity>): WhitelistEntryEntity? {
        val enabled = entries.filter { it.enabled && it.keyword.isNotBlank() }
        if (enabled.isEmpty()) return null

        val cleanTitles = titles.map { it.trim() }.filter { it.isNotEmpty() }
        cleanTitles.forEach { matchIn(it, enabled)?.let { entry -> return entry } }

        // 所有标题都为空或都是通用应用名时，退回解析正文里的发送者名
        val allGeneric = cleanTitles.isEmpty() || cleanTitles.all { genericTitles.contains(it.lowercase()) }
        if (allGeneric) {
            senderOf(text)?.let { matchIn(it, enabled)?.let { entry -> return entry } }
        }
        return null
    }

    /**
     * 从通知正文里取发送者名：
     * - QQ 聚合通知：「张三: 消息内容」；
     * - 微信聚合通知：「张三: 内容」「群名 (2条新消息)」「[2条] 张三: 内容」。
     */
    private fun senderOf(text: String?): String? {
        val raw = text?.substringBefore('\n').orEmpty()
        val beforeColon = raw.substringBefore(':').substringBefore('：')
        return beforeColon
            .replace(Regex("^\\[[^]]*]\\s*"), "")
            .substringBefore('(').substringBefore('（')
            .trim()
            .takeIf { it.isNotBlank() }
    }

    private fun matchIn(source: String, entries: List<WhitelistEntryEntity>): WhitelistEntryEntity? {
        if (source.isBlank()) return null
        return entries.firstOrNull { source.contains(it.keyword.trim(), ignoreCase = true) }
    }
}
