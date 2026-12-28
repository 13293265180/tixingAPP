package com.personal.workbench.domain

/**
 * 提醒监听的来源应用。
 * 只读取通知的标题 / 正文前缀用于白名单匹配，不读取聊天内容，也不区分 QQ 与微信的白名单。
 */
object AlertSources {
    const val QQ = "qq"
    const val WECHAT = "wechat"

    const val QQ_PACKAGE = "com.tencent.mobileqq"
    const val WECHAT_PACKAGE = "com.tencent.mm"

    val packages = setOf(QQ_PACKAGE, WECHAT_PACKAGE)

    /** 是否是需要处理的消息通知来源 */
    fun isWatched(packageName: String?): Boolean = packageName != null && packageName in packages

    /** 包名 → 来源标识；非监听来源返回 null */
    fun fromPackage(packageName: String?): String? = when (packageName) {
        QQ_PACKAGE -> QQ
        WECHAT_PACKAGE -> WECHAT
        else -> null
    }

    /** 通知与提示条上展示的来源名称 */
    fun label(source: String?): String = when (source) {
        WECHAT -> "微信提醒"
        else -> "QQ 提醒"
    }

    /** 命中记录里的来源前缀，便于区分是 QQ 还是微信来的 */
    fun prefix(source: String?): String = when (source) {
        WECHAT -> "[微信] "
        else -> "[QQ] "
    }
}
