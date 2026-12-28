package com.personal.workbench.backup

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import com.personal.workbench.data.AppSettings
import com.personal.workbench.data.DataRepository
import com.personal.workbench.data.DataSnapshot
import com.personal.workbench.data.SettingsStore

/** 备份文件结构，schemaVersion 用于后续兼容 */
data class BackupFile(
    val schemaVersion: Int = BackupManager.SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val appVersion: String = "1.0.0",
    val data: DataSnapshot = DataSnapshot(),
    val settings: AppSettings = AppSettings()
)

class BackupException(message: String) : Exception(message)

/**
 * 备份/恢复的纯逻辑层：快照 → JSON，JSON → 校验 → 覆盖。
 * 文件读写（SAF）在调用方完成，便于单元测试。
 */
class BackupManager(
    private val dataRepository: DataRepository,
    private val settingsStore: SettingsStore
) {
    private val gson = Gson()

    suspend fun exportJson(): String {
        val backup = BackupFile(
            data = dataRepository.snapshot(),
            settings = settingsStore.current()
        )
        return gson.toJson(backup)
    }

    suspend fun exportAndMark(): String {
        val json = exportJson()
        settingsStore.setLastBackupAt(System.currentTimeMillis())
        return json
    }

    /** 解析并校验；不合法抛 BackupException，不产生任何写入 */
    fun parse(json: String): BackupFile {
        // 先显式检查必需字段：Kotlin 默认参数会让 Gson 把 "{}" 伪装成合法备份
        val root = try {
            JsonParser.parseString(json)
        } catch (e: RuntimeException) {
            throw BackupException("备份文件损坏，无法解析")
        }
        if (root == null || !root.isJsonObject) throw BackupException("备份文件格式不正确")
        val obj = root.asJsonObject
        listOf("schemaVersion", "exportedAt", "appVersion", "data", "settings").forEach { key ->
            if (!obj.has(key)) throw BackupException("备份缺少必要字段：$key")
        }
        // 旧备份的 settings 不含响铃模式：补齐默认值，避免 Gson 反序列化出 null 字段
        obj.getAsJsonObject("settings")?.takeIf { !it.has("ringMode") }
            ?.addProperty("ringMode", "off")
        val normalized = obj.toString()
        val backup = try {
            gson.fromJson(normalized, BackupFile::class.java)
        } catch (e: JsonSyntaxException) {
            throw BackupException("备份文件损坏，无法解析")
        } catch (e: RuntimeException) {
            throw BackupException("备份文件格式不正确")
        }
        if (backup == null) throw BackupException("备份文件为空")
        if (backup.schemaVersion <= 0) throw BackupException("缺少数据版本号，不是有效的备份文件")
        if (backup.schemaVersion > SCHEMA_VERSION) {
            throw BackupException("备份来自更新版本（v${backup.schemaVersion}），当前版本无法恢复")
        }
        if (backup.exportedAt <= 0) throw BackupException("备份缺少导出时间，文件无效")
        if (backup.data == null || backup.settings == null) throw BackupException("备份内容不完整")
        val plans: List<com.personal.workbench.data.PlanEntity>? = backup.data.plans
        plans?.forEach {
            if (it.title.isBlank()) throw BackupException("备份中存在无标题的计划，文件无效")
            if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(it.date)) throw BackupException("备份中存在非法日期，文件无效")
        }
        val memos: List<com.personal.workbench.data.MemoEntity>? = backup.data.memos
        memos?.forEach {
            if (it.text.isBlank()) throw BackupException("备份中存在空备忘，文件无效")
        }
        return backup
    }

    /**
     * 恢复：先对当前数据做一次自动备份（由调用方落盘），再覆盖。
     * 返回恢复前的自动备份 JSON，调用方必须保存它。
     */
    suspend fun restore(
        backup: BackupFile,
        saveSafetyCopy: suspend (String) -> Unit = {}
    ): String {
        val safetyCopy = exportJson()
        // 必须先成功落盘自动备份，再覆盖数据；落盘失败则抛出，恢复中止
        saveSafetyCopy(safetyCopy)
        dataRepository.replaceAll(backup.data)
        settingsStore.replaceAll(backup.settings)
        return safetyCopy
    }

    suspend fun clearAll() {
        dataRepository.clearAll()
    }

    companion object {
        const val SCHEMA_VERSION = 1
    }
}
