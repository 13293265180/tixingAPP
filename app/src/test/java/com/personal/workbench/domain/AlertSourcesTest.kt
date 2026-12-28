package com.personal.workbench.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertSourcesTest {

    @Test
    fun `QQ与微信包名都是监听来源`() {
        assertTrue(AlertSources.isWatched(AlertSources.QQ_PACKAGE))
        assertTrue(AlertSources.isWatched(AlertSources.WECHAT_PACKAGE))
        assertFalse(AlertSources.isWatched("com.tencent.mobileqqi"))
        assertFalse(AlertSources.isWatched("com.android.systemui"))
        assertFalse(AlertSources.isWatched(null))
    }

    @Test
    fun `包名映射到来源标识`() {
        assertEquals(AlertSources.QQ, AlertSources.fromPackage(AlertSources.QQ_PACKAGE))
        assertEquals(AlertSources.WECHAT, AlertSources.fromPackage(AlertSources.WECHAT_PACKAGE))
        assertNull(AlertSources.fromPackage("com.example.other"))
        assertNull(AlertSources.fromPackage(null))
    }

    @Test
    fun `来源标签与命中记录前缀`() {
        assertEquals("QQ 提醒", AlertSources.label(AlertSources.QQ))
        assertEquals("微信提醒", AlertSources.label(AlertSources.WECHAT))
        assertEquals("[QQ] ", AlertSources.prefix(AlertSources.QQ))
        assertEquals("[微信] ", AlertSources.prefix(AlertSources.WECHAT))
        assertEquals("QQ 提醒", AlertSources.label(null))
    }
}
