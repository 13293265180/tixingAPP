package com.personal.workbench.domain

import com.personal.workbench.data.WhitelistEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderMatcherTest {

    private val entries = listOf(
        WhitelistEntryEntity(id = 1, keyword = "老妈", type = "friend"),
        WhitelistEntryEntity(id = 2, keyword = "项目组群", type = "group"),
        WhitelistEntryEntity(id = 3, keyword = "已停用的人", enabled = false),
        WhitelistEntryEntity(id = 4, keyword = "  ", type = "friend"),
        WhitelistEntryEntity(id = 5, keyword = "Boss", type = "friend")
    )

    @Test
    fun `标题包含联系人关键词时命中`() {
        val hit = ReminderMatcher.match("老妈", null, entries)
        assertEquals(1L, hit?.id)
    }

    @Test
    fun `群通知带未读条数后缀也能命中`() {
        val hit = ReminderMatcher.match("项目组群 (3条新消息)", null, entries)
        assertEquals(2L, hit?.id)
    }

    @Test
    fun `非白名单来源不命中`() {
        assertNull(ReminderMatcher.match("快递员", "你的快递到了", entries))
    }

    @Test
    fun `匹配忽略大小写`() {
        val hit = ReminderMatcher.match("BOSS", null, entries)
        assertEquals(5L, hit?.id)
    }

    @Test
    fun `停用条目与空关键词不参与匹配`() {
        assertNull(ReminderMatcher.match("已停用的人", null, entries))
        assertNull(ReminderMatcher.match("任意标题", null, listOf(entries[3])))
    }

    @Test
    fun `标题为通用QQ时退回用正文发送者匹配`() {
        val hit = ReminderMatcher.match("QQ", "老妈: 吃饭了吗", entries)
        assertEquals(1L, hit?.id)
    }

    @Test
    fun `通用标题正文也无法匹配时返回空`() {
        assertNull(ReminderMatcher.match("QQ", "陌生人: 在吗", entries))
    }

    @Test
    fun `空白名单时不命中`() {
        assertNull(ReminderMatcher.match("老妈", null, emptyList()))
    }

    @Test
    fun `标题为null时仍能使用正文前缀`() {
        val hit = ReminderMatcher.match(null, "项目组群：今晚开会", entries)
        assertEquals(2L, hit?.id)
    }

    @Test
    fun `微信通用标题退回用正文发送者匹配`() {
        val hit = ReminderMatcher.match("微信", "老妈: 记得吃药", entries)
        assertEquals(1L, hit?.id)
    }

    @Test
    fun `微信通用标题带未读标记与中文冒号也能命中`() {
        assertEquals(1L, ReminderMatcher.match("微信", "[2条] 老妈：在吗", entries)?.id)
        assertEquals(2L, ReminderMatcher.match("微信消息", "项目组群 (3条新消息)", entries)?.id)
    }

    @Test
    fun `微信联系人与群名直接作为标题时命中`() {
        assertEquals(1L, ReminderMatcher.match("老妈", "在吗", entries)?.id)
        assertEquals(2L, ReminderMatcher.match("项目组群", "张三: 收到", entries)?.id)
    }

    @Test
    fun `MessagingStyle多个候选标题任一命中即可`() {
        assertEquals(1L, ReminderMatcher.match(listOf("微信", "老妈"), "在吗", entries)?.id)
        assertEquals(2L, ReminderMatcher.match(listOf("微信", "子标题", "项目组群 (2条)"), "收到", entries)?.id)
    }

    @Test
    fun `候选标题都是通用名时才退回正文发送者`() {
        assertEquals(1L, ReminderMatcher.match(listOf("微信", "微信消息"), "老妈: 在吗", entries)?.id)
        assertNull(ReminderMatcher.match(listOf("微信", "微信消息"), "陌生人: 在吗", entries))
    }
}
