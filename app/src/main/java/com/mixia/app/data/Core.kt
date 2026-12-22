package com.mixia.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

// ---------- 数据模型（记录内容为有序字段列表） ----------

/** 字段类型：账号/密码/链接/二次验证/文本/备注，自定义字段用文本改标签+保密开关 */
object FieldTypes {
    const val USERNAME = "username"
    const val PASSWORD = "password"
    const val URL = "url"
    const val TOTP = "totp"
    const val TEXT = "text"
    const val NOTE = "note"

    val all = listOf(USERNAME, PASSWORD, URL, TOTP, TEXT, NOTE)

    fun defaultLabel(type: String): String = when (type) {
        USERNAME -> "账号"; PASSWORD -> "密码"; URL -> "链接"; TOTP -> "二次验证"
        TEXT -> "文本"; NOTE -> "备注"; else -> "字段"
    }

    /** 未知类型归一为文本（标签与值保留） */
    fun normalize(type: String): String = if (type in all) type else TEXT

    fun defaultSecret(type: String): Boolean =
        type == PASSWORD || type == TOTP

    /** 本质保密：密码/二次验证永远保密，不给关闭开关，避免误关露明文。
     *  其余类型（账号/链接/备注/自定义）每字段可调，账号也可能需要保密。 */
    fun inherentSecret(type: String): Boolean =
        type == PASSWORD || type == TOTP

    /** 添加字段菜单：常用模板 + 自定义（TEXT 呈现为「自定义字段」，
     *  自己改名、保密开关调）。 */
    val addable = listOf(USERNAME, PASSWORD, URL, TOTP, NOTE, TEXT)
}

/**
 * 记录中的一个字段。账号、密码、链接、二次验证、手机号等全部统一为字段，
 * 在 fields 列表中的顺序即展示顺序，可任意拖拽排序，同类型可有多个。
 */
data class FieldItem(
    var id: String = UUID.randomUUID().toString(),
    var type: String = FieldTypes.TEXT,
    var label: String = "",
    var value: String = "",
    var secret: Boolean = false,
    // 仅 type=totp 时有效
    var totpDigits: Int = 6,
    var totpPeriod: Int = 30,
    var totpAlgorithm: String = "SHA1"
) {
    fun displayLabel(): String = label.ifBlank { FieldTypes.defaultLabel(type) }

    /** 切换保密状态：本质保密类型恒为保密，其余按开关 */
    fun withSecret(on: Boolean): FieldItem =
        if (FieldTypes.inherentSecret(type)) copy(secret = true)
        else copy(secret = on)

    fun toJson() = JSONObject().apply {
        put("id", id); put("type", type); put("label", label); put("value", value)
        put("secret", secret)
        if (type == FieldTypes.TOTP) {
            put("totpDigits", totpDigits); put("totpPeriod", totpPeriod)
            put("totpAlgorithm", totpAlgorithm)
        }
    }

    companion object {
        fun of(type: String, label: String = "", value: String = "") = FieldItem(
            type = type,
            label = label.ifBlank { FieldTypes.defaultLabel(type) },
            value = value,
            secret = FieldTypes.defaultSecret(type)
        )

        fun fromJson(o: JSONObject): FieldItem {
            val type = FieldTypes.normalize(o.optString("type", FieldTypes.TEXT))
            val label = o.optString("label")
            return FieldItem(
                o.optString("id", UUID.randomUUID().toString()), type,
                label, o.optString("value"),
                // 本质保密类型强制 secret：导入数据写 false 也不能让密码/TOTP 露明文
                o.optBoolean("secret", FieldTypes.defaultSecret(type)) ||
                    FieldTypes.defaultSecret(type),
                o.optInt("totpDigits", 6), o.optInt("totpPeriod", 30),
                o.optString("totpAlgorithm", "SHA1")
            )
        }

        fun listToJson(fields: List<FieldItem>): JSONArray =
            JSONArray().apply { fields.forEach { put(it.toJson()) } }

        fun listFromJson(arr: JSONArray?): MutableList<FieldItem> {
            val out = mutableListOf<FieldItem>()
            if (arr != null) for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { out.add(fromJson(it)) }
            }
            return out
        }
    }
}

/** 分类图标：emoji 或 1-2 个文字，或自定义图片/矢量 */
object CategoryIcons {
    fun normalize(icon: String): String {
        val t = icon.trim()
        // 自定义图片/矢量图标：img:<base64> / svg:<base64>，原样保留
        if (t.startsWith("img:") || t.startsWith("svg:")) return t
        return t.ifBlank { "🏷️" }
    }
    fun isCustom(icon: String): Boolean =
        icon.startsWith("img:") || icon.startsWith("svg:")

    /** 分类名长度上限（UI 与导入清洗共用；超限在加载时截断并报告） */
    const val MAX_NAME_LENGTH = 30
    /** 自定义图片/矢量图标数据上限（字符数），超限导入降级、UI 明示 */
    const val MAX_CUSTOM_ICON_LENGTH = 200_000
    /** 自定义文字图标最多 2 个字形簇（emoji 组合序列算 1 个） */
    const val MAX_TEXT_ICON_GRAPHEMES = 2

    fun graphemeCount(text: String): Int {
        val it = java.text.BreakIterator.getCharacterInstance()
        it.setText(text)
        var n = 0
        while (it.next() != java.text.BreakIterator.DONE) n++
        return n
    }

    /** 自定义文字图标校验：合法返回 null，否则中文原因（不再超限静默不生效） */
    fun validateTextIcon(text: String): String? {
        val t = text.trim()
        if (t.isEmpty()) return "图标不能为空"
        if (isCustom(t)) return "请用上传按钮添加图片图标"
        if (graphemeCount(t) > MAX_TEXT_ICON_GRAPHEMES)
            return "图标最多 $MAX_TEXT_ICON_GRAPHEMES 个字或 emoji"
        return null
    }

    fun validateName(name: String): String? = when {
        name.isBlank() -> "分类名称不能为空"
        name.trim().length > MAX_NAME_LENGTH ->
            "分类名称最多 $MAX_NAME_LENGTH 个字"
        else -> null
    }
}

/** 分类：id 稳定不变，记录以 categoryId 引用；删除分类时记录归入未分类 */
data class Category(
    var id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var colorArgb: Long = 0xFF2F7CF6,
    var icon: String = "🏷️"
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("color", colorArgb); put("icon", icon)
    }
    companion object {
        fun fromJson(o: JSONObject) = Category(
            o.optString("id", UUID.randomUUID().toString()),
            o.optString("name"),
            o.optLong("color", 0xFF2F7CF6),
            CategoryIcons.normalize(o.optString("icon", "🏷️"))
        )

        /** 默认分类（固定 id，便于 CSV 按名称匹配与旧标签迁移） */
        fun defaults(): MutableList<Category> = mutableListOf(
            Category("cat_social", "社交", 0xFF2F7CF6, "👥"),
            Category("cat_finance", "金融", 0xFF3DD68C, "🏦"),
            Category("cat_shopping", "购物", 0xFFFFB74D, "🛍️"),
            Category("cat_work", "工作", 0xFF8B7CF6, "💼"),
            Category("cat_entertainment", "娱乐", 0xFFFF6B9D, "🎮"),
            Category("cat_other", "其他", 0xFF9A9AA3, "🏷️")
        )
    }
}

enum class ExpiryState { NONE, OK, EXPIRING, EXPIRED }

/** 每条记录最多保留的历史版本数，超出自动淘汰最旧 */
const val HISTORY_LIMIT = 20

/**
 * 记录的一个历史版本：某次修改保存前的完整状态（标题/分类/过期/全部字段）。
 * 随保险箱加密存储；明文 CSV 导出不带历史。
 */
data class RecordHistoryEntry(
    var id: String = UUID.randomUUID().toString(),
    /** 该版本被新内容取代（即历史产生）的时间 */
    var savedAt: Long = System.currentTimeMillis(),
    var title: String = "",
    var favorite: Boolean = false,
    var categoryId: String = "",
    var expiresAt: Long = 0,
    var remindDaysBefore: Int = 3,
    var fields: MutableList<FieldItem> = mutableListOf()
) {
    fun deepCopy() = copy(fields = fields.map { it.copy() }.toMutableList())

    fun toJson() = JSONObject().apply {
        put("id", id); put("savedAt", savedAt); put("title", title)
        put("favorite", favorite); put("categoryId", categoryId)
        put("expiresAt", expiresAt); put("remindDaysBefore", remindDaysBefore)
        put("fields", FieldItem.listToJson(fields))
    }

    /** 内容是否与另一快照相同（不看 id/时间） */
    fun sameContentAs(other: RecordHistoryEntry): Boolean =
        title == other.title && favorite == other.favorite &&
            categoryId == other.categoryId && expiresAt == other.expiresAt &&
            remindDaysBefore == other.remindDaysBefore && fields == other.fields

    /**
     * 变更摘要：从本版本（旧）到 [newer]（新）改了什么。
     * 只报字段名，不报值，避免在列表里露明文。
     */
    fun changeSummaryTo(newer: RecordHistoryEntry): String {
        val parts = mutableListOf<String>()
        if (title != newer.title) parts.add("标题修改")
        if (categoryId != newer.categoryId) parts.add("分类修改")
        if (expiresAt != newer.expiresAt || remindDaysBefore != newer.remindDaysBefore)
            parts.add("过期时间修改")
        if (favorite != newer.favorite) parts.add("收藏变更")
        val oldById = fields.associateBy { it.id }
        val newById = newer.fields.associateBy { it.id }
        newer.fields.forEach { f ->
            val old = oldById[f.id]
            when {
                old == null -> parts.add("新增「${f.displayLabel()}」")
                old != f -> parts.add("修改「${f.displayLabel()}」")
            }
        }
        fields.forEach { f ->
            if (f.id !in newById) parts.add("删除「${f.displayLabel()}」")
        }
        if (parts.isEmpty() &&
            fields.map { it.id } != newer.fields.map { it.id })
            parts.add("字段顺序调整")
        return if (parts.isEmpty()) "无内容变化" else parts.joinToString("、")
    }

    companion object {
        fun fromJson(o: JSONObject) = RecordHistoryEntry(
            id = o.optString("id", UUID.randomUUID().toString()),
            savedAt = o.optLong("savedAt"),
            title = o.optString("title"),
            favorite = o.optBoolean("favorite"),
            categoryId = o.optString("categoryId"),
            expiresAt = o.optLong("expiresAt"),
            remindDaysBefore = o.optInt("remindDaysBefore", 3),
            fields = FieldItem.listFromJson(o.optJSONArray("fields"))
        )

        fun listToJson(list: List<RecordHistoryEntry>): JSONArray =
            JSONArray().apply { list.forEach { put(it.toJson()) } }

        fun listFromJson(arr: JSONArray?): MutableList<RecordHistoryEntry> {
            val out = mutableListOf<RecordHistoryEntry>()
            if (arr != null) for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { out.add(fromJson(it)) }
            }
            // 上限与排序在 VaultData 加载清洗时统一处理，避免未排序先截断丢最新
            return out
        }
    }
}

data class VaultRecord(
    var id: String = UUID.randomUUID().toString(),
    var title: String = "",
    var favorite: Boolean = false,
    /** 所属分类 id，空串 = 未分类 */
    var categoryId: String = "",
    /** 过期时间（epoch 毫秒），0 = 无过期 */
    var expiresAt: Long = 0,
    /** 提前提醒天数 */
    var remindDaysBefore: Int = 3,
    var updatedAt: Long = System.currentTimeMillis(),
    /** 创建时间（旧数据迁移时以 updatedAt 代替） */
    var createdAt: Long = System.currentTimeMillis(),
    /** 最近复制/使用时间，用于最近使用置顶 */
    var lastUsedAt: Long = 0,
    /** 移入回收站时间，0 = 未删除；超过 30 天自动彻底清理 */
    var deletedAt: Long = 0,
    /** 归档时间，0 = 未归档。归档记录仍在 records 里（老版本打开只会
     *  显示出来、不丢数据），新版主列表/搜索/首页/安全检查/提醒都排除它，
     *  只在密码库「归档」分区查看。 */
    var archivedAt: Long = 0,
    /** 密码最近一次变更时间（安全检查「老旧密码」口径）；
     *  旧数据无此字段时以 updatedAt 代替，见 fromJson。 */
    var passwordChangedAt: Long = 0,
    /** 有序字段列表：账号/密码/链接/二次验证/… 全部在此，顺序即展示顺序 */
    var fields: MutableList<FieldItem> = mutableListOf(),
    /** 历史版本（旧→新排列），最多 [HISTORY_LIMIT] 条 */
    var history: MutableList<RecordHistoryEntry> = mutableListOf()
) {
    /** 当前状态的快照（深拷贝字段） */
    fun snapshot(now: Long = System.currentTimeMillis()) = RecordHistoryEntry(
        savedAt = now, title = title, favorite = favorite,
        categoryId = categoryId, expiresAt = expiresAt,
        remindDaysBefore = remindDaysBefore,
        fields = fields.map { it.copy() }.toMutableList()
    )

    /** 追加一条历史并淘汰最旧，超过上限只留最近 [HISTORY_LIMIT] 条 */
    fun pushHistory(entry: RecordHistoryEntry) {
        history.add(entry)
        while (history.size > HISTORY_LIMIT) history.removeAt(0)
    }

    fun deleteHistory(entryId: String): Boolean =
        history.removeAll { it.id == entryId }

    /**
     * 恢复到某历史版本：恢复前当前状态先入历史（[keepCurrent] 为真时），
     * 这样恢复错了还能再回来。历史条目本身保留不删。
     */
    fun restoreHistory(entryId: String, keepCurrent: Boolean = true,
                       now: Long = System.currentTimeMillis()): Boolean {
        val entry = history.firstOrNull { it.id == entryId } ?: return false
        if (keepCurrent && !snapshot(now).sameContentAs(entry)) {
            pushHistory(snapshot(now))
        }
        title = entry.title; favorite = entry.favorite
        categoryId = entry.categoryId; expiresAt = entry.expiresAt
        remindDaysBefore = entry.remindDaysBefore
        fields = entry.fields.map { it.copy() }.toMutableList()
        updatedAt = now
        return true
    }

    fun fieldsOf(type: String): List<FieldItem> = fields.filter { it.type == type }
    fun firstField(type: String): FieldItem? =
        fields.firstOrNull { it.type == type && it.value.isNotBlank() }
            ?: fields.firstOrNull { it.type == type }

    /** 字段值是否保密：secret 标志或本质保密类型（密码/二次验证）任一成立即保密，
     *  导入数据把 secret 写成 false 也不能让密码进副标题/搜索结果 */
    fun isSecretField(f: FieldItem): Boolean = f.secret ||
        f.type == FieldTypes.PASSWORD || f.type == FieldTypes.TOTP

    /** 列表副标题：优先账号，其次链接/任意非保密字段（手机号等已是文本字段） */
    fun subtitle(): String {
        for (t in listOf(FieldTypes.USERNAME, FieldTypes.URL)) {
            firstField(t)?.takeIf { !isSecretField(it) && it.value.isNotBlank() }
                ?.let { return it.value }
        }
        return fields.firstOrNull { !isSecretField(it) && it.value.isNotBlank() }
            ?.value ?: ""
    }

    fun hasTotp(): Boolean = fields.any { it.type == FieldTypes.TOTP && it.value.isNotBlank() }
    fun passwordValues(): List<String> =
        fieldsOf(FieldTypes.PASSWORD).map { it.value }.filter { it.isNotBlank() }

    /**
     * 距过期剩余天数（按本地日历日算，与「今天/明天到期」口径一致）：
     * 今天到期=0，明天=1，昨天已过期=-1。无过期返回 null。
     */
    fun daysLeft(now: Long = System.currentTimeMillis()): Long? {
        if (expiresAt <= 0) return null
        fun startOfDay(ms: Long): Long {
            val cal = java.util.Calendar.getInstance()
            cal.timeInMillis = ms
            cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
            cal.set(java.util.Calendar.MINUTE, 0)
            cal.set(java.util.Calendar.SECOND, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
        val diffMs = startOfDay(expiresAt) - startOfDay(now)
        // 夏令时切换日不是整 24 小时，四舍五入到整天
        return Math.round(diffMs.toDouble() / (24.0 * 3600 * 1000))
    }

    fun expiryState(now: Long = System.currentTimeMillis()): ExpiryState {
        if (expiresAt <= 0) return ExpiryState.NONE
        if (now >= expiresAt) return ExpiryState.EXPIRED
        // 提前 N 天进入临期（按日历日）；「当天提醒」(0) 只在到期当天临期
        val days = daysLeft(now) ?: return ExpiryState.OK
        return if (days <= remindDaysBefore.coerceAtLeast(0))
            ExpiryState.EXPIRING else ExpiryState.OK
    }

    /**
     * 搜索匹配：标题、分类名、字段标签、非保密字段值（拼音由 UI 层补充）。
     * 保密字段值（密码/二次验证密钥/保密文本）默认不参与搜索，旁观者无法
     * 逐字试探；用户在搜索页手动打开「含保密字段」后才匹配（默认关）。
     */
    fun matchesQuery(query: String, categoryName: String = "",
                     includeSecretValues: Boolean = false): Boolean {
        if (query.isBlank()) return true
        val q = query.trim()
        return title.contains(q, true) || categoryName.contains(q, true) ||
            fields.any { f ->
                f.displayLabel().contains(q, true) ||
                    ((includeSecretValues || !isSecretField(f)) &&
                        f.value.contains(q, true))
            }
    }

    fun toJson() = JSONObject().apply {
        put("id", id); put("title", title); put("favorite", favorite)
        put("categoryId", categoryId); put("expiresAt", expiresAt)
        put("remindDaysBefore", remindDaysBefore)
        put("updatedAt", updatedAt); put("createdAt", createdAt)
        put("lastUsedAt", lastUsedAt); put("deletedAt", deletedAt)
        if (archivedAt > 0) put("archivedAt", archivedAt)
        if (passwordChangedAt > 0) put("passwordChangedAt", passwordChangedAt)
        put("fields", FieldItem.listToJson(fields))
        if (history.isNotEmpty())
            put("history", RecordHistoryEntry.listToJson(history))
    }

    fun deepCopy() = copy(
        fields = fields.map { it.copy() }.toMutableList(),
        history = history.map { it.deepCopy() }.toMutableList())

    companion object {
        fun newRecord(): VaultRecord = VaultRecord(fields = mutableListOf(
            FieldItem.of(FieldTypes.USERNAME),
            FieldItem.of(FieldTypes.PASSWORD)
        ))

        fun fromJson(o: JSONObject): VaultRecord {
            val rec = VaultRecord(
                id = o.optString("id", UUID.randomUUID().toString()),
                title = o.optString("title"),
                favorite = o.optBoolean("favorite"),
                categoryId = o.optString("categoryId"),
                expiresAt = o.optLong("expiresAt"),
                remindDaysBefore = o.optInt("remindDaysBefore", 3),
                updatedAt = o.optLong("updatedAt"),
                createdAt = o.optLong("createdAt", o.optLong("updatedAt")),
                lastUsedAt = o.optLong("lastUsedAt"),
                deletedAt = o.optLong("deletedAt"),
                archivedAt = o.optLong("archivedAt").coerceAtLeast(0),
                passwordChangedAt = o.optLong("passwordChangedAt")
                    .takeIf { it > 0 } ?: o.optLong("updatedAt")
            )
            val fieldsArr = o.optJSONArray("fields")
                ?: throw IllegalArgumentException("记录缺少 fields，数据格式不支持")
            rec.fields = FieldItem.listFromJson(fieldsArr)
            rec.history = RecordHistoryEntry.listFromJson(o.optJSONArray("history"))
            return rec
        }

    }
}

data class TotpEntry(
    var id: String = UUID.randomUUID().toString(),
    var issuer: String = "",
    var account: String = "",
    var secret: String = "",
    var digits: Int = 6,
    var period: Int = 30,
    var algorithm: String = "SHA1"
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("issuer", issuer); put("account", account); put("secret", secret)
        put("digits", digits); put("period", period); put("algorithm", algorithm)
    }
    companion object {
        fun fromJson(o: JSONObject) = TotpEntry(
            o.optString("id", UUID.randomUUID().toString()), o.optString("issuer"),
            o.optString("account"), o.optString("secret"), o.optInt("digits", 6),
            o.optInt("period", 30), o.optString("algorithm", "SHA1")
        )
    }
}

data class WebDavConfig(var url: String = "", var user: String = "", var pass: String = "")

/** 回收站保留天数 */
const val TRASH_RETENTION_DAYS = 30L

data class VaultData(
    val records: MutableList<VaultRecord> = mutableListOf(),
    /** 回收站：软删除的记录，保留 30 天 */
    val trash: MutableList<VaultRecord> = mutableListOf(),
    val totps: MutableList<TotpEntry> = mutableListOf(),
    var webdav: WebDavConfig = WebDavConfig(),
    val categories: MutableList<Category> = Category.defaults(),
    /** 库版本号：每次保存递增，WebDAV 备份/恢复时比对新旧防互相覆盖。
     *  缺失时为 0（未知版本，按需用户确认处理） */
    var rev: Long = 0,
    /** 最近一次保存时间（epoch 毫秒），与 rev 一起写进加密文件头供比对展示 */
    var revAt: Long = 0,
    /** 安全检查已忽略的问题键（"weak:<记录id>" 等，见 SecurityAudit）。
     *  随库加密保存； */
    val auditIgnores: MutableSet<String> = mutableSetOf(),
    /** 本次加载的清洗报告（不序列化）：坏记录/引用修正等不再静默发生，UI 必须提示 */
    var loadWarnings: MutableList<String> = mutableListOf()
) {
    /** 保存前递增版本号（单调递增，恢复旧备份后也不会倒退到比远端更小的值之外） */
    fun bumpRev(now: Long = System.currentTimeMillis()) {
        rev += 1
        revAt = now
    }
    /** 未归档记录：主列表/搜索/首页/安全检查/提醒的统一口径 */
    val activeRecords: List<VaultRecord>
        get() = records.filter { it.archivedAt <= 0 }
    val archivedRecords: List<VaultRecord>
        get() = records.filter { it.archivedAt > 0 }

    /** 归档/取消归档单条，返回是否成功。归档不改 updatedAt，
     *  避免重置「长期未更新/老旧密码」判定。 */
    fun setArchived(id: String, archived: Boolean,
                    now: Long = System.currentTimeMillis()): Boolean {
        val rec = records.firstOrNull { it.id == id } ?: return false
        rec.archivedAt = if (archived) now else 0
        return true
    }

    /** 批量归档/取消，返回实际变更条数 */
    fun setArchivedBatch(ids: Collection<String>, archived: Boolean,
                         now: Long = System.currentTimeMillis()): Int {
        var n = 0
        records.forEach { rec ->
            if (rec.id in ids && (rec.archivedAt > 0) != archived) {
                rec.archivedAt = if (archived) now else 0; n++
            }
        }
        return n
    }

    fun categoryById(id: String): Category? = categories.firstOrNull { it.id == id }
    fun categoryName(id: String): String = categoryById(id)?.name ?: "未分类"

    /** 按名称找分类，没有则新建（CSV 导入用） */
    fun categoryIdForName(name: String): String {
        val n = name.trim()
        if (n.isBlank() || n == "未分类") return ""
        categories.firstOrNull { it.name == n }?.let { return it.id }
        val created = Category(name = n)
        categories.add(created)
        return created.id
    }

    /** 删除记录：先移入回收站（软删除），不直接销毁 */
    fun moveToTrash(id: String, now: Long = System.currentTimeMillis()): Boolean {
        val rec = records.firstOrNull { it.id == id } ?: return false
        records.remove(rec)
        rec.deletedAt = now
        trash.removeAll { it.id == id }
        trash.add(rec)
        return true
    }

    /**
     * 从回收站恢复。若 records 里已有同 id（异常双份/克隆冲突），
     * 给恢复的记录换新 id，两份都保留，绝不出现同 id 双份。
     */
    fun restoreFromTrash(id: String): Boolean {
        val rec = trash.firstOrNull { it.id == id } ?: return false
        trash.remove(rec)
        rec.deletedAt = 0
        if (records.any { it.id == rec.id }) {
            rec.id = UUID.randomUUID().toString()
        }
        records.add(rec)
        return true
    }

    /**
     * 清理回收站中超过保留期的记录，返回清理条数。
     * deletedAt 异常（<=0 或未来时间）先归一为 now 重新计时，
     * 避免异常值让记录永不清理或刚删就被清。
     */
    fun purgeExpiredTrash(now: Long = System.currentTimeMillis()): Int {
        trash.forEach { if (it.deletedAt <= 0 || it.deletedAt > now) it.deletedAt = now }
        val cutoff = now - TRASH_RETENTION_DAYS * 24 * 3600 * 1000
        val before = trash.size
        trash.removeAll { it.deletedAt in 1..cutoff }
        return before - trash.size
    }

    /**
     * 保存编辑结果：已有记录内容有变化且开启历史时，
     * 把修改前状态存为一条历史版本。返回是否新增了历史。
     */
    fun applyEdit(saved: VaultRecord, historyEnabled: Boolean,
                  now: Long = System.currentTimeMillis()): Boolean {
        val idx = records.indexOfFirst { it.id == saved.id }
        if (idx < 0) {
            // 编辑的是回收站里的记录时先移出回收站，避免同 id 双份
            trash.removeAll { it.id == saved.id }
            saved.deletedAt = 0
            saved.updatedAt = now
            if (saved.passwordChangedAt <= 0) saved.passwordChangedAt = now
            records.add(saved)
            return false
        }
        val previous = records[idx]
        // 历史以库中现有记录为准，不信任编辑副本里带回的
        saved.history = previous.history.map { it.deepCopy() }.toMutableList()
        // 归档状态以库中为准：编辑归档记录不顺带取消归档
        saved.archivedAt = previous.archivedAt
        // 密码值变了才刷新密码变更时间（老旧密码判定口径）
        saved.passwordChangedAt =
            if (saved.passwordValues().toSet() !=
                previous.passwordValues().toSet()) now
            else previous.passwordChangedAt
        // 纯收藏切换不算内容变更：与详情页点星一致，不刷新
        // updatedAt、不生成更改记录（审计）
        val favOnly = previous.favorite != saved.favorite &&
            previous.snapshot(now).copy(favorite = saved.favorite)
                .sameContentAs(saved.snapshot(now))
        val changed = !favOnly &&
            !previous.snapshot(now).sameContentAs(saved.snapshot(now))
        // 无内容变化不刷新 updatedAt，避免重置「长期未更新」与最近排序
        saved.updatedAt = if (changed) now else previous.updatedAt
        var added = false
        if (historyEnabled && changed) {
            saved.pushHistory(previous.snapshot(now))
            added = true
        }
        records[idx] = saved
        return added
    }

    /** 清空全部记录（含回收站）的历史版本，返回受影响记录数 */
    fun clearAllHistory(): Int {
        var count = 0
        (records + trash).forEach {
            if (it.history.isNotEmpty()) { it.history.clear(); count++ }
        }
        return count
    }

    /** 删除分类：其中记录归入未分类，不删记录 */
    fun deleteCategory(id: String) { deleteCategoryWithUndo(id) }

    /** 分类删除/合并的影响范围（确认框明示 + 撤销恢复共用） */
    data class CategoryRemoval(
        val category: Category,
        val index: Int,
        /** 被改归属的记录 id（含回收站） */
        val recordIds: List<String>,
        /** 历史版本中被改归属的 (记录 id, 历史条目 id) */
        val historyRecordIds: List<Pair<String, String>>,
        /** 合并目标 id；null 表示删除后归入未分类 */
        val mergedIntoId: String?
    ) {
        val affectedCount: Int get() = recordIds.size
    }

    fun categoryImpact(id: String): Pair<Int, Int> {
        val inRecords = records.count { it.categoryId == id }
        val inTrash = trash.count { it.categoryId == id }
        return inRecords to inTrash
    }

    /**
     * 删除分类并返回可撤销凭据：记录（含回收站与历史）归入未分类。
     * 分类不存在返回 null。
     */
    fun deleteCategoryWithUndo(id: String): CategoryRemoval? =
        removeCategory(id, mergedIntoId = null)

    /** 把分类 [id] 合并进 [targetId]：记录改归目标分类，源分类删除，可撤销 */
    fun mergeCategory(id: String, targetId: String): CategoryRemoval? {
        if (id == targetId || categoryById(targetId) == null) return null
        return removeCategory(id, mergedIntoId = targetId)
    }

    private fun removeCategory(id: String, mergedIntoId: String?): CategoryRemoval? {
        val index = categories.indexOfFirst { it.id == id }
        if (index < 0) return null
        val category = categories.removeAt(index)
        val dest = mergedIntoId ?: ""
        val recordIds = mutableListOf<String>()
        val historyIds = mutableListOf<Pair<String, String>>()
        (records + trash).forEach { rec ->
            if (rec.categoryId == id) {
                rec.categoryId = dest; recordIds.add(rec.id)
            }
            rec.history.forEach {
                if (it.categoryId == id) {
                    it.categoryId = dest; historyIds.add(rec.id to it.id)
                }
            }
        }
        return CategoryRemoval(category, index, recordIds, historyIds, mergedIntoId)
    }

    /** 撤销一次分类删除/合并：分类放回原位置，记录归属改回 */
    fun undoCategoryRemoval(removal: CategoryRemoval) {
        if (categoryById(removal.category.id) == null) {
            categories.add(
                removal.index.coerceIn(0, categories.size), removal.category)
        }
        val dest = removal.mergedIntoId ?: ""
        (records + trash).forEach { rec ->
            if (rec.id in removal.recordIds && rec.categoryId == dest)
                rec.categoryId = removal.category.id
            val touched = removal.historyRecordIds
                .filter { it.first == rec.id }.map { it.second }.toSet()
            if (touched.isNotEmpty()) {
                rec.history.forEach {
                    if (it.id in touched && it.categoryId == dest)
                        it.categoryId = removal.category.id
                }
            }
        }
    }

    fun toJsonString(): String {
        val o = JSONObject()
        o.put("version", 2)
        o.put("rev", rev)
        o.put("revAt", revAt)
        o.put("records", JSONArray().apply { records.forEach { put(it.toJson()) } })
        o.put("trash", JSONArray().apply { trash.forEach { put(it.toJson()) } })
        o.put("totps", JSONArray().apply { totps.forEach { put(it.toJson()) } })
        o.put("categories", JSONArray().apply { categories.forEach { put(it.toJson()) } })
        if (auditIgnores.isNotEmpty())
            o.put("auditIgnores", JSONArray(auditIgnores.sorted()))
        o.put("webdav", JSONObject().apply {
            put("url", webdav.url); put("user", webdav.user); put("pass", webdav.pass)
        })
        return o.toString()
    }
    companion object {
        /** 当前数据格式版本；更高版本的数据拒绝打开，绝不剥未知字段后保存 */
        const val CURRENT_VERSION = 2

        fun fromJsonString(s: String): VaultData {
            val o = JSONObject(s)
            val version = o.optInt("version", -1)
            if (version > CURRENT_VERSION) {
                throw IllegalArgumentException(
                    "保险箱数据版本过新（v$version），请升级密匣后再打开，" +
                        "已拒绝打开以免丢失新版字段")
            }
            if (version < CURRENT_VERSION) throw IllegalArgumentException(
                "保险箱数据版本过旧（v$version），当前只支持 v$CURRENT_VERSION")
            val d = VaultData()
            val warnings = d.loadWarnings
            val now = System.currentTimeMillis()
            var dropped = 0
            var fixedRefs = 0
            var fixedValues = 0

            // 分类先加载，id 独立命名空间：分类 id 与记录 id 撞名不再互相挤掉，
            // 记录的 categoryId 引用因此不会因重映射而断裂。
            // 重复分类 id：首个保留原 id（引用指向它），后续换新 id 并报告。
            val categoryIds = mutableSetOf<String>()
            val categoryRemap = mutableMapOf<String, String>()
            o.optJSONArray("categories")?.let { arr ->
                d.categories.clear()
                for (i in 0 until arr.length()) {
                    val cat = arr.optJSONObject(i)?.let {
                        runCatching { Category.fromJson(it) }.getOrNull()
                    }
                    if (cat == null) { dropped++; continue }
                    // fav/archived 是筛选保留字，分类 id 撞上会永远
                    // 看不到该分类：重映射并同步记录引用（审计）
                    if (cat.id.isBlank() || cat.id == "fav" ||
                        cat.id == "archived" || !categoryIds.add(cat.id)) {
                        val oldId = cat.id
                        cat.id = UUID.randomUUID().toString()
                        categoryIds.add(cat.id); fixedRefs++
                        // 普通重复 id：首个已占原 id，引用继续指向首个，
                        // 不登记重映射；只有保留字才需要改引用
                        if ((oldId == "fav" || oldId == "archived") &&
                            oldId !in categoryRemap) {
                            categoryRemap[oldId] = cat.id
                        }
                    }
                    // 超大自定义图标会撑爆保险箱与内存：超限降级为默认图标并报告
                    if (CategoryIcons.isCustom(cat.icon) && cat.icon.length > CategoryIcons.MAX_CUSTOM_ICON_LENGTH) {
                        cat.icon = "🏷️"; fixedValues++
                    }
                    if (cat.name.length > CategoryIcons.MAX_NAME_LENGTH) {
                        cat.name = cat.name.take(CategoryIcons.MAX_NAME_LENGTH)
                        fixedValues++
                    }
                    d.categories.add(cat)
                }
            }
            val validCategoryIds = d.categories.map { it.id }.toSet()

            fun cleanFields(fields: MutableList<FieldItem>) {
                val seen = mutableSetOf<String>()
                fields.forEach { f ->
                    if (f.id.isBlank() || !seen.add(f.id)) {
                        f.id = UUID.randomUUID().toString(); seen.add(f.id); fixedRefs++
                    }
                    // 本质保密类型强制 secret，导入数据写 false 也不能让密码露明文
                    if ((f.type == FieldTypes.PASSWORD || f.type == FieldTypes.TOTP) && !f.secret) {
                        f.secret = true; fixedValues++
                    }
                    // TOTP 参数不静默钳制：非法值保留原样，生成时明确报错，
                    // 用户能发现并修正，而不是拿到错误验证码
                    if (f.type == FieldTypes.TOTP &&
                        Totp.validateParams(f.totpDigits, f.totpPeriod,
                            f.totpAlgorithm) != null) fixedValues++
                }
            }
            fun cleanHistory(rec: VaultRecord) {
                val seen = mutableSetOf<String>()
                rec.history.forEach { h ->
                    if (h.id.isBlank() || !seen.add(h.id)) {
                        h.id = UUID.randomUUID().toString(); seen.add(h.id); fixedRefs++
                    }
                    categoryRemap[h.categoryId]?.let {
                        h.categoryId = it; fixedRefs++
                    }
                    if (h.categoryId.isNotBlank() && h.categoryId !in validCategoryIds) {
                        h.categoryId = ""; fixedRefs++
                    }
                    if (h.expiresAt < 0) { h.expiresAt = 0; fixedValues++ }
                    val rd = h.remindDaysBefore.coerceIn(0, 365)
                    if (rd != h.remindDaysBefore) { h.remindDaysBefore = rd; fixedValues++ }
                    if (h.savedAt < 0) { h.savedAt = 0; fixedValues++ }
                    cleanFields(h.fields)
                }
                // 按时间排序并只留最近上限条，淘汰最旧
                rec.history.sortBy { it.savedAt }
                while (rec.history.size > HISTORY_LIMIT) {
                    rec.history.removeAt(0); fixedValues++
                }
            }

            val recordIds = mutableSetOf<String>()
            fun loadRecords(key: String, into: MutableList<VaultRecord>,
                            inTrash: Boolean) {
                o.optJSONArray(key)?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val rec = arr.optJSONObject(i)?.let {
                            runCatching { VaultRecord.fromJson(it) }.getOrNull()
                        }
                        if (rec == null) { dropped++; continue }
                        if (rec.id.isBlank() || !recordIds.add(rec.id)) {
                            rec.id = UUID.randomUUID().toString()
                            recordIds.add(rec.id); fixedRefs++
                        }
                        categoryRemap[rec.categoryId]?.let {
                            rec.categoryId = it; fixedRefs++
                        }
                        if (rec.categoryId.isNotBlank() &&
                            rec.categoryId !in validCategoryIds) {
                            rec.categoryId = ""; fixedRefs++
                        }
                        if (rec.expiresAt < 0) { rec.expiresAt = 0; fixedValues++ }
                        val rd = rec.remindDaysBefore.coerceIn(0, 365)
                        if (rd != rec.remindDaysBefore) {
                            rec.remindDaysBefore = rd; fixedValues++
                        }
                        if (inTrash) {
                            if (rec.deletedAt <= 0 || rec.deletedAt > now) {
                                rec.deletedAt = now; fixedValues++
                            }
                        } else if (rec.deletedAt != 0L) {
                            rec.deletedAt = 0; fixedValues++
                        }
                        if (rec.archivedAt > now) {
                            rec.archivedAt = now; fixedValues++
                        }
                        if (rec.passwordChangedAt < 0 ||
                            rec.passwordChangedAt > now) {
                            rec.passwordChangedAt =
                                rec.updatedAt.coerceIn(0, now)
                            fixedValues++
                        }
                        cleanFields(rec.fields)
                        cleanHistory(rec)
                        into.add(rec)
                    }
                }
            }
            loadRecords("records", d.records, inTrash = false)
            loadRecords("trash", d.trash, inTrash = true)

            val totpIds = mutableSetOf<String>()
            o.optJSONArray("totps")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val e = arr.optJSONObject(i)?.let {
                        runCatching { TotpEntry.fromJson(it) }.getOrNull()
                    }
                    if (e == null) { dropped++; continue }
                    if (e.id.isBlank() || !totpIds.add(e.id)) {
                        e.id = UUID.randomUUID().toString(); totpIds.add(e.id)
                        fixedRefs++
                    }
                    if (Totp.validateParams(e.digits, e.period, e.algorithm) != null)
                        fixedValues++
                    d.totps.add(e)
                }
            }
            o.optJSONObject("webdav")?.let {
                d.webdav = WebDavConfig(it.optString("url"), it.optString("user"), it.optString("pass"))
            }
            o.optJSONArray("auditIgnores")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }
                        ?.let { d.auditIgnores.add(it) }
                }
            }
            d.rev = o.optLong("rev", 0).coerceAtLeast(0)
            d.revAt = o.optLong("revAt", 0).coerceAtLeast(0)
            if (dropped > 0) warnings.add("有 $dropped 条损坏数据未能读取，已跳过")
            if (fixedRefs > 0) warnings.add("已修正 $fixedRefs 处重复编号或失效的分类引用")
            if (fixedValues > 0) warnings.add(
                "已修正 $fixedValues 处异常值（过期/提醒/保密标志/图标等），" +
                    "二次验证参数异常的条目会明确标为无效")
            return d
        }
    }
}


// ---------- 加密 ----------
/**
 * 加密文件格式 MIXIA2：JSON 头 {magic, iterations, salt, iv, rev, revAt, data}，
 * magic/iterations/salt/iv/rev/revAt 全部作为 AES-GCM 的 AAD 绑定。
 * 盐/迭代/版本被篡改或损坏时解密直接失败，不会出现「生物识别解锁后
 * 把错误盐写回、主密码从此解不开」。未知格式一律拒绝读取。
 */
object Crypto {
    const val ITERATIONS = 600_000
    const val MAGIC_V2 = "MIXIA2"
    /** 盐的标准长度；短于此或迭代低于标准时，密码解锁后自动换盐升级 */
    const val SALT_BYTES = 16
    private val rng = SecureRandom()

    /** 解密失败（密码错误或密文/文件头被篡改，GCM 下不可区分） */
    open class DecryptFailed(message: String = "解密失败") : Exception(message)
    class WrongPassword : DecryptFailed("主密码不正确")
    /** 文件头不可解析/参数异常：文件损坏，与密码错误分开上报 */
    class CorruptFile(message: String) : IllegalArgumentException(message)
    /** 文件由更新版本创建：与损坏分开，提示升级而不是误报密码错误 */
    class UnsupportedVersion(message: String) : IllegalArgumentException(message)

    /**
     * 主密码 NFC 规范化：同一字符的不同组合形式（如 e+组合重音 vs é）
     * 换键盘/系统后仍能解锁。新设/改密一律存 NFC 形式。
     */
    fun normalizePassword(password: CharArray): CharArray =
        java.text.Normalizer.normalize(
            String(password), java.text.Normalizer.Form.NFC).toCharArray()

    fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun randomBytes(n: Int) = ByteArray(n).also { rng.nextBytes(it) }

    /** KDF 参数是否低于当前标准（弱迭代/短盐的导入文件解锁后需升级） */
    fun needsKdfUpgrade(iterations: Int, saltSize: Int): Boolean =
        iterations < ITERATIONS || saltSize < SALT_BYTES

    /** 盐指纹：只存哈希，用于生物识别解锁时校验文件头盐未被篡改/损坏（不含秘密） */
    fun saltFingerprint(salt: ByteArray, iterations: Int): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(iterations.toString().toByteArray(Charsets.UTF_8))
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** 明文 -> 加密文件字节（MIXIA2，JSON 头 + Base64 密文，头作 AAD） */
    fun encryptVault(plain: String, password: CharArray,
                     rev: Long = 0, revAt: Long = 0): Pair<ByteArray, ByteArray> {
        val salt = randomBytes(SALT_BYTES)
        val normalized = normalizePassword(password)
        val key = try {
            deriveKey(normalized, salt)
        } finally {
            normalized.fill('\u0000')
        }
        return encryptWithKey(plain, key, salt, ITERATIONS, rev, revAt) to key
    }

    fun encryptWithKey(plain: String, key: ByteArray, salt: ByteArray,
                       iterations: Int, rev: Long = 0, revAt: Long = 0): ByteArray {
        val iv = randomBytes(12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(aad(iterations, salt, iv, rev, revAt))
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val o = JSONObject().apply {
            put("magic", MAGIC_V2); put("iterations", iterations)
            put("salt", Base64.getEncoder().encodeToString(salt))
            put("iv", Base64.getEncoder().encodeToString(iv))
            put("rev", rev); put("revAt", revAt)
            put("data", Base64.getEncoder().encodeToString(ct))
        }
        return o.toString().toByteArray(Charsets.UTF_8)
    }

    /** AAD 由解码后的原始字节拼成，Base64 换行/BOM 等文本差异不影响校验 */
    private fun aad(iterations: Int, salt: ByteArray, iv: ByteArray,
                    rev: Long, revAt: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        out.write(MAGIC_V2.toByteArray(Charsets.UTF_8)); out.write(0)
        out.write(iterations.toString().toByteArray(Charsets.UTF_8)); out.write(0)
        out.write(salt); out.write(0)
        out.write(iv); out.write(0)
        out.write(rev.toString().toByteArray(Charsets.UTF_8)); out.write(0)
        out.write(revAt.toString().toByteArray(Charsets.UTF_8))
        return out.toByteArray()
    }

    /** 解析后的文件头（rev/revAt 缺失为 -1，表示版本未知） */
    data class HeaderInfo(val iterations: Int,
                          val salt: ByteArray, val iv: ByteArray,
                          val rev: Long, val revAt: Long)

    private fun parseHeader(bytes: ByteArray): Pair<HeaderInfo, ByteArray> {
        // 容忍 BOM（UTF-8/UTF-16）与首尾空白：文件经其他工具转手时常见。
        // AAD 由解码后原始字节拼成，文本层差异不影响校验，旧备份照常可恢复。
        val text = when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() &&
                bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> String(bytes, Charsets.UTF_8)
        }.trim().trim('\uFEFF').trim()
        val o = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw CorruptFile("不是密匣加密文件或文件已损坏")
        }
        val magic = o.optString("magic")
        if (magic != MAGIC_V2) {
            if (magic.startsWith("MIXIA")) throw UnsupportedVersion(
                "这个加密文件是其他版本的密匣格式（$magic），当前版本无法读取")
            throw CorruptFile("不是密匣加密文件")
        }
        val iter = o.optInt("iterations", -1)
        if (iter !in 100_000..2_000_000) throw CorruptFile("加密文件参数异常")
        fun b64(key: String): ByteArray = try {
            // MIME 解码器容忍换行；再去掉空格/制表符，长度校验在下面统一做
            Base64.getMimeDecoder().decode(
                o.getString(key).replace(" ", "").replace("\t", ""))
        } catch (e: Exception) {
            throw CorruptFile("加密文件已损坏")
        }
        val salt = b64("salt"); val iv = b64("iv"); val data = b64("data")
        if (salt.size !in 8..64 || iv.size != 12 || data.size <= 16) {
            throw CorruptFile("加密文件已损坏")
        }
        return HeaderInfo(iter, salt, iv,
            o.optLong("rev", -1), o.optLong("revAt", -1)) to data
    }

    /**
     * 校验加密文件头是否完整合法（magic/iterations 范围/salt/iv/data 长度）。
     * 导入/恢复替换主库前必须先过这一关，避免任意 JSON 或极大 iterations
     * 把保险箱换成打不开/解锁挂死的文件。注意：只验头不验密码，
     * 恢复流程还必须试解密（见 VaultStore.restoreVerified）。
     */
    fun validateHeader(bytes: ByteArray) { parseHeader(bytes) }

    fun headerInfo(bytes: ByteArray): HeaderInfo = parseHeader(bytes).first

    /** 文件头能否解析（区分「文件损坏」与「密码错误」：后者不该轻易回退 .bak） */
    fun isParseableHeader(bytes: ByteArray): Boolean =
        runCatching { parseHeader(bytes) }.isSuccess

    /**
     * 用主密码解密，返回 明文 to 密钥。头损坏抛 CorruptFile，密码不对抛
     * WrongPassword。密码一律 NFC 规范化后派生（与设密/改密一致）。
     */
    fun decryptVault(bytes: ByteArray, password: CharArray): Pair<String, ByteArray> {
        val (header, _) = parseHeader(bytes)
        val normalized = normalizePassword(password)
        try {
            val key = deriveKey(normalized, header.salt, header.iterations)
            try {
                return decryptWithKey(bytes, key) to key
            } catch (e: DecryptFailed) {
                key.fill(0)
                throw WrongPassword()
            }
        } finally {
            normalized.fill('\u0000')
        }
    }

    fun decryptWithKey(bytes: ByteArray, key: ByteArray): String {
        val (header, ct) = parseHeader(bytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"),
            GCMParameterSpec(128, header.iv))
        cipher.updateAAD(aad(header.iterations, header.salt, header.iv,
            header.rev, header.revAt))
        return try {
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (e: Exception) {
            throw DecryptFailed()
        }
    }

    fun saltOf(bytes: ByteArray): Pair<ByteArray, Int> {
        val header = parseHeader(bytes).first
        return header.salt to header.iterations
    }
}

// ---------- TOTP (RFC 4226 / 6238，完全离线) ----------
object Totp {
    // clamp* 仅供旧 UI 控件选值兜底；解析/生成一律严格校验，非法明确报错，
    // 绝不静默钳成默认值生成错误验证码。
    fun clampPeriod(p: Int) = p.coerceIn(5, 300)
    /** 参数校验：合法返回 null，否则返回中文原因 */
    fun validateParams(digits: Int, period: Int, algorithm: String): String? = when {
        digits != 6 && digits != 8 -> "验证码位数只能是 6 或 8（当前 $digits）"
        period !in 5..300 -> "验证码周期应在 5–300 秒之间（当前 $period）"
        algorithm.uppercase().replace("-", "") !in
            listOf("SHA1", "SHA256", "SHA512") ->
            "不支持的算法「$algorithm」，只支持 SHA1/SHA256/SHA512"
        else -> null
    }

    fun normalizeAlgorithm(a: String): String =
        a.uppercase().replace("-", "").trim()

    /** 密钥归一：去空格/连字符转大写（不改其他字符，非法字符在解码时报错） */
    fun normalizeSecret(s: String): String =
        s.trim().uppercase().replace(" ", "").replace("-", "")

    /** 密钥是否可用：非空、Base32 合法、解码后至少 5 字节 */
    fun validateSecret(s: String): String? {
        val clean = normalizeSecret(s)
        if (clean.isBlank()) return "密钥不能为空"
        val decoded = runCatching { base32Decode(clean) }.getOrElse {
            return it.message ?: "密钥格式不正确"
        }
        if (decoded.size < 5) return "密钥太短，请确认完整复制"
        return null
    }

    fun base32Decode(s: String): ByteArray {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val clean = s.uppercase().replace(" ", "").replace("-", "").trimEnd('=')
        require(clean.isNotEmpty()) { "密钥不能为空" }
        // Base32 合法长度余数只能是 0/2/4/5/7，其余必是截断或抄错
        require(clean.length % 8 !in listOf(1, 3, 6)) { "密钥长度不正确，可能少抄了字符" }
        var bits = 0; var value = 0
        val out = mutableListOf<Byte>()
        for (c in clean) {
            val idx = alphabet.indexOf(c)
            require(idx >= 0) { "密钥包含非法字符: $c" }
            value = (value shl 5) or idx; bits += 5
            if (bits >= 8) { out.add(((value shr (bits - 8)) and 0xFF).toByte()); bits -= 8 }
        }
        return out.toByteArray()
    }

    fun hotp(secret: ByteArray, counter: Long, digits: Int = 6, algorithm: String = "SHA1"): String {
        validateParams(digits, 30, algorithm)?.let {
            throw IllegalArgumentException(it)
        }
        require(counter >= 0) { "计数器不能为负" }
        require(secret.isNotEmpty()) { "密钥不能为空" }
        val msg = ByteArray(8)
        var c = counter
        for (i in 7 downTo 0) { msg[i] = (c and 0xFF).toByte(); c = c shr 8 }
        val macAlg = when (normalizeAlgorithm(algorithm)) {
            "SHA256" -> "HmacSHA256"; "SHA512" -> "HmacSHA512"; else -> "HmacSHA1"
        }
        val mac = Mac.getInstance(macAlg)
        mac.init(SecretKeySpec(secret, macAlg))
        val hash = mac.doFinal(msg)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val mod = Math.pow(10.0, digits.toDouble()).toInt()
        return (binary % mod).toString().padStart(digits, '0')
    }

    fun code(secretBase32: String, digits: Int = 6, period: Int = 30,
             algorithm: String = "SHA1", timeMillis: Long = System.currentTimeMillis()): String {
        validateParams(digits, period, algorithm)?.let {
            throw IllegalArgumentException(it)
        }
        validateSecret(secretBase32)?.let { throw IllegalArgumentException(it) }
        val counter = (timeMillis / 1000) / period
        return hotp(base32Decode(normalizeSecret(secretBase32)), counter, digits, algorithm)
    }

    fun remainingSeconds(period: Int = 30, timeMillis: Long = System.currentTimeMillis()): Int {
        val p = clampPeriod(period)
        val sec = timeMillis / 1000
        return (p - (sec % p)).toInt()
    }

    /**
     * 严格解析 otpauth 链接：hotp 明确拒绝、非法参数明确报错、
     * label 中的 + 是字面加号（路径段不是表单编码）不转空格。
     */
    fun parseOtpauth(uri: String): TotpEntry {
        val u = try {
            java.net.URI(uri.trim())
        } catch (e: Exception) {
            throw IllegalArgumentException("链接格式不正确")
        }
        require(u.scheme?.lowercase() == "otpauth") { "不是 otpauth 链接" }
        val type = (u.host ?: "").lowercase()
        if (type == "hotp") {
            throw IllegalArgumentException("这是计数型（HOTP）验证码，密匣只支持时间型（TOTP）")
        }
        require(type == "totp") { "不支持的验证码类型「$type」" }
        // 路径里的 + 保留字面含义：先转义再 URL 解码
        val rawLabel = (u.rawPath ?: "").removePrefix("/")
        val label = java.net.URLDecoder.decode(
            rawLabel.replace("+", "%2B"), "UTF-8")
        val params = (u.rawQuery ?: "").split("&").filter { it.isNotBlank() }
            .associate {
                val kv = it.split("=", limit = 2)
                kv[0].lowercase() to java.net.URLDecoder.decode(
                    kv.getOrElse(1) { "" }, "UTF-8")
            }
        val secretRaw = params["secret"]
            ?: throw IllegalArgumentException("链接缺少 secret 密钥")
        val secret = normalizeSecret(secretRaw)
        validateSecret(secret)?.let {
            throw IllegalArgumentException("链接里的密钥无效：$it")
        }
        val digits = params["digits"]?.let {
            it.toIntOrNull() ?: throw IllegalArgumentException("digits 参数不是数字：$it")
        } ?: 6
        val period = params["period"]?.let {
            it.toIntOrNull() ?: throw IllegalArgumentException("period 参数不是数字：$it")
        } ?: 30
        val algorithm = normalizeAlgorithm(params["algorithm"] ?: "SHA1")
        validateParams(digits, period, algorithm)?.let {
            throw IllegalArgumentException(it)
        }
        val issuer = params["issuer"] ?: label.substringBefore(":", "")
        val account = if (label.contains(":")) label.substringAfter(":").trim() else label
        return TotpEntry(
            issuer = issuer.trim(), account = account.trim(), secret = secret,
            digits = digits, period = period, algorithm = algorithm
        )
    }
}

/**
 * TOTP 值框粘贴判定：只有完整粘贴（一次输入大幅增长）才触发 otpauth 解析，
 * 逐字打字输入 otpauth 前缀不反复弹解析失败、内容正常落框。
 */
object OtpauthPaste {
    fun shouldParse(old: String, new: String): Boolean {
        val t = new.trim()
        if (!t.startsWith("otpauth://", ignoreCase = true)) return false
        if (!t.contains("secret=", ignoreCase = true)) return false
        // 一次粘贴通常带来整条链接；逐字输入每次只多 1-2 个字符
        return new.length - old.length >= 10 || old.isBlank() && new.length >= 30
    }
}

// ---------- CSV ----------
object Csv {
    /** CSV 导入报告：不再静默有损，跳过/修正/新建分类都明示 */
    data class ImportResult(
        val records: List<VaultRecord>,
        val totps: List<TotpEntry> = emptyList(),
        val skippedRows: Int = 0,
        val duplicateRows: Int = 0,
        val newCategories: List<String> = emptyList(),
        val encoding: String = "UTF-8",
        val warnings: List<String> = emptyList()
    ) {
        fun summary(): String {
            val parts = mutableListOf<String>()
            if (records.isNotEmpty()) parts.add("导入 ${records.size} 条记录")
            if (totps.isNotEmpty()) parts.add("${totps.size} 条独立验证器")
            if (duplicateRows > 0) parts.add("跳过 $duplicateRows 条完全重复")
            if (skippedRows > 0) parts.add("跳过 $skippedRows 行无效数据")
            if (newCategories.isNotEmpty())
                parts.add("新建分类：${newCategories.joinToString("、")}")
            if (parts.isEmpty()) parts.add("没有可导入的记录")
            return parts.joinToString("，")
        }
    }

    data class Decoded(val text: String, val encoding: String,
                       val warnings: List<String> = emptyList())

    /**
     * 编码探测：BOM（UTF-8/16/32）优先，其次 NUL 分布判 UTF-16，
     * 再严格 UTF-8，失败回退 GBK/GB18030。乱码不再当正常数据保存。
     */
    fun decodeBytes(bytes: ByteArray): Decoded {
        fun strict(charset: java.nio.charset.Charset, offset: Int = 0): String? =
            runCatching {
                charset.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes, offset, bytes.size - offset))
                    .toString()
            }.getOrNull()
        when {
            bytes.size >= 4 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() &&
                bytes[2] == 0.toByte() && bytes[3] == 0.toByte() ->
                strict(Charsets.UTF_32LE, 4)?.let { return Decoded(it, "UTF-32LE") }
            bytes.size >= 4 && bytes[0] == 0.toByte() && bytes[1] == 0.toByte() &&
                bytes[2] == 0xFE.toByte() && bytes[3] == 0xFF.toByte() ->
                strict(Charsets.UTF_32BE, 4)?.let { return Decoded(it, "UTF-32BE") }
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte() ->
                strict(Charsets.UTF_8, 3)?.let { return Decoded(it, "UTF-8") }
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                strict(Charsets.UTF_16LE, 2)?.let { return Decoded(it, "UTF-16LE") }
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                strict(Charsets.UTF_16BE, 2)?.let { return Decoded(it, "UTF-16BE") }
        }
        // 无 BOM 的 UTF-16：ASCII 字符一侧大量 NUL
        if (bytes.size >= 4) {
            val sample = minOf(bytes.size, 4096)
            var evenNul = 0; var oddNul = 0
            for (i in 0 until sample) {
                if (bytes[i] == 0.toByte()) {
                    if (i % 2 == 0) evenNul++ else oddNul++
                }
            }
            if (oddNul > sample / 8 && evenNul == 0) {
                strict(Charsets.UTF_16LE)?.let { return Decoded(it, "UTF-16LE") }
            }
            if (evenNul > sample / 8 && oddNul == 0) {
                strict(Charsets.UTF_16BE)?.let { return Decoded(it, "UTF-16BE") }
            }
        }
        strict(Charsets.UTF_8)?.let { return Decoded(it, "UTF-8") }
        val gbk = java.nio.charset.Charset.forName("GBK")
        strict(gbk)?.let {
            return Decoded(it, "GBK", listOf("文件不是 UTF-8，已按 GBK 编码读取"))
        }
        val gb18030 = java.nio.charset.Charset.forName("GB18030")
        val text = String(bytes, gb18030)
        val bad = text.count { it == '\uFFFD' }
        return Decoded(text, "GB18030",
            listOf("文件编码无法确定，已按 GB18030 读取" +
                if (bad > 0) "，其中 $bad 个字符无法识别" else ""))
    }

    /** 分隔符探测：看首行引号外 , ; \t 哪个最多（欧洲 Excel 常用分号） */
    fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: ""
        var inQuotes = false
        val counts = mutableMapOf(',' to 0, ';' to 0, '\t' to 0)
        for (c in firstLine) {
            if (c == '"') inQuotes = !inQuotes
            else if (!inQuotes && counts.containsKey(c)) counts[c] = counts[c]!! + 1
        }
        return counts.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key ?: ','
    }

    fun parse(text: String, delimiter: Char = detectDelimiter(text)): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>(); val sb = StringBuilder(); var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { sb.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == delimiter -> { row.add(sb.toString()); sb.clear() }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(sb.toString()); sb.clear()
                    if (row.any { it.isNotBlank() }) rows.add(row)
                    row = mutableListOf()
                }
                else -> sb.append(c)
            }
            i++
        }
        row.add(sb.toString())
        if (row.any { it.isNotBlank() }) rows.add(row)
        return rows
    }

    /**
     * 单元格转义 + 公式注入防护：以 = + - @ | % 开头（Excel 还会忽略前导空白/制表符）
     * 的单元格会被当公式执行，前缀单引号强制按文本处理。
     * fields JSON 列以 [ 开头不受影响，密匣自身往返仍精确还原；
     * 传统列里以这些字符开头的密码在外部工具里会多一个前导单引号，属安全取舍。
     */
    private fun esc(s: String): String {
        val first = s.trimStart(' ', '\t').firstOrNull()
        val safe = if (first != null && first in "=+-@|%") "'$s" else s
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' })
            "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    /**
     * 导出范围（明示）：全部记录（含全部字段/分类样式/时间）+ 独立验证器条目。
     * 不含回收站与历史版本（历史含旧密码，明文导出风险过高；完整备份请用加密导出）。
     * fields 列（JSON）完整保存有序字段与保密标志；传统列方便其他工具读取。
     */
    fun export(records: List<VaultRecord>, categories: List<Category> = Category.defaults(),
               totps: List<TotpEntry> = emptyList()): String {
        val sb = StringBuilder(
            "\uFEFFrecord_type,title,username,password,url,note,totp,totp_digits," +
                "totp_period,totp_algorithm,category,category_color,category_icon," +
                "expires_at,remind_days,favorite,created_at,updated_at,fields\n")
        records.forEach { rec ->
            val totp = rec.firstField(FieldTypes.TOTP)
            val cat = categories.firstOrNull { it.id == rec.categoryId }
            val row = listOf(
                "record",
                rec.title,
                rec.firstField(FieldTypes.USERNAME)?.value ?: "",
                rec.firstField(FieldTypes.PASSWORD)?.value ?: "",
                rec.firstField(FieldTypes.URL)?.value ?: "",
                rec.fieldsOf(FieldTypes.NOTE).joinToString("\n") { it.value },
                totp?.value ?: "",
                totp?.totpDigits?.toString() ?: "",
                totp?.totpPeriod?.toString() ?: "",
                totp?.totpAlgorithm ?: "",
                cat?.name ?: "",
                cat?.colorArgb?.toString() ?: "",
                cat?.icon?.takeIf { !CategoryIcons.isCustom(it) } ?: "",
                if (rec.expiresAt > 0) rec.expiresAt.toString() else "",
                rec.remindDaysBefore.toString(),
                if (rec.favorite) "1" else "",
                if (rec.createdAt > 0) rec.createdAt.toString() else "",
                if (rec.updatedAt > 0) rec.updatedAt.toString() else "",
                FieldItem.listToJson(rec.fields).toString()
            )
            sb.append(row.joinToString(",") { esc(it) }).append("\n")
        }
        totps.forEach { e ->
            val row = listOf(
                "totp", e.issuer, e.account, "", "", "", e.secret,
                e.digits.toString(), e.period.toString(), e.algorithm,
                "", "", "", "", "", "", "", "", ""
            )
            sb.append(row.joinToString(",") { esc(it) }).append("\n")
        }
        return sb.toString()
    }

    /** 解析 Bitwarden fields 列（每行「标签: 值」）为自定义字段 */
    fun parseBitwardenFields(raw: String): MutableList<FieldItem> {
        val s = raw.trim()
        if (s.isBlank()) return mutableListOf()
        return s.lines().mapNotNull { line ->
            val idx = line.indexOf(':')
            if (idx <= 0) null else FieldItem(
                type = FieldTypes.TEXT,
                label = line.substring(0, idx).trim(),
                value = line.substring(idx + 1).trim()
            )
        }.toMutableList()
    }

    /**
     * expires_at 严格解析：epoch 毫秒 / epoch 秒（自动换算）/
     * yyyy-MM-dd / yyyy/MM/dd / yyyy-MM-dd HH:mm:ss。
     * 宽松解析（如 2026-13-45 自动进位）一律拒绝，返回 null 表示无法识别。
     */
    fun parseExpiryStrict(raw: String): Long? {
        val s = raw.trim()
        if (s.isBlank()) return 0L
        s.toLongOrNull()?.let { v ->
            return when {
                v <= 0 -> null
                // 10 位左右是秒级时间戳，换算为毫秒，不再当 1970 年
                v < 100_000_000_000L -> v * 1000
                else -> v
            }
        }
        for (pattern in listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd", "yyyy/MM/dd")) {
            val fmt = java.text.SimpleDateFormat(pattern, java.util.Locale.CHINA)
                .apply { isLenient = false }
            val pos = java.text.ParsePosition(0)
            val date = fmt.parse(s, pos)
            if (date != null && pos.index == s.length) return date.time
        }
        return null
    }

    /** expires_at 列：无法识别时返回 0（导入流程用严格版并报告） */

    /** 完整内容签名：去重看全部字段/分类/过期等，不再只看标题+账号+密码 */
    fun signature(rec: VaultRecord, categoryName: String): String {
        val parts = mutableListOf(
            rec.title.trim(), categoryName.trim(), rec.favorite.toString(),
            rec.expiresAt.toString(), rec.remindDaysBefore.toString())
        rec.fields.forEach { f ->
            parts.add(listOf(f.type, f.displayLabel(), f.value,
                f.secret.toString(), f.totpDigits.toString(),
                f.totpPeriod.toString(), f.totpAlgorithm).joinToString("\u0002"))
        }
        return parts.joinToString("\u0001")
    }

    fun totpSignature(e: TotpEntry): String =
        listOf(e.issuer.trim(), e.account.trim(),
            Totp.normalizeSecret(e.secret), e.digits.toString(),
            e.period.toString(), Totp.normalizeAlgorithm(e.algorithm))
            .joinToString("\u0001")

    /**
     * 解析 CSV（不写库）：分类只记录名称不立即创建，避免去重后留下幽灵分类；
     * categoryId 暂存分类名标记，importInto 落库时才真正建分类。
     * 这里返回的 records.categoryId 为已有分类 id 或空，分类名在 warnings 外
     * 通过 pendingCategoryNames 与 records 一一对应返回（见 importInto）。
     */
    private class Parsed(
        val records: MutableList<VaultRecord>,
        val categoryNames: MutableList<String>,
        val categoryStyles: MutableMap<String, Pair<Long, String>>,
        val totps: MutableList<TotpEntry>,
        val skipped: Int,
        val warnings: MutableList<String>
    )

    private fun parseRows(text: String, existingCategories: List<Category>): Parsed {
        val warnings = mutableListOf<String>()
        var skipped = 0
        var badExpiry = 0
        var badRemind = 0
        var badTotp = 0
        var mergedEdits = 0
        var badFieldsJson = 0
        val rows = parse(text.removePrefix("\uFEFF"))
        val records = mutableListOf<VaultRecord>()
        val categoryNames = mutableListOf<String>()
        val categoryStyles = mutableMapOf<String, Pair<Long, String>>()
        val totps = mutableListOf<TotpEntry>()
        if (rows.isEmpty()) return Parsed(records, categoryNames,
            categoryStyles, totps, 0, warnings)
        val header = rows[0].map { it.trim().lowercase() }
        fun idx(vararg names: String) = names.firstNotNullOfOrNull { n ->
            header.indexOf(n).takeIf { it >= 0 }
        } ?: -1
        val iType = idx("record_type", "type")
        val iTitle = idx("title", "name", "标题", "名称")
        val iUser = idx("username", "login_username", "账号", "用户名", "user")
        val iPass = idx("password", "login_password", "密码")
        val iUrl = idx("url", "login_uri", "网址", "uri", "website")
        val iNote = idx("note", "notes", "备注")
        val iTags = idx("folder")
        val iTotp = idx("totp", "login_totp")
        val iFields = idx("fields", "字段")
        val iCategory = idx("category", "分类")
        val iCatColor = idx("category_color")
        val iCatIcon = idx("category_icon")
        val iExpires = idx("expires_at", "expiry", "过期时间", "过期")
        val iRemind = idx("remind_days", "提前提醒天数")
        val iFavorite = idx("favorite", "收藏")
        val iCreated = idx("created_at")
        val iUpdated = idx("updated_at")
        val iTotpDigits = idx("totp_digits")
        val iTotpPeriod = idx("totp_period")
        val iTotpAlg = idx("totp_algorithm")
        val hasHeader = iTitle >= 0 || iUser >= 0 || iPass >= 0
        val body = if (hasHeader) rows.drop(1) else rows
        for (r in body) {
            fun g(i: Int) = if (i in r.indices) r[i].trim() else ""
            fun gRaw(i: Int) = if (i in r.indices) r[i] else ""
            val title = if (hasHeader) g(iTitle) else r.getOrElse(0) { "" }.trim()
            val user = if (hasHeader) g(iUser) else r.getOrElse(1) { "" }.trim()
            val pass = if (hasHeader) gRaw(iPass) else r.getOrElse(2) { "" }
            val fieldsRaw = g(iFields)
            // 独立验证器行
            if (g(iType).lowercase() == "totp") {
                val secret = Totp.normalizeSecret(g(iTotp))
                val digits = g(iTotpDigits).toIntOrNull() ?: 6
                val period = g(iTotpPeriod).toIntOrNull() ?: 30
                val alg = Totp.normalizeAlgorithm(g(iTotpAlg).ifBlank { "SHA1" })
                val err = Totp.validateSecret(secret)
                    ?: Totp.validateParams(digits, period, alg)
                if (err != null) { skipped++; badTotp++; continue }
                totps.add(TotpEntry(issuer = title, account = user,
                    secret = secret, digits = digits, period = period,
                    algorithm = alg))
                continue
            }
            if (title.isBlank() && user.isBlank() && pass.isBlank() &&
                fieldsRaw.isBlank()) { skipped++; continue }
            val parsedFields = if (fieldsRaw.startsWith("[")) {
                val parsed = runCatching {
                    FieldItem.listFromJson(JSONArray(fieldsRaw))
                }.getOrNull()
                if (parsed.isNullOrEmpty()) { badFieldsJson++; null } else parsed
            } else null
            val fields: MutableList<FieldItem> = if (parsedFields != null) {
                // fields JSON 为底；传统列被手改过（与 fields 不一致）时
                // 以手改列为准更新对应字段，不再静默忽略
                fun mergeColumn(type: String, label: String, columnValue: String,
                                trimValue: Boolean = true) {
                    var v = if (trimValue) columnValue.trim() else columnValue
                    if (v.isBlank()) return
                    val existing = parsedFields.firstOrNull { it.type == type }
                    // 公式注入防护的单引号前缀不是手改：与 fields 值仅差
                    // 前导单引号时视为一致，不覆盖
                    if (existing != null && v.length > 1 && v[0] == '\'' &&
                        v.substring(1) == existing.value) return
                    if (existing == null) {
                        if (v.length > 1 && v[0] == '\'' &&
                            v[1] in "=+-@|%") v = v.substring(1)
                        parsedFields.add(FieldItem.of(type, label, v))
                        mergedEdits++
                    } else if (existing.value != v) {
                        existing.value = v; mergedEdits++
                    }
                }
                mergeColumn(FieldTypes.USERNAME, "账号", user)
                mergeColumn(FieldTypes.PASSWORD, "密码", pass, trimValue = false)
                mergeColumn(FieldTypes.URL, "链接", g(iUrl))
                mergeColumn(FieldTypes.NOTE, "备注", g(iNote))
                val totpCol = g(iTotp)
                if (totpCol.isNotBlank() &&
                    parsedFields.none { it.type == FieldTypes.TOTP }) {
                    mergeColumn(FieldTypes.TOTP, "二次验证",
                        Totp.normalizeSecret(totpCol))
                }
                parsedFields
            } else {
                val out = mutableListOf<FieldItem>()
                fun add(type: String, label: String, value: String) {
                    if (value.isNotBlank()) out.add(FieldItem.of(type, label, value))
                }
                add(FieldTypes.USERNAME, "账号", user)
                add(FieldTypes.PASSWORD, "密码", pass)
                add(FieldTypes.URL, "链接", g(iUrl))
                val totpRaw = g(iTotp)
                val parsed = totpRaw.takeIf {
                    it.startsWith("otpauth://", ignoreCase = true)
                }?.let { runCatching { Totp.parseOtpauth(it) }.getOrNull() }
                if (totpRaw.startsWith("otpauth://", ignoreCase = true) &&
                    parsed == null) badTotp++
                val secret = parsed?.secret ?: Totp.normalizeSecret(totpRaw)
                if (secret.isNotBlank()) {
                    val digits = parsed?.digits
                        ?: g(iTotpDigits).toIntOrNull() ?: 6
                    val period = parsed?.period
                        ?: g(iTotpPeriod).toIntOrNull() ?: 30
                    val alg = Totp.normalizeAlgorithm(
                        parsed?.algorithm ?: g(iTotpAlg).ifBlank { "SHA1" })
                    if (Totp.validateSecret(secret) != null ||
                        Totp.validateParams(digits, period, alg) != null) badTotp++
                    out.add(FieldItem(
                        type = FieldTypes.TOTP, label = "二次验证",
                        value = secret, secret = true,
                        totpDigits = digits, totpPeriod = period,
                        totpAlgorithm = alg))
                }
                add(FieldTypes.NOTE, "备注", g(iNote))
                if (fieldsRaw.isNotBlank()) {
                    out.addAll(parseBitwardenFields(fieldsRaw))
                }
                out
            }
            val catName = g(iCategory).ifBlank { g(iTags) }
            if (catName.isNotBlank() && catName != "未分类") {
                val color = g(iCatColor).toLongOrNull() ?: 0xFF2F7CF6
                val icon = g(iCatIcon).ifBlank { "🏷️" }
                categoryStyles.putIfAbsent(catName, color to icon)
            }
            val expiry = parseExpiryStrict(g(iExpires))
            if (expiry == null) badExpiry++
            val remindRaw = g(iRemind)
            val remindParsed = remindRaw.toIntOrNull()
            val remind = when {
                remindRaw.isBlank() -> 3
                remindParsed == null -> { badRemind++; 3 }
                remindParsed !in 0..365 -> {
                    badRemind++; remindParsed.coerceIn(0, 365)
                }
                else -> remindParsed
            }
            val now = System.currentTimeMillis()
            val cleanTitle = if (title.length > 1 && title[0] == '\'' &&
                title[1] in "=+-@|%") title.substring(1) else title
            records.add(VaultRecord(
                title = cleanTitle.ifBlank { user.ifBlank { "未命名" } },
                favorite = g(iFavorite).lowercase() in
                    listOf("1", "true", "yes", "是", "y"),
                categoryId = "",
                expiresAt = expiry ?: 0,
                remindDaysBefore = remind,
                createdAt = parseExpiryStrict(g(iCreated))?.takeIf { it > 0 } ?: now,
                updatedAt = parseExpiryStrict(g(iUpdated))?.takeIf { it > 0 } ?: now,
                fields = fields
            ))
            categoryNames.add(if (catName == "未分类") "" else catName)
        }
        if (badExpiry > 0) warnings.add(
            "$badExpiry 条记录的过期时间无法识别，已按无过期导入，请检查")
        if (badRemind > 0) warnings.add(
            "$badRemind 条记录的提前提醒天数异常，已修正到 0–365")
        if (badTotp > 0) warnings.add(
            "$badTotp 条二次验证密钥/参数无效，已保留待修正或跳过，请检查")
        if (mergedEdits > 0) warnings.add(
            "检测到 $mergedEdits 处传统列（账号/密码等）与 fields 列不一致，" +
                "已按手改的传统列为准")
        if (badFieldsJson > 0) warnings.add(
            "$badFieldsJson 行 fields 列损坏，已改用传统列导入")
        return Parsed(records, categoryNames, categoryStyles, totps,
            skipped, warnings)
    }

    /**
     * 导入到现有库：完整去重（与现有及文件内重复都跳过）、
     * 只为真正导入的记录建分类（无幽灵分类）、独立验证器一并导入。
     * 调用方负责 save()。
     */
    fun importInto(data: VaultData, bytes: ByteArray): ImportResult {
        val decoded = decodeBytes(bytes)
        val parsed = parseRows(decoded.text, data.categories)
        val warnings = (decoded.warnings + parsed.warnings).toMutableList()
        val existingSigs = data.records.map {
            signature(it, data.categoryName(it.categoryId)
                .takeIf { n -> n != "未分类" } ?: "")
        }.toMutableSet()
        val fresh = mutableListOf<VaultRecord>()
        val freshCatNames = mutableListOf<String>()
        var duplicates = 0
        parsed.records.forEachIndexed { i, rec ->
            val catName = parsed.categoryNames[i]
            if (existingSigs.add(signature(rec, catName))) {
                fresh.add(rec); freshCatNames.add(catName)
            } else duplicates++
        }
        val newCategories = mutableListOf<String>()
        fresh.forEachIndexed { i, rec ->
            val catName = freshCatNames[i]
            if (catName.isBlank()) {
                rec.categoryId = ""
            } else {
                val existing = data.categories.firstOrNull { it.name == catName }
                if (existing != null) {
                    rec.categoryId = existing.id
                } else {
                    val (color, icon) = parsed.categoryStyles[catName]
                        ?: (0xFF2F7CF6L to "🏷️")
                    val created = Category(name = catName,
                        colorArgb = color, icon = CategoryIcons.normalize(icon))
                    data.categories.add(created)
                    rec.categoryId = created.id
                    newCategories.add(catName)
                }
            }
        }
        data.records.addAll(fresh)
        val existingTotpSigs = data.totps.map { totpSignature(it) }.toMutableSet()
        val freshTotps = parsed.totps.filter {
            existingTotpSigs.add(totpSignature(it))
        }
        duplicates += parsed.totps.size - freshTotps.size
        data.totps.addAll(freshTotps)
        return ImportResult(fresh, freshTotps, parsed.skipped, duplicates,
            newCategories, decoded.encoding, warnings)
    }

}

// ---------- 密码生成 ----------
object PasswordGen {
    fun generate(length: Int, lower: Boolean, upper: Boolean, digits: Boolean,
                 symbols: Boolean, readable: Boolean): String {
        val classes = mutableListOf<String>()
        if (lower) classes.add(
            if (readable) "abcdefghjkmnpqrstuvwxyz" else "abcdefghijklmnopqrstuvwxyz")
        if (upper) classes.add(
            if (readable) "ABCDEFGHJKMNPQRSTUVWXYZ" else "ABCDEFGHIJKLMNOPQRSTUVWXYZ")
        if (digits) classes.add(if (readable) "23456789" else "0123456789")
        if (symbols) classes.add("!@#\$%^&*()-_=+")
        if (classes.isEmpty()) classes.add("abcdefghijklmnopqrstuvwxyz")
        val pool = classes.joinToString("")
        val rng = SecureRandom()
        val len = length.coerceAtLeast(1)
        val chars = mutableListOf<Char>()
        // 勾选的每一类至少出现一个（长度小于类别数时按勾选顺序优先保证前几类）
        for (cls in classes) {
            if (chars.size >= len) break
            chars.add(cls[rng.nextInt(cls.length)])
        }
        while (chars.size < len) chars.add(pool[rng.nextInt(pool.length)])
        // Fisher-Yates 洗牌，保证字符位置无规律
        for (i in chars.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = chars[i]; chars[i] = chars[j]; chars[j] = tmp
        }
        return chars.joinToString("")
    }

    /**
     * 口令短语词表（213 个常见英文词，每词约 8 bit 熵）。
     * 自研词表，不抄任何现成词表文件。
     */
    val passphraseWords = listOf(
        "apple", "river", "mountain", "tiger", "ocean", "forest", "silver", "golden",
        "happy", "brave", "cloud", "stone", "bridge", "garden", "market", "window",
        "summer", "winter", "autumn", "spring", "morning", "evening", "thunder", "lightning",
        "rainbow", "crystal", "diamond", "copper", "iron", "velvet", "satin", "harbor",
        "island", "valley", "desert", "meadow", "canyon", "glacier", "volcano", "lagoon",
        "prairie", "tundra", "falcon", "eagle", "owl", "wolf", "bear", "lion",
        "zebra", "panda", "koala", "otter", "beaver", "maple", "cedar", "pine",
        "oak", "birch", "willow", "bamboo", "lotus", "orchid", "tulip", "coffee",
        "cocoa", "vanilla", "ginger", "pepper", "mint", "basil", "lemon", "melon",
        "peach", "violin", "piano", "guitar", "trumpet", "cello", "banjo", "harp",
        "flute", "drum", "horn", "rocket", "comet", "meteor", "orbit", "lunar",
        "solar", "stellar", "cosmic", "nebula", "quasar", "anchor", "sailor", "captain",
        "compass", "voyage", "beacon", "lighthouse", "tide", "wave", "shore", "castle",
        "tower", "palace", "temple", "cottage", "cabin", "villa", "mansion", "fortress",
        "dungeon", "knight", "wizard", "dragon", "phoenix", "unicorn", "griffin", "sphinx",
        "chimera", "hydra", "titan", "amber", "jade", "pearl", "ruby", "sapphire",
        "emerald", "topaz", "opal", "quartz", "garnet", "breeze", "storm", "frost",
        "snow", "rain", "mist", "fog", "dew", "drizzle", "cyclone", "cinder",
        "ember", "flame", "spark", "blaze", "inferno", "ash", "smoke", "steam",
        "vapor", "brook", "stream", "waterfall", "pond", "lake", "reservoir", "marsh",
        "swamp", "delta", "fjord", "cliff", "ridge", "summit", "peak", "slope",
        "plateau", "basin", "gorge", "ravine", "cavern", "saddle", "bridle", "harness",
        "stirrup", "rein", "spur", "boot", "glove", "helmet", "shield", "basket",
        "barrel", "crate", "chest", "trunk", "vault", "locker", "drawer", "shelf",
        "cabinet", "candle", "lantern", "torch", "lamp", "bulb", "flare", "signal",
        "mirror", "lens", "prism", "paper", "pencil", "brush", "canvas", "easel",
        "palette", "sketch", "portrait", "mural", "fresco")

    /**
     * 易记口令短语：随机抽 [wordCount] 个词用分隔符连接，
     * 可选首字母大写与末尾加一位数字。5 词约 40 bit，
     * 适合主密码这类需要人记的场景；账号密码仍建议随机长密码。
     */
    fun generatePassphrase(wordCount: Int, capitalize: Boolean = true,
                           includeNumber: Boolean = true,
                           separator: String = "-"): String {
        val rng = SecureRandom()
        val n = wordCount.coerceIn(3, 10)
        val parts = (1..n).map {
            val w = passphraseWords[rng.nextInt(passphraseWords.size)]
            if (capitalize) w.replaceFirstChar { it.uppercase() } else w
        }.toMutableList()
        if (includeNumber) parts.add(rng.nextInt(10).toString())
        return parts.joinToString(separator)
    }

    /** 纯数字 PIN 码 */
    fun generatePin(length: Int): String {
        val rng = SecureRandom()
        return (1..length).map { '0' + rng.nextInt(10) }.joinToString("")
    }

    private val commonWords = listOf(
        "password", "qwerty", "letmein", "admin", "welcome", "iloveyou",
        "woaini", "mima", "123456", "123123", "111111", "000000",
        "abc123", "a123456", "zxcvbn", "monkey", "dragon", "football")
    private val sequences = listOf(
        "01234567890123456789", "abcdefghijklmnopqrstuvwxyz",
        "qwertyuiopasdfghjklzxcvbnm")

    /**
     * 0..4 强度分。按有效熵粗估：长度为主、字符类为辅；
     * 长口令（多词/长串）不再被低估，Password123! 这类
     * 「常见词+数字+符号」的套路密码不再被高估。
     */
    fun strength(pw: String): Int {
        if (pw.isEmpty()) return 0
        val lower = pw.lowercase()
        // 常见词/键盘序/全同字符：套路明显，直接压到弱
        val stripped = lower.trim { !it.isLetterOrDigit() }
            .trimEnd { it.isDigit() }
        if (stripped in commonWords || lower in commonWords) return 1
        if (pw.toSet().size == 1) return 0
        if (sequences.any { it.contains(lower) || it.contains(lower.reversed()) })
            return 1
        val kinds = listOf(pw.any { it.isLowerCase() }, pw.any { it.isUpperCase() },
            pw.any { it.isDigit() }, pw.any { !it.isLetterOrDigit() }).count { it }
        val uniqueRatio = pw.toSet().size.toDouble() / pw.length
        var score = when {
            pw.length >= 24 -> 4
            pw.length >= 18 -> 3
            pw.length >= 14 -> 3
            pw.length >= 11 -> 2
            pw.length >= 8 -> 1
            else -> 0
        }
        // 多字符类且长度够才加分；短密码凑齐四类也不虚高
        if (kinds >= 3 && pw.length >= 10) score++
        if (kinds == 4 && pw.length >= 16) score++
        // 重复字符占比过高（如 abababab…）降一档
        if (pw.length >= 8 && uniqueRatio < 0.35) score--
        // 含常见词片段且不长：降一档
        if (pw.length < 16 && commonWords.any { lower.contains(it) }) score--
        return score.coerceIn(0, 4)
    }
}

// ---------- 稳定性与数据安全（纯逻辑，可单测） ----------

/**
 * 生成历史：只存内存，绝不落盘。锁定时由 Session.lock 清除，
 * 关生成器页不清除（同一次解锁内可回看刚生成的）。
 */
object GenHistory {
    const val LIMIT = 10
    private val items = mutableListOf<String>()
    fun add(value: String) {
        if (value.isBlank()) return
        items.remove(value)
        items.add(0, value)
        while (items.size > LIMIT) items.removeAt(items.lastIndex)
    }
    fun list(): List<String> = items.toList()
    fun clear() { items.clear() }
    fun isEmpty() = items.isEmpty()
}

/** 自动加密备份文件命名与轮换（纯逻辑，可单测） */
object AutoBackupFiles {
    const val KEEP = 5
    private val nameRegex =
        Regex("^mixia-auto-(\\d{8})-(\\d{6})-r(\\d+)\\.mbx$")

    fun fileName(now: Long, rev: Long): String {
        val stamp = java.text.SimpleDateFormat(
            "yyyyMMdd-HHmmss", java.util.Locale.CHINA)
            .format(java.util.Date(now))
        return "mixia-auto-$stamp-r$rev.mbx"
    }

    fun isAutoBackupName(name: String): Boolean = nameRegex.matches(name)

    /**
     * 轮换：只认自己命名格式的文件（用户文件夹里的其他文件绝不碰），
     * 按文件名时间序保留最近 [keep] 份，返回应删除的旧文件名。
     */
    fun toDelete(existingNames: List<String>, keep: Int = KEEP): List<String> {
        val ours = existingNames.filter { isAutoBackupName(it) }.sorted()
        return if (ours.size <= keep) emptyList()
        else ours.dropLast(keep)
    }
}

/**
 * 自动锁定策略（秒制）：-1 = 立即（切后台/息屏立刻锁），0 = 永不，
 * 正数 = 切后台多少秒后锁。7 档由用户自选（v1.1.2 真机反馈：
 * 复制填完回来反复指纹太繁琐，档位细化但不堆砌）。
 * 值存 prefs autoLockSec。
 */
object AutoLockPolicy {
    const val IMMEDIATE = -1
    const val NEVER = 0
    const val DEFAULT_SECONDS = 300
    val options = listOf(IMMEDIATE, 30, 60, 180, 300, 900, NEVER)

    fun label(seconds: Int): String = when (seconds) {
        IMMEDIATE -> "立即"
        NEVER -> "永不"
        30 -> "30秒"
        else -> "${seconds / 60}分钟"
    }

    fun describe(seconds: Int): String = when (seconds) {
        IMMEDIATE -> "切到后台或息屏立刻锁定（应用内打开链接/分享/" +
            "选文件回来 2 分钟内免验证），前台无操作 1 分钟锁定"
        NEVER -> "切后台不自动锁定（息屏仍会锁定）"
        30 -> "切到后台 30 秒后锁定，30 秒内回来免验证；应用内" +
            "打开链接/分享/选文件回来 2 分钟内免验证；前台无操作 1 分钟锁定"
        else -> "切到后台或前台无操作 ${seconds / 60} 分钟后自动锁定，" +
            "未到时回来免验证"
    }

    /** 任意存值归一到合法档位（防损坏值让设置页无选中项） */
    fun normalize(seconds: Int): Int =
        if (seconds in options) seconds else DEFAULT_SECONDS

    /** 在后台停留 [elapsedMs] 后回到前台时是否应锁定 */
    fun shouldLockAfterBackground(seconds: Int, elapsedMs: Long): Boolean =
        when {
            seconds == IMMEDIATE -> elapsedMs >= 0
            seconds <= 0 -> false
            else -> elapsedMs > seconds * 1000L
        }

    /**
     * 应用内主动外部跳转（打开链接/分享/选文件/扫码/系统设置）的
     * 豁免窗口：至少 2 分钟（立即档也给操作时间），宽限档位更长
     * 时与宽限一致。旧实现固定 2 分钟与档位脱节，且豁免标记在
     * 每次 onStart 无条件清除，分享面板等中间态的 onStart 会先
     * 吃掉豁免，真正从外部回来反而被锁；回主页则按宽限计时
     * 不锁——逻辑看起来反了（用户实测）。
     */
    const val EXTERNAL_JUMP_MIN_EXEMPT_MS = 120_000L

    fun externalJumpExemptMs(seconds: Int): Long = when {
        seconds == NEVER -> Long.MAX_VALUE
        seconds == IMMEDIATE -> EXTERNAL_JUMP_MIN_EXEMPT_MS
        else -> maxOf(EXTERNAL_JUMP_MIN_EXEMPT_MS, seconds * 1000L)
    }

    /**
     * 回到前台统一判定：[externalJumpElapsedMs] 非空表示本次离开
     * 是应用内主动外部跳转、距跳转时刻的毫秒数。豁免窗口内回来
     * 免验证停原页面；普通切后台（回主页/切其他应用）按档位
     * 计时，超时才锁。外部跳转超过豁免窗口同样按档位判定。
     */
    fun shouldLockOnReturn(seconds: Int, backgroundElapsedMs: Long,
                           externalJumpElapsedMs: Long?): Boolean {
        if (externalJumpElapsedMs != null &&
            externalJumpElapsedMs in 0..externalJumpExemptMs(seconds)) {
            return false
        }
        return shouldLockAfterBackground(seconds, backgroundElapsedMs)
    }

    /**
     * 前台闲置上限：立即档 1 分钟；定时档与后台同档但不少于 1 分钟
     * （30 秒档是给切后台复制粘贴的宽限，前台盯着看不该 30 秒就锁）；
     * 永不档不锁。
     */
    fun foregroundIdleLimitMs(seconds: Int): Long = when {
        seconds == IMMEDIATE -> 60_000L
        seconds <= 0 -> Long.MAX_VALUE
        else -> maxOf(seconds, 60) * 1000L
    }

    fun shouldLockAfterForegroundIdle(seconds: Int, idleMs: Long): Boolean =
        idleMs > foregroundIdleLimitMs(seconds)

    // ---------- 后台到点真锁定 + 锁定通知状态一致（v1.0.1） ----------
    // 旧实现只在回前台时判定超时：切后台超过档位后、回来之前，
    // 内存会话其实还没锁，通知栏一直挂着「保险箱已解锁」，
    // 进程被系统杀掉后通知还残留（用户实测）。现在切后台就按
    // 截止时刻排闹钟，到点在后台真正锁定并撤通知；通知本身
    // 带 setTimeoutAfter 与截止对齐，进程死了系统也会自动撤。

    /** 看门狗复查间隔：永不档/前台无截止时刻时靠它续通知超时 */
    const val WATCHDOG_MS = 600_000L // 10 分钟

    /** 通知超时比下一次复查多留的余量：闹钟被 Doze 配额拖延时
     *  通知不先消失；进程被杀时残留最多多这 5 分钟 */
    const val NOTIFICATION_TIMEOUT_BUFFER_MS = 300_000L

    /** 后台截止后通知超时余量：到点闹钟锁定会主动撤通知，
     *  超时只是进程被杀的兜底，留 30 秒防闹钟微延迟先撤 */
    const val DEADLINE_TIMEOUT_BUFFER_MS = 30_000L

    /**
     * 切后台后的自动锁截止时刻（单调时钟 elapsedRealtime 口径）。
     * 返回 null = 没有截止（永不档，或根本没切后台）。
     * 立即档无外部跳转：切后台即截止（onStop 已同步锁，这里是
     * 回调丢失时的闹钟兜底）；有外部跳转：豁免窗口结束才截止。
     * 定时档：档位截止与外部跳转豁免截止取较晚者——豁免至少
     * 2 分钟，30 秒/1 分钟档去浏览器填密码不会被闹钟提前锁。
     */
    fun backgroundDeadlineElapsed(seconds: Int,
                                  backgroundedAtElapsed: Long,
                                  externalJumpActiveAtElapsed: Long): Long? {
        if (backgroundedAtElapsed == 0L) return null
        if (seconds == NEVER) return null
        val tierDeadline = if (seconds == IMMEDIATE) backgroundedAtElapsed
            else backgroundedAtElapsed + seconds * 1000L
        if (externalJumpActiveAtElapsed == 0L) return tierDeadline
        val exemptDeadline = externalJumpActiveAtElapsed +
            externalJumpExemptMs(seconds)
        return maxOf(tierDeadline, exemptDeadline)
    }

    /**
     * 后台闹钟触发时是否真的该锁。迟到闹钟绝不能锁正在用的
     * 前台会话：已回前台（backgroundedAt 清零或 foreground）
     * 一律不锁；配置变化重建窗口（skipLockCheck）不锁；
     * 永不档不锁；未到截止（档位被改长/闹钟是旧的）不锁，
     * 由调用方按新截止重排。
     */
    fun shouldLockAtAlarm(seconds: Int, nowElapsed: Long,
                          backgroundedAtElapsed: Long,
                          externalJumpActiveAtElapsed: Long,
                          foreground: Boolean,
                          skipLockCheck: Boolean): Boolean {
        if (foreground || skipLockCheck) return false
        val deadline = backgroundDeadlineElapsed(
            seconds, backgroundedAtElapsed, externalJumpActiveAtElapsed)
            ?: return false
        return nowElapsed >= deadline
    }

    /**
     * 下一次闹钟复查的延迟（毫秒），null = 不用排闹钟。
     * 后台有截止：到截止时刻（已过期则 0，立刻触发锁定）。
     * 后台永不档 / 前台：只为续锁定通知的超时排看门狗，
     * 通知不会显示时（开关关/无权限/渠道关）不排，省电；
     * 前台间隔取闲置上限与看门狗较小者，闲置锁到点前先复查
     * 一次（用户在用就续通知，用户没动则闲置锁撤通知）。
     */
    fun nextCheckDelayMs(seconds: Int, nowElapsed: Long,
                         backgroundedAtElapsed: Long,
                         externalJumpActiveAtElapsed: Long,
                         lastInteractionElapsed: Long,
                         notificationWouldShow: Boolean): Long? {
        val deadline = backgroundDeadlineElapsed(
            seconds, backgroundedAtElapsed, externalJumpActiveAtElapsed)
        if (deadline != null) return (deadline - nowElapsed).coerceAtLeast(0)
        if (!notificationWouldShow) return null
        if (backgroundedAtElapsed != 0L) return WATCHDOG_MS // 永不档后台
        // 前台（含 paused 中间态）：按闲置剩余与看门狗取小，
        // 下限 5 秒防闲置已超限时闹钟连环触发（UI 闲置检查
        // 5 秒一轮会先锁，闹钟只是备份）
        val idleLimit = foregroundIdleLimitMs(seconds)
        if (idleLimit == Long.MAX_VALUE) return WATCHDOG_MS
        val idleRemaining = lastInteractionElapsed + idleLimit - nowElapsed
        return idleRemaining.coerceIn(5_000L, WATCHDOG_MS)
    }

    /**
     * 锁定通知的 setTimeoutAfter（毫秒）：系统到时自动撤通知，
     * 哪怕进程已被杀。后台有截止时与截止对齐（+30 秒余量）；
     * 其余情况（前台/永不档）覆盖到下一次看门狗复查 +5 分钟，
     * 复查时仍解锁就重发续期、已锁/进程重启就撤，通知永远
     * 不会无限残留。划掉重发时按当前状态重新算，不会重发后
     * 又无限挂着。
     */
    fun notificationTimeoutMs(seconds: Int, nowElapsed: Long,
                              backgroundedAtElapsed: Long,
                              externalJumpActiveAtElapsed: Long,
                              lastInteractionElapsed: Long): Long {
        val deadline = backgroundDeadlineElapsed(
            seconds, backgroundedAtElapsed, externalJumpActiveAtElapsed)
        if (deadline != null) {
            return (deadline - nowElapsed).coerceAtLeast(0) +
                DEADLINE_TIMEOUT_BUFFER_MS
        }
        val next = nextCheckDelayMs(seconds, nowElapsed,
            backgroundedAtElapsed, externalJumpActiveAtElapsed,
            lastInteractionElapsed, notificationWouldShow = true)
            ?: WATCHDOG_MS
        return next + NOTIFICATION_TIMEOUT_BUFFER_MS
    }
}

/** 分类排序纯逻辑（可单测）：与相邻「可见」分类换位 */
object CategoryOrder {
    /**
     * 把 [id] 分类向 [delta] 方向（-1 上 / +1 下）移动一格：
     * 与相邻的可见分类交换在全表中的位置。搜索过滤时只与看得见的
     * 邻居换位，避免和隐藏分类换了位用户却看不出变化。
     * [visibleIds] 为 null 表示不过滤。成功换位返回 true。
     */
    fun move(categories: MutableList<Category>, id: String, delta: Int,
             visibleIds: Set<String>? = null): Boolean {
        val from = categories.indexOfFirst { it.id == id }
        if (from < 0 || delta == 0) return false
        var to = from + delta
        while (to in categories.indices &&
            visibleIds != null && categories[to].id !in visibleIds) {
            to += delta
        }
        if (to !in categories.indices) return false
        val tmp = categories[from]
        categories[from] = categories[to]
        categories[to] = tmp
        return true
    }

    /** [id] 在可见序里是否还能向 [delta] 方向移动（箭头置灰判定） */
    fun canMove(categories: List<Category>, id: String, delta: Int,
                visibleIds: Set<String>? = null): Boolean {
        val from = categories.indexOfFirst { it.id == id }
        if (from < 0) return false
        var to = from + delta
        while (to in categories.indices &&
            visibleIds != null && categories[to].id !in visibleIds) {
            to += delta
        }
        return to in categories.indices
    }
}

/** 剪贴板清理判定（纯逻辑，可单测） */
object ClipboardClearPolicy {
    enum class ReadState {
        /** 读得到且确是密匣复制的内容（label 或内容哈希命中） */
        OURS,
        /** 读得到且是用户后来复制的其他内容，绝不能清 */
        OTHER,
        /** 剪贴板为空，无需清 */
        EMPTY,
        /** 读不到：安卓10+ 后台应用读剪贴板被系统拦截（primaryClip=null），
         *  或 OEM 剪贴板改写了 label。此时不能因「读不到」就放弃清理，
         *  否则切到别的 App 粘贴后秘密永远留在剪贴板（v1.1.0 真机反馈）。
         *  token 仍是最新一次复制时按时尝试清；用户若在窗口内改复制了
         *  其他内容，前台监听会先作废 token（见 ClipboardGuard）。 */
        UNREADABLE
    }

    /**
     * 是否可以「盲清」（读不到也写空）：只允许闹钟/Handler/锁定等
     * 后台路径，此时秘密残留代价大于误清，且用户改复制其他内容时
     * 前台监听通常已作废 token。回前台的补清检查绝不能盲清——
     * onStart/onResume 时窗口还没拿到焦点，安卓10+ 读剪贴板返回
     * null（UNREADABLE），若此时盲写，用户在别的 App 新复制的
     * 内容会在焦点到手、能读到 OTHER 之前就被清掉，OTHER 保护
     * 形同虚设。回前台只认读得到的判定，读不到就保留待补清标记，
     * 等 onWindowFocusChanged(true) 焦点真正到手后再查。
     */
    fun shouldBlindClear(state: ReadState,
                         verifiedForeground: Boolean): Boolean =
        state == ReadState.OURS ||
            (state == ReadState.UNREADABLE && !verifiedForeground)

    /** 清理写完读回验证后短重试的上限（防无限循环） */
    const val MAX_CLEAR_RETRIES = 3

    /**
     * 清理写完读回验证后是否保留「待补清」标记：写空后必须读回
     * 确认。读回 EMPTY（已空）或 OTHER（已是用户新复制的内容，
     * 绝不能再动）才解除标记；读回仍是 OURS 说明写被系统/ROM
     * 静默忽略（不抛异常），读回 UNREADABLE 说明无法验证（后台
     * 拦截、焦点未稳或 clearPrimaryClip 后 primaryClip 为 null），
     * 两者都保留标记等焦点补清/闹钟重试，绝不能乐观地当已清掉
     * 删 token，否则秘密一直残留（真机反馈：剪贴板清不掉）。
     * 注意验证顺序：先 setPrimaryClip 空文本并读回 EMPTY 才算
     * 验证通过，之后再 clearPrimaryClip 收尾；若先 clear 再读，
     * primaryClip 本来就是 null，永远读回 UNREADABLE、标记
     * 永远解不掉。
     */
    fun retainPendingAfterClear(writeOk: Boolean,
                                readback: ReadState): Boolean =
        readback == ReadState.OURS || readback == ReadState.UNREADABLE

    /**
     * 读回仍是 OURS（写被静默忽略）时安排有限次短重试：焦点刚
     * 到手/生物识别弹窗刚关闭的瞬间写可能被忽略，稍等再试常能
     * 成功；超过上限就停，靠待补清标记等下次回前台/闹钟重试，
     * 不无限刷。读回 UNREADABLE 不走盲重试，走有界复查
     * （shouldRecheckAfterUnreadable，只读判定不盲写）。
     */
    fun shouldRetryClear(readback: ReadState, attempt: Int): Boolean =
        readback == ReadState.OURS && attempt < MAX_CLEAR_RETRIES

    /** 焦点到手仍读不到时有界复查（焦点/剪贴板服务可能还没稳） */
    fun shouldRecheckAfterUnreadable(attempt: Int): Boolean =
        attempt < MAX_CLEAR_RETRIES

    /** 回前台补清判定：已过清理时刻，或有未确认的待补清标记 */
    fun shouldRecheckOnForeground(copiedAtMs: Long, seconds: Int,
                                  nowMs: Long, pending: Boolean): Boolean =
        pending || isExpired(copiedAtMs, seconds, nowMs)

    /** 是否已到清理时刻；seconds<=0 表示不自动清理 */
    fun isExpired(copiedAtMs: Long, seconds: Int, nowMs: Long): Boolean =
        seconds > 0 && copiedAtMs > 0 && nowMs >= copiedAtMs + seconds * 1000L

    /** 键盘弹起时是否收起底栏/页头，给搜索结果让位（ime 高度>0 即弹起） */
    fun imeVisible(imeBottomPx: Int): Boolean = imeBottomPx > 0
}

/**
 * 复制时敏感标记（ClipDescription.EXTRA_IS_SENSITIVE）判定。
 * 用户实测：系统剪贴板会被清理，但输入法自带剪贴板历史里还留着。
 * 敏感标记是安卓13+ 的官方信号：系统不显示复制预览，合规输入法
 * 不把内容记入自己的剪贴板历史。标记本身在所有系统版本都写入
 * （旧系统忽略、认这个标记的输入法照样能读到），不按版本门控。
 * 保密字段（密码/二次验证/开了保密开关的字段）恒标记，
 * 不受设置影响；非保密字段（账号/链接/备注）由设置决定，默认
 * 一并标记——账号同样不该进输入法历史。注意：输入法自带历史
 * 不受应用控制，不认标记的输入法仍可能记录，设置页已如实说明。
 */
object ClipboardSensitivePolicy {
    /** 字段本身是否保密（与 VaultRecord.isSecretField 同口径） */
    fun isSecretField(f: FieldItem): Boolean = f.secret ||
        f.type == FieldTypes.PASSWORD || f.type == FieldTypes.TOTP

    /** 本次复制是否打敏感标记：保密恒打，非保密看设置（默认打） */
    fun shouldMark(isSecret: Boolean, markNonSecret: Boolean): Boolean =
        isSecret || markNonSecret
}

/**
 * 键盘可见性判定（纯逻辑，可单测）。
 *
 * 根因（v1.2.0 真机截图）：App 未开启 edge-to-edge
 * （未 setDecorFitsSystemWindows(false)），Manifest 又是 adjustResize，
 * 系统靠缩小窗口给键盘让位并消费 IME inset，Compose 的
 * WindowInsets.ime 读到的高度恒为 0——v1.1.1 的「键盘弹起收起
 * 页头/分类/排序/底栏」因此从未生效。
 *
 * 可靠信号是窗口本身被压矮：以同一宽度下见过的最大窗口高度为
 * 基线（无键盘高度），当前高度比基线矮超过阈值（且超过基线
 * 15%）即键盘弹起。宽度变化（旋转/分屏）重置基线，避免把
 * 横屏的矮窗口误判为键盘。导航栏显隐等小高度变化低于阈值，
 * 不会误触发。
 */
object KeyboardVisibilityPolicy {
    /** 返回 (基线宽度, 基线高度)；宽度变化时以当前高度重新起基线 */
    fun updatedBaseline(prevWidth: Int, prevHeight: Int,
                        width: Int, height: Int): Pair<Int, Int> =
        if (width != prevWidth) width to height
        else width to maxOf(prevHeight, height)

    fun isVisible(baselineHeightPx: Int, currentHeightPx: Int,
                  minShrinkPx: Int): Boolean {
        if (baselineHeightPx <= 0 || currentHeightPx <= 0) return false
        val shrink = baselineHeightPx - currentHeightPx
        return shrink > maxOf(minShrinkPx, baselineHeightPx * 15 / 100)
    }
}

/** 解锁失败退避：连续失败 5 次起等待 30 秒，之后翻倍，上限 5 分钟 */
object UnlockBackoff {
    fun waitSeconds(failures: Int): Long = when {
        failures < 5 -> 0
        failures == 5 -> 30
        failures == 6 -> 60
        failures == 7 -> 120
        failures == 8 -> 240
        else -> 300
    }

    /**
     * 剩余等待秒数：同一开机周期内用单调时钟（改系统时间绕不过），
     * 重启后单调时钟重置，改用墙钟截止时间兜底。
     */
    fun remainingSeconds(nowWallMs: Long, nowElapsedMs: Long,
                         untilWallMs: Long, untilElapsedMs: Long,
                         sameBoot: Boolean): Long {
        val remainMs = if (sameBoot && untilElapsedMs > 0) {
            untilElapsedMs - nowElapsedMs
        } else {
            untilWallMs - nowWallMs
        }
        if (remainMs <= 0) return 0
        return (remainMs + 999) / 1000
    }
}

/** 生物识别错误码 -> 中文提示，系统英文不再透传 */
object BiometricErrors {
    fun message(code: Int): String = when (code) {
        1 -> "生物识别硬件暂不可用，请用主密码解锁"
        2 -> "没识别清楚，请重试或用主密码解锁"
        3 -> "生物识别超时，请重试或用主密码解锁"
        4 -> "生物识别存储空间不足，请用主密码解锁"
        5 -> "生物识别已取消"
        7 -> "尝试次数过多，生物识别暂时锁定，请用主密码解锁"
        8 -> "生物识别被系统中断，请重试"
        9 -> "生物识别已锁定，请用主密码解锁后重新开启"
        10 -> "生物识别已取消"
        11 -> "此设备未录入指纹或人脸，请先在系统设置中录入"
        12 -> "此设备没有生物识别硬件"
        13 -> "已选择使用主密码"
        14 -> "此设备未设置锁屏密码，无法使用生物识别"
        15 -> "系统需要安全更新后才能使用生物识别"
        else -> "生物识别失败，请用主密码解锁"
    }
    fun isCancel(code: Int): Boolean = code == 5 || code == 10 || code == 13
}

/** 备份提醒：超过 30 天未备份时提醒；关闭后 7 天内不再提醒 */
object BackupReminder {
    const val INTERVAL_DAYS = 30L
    const val DISMISS_DAYS = 7L
    fun shouldRemind(lastBackupAt: Long, dismissedAt: Long,
                     now: Long = System.currentTimeMillis()): Boolean {
        if (dismissedAt > 0 &&
            now - dismissedAt < DISMISS_DAYS * 24 * 3600 * 1000) return false
        if (lastBackupAt <= 0) return true
        return now - lastBackupAt >= INTERVAL_DAYS * 24 * 3600 * 1000
    }
}

/** 密码库排序方式 */
enum class RecordSort { RECENT, NAME, CREATED, EXPIRY }

fun sortRecords(records: List<VaultRecord>, sort: RecordSort,
                nameKey: (VaultRecord) -> String = { it.title.lowercase() }
): List<VaultRecord> =
    when (sort) {
        // 最近使用只看使用时间（没用过按创建时间兜底），编辑不霸榜
        RecordSort.RECENT -> records.sortedByDescending {
            if (it.lastUsedAt > 0) it.lastUsedAt else it.createdAt }
        RecordSort.NAME -> records.sortedBy { nameKey(it) }
        RecordSort.CREATED -> records.sortedByDescending { it.createdAt }
        // 有过期时间的在前（越早到期越靠前），无过期的在后按最近使用
        RecordSort.EXPIRY -> records.sortedWith(
            compareBy<VaultRecord> { if (it.expiresAt > 0) 0 else 1 }
                .thenBy { if (it.expiresAt > 0) it.expiresAt else Long.MAX_VALUE }
                .thenByDescending { maxOf(it.lastUsedAt, it.updatedAt) })
    }

/**
 * 搜索相关度分档（越小越靠前）：标题完全命中 < 标题前缀命中 <
 * 标题包含/拼音首字母命中 < 分类名（或其拼音首字母）命中 <
 * 字段命中（自定义标签、非保密字段值；「含保密字段」开时含保密值）。
 * 保密字段值默认不参与分档，与搜索索引同口径，旁观者无法靠
 * 排序位置逐字试探保密内容。多关键词时逐词分档，取最差一档
 * 为整条档位（每个词都得命中才进结果，最弱一环决定相关度），
 * 同档再比各词档位之和。
 */
object SearchRelevance {
    const val TIER_TITLE_EXACT = 0
    const val TIER_TITLE_PREFIX = 1
    const val TIER_TITLE_CONTAINS = 2
    const val TIER_CATEGORY = 3
    const val TIER_FIELD = 4
    const val TIER_NONE = 5

    /** 名称本身的分档（分类搜索共用）：完全/前缀/包含或拼音首字母 */
    fun nameTier(name: String, pinyinInitials: String, token: String): Int {
        val n = name.trim().lowercase()
        val t = token.trim().lowercase()
        if (t.isEmpty()) return TIER_NONE
        return when {
            n == t -> TIER_TITLE_EXACT
            n.startsWith(t) -> TIER_TITLE_PREFIX
            n.contains(t) || pinyinInitials.lowercase().contains(t) ->
                TIER_TITLE_CONTAINS
            else -> TIER_NONE
        }
    }

    private fun tokenTier(rec: VaultRecord, categoryName: String,
                          titlePinyin: String, categoryPinyin: String,
                          token: String,
                          includeSecretValues: Boolean): Int {
        val titleTier = nameTier(rec.title, titlePinyin, token)
        if (titleTier != TIER_NONE) return titleTier
        val t = token.trim().lowercase()
        if (categoryName.lowercase().contains(t) ||
            categoryPinyin.lowercase().contains(t)) return TIER_CATEGORY
        val fieldHit = rec.fields.any { f ->
            // 与搜索索引同口径：默认标签不算命中，只认自定义标签
            (f.label.isNotBlank() &&
                f.label != FieldTypes.defaultLabel(f.type) &&
                f.label.lowercase().contains(t)) ||
                ((includeSecretValues || !rec.isSecretField(f)) &&
                    f.value.lowercase().contains(t))
        }
        return if (fieldHit) TIER_FIELD else TIER_NONE
    }

    /** 整条记录对搜索词的档位；空白搜索返回 TIER_NONE（不参与排序） */
    fun tier(rec: VaultRecord, query: String, categoryName: String = "",
             titlePinyin: String = "", categoryPinyin: String = "",
             includeSecretValues: Boolean = false): Int {
        val tokens = query.trim().lowercase()
            .split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return TIER_NONE
        return tokens.maxOf {
            tokenTier(rec, categoryName, titlePinyin, categoryPinyin,
                it, includeSecretValues)
        }
    }

    private fun tierSum(rec: VaultRecord, query: String,
                        categoryName: String, titlePinyin: String,
                        categoryPinyin: String,
                        includeSecretValues: Boolean): Int =
        query.trim().lowercase().split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .sumOf {
                tokenTier(rec, categoryName, titlePinyin, categoryPinyin,
                    it, includeSecretValues)
            }

    /**
     * 搜索结果排序：先按用户所选排序，再按相关度档位稳定重排，
     * 同档保持用户排序；不搜索时与 [sortRecords] 完全一致。
     * 收藏没有置顶规则（只是筛选分区），搜索时不额外叠加。
     */
    fun sortResults(records: List<VaultRecord>, query: String,
                    sort: RecordSort,
                    nameKey: (VaultRecord) -> String =
                        { it.title.lowercase() },
                    categoryName: (VaultRecord) -> String = { "" },
                    titlePinyin: (VaultRecord) -> String = { "" },
                    categoryPinyin: (VaultRecord) -> String = { "" },
                    includeSecretValues: Boolean = false
    ): List<VaultRecord> {
        val byUserSort = sortRecords(records, sort, nameKey)
        if (query.isBlank()) return byUserSort
        return byUserSort.sortedWith(
            compareBy<VaultRecord> {
                tier(it, query, categoryName(it), titlePinyin(it),
                    categoryPinyin(it), includeSecretValues)
            }.thenBy {
                tierSum(it, query, categoryName(it), titlePinyin(it),
                    categoryPinyin(it), includeSecretValues)
            })
    }
}

/**
 * 原子写 + 上一版 .bak + 加密快照轮换。
 * 写流程：写临时文件并 fsync -> 现文件复制为 .bak -> 临时文件 rename 替换现文件，
 * 任一步崩溃都不会把主文件写坏一半。
 */
object AtomicFiles {
    fun backupOf(file: java.io.File) = java.io.File(file.parentFile, file.name + ".bak")

    /**
     * keepBackup=false 时不保留 .bak（改主密码/导入恢复后旧密码的
     * 副本必须清掉，否则旧密码能把整个库回滚）。
     */
    fun writeAtomic(file: java.io.File, bytes: ByteArray, keepBackup: Boolean = true) {
        val dir = file.parentFile
        dir?.mkdirs()
        // 唯一临时名：并发/残留不互相踩；失败绝不原地截断写主文件
        val uniq = "${System.nanoTime()}-${Thread.currentThread().id}"
        val tmp = java.io.File(dir, file.name + "." + uniq + ".tmp")
        try {
            java.io.FileOutputStream(tmp).use { out ->
                out.write(bytes); out.flush(); out.fd.sync()
            }
            if (tmp.length() != bytes.size.toLong()) {
                throw java.io.IOException("保存文件失败：写入不完整")
            }
            if (file.exists() && keepBackup) {
                val bakTmp = java.io.File(dir, file.name + ".bak." + uniq + ".tmp")
                try {
                    file.inputStream().use { input ->
                        java.io.FileOutputStream(bakTmp).use { out ->
                            input.copyTo(out); out.flush(); out.fd.sync()
                        }
                    }
                    // .bak 更新失败就中止本次写入：绝不原地截断覆盖，
                    // 否则崩溃时主文件与 .bak 可能同时损坏
                    if (!bakTmp.renameTo(backupOf(file))) {
                        throw java.io.IOException("更新本地备份失败")
                    }
                    syncDir(dir)
                } finally {
                    bakTmp.delete()
                }
            }
            if (!tmp.renameTo(file)) {
                throw java.io.IOException("保存文件失败")
            }
            syncDir(dir)
        } finally {
            tmp.delete()
        }
        if (!keepBackup) backupOf(file).delete()
    }

    /** 目录 fsync：rename 后断电也不丢目录项（不支持的平台静默跳过） */
    private fun syncDir(dir: java.io.File?) {
        if (dir == null) return
        runCatching {
            java.io.FileInputStream(dir).use { it.channel.force(true) }
        }
    }

    /** 删除 .bak（彻底删除/改密后清旧副本用），返回是否已不存在 */
    fun deleteBackup(file: java.io.File): Boolean {
        val bak = backupOf(file)
        return !bak.exists() || bak.delete()
    }

    /** 清空全部快照（含残留 .tmp/.bak 孤儿），返回删除份数；有删不掉的抛异常 */
    fun clearSnapshots(dir: java.io.File): Int {
        val files = dir.listFiles()?.filter {
            it.name.startsWith("snap-")
        } ?: return 0
        var removed = 0
        files.forEach {
            if (it.delete()) removed++
            else throw java.io.IOException("清理旧留底失败：${it.name}")
        }
        return removed
    }

    /**
     * 启动时清理崩溃残留：.tmp 加密副本、快照的 .bak 孤儿。
     * 主文件的 .bak 是正经回退副本，不在这里删。
     */
    fun cleanupTempFiles(dir: java.io.File) {
        dir.listFiles()?.filter {
            it.name.endsWith(".tmp") ||
                (it.name.startsWith("snap-") && it.name.endsWith(".bak"))
        }?.forEach { runCatching { it.delete() } }
    }

    /**
     * 快照文件名：snap-<时间戳>-<去重标记前12位>.mbx。
     * 去重标记由调用方用保险箱密钥 HMAC 明文得到（见 VaultStore），
     * 不是明文哈希：拿到文件名无法验证猜测的内容。
     */
    fun snapshotName(timestamp: Long, dedupeTag: String) =
        "snap-$timestamp-${dedupeTag.take(12)}.mbx"

    fun snapshotTagOf(name: String): String =
        name.removePrefix("snap-").substringAfter('-', "")
            .removeSuffix(".mbx")

    fun snapshotTimestampOf(name: String): Long =
        name.removePrefix("snap-").substringBefore('-').toLongOrNull() ?: 0L

    /** 轮换：按文件名里的时间戳数值排序（不是字符串序），只保留最近 keep 份 */
    fun snapshotsToPrune(names: List<String>, keep: Int = 5): List<String> =
        names.filter { it.startsWith("snap-") && it.endsWith(".mbx") }
            .sortedWith(compareByDescending<String> { snapshotTimestampOf(it) }
                .thenByDescending { it })
            .drop(keep)

    /**
     * 保存一份快照并轮换到最近 keep 份；与最新快照标记相同则跳过。
     * 快照不可变，不留 .bak；轮换删除失败抛异常，不再静默吞掉。
     */
    fun saveSnapshot(dir: java.io.File, bytes: ByteArray, dedupeTag: String,
                     now: Long = System.currentTimeMillis(), keep: Int = 5): Boolean {
        dir.mkdirs()
        cleanupTempFiles(dir)
        val existing = listSnapshots(dir)
        if (existing.firstOrNull()?.let { snapshotTagOf(it.name) } ==
            dedupeTag.take(12)) return false
        var target = java.io.File(dir, snapshotName(now, dedupeTag))
        if (target.exists()) {
            target = java.io.File(dir,
                snapshotName(now, dedupeTag + "-" + System.nanoTime()))
        }
        writeAtomic(target, bytes, keepBackup = false)
        snapshotsToPrune(listSnapshots(dir).map { it.name }, keep)
            .forEach {
                val f = java.io.File(dir, it)
                if (f.exists() && !f.delete()) {
                    throw java.io.IOException("清理旧留底失败：$it")
                }
            }
        return true
    }

    fun listSnapshots(dir: java.io.File): List<java.io.File> =
        (dir.listFiles { f -> f.name.startsWith("snap-") && f.name.endsWith(".mbx") }
            ?.toList() ?: emptyList())
            .sortedWith(compareByDescending<java.io.File> {
                snapshotTimestampOf(it.name)
            }.thenByDescending { it.lastModified() }.thenByDescending { it.name })
}

/**
 * 主密码策略：只约束新建/修改主密码，解锁与恢复旧备份不做任何拦截，
 * 已有弱密码用户不会被锁在门外（建议改密时再升级）。
 * 返回 null 表示通过，否则返回给用户看的拦截原因。
 */
object MasterPasswordPolicy {
    const val MIN_LENGTH = 10
    private val common = setOf(
        "password", "password1", "password123", "password123!", "1234567890",
        "123456789", "12345678", "qwerty123", "qwertyuiop", "1111111111",
        "0000000000", "abc1234567", "iloveyou12", "admin12345", "letmein123",
        "woaini1314", "5201314520", "a123456789", "qq12345678", "wo12345678"
    )
    private val sequences = listOf(
        "01234567890123456789", "abcdefghijklmnopqrstuvwxyz",
        "qwertyuiopasdfghjklzxcvbnm"
    )

    fun validate(pw: String): String? {
        if (pw.length < MIN_LENGTH) {
            return "主密码至少 $MIN_LENGTH 位，建议用一句好记的长口令"
        }
        val lower = pw.lowercase()
        if (lower in common) return "这个主密码太常见，容易被猜到，请换一个"
        if (pw.toSet().size == 1) return "主密码不能全部是同一个字符"
        if (sequences.any { it.contains(lower) || it.contains(lower.reversed()) }) {
            return "主密码不能是连续的数字或字母顺序"
        }
        val kinds = listOf(
            pw.any { it.isLowerCase() }, pw.any { it.isUpperCase() },
            pw.any { it.isDigit() }, pw.any { !it.isLetterOrDigit() }
        ).count { it }
        if (kinds == 1 && pw.length < 16) {
            return "只用一类字符时至少 16 位，或混合大小写、数字、符号"
        }
        if (PasswordGen.strength(pw) < 2 && pw.length < 16) {
            return "主密码强度不足：混合大小写、数字或符号，或加长到 16 位以上"
        }
        return null
    }
}

/**
 * 主密码提示：明文存本地 prefs，解锁页点开才显示。
 * 提示本身不加密，所以绝不能等于或包含主密码——校验在这里统一做，
 * 设置/修改/改密三处共用，避免某处漏检把密码明文落盘。
 */
object MasterPasswordHint {
    const val MAX_LENGTH = 100

    /** 规范化：去首尾空白、限长；空串表示未设置 */
    fun normalize(raw: String?): String =
        raw?.trim()?.take(MAX_LENGTH) ?: ""

    /** 返回错误文案，null 表示可用（空提示合法，表示不设置） */
    fun validate(hint: String, password: String): String? {
        val h = normalize(hint)
        if (h.isEmpty()) return null
        if (password.isNotEmpty() && h.contains(password)) {
            return "提示不能包含主密码本身，提示是明文保存的"
        }
        return null
    }
}

/**
* 主密码定期提醒：长期只靠指纹解锁容易把主密码忘掉，到期后解锁必须
* 手输一次主密码（跳过指纹快捷），输对刷新计时。默认关闭不打扰，
* 用户在安全设置里自选 7/14/30 天；输错走原有解锁退避，不锁死数据。
* 沿用旧「生物识别周期性主密码」的 prefs 键，老用户已选档位原样保留。
*/
object PasswordReminderPolicy {
    const val OFF = 0
    val options = listOf(OFF, 7, 14, 30)
    const val DEFAULT_DAYS = OFF

    fun normalize(days: Int): Int =
        if (days in options) days else DEFAULT_DAYS

    fun label(days: Int): String =
        if (days == OFF) "关闭" else "每 $days 天"

    fun describe(days: Int): String = when (days) {
        OFF -> "默认关闭，不打扰。开启后长期只靠指纹也不会忘主密码，" +
            "推荐每 14 天手输一次"
        else -> "每 $days 天解锁时须手输一次主密码（跳过指纹），" +
            "输对后重新计时；从保存设置时开始计"
    }

    /**
    * 是否到期必须手输主密码。[lastPasswordAt] 为上次手输主密码成功时刻，
    * 从未记录（<=0）视为到期；系统时间被调回过去（now < last）不误触发。
    */
    fun isDue(days: Int, lastPasswordAt: Long, now: Long): Boolean {
        if (normalize(days) == OFF) return false
        if (lastPasswordAt <= 0) return true
        if (now <= lastPasswordAt) return false
        return now - lastPasswordAt > days * 24L * 3600 * 1000
    }
}

/**
* 粘贴整段智能填充：把别人发来的一整段文字（账号/密码/链接/二次验证
* 密钥混在一起）拆成字段。纯逻辑可单测；UI 必须先预览确认再填入，
* 且只填空字段/新增字段，绝不覆盖已有内容。识别不了的行进备注，
* 一字不丢。保密项在预览里打码显示。
*/
object SmartPaste {
    /** 标题不是字段类型，用伪类型表示，填入时只填空标题 */
    const val TITLE = "title"
    const val MAX_TEXT_LENGTH = 20_000

    data class Item(
        val type: String,
        val label: String,
        val value: String,
        val secret: Boolean = FieldTypes.defaultSecret(type),
        val totpDigits: Int = 6,
        val totpPeriod: Int = 30,
        val totpAlgorithm: String = "SHA1"
) {
        val isTitle get() = type == TITLE
        /** 预览显示：保密项只露长度，明文不摆在预览里 */
        fun previewValue(): String =
            if (secret) "••••••（保密，${value.length} 位）" else value
    }

    data class Result(val items: List<Item>) {
        val isEmpty get() = items.isEmpty()
    }

    // 键名归一：小写、去空格/下划线/连字符
    private fun normKey(raw: String): String =
        raw.trim().lowercase().replace(Regex("[\\s_\\-·]"), "")

    private val titleKeys = setOf("标题", "名称", "网站", "站点", "应用",
        "软件", "平台", "服务", "name", "title", "site", "app", "service")
    private val usernameKeys = setOf("账号", "帐号", "账户", "用户名",
        "用户", "登录名", "登录账号", "登录帐号", "id", "username",
        "user", "account", "login", "userid", "邮箱", "email", "mail",
        "手机号", "手机", "电话", "phone", "tel", "mobile")
    private val passwordKeys = setOf("密码", "口令", "登录密码",
        "password", "pass", "pwd", "passwd", "passcode")
    private val urlKeys = setOf("链接", "网址", "地址", "url", "link",
        "website", "官网", "域名", "domain", "web")
    private val totpKeys = setOf("二次验证", "二次验证密钥", "验证码密钥", "验证密钥", "动态验证码密钥",
        "2fa", "totp", "otp", "密钥", "secretkey", "authenticator",
        "动态口令密钥", "totpsecret", "otpsecret")
    private val noteKeys = setOf("备注", "说明", "注释", "note",
        "notes", "remark", "remarks")
    private val recoveryKeys = setOf("恢复码", "备用码", "备用代码",
        "恢复代码", "recoverycode", "recoverycodes", "backupcode",
        "backupcodes")
    private val secretCustomKeys = setOf("身份证", "身份证号", "银行卡",
        "银行卡号", "卡号", "令牌", "token", "apikey", "私钥", "pin")

    private val allKeys: Set<String> = titleKeys + usernameKeys +
        passwordKeys + urlKeys + totpKeys + noteKeys + recoveryKeys +
        secretCustomKeys

    private val otpauthRegex = Regex("""otpauth://\S+""", RegexOption.IGNORE_CASE)
    private val urlRegex = Regex(
        """(?:https?://|www\.)[^\s，。；、）】」』"'<>]+""",
        RegexOption.IGNORE_CASE)
    private val emailRegex = Regex(
        """^[\w.+\-]+@[\w\-]+(?:\.[\w\-]+)+$""")
    private val phoneRegex = Regex("""^1[3-9]\d{9}$""")
    private val domainRegex = Regex(
        """^(?:www\.)?[a-zA-Z0-9\-]+(?:\.[a-zA-Z]{2,})+(?:/\S*)?$""")
    private val kvRegex = Regex("""^([^:：=]{1,24})\s*[:：=]\s*(.+)$""")

    private fun cleanValue(raw: String): String {
        var v = raw.trim()
        // 去掉整段包裹的引号/书名号，内部内容原样保留
        val pairs = listOf('"' to '"', '\'' to '\'',
            '\u201C' to '\u201D', '\u300C' to '\u300D', '\u3010' to '\u3011')
        for ((open, close) in pairs) {
            if (v.length >= 2 && v.first() == open && v.last() == close) {
                v = v.substring(1, v.lastIndex).trim()
                break
            }
        }
        return v
    }

    private fun cleanUrl(raw: String): String {
        var v = cleanValue(raw).trimEnd('。', '，', '；', '、', ')', '）',
            ']', '】', '.', ',', ';')
        if (v.startsWith("www.", ignoreCase = true)) v = "https://$v"
        return v
    }

    /** 裸 Base32 密钥判定：够长、合法、且像密钥不像普通密码 */
    private fun bareTotpSecret(line: String): String? {
        val grouped = line.contains(' ') || line.contains('-')
        val clean = Totp.normalizeSecret(line)
        if (clean.length < 16) return null
        if (!clean.all { it in 'A'..'Z' || it in '2'..'7' || it == '='}) {
            return null
        }
        // 无分隔的纯大写串很容易是普通密码：只认典型密钥长度
        if (!grouped && clean.length!in listOf(26, 32, 52, 64)) return null
        if (Totp.validateSecret(clean)!= null) return null
        return clean
    }

    fun parse(rawText: String): Result {
        var text = rawText.take(MAX_TEXT_LENGTH)
            .replace("\r\n", "\n").replace('\r', '\n')
        val items = mutableListOf<Item>()
        val noteLines = mutableListOf<String>()

        fun add(item: Item) {
            if (item.value.isBlank()) return
            val dup = items.any {
                it.type == item.type && it.label == item.label &&
                    it.value == item.value
            }
            if (!dup) items.add(item)
        }

        // 1) otpauth 链接：解析出密钥/发行方/账号，整段先摘走
        otpauthRegex.findAll(text).forEach { m ->
                val entry = runCatching {
                Totp.parseOtpauth(m.value.trimEnd('。', '，', '；', ')', '）'))
            }.getOrNull()
            if (entry!= null) {
                if (entry.issuer.isNotBlank()) {
                    add(Item(TITLE, "标题", entry.issuer, secret = false))
                }
                if (entry.account.isNotBlank()) {
                    add(Item(FieldTypes.USERNAME, "账号", entry.account))
                }
                add(Item(FieldTypes.TOTP, "二次验证", entry.secret,
                    totpDigits = entry.digits, totpPeriod = entry.period,
                    totpAlgorithm = entry.algorithm))
            } else {
                noteLines.add(m.value)
            }
        }
        text = otpauthRegex.replace(text, "\n")

        // 2) 同行多对「账号: x 密码: y」先按已知键名拆行
        val keyAlt = allKeys.filter { it.any { c -> c.code > 127}}
            .sortedByDescending { it.length}
            .joinToString("|") { Regex.escape(it)}
        if (keyAlt.isNotEmpty()) {
            text = text.replace(
                Regex("""(?<=\S)[ \t;；|]+(?=(?:$keyAlt)\s*[:：=])"""), "\n")
        }

        val lines = text.split("\n")
            .map { it.trim().trimStart('-', '•', '*', '·', ' ').trim()}
            .filter { it.isNotEmpty()}
        val hasLabeled = lines.any { line ->
                kvRegex.matchEntire(line)?.let {
                normKey(it.groupValues[1]) in allKeys
            } == true
        }

        lines.forEachIndexed { index, rawLine ->
                var line = rawLine
            // 行内裸链接先摘出来（带标签的链接行走键值分支，不重复摘）
            val kv = kvRegex.matchEntire(line)
            val kvKey = kv?.let { normKey(it.groupValues[1])}
            if (kvKey == null || kvKey!in urlKeys) {
                val urls = urlRegex.findAll(line).toList()
                if (urls.isNotEmpty() && kvKey!in passwordKeys) {
                    urls.forEach {
                        add(Item(FieldTypes.URL, "链接", cleanUrl(it.value)))
                    }
                    line = urlRegex.replace(line, " ").trim()
                        .trim(':', '：', '=', '，', ',', '；', ';', ' ')
                    if (line.isEmpty()) return@forEachIndexed
                }
            }

            val m = kvRegex.matchEntire(line)
            if (m!= null) {
                val rawKey = m.groupValues[1].trim()
                val key = normKey(rawKey)
                val value = cleanValue(m.groupValues[2])
                when {
                    key in titleKeys ->
                        add(Item(TITLE, "标题", value, secret = false))
                    key in usernameKeys -> add(Item(
                        FieldTypes.USERNAME,
                        when (key) {
                        "邮箱", "email", "mail" -> "邮箱"
                        "手机号", "手机", "电话", "phone", "tel",
                            "mobile" -> "手机号"
                        else -> "账号"
                    }, value))
                    key in passwordKeys ->
                        add(Item(FieldTypes.PASSWORD, "密码", value))
                    key in urlKeys ->
                        add(Item(FieldTypes.URL, "链接", cleanUrl(value)))
                    key in totpKeys -> {
                        val secret = Totp.normalizeSecret(value)
                        if (Totp.validateSecret(secret) == null) {
                            add(Item(FieldTypes.TOTP, "二次验证", secret))
                        } else noteLines.add(rawLine)
                    }
                    key in recoveryKeys -> add(Item(
                        FieldTypes.TEXT, "恢复码", value, secret = true))
                    key in noteKeys -> noteLines.add(value)
                    key in secretCustomKeys -> add(Item(
                        FieldTypes.TEXT, rawKey, value, secret = true))
                    // 未知短键名：自定义字段保留，不丢信息；
                    // 键名带密/码/令牌等字样默认保密
                    rawKey.length <= 10 &&
                        !rawKey.any { it in "，。！？、；"} -> add(Item(
                        FieldTypes.TEXT, rawKey, value,
                        secret = rawKey.any { it in "密密码令"} ||
                        key.contains("token") || key.contains("key")))
                    else -> noteLines.add(rawLine)
                }
                return@forEachIndexed
            }

            // 无冒号标签：「账号 xxx」「密码 xxx」
            val spaceParts = line.split(Regex("\\s+"), limit = 2)
            if (spaceParts.size == 2) {
                val key = normKey(spaceParts[0])
                val value = cleanValue(spaceParts[1])
                when (key) {
                    in usernameKeys -> {
                        add(Item(FieldTypes.USERNAME, "账号", value))
                        return@forEachIndexed
                    }
                    in passwordKeys -> {
                        add(Item(FieldTypes.PASSWORD, "密码", value))
                        return@forEachIndexed
                    }
                    in urlKeys -> {
                        add(Item(FieldTypes.URL, "链接", cleanUrl(value)))
                        return@forEachIndexed
                    }
                    in totpKeys -> {
                        val secret = Totp.normalizeSecret(value)
                        if (Totp.validateSecret(secret) == null) {
                            add(Item(FieldTypes.TOTP, "二次验证", secret))
                            return@forEachIndexed
                        }
                    }
                }
            }

            // 裸行启发式
            val bare = cleanValue(line)
            when {
                emailRegex.matches(bare) ->
                    add(Item(FieldTypes.USERNAME, "邮箱", bare))
                phoneRegex.matches(bare.replace(" ", "")) ->
                    add(Item(FieldTypes.USERNAME, "手机号",
                    bare.replace(" ", "")))
                domainRegex.matches(bare) ->
                    add(Item(FieldTypes.URL, "链接", cleanUrl(bare)))
                bareTotpSecret(bare)!= null ->
                    add(Item(FieldTypes.TOTP, "二次验证",
                    bareTotpSecret(bare)!!))
                // 首行短标题：后面有带标签字段时，第一行多半是名称
                index == 0 && hasLabeled && bare.length <= 24 &&
                    !bare.contains(' ') &&
                    items.none { it.isTitle} ->
                    add(Item(TITLE, "标题", bare, secret = false))
                else -> {
                    // 单行两段「账号 密码」：首段像账号、次段像密码才拆
                    val tokens = bare.split(Regex("\\s+"))
                    val looksAccount = tokens.size == 2 &&
                        (emailRegex.matches(tokens[0]) ||
                        phoneRegex.matches(tokens[0]) ||
                        tokens[0].matches(Regex("""[\w.\-]{3,32}""")))
                    val looksPassword = tokens.size == 2 &&
                        tokens[1].length >= 6 &&
                        tokens[1].any { it.isDigit()} &&
                        tokens[1].any { it.isLetter() ||!it.isLetterOrDigit()}
                    if (looksAccount && looksPassword &&
                        items.none { it.type == FieldTypes.PASSWORD}) {
                        add(Item(FieldTypes.USERNAME, "账号", tokens[0]))
                        add(Item(FieldTypes.PASSWORD, "密码", tokens[1]))
                    } else {
                        noteLines.add(rawLine)
                    }
                }
            }
        }

        // 识别不了的进备注，一字不丢（与已有备注项合并为一项）
        val note = noteLines.map { it.trim()}.filter { it.isNotEmpty()}
            .distinct().joinToString("\n")
        if (note.isNotBlank()) {
            add(Item(FieldTypes.NOTE, "备注", note, secret = false))
        }
        // 标题排最前，其余保持识别顺序
        val ordered = items.sortedBy { if (it.isTitle) 0 else 1}
        return Result(ordered)
    }
}

/** 流式限长读取：边读边查，超限立即抛错，避免超大导入文件先全量进内存 OOM */
object LimitedIO {
    const val MAX_IMPORT_BYTES = 50L * 1024 * 1024
    const val MAX_ICON_BYTES = 8L * 1024 * 1024

    class TooLarge(message: String) : Exception(message)

    fun readLimited(input: java.io.InputStream, maxBytes: Long,
                    label: String = "文件"): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) {
                throw TooLarge("${label}太大（超过 ${maxBytes / 1024 / 1024}MB）")
            }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}

/**
 * 崩溃日志脱敏：只保留异常类型、脱敏后的消息与堆栈帧。
 * 路径、URL、otpauth 链接、邮箱、长令牌一律隐藏，避免导入片段/凭据进日志。
 */
object CrashSanitizer {
    private val patterns = listOf(
        Regex("""otpauth://\S+""") to "[otpauth链接已隐藏]",
        Regex("""https?://\S+""") to "[链接已隐藏]",
        Regex("""(/[\w.\-]+)+/?""") to "[路径已隐藏]",
        Regex("""[\w.+\-]+@[\w.\-]+\.[A-Za-z]{2,}""") to "[邮箱已隐藏]",
        Regex("""[A-Za-z0-9+/=_-]{24,}""") to "[令牌已隐藏]"
    )

    fun sanitizeMessage(message: String?): String {
        var s = (message ?: "").take(300)
        patterns.forEach { (re, replacement) -> s = s.replace(re, replacement) }
        return s
    }

    fun format(header: String, e: Throwable): String {
        val sb = StringBuilder(header).append('\n')
        var cur: Throwable? = e
        var depth = 0
        while (cur != null && depth < 3) {
            if (depth > 0) sb.append("Caused by: ")
            sb.append(cur.javaClass.name)
            val msg = sanitizeMessage(cur.message)
            if (msg.isNotBlank()) sb.append(": ").append(msg)
            sb.append('\n')
            cur.stackTrace.take(30).forEach { frame ->
                sb.append("    at ").append(frame.className).append('.')
                    .append(frame.methodName)
                    .append('(').append(frame.fileName ?: "Unknown")
                    .append(':').append(frame.lineNumber).append(")\n")
            }
            cur = cur.cause
            depth++
        }
        return sb.toString()
    }
}

/** WebDAV 地址校验与目标 URL 拼接（纯逻辑，数据层强制 HTTPS） */
object WebDavUrl {
    /** 校验并返回规范化地址；非 https 或无主机名直接抛错，凭据绝不明文发送 */
    fun requireHttps(rawUrl: String): String {
        val url = rawUrl.trim()
        val uri = try {
            java.net.URI(url)
        } catch (e: Exception) {
            throw IllegalArgumentException("WebDAV 地址格式不正确")
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) {
            throw IllegalArgumentException(
                "WebDAV 地址必须以 https:// 开头（明文地址会泄露账号密码，已拒绝）")
        }
        if (uri.host.isNullOrBlank()) {
            throw IllegalArgumentException("WebDAV 地址格式不正确")
        }
        if (uri.userInfo != null) {
            throw IllegalArgumentException("WebDAV 地址里不要带账号密码，请填在下方输入框")
        }
        if (uri.query != null || uri.fragment != null) {
            throw IllegalArgumentException("WebDAV 地址不要带 ? 或 # 后面的内容")
        }
        return url
    }

    fun target(rawUrl: String, fileName: String = "mixia-backup.mbx"): String {
        val base = requireHttps(rawUrl).trimEnd('/')
        return if (base.endsWith(".mbx")) base else "$base/$fileName"
    }

    /** 临时上传目标：与正式文件同目录、唯一名，文件型地址也不会与正式文件重合 */
    fun tmpTarget(rawUrl: String): String {
        val dest = target(rawUrl)
        return dest + ".tmp-" + java.util.UUID.randomUUID()
    }
}

/** WebDAV 备份版本比对结论 */
enum class BackupVersionDecision { OK, REMOTE_NEWER, REMOTE_UNKNOWN }

object BackupVersion {
    /**
     * remoteRev/localRev 为文件头版本号，-1 或 0 表示未知。
     * 远端更新或版本未知时默认拒绝覆盖，用户明确确认（force）后才放行。
     */
    fun decide(remoteRev: Long, localRev: Long, force: Boolean): BackupVersionDecision =
        when {
            force -> BackupVersionDecision.OK
            remoteRev > 0 && localRev > 0 && remoteRev > localRev ->
                BackupVersionDecision.REMOTE_NEWER
            remoteRev <= 0 || localRev <= 0 ->
                BackupVersionDecision.REMOTE_UNKNOWN
            else -> BackupVersionDecision.OK
        }

    /** 恢复时远端是否比本地旧（需要提醒用户将回滚） */
    fun isRemoteOlder(remoteRev: Long, localRev: Long): Boolean =
        remoteRev > 0 && localRev > 0 && remoteRev < localRev
}

/**
 * .bak 回退判定（纯逻辑）：
 * - 主文件头损坏：.bak 能解密即可恢复（主文件已不可读，无回滚可言），
 *   但存有盐指纹且 .bak 盐不匹配时拒绝（可能是改密前的旧副本）。
 * - 主文件头完好但解密失败：只有 .bak 与主文件同盐同迭代（同密码时代），
 *   或 .bak 盐与已存指纹一致（主文件盐损坏、.bak 才是正主）时才回退；
 *   否则按密码错误处理，旧密码不能借 .bak 回滚整库。
 */
object BackupFallback {
    fun shouldTryBackup(
        mainHeaderParseable: Boolean,
        mainSalt: ByteArray?, mainIterations: Int,
        bakSalt: ByteArray?, bakIterations: Int,
        bakMatchesFingerprint: Boolean,
        hasFingerprint: Boolean
    ): Boolean {
        if (bakSalt == null) return false
        if (!mainHeaderParseable) {
            return !hasFingerprint || bakMatchesFingerprint
        }
        if (bakMatchesFingerprint) return true
        // 存有指纹却不匹配：可能是改密前旧副本，同盐也不能回退
        if (hasFingerprint) return false
        return mainSalt != null && bakSalt.contentEquals(mainSalt) &&
            bakIterations == mainIterations
    }
}

/**
 * 快照重加密（改主密码/KDF 升级时）：能用旧凭据解开的快照换新凭据重加密保留，
 * 解不开的（旧密码时代残留）直接删除，旧密码从此不能借快照回滚整库。
 * 返回 重加密份数 to 删除份数。
 */
object SnapshotCrypto {
    fun reencryptAll(
        snapshots: List<java.io.File>,
        decrypt: (ByteArray) -> String?,
        encrypt: (String) -> ByteArray
    ): Pair<Int, Int> {
        var kept = 0
        var removed = 0
        snapshots.forEach { snap ->
            val plain = runCatching {
                decrypt(snap.inputStream().use {
                    LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES)
                })
            }.getOrNull()
            if (plain == null) {
                if (snap.delete()) removed++
            } else {
                val ok = runCatching {
                    AtomicFiles.writeAtomic(snap, encrypt(plain), keepBackup = false)
                }.isSuccess
                if (ok) kept++ else if (snap.delete()) removed++
            }
        }
        return kept to removed
    }
}

/**
 * 安全检查（纯逻辑）：问题数与健康分同一口径——
 * totalIssues 是各类别计数之和，扣分也按同一批类别计算；
 * 覆盖记录、独立验证器、历史旧密码、过期。空库不给满分（score=null）。
 */
object SecurityAudit {
    data class Result(
        val weak: List<VaultRecord>,
        val reusedGroups: List<List<VaultRecord>>,
        val reused: List<VaultRecord>,
        val stale: List<VaultRecord>,
        /** 老旧密码：密码本身超过 1 年未变更（与 stale 的记录未更新分开） */
        val oldPasswords: List<VaultRecord>,
        val noTotp: List<VaultRecord>,
        val expired: List<VaultRecord>,
        val expiring: List<VaultRecord>,
        val invalidTotpRecords: List<VaultRecord>,
        val invalidTotpEntries: List<TotpEntry>,
        val duplicateTotpEntries: List<TotpEntry>,
        val historyRiskRecords: List<VaultRecord>,
        val totalIssues: Int,
        val score: Int?,
        /** 已被用户忽略、未计入问题数与评分的条目数 */
        val ignoredCount: Int = 0
    )

    /** 忽略键：问题类型 + 记录/条目 id，持久化在 VaultData.auditIgnores */
    fun ignoreKey(kind: String, id: String) = "$kind:$id"
    const val OLD_PASSWORD_DAYS = 365L

    // 结果缓存：同一库版本（rev）+ 规模不变时不重复全量扫描；
    // 每次保存 rev 递增，数据一变缓存自动失效。日期相关项最多滞后到下次保存，
    // 页面重开时若跨天由调用方传新 now 仍命中缓存——故缓存只存 1 小时。
    private var cachedKey: String? = null
    private var cachedAt: Long = 0
    private var cachedResult: Result? = null

    fun analyze(data: VaultData, now: Long = System.currentTimeMillis()): Result {
        val key = "${System.identityHashCode(data)}|${data.rev}|" +
            "${data.records.size}|${data.totps.size}|" +
            "${data.trash.size}|${data.records.sumOf { it.history.size }}|" +
            "${data.auditIgnores.hashCode()}|${data.archivedRecords.size}"
        cachedResult?.let {
            if (cachedKey == key && now - cachedAt < 3600_000) return it
        }
        val result = analyzeFresh(data, now)
        cachedKey = key; cachedAt = now; cachedResult = result
        return result
    }

    private fun analyzeFresh(data: VaultData, now: Long): Result {
        // 归档记录冷藏：不进安全检查（过期/弱密码都不报），取消归档后恢复
        val active = data.activeRecords
        val ignores = data.auditIgnores
        var ignoredCount = 0
        fun <T> dropIgnored(kind: String, list: List<T>,
                            idOf: (T) -> String): List<T> {
            val kept = list.filter { ignoreKey(kind, idOf(it)) !in ignores }
            ignoredCount += list.size - kept.size
            return kept
        }
        val weakAll = active.filter { rec ->
            rec.passwordValues().any { PasswordGen.strength(it) <= 1 }
        }
        val reusedGroupsAll = active
            .flatMap { rec -> rec.passwordValues().map { it to rec } }
            .groupBy { it.first }.values
            .map { pairs -> pairs.map { it.second }.distinctBy { it.id } }
            .filter { it.size > 1 }
        val staleAll = active.filter {
            it.updatedAt > 0 && now - it.updatedAt > 180L * 24 * 3600 * 1000
        }
        fun recordTotpValid(rec: VaultRecord): Boolean =
            rec.fields.any { f ->
                f.type == FieldTypes.TOTP && f.value.isNotBlank() &&
                    Totp.validateSecret(f.value) == null &&
                    Totp.validateParams(f.totpDigits, f.totpPeriod,
                        f.totpAlgorithm) == null
            }
        val noTotpAll = active.filter {
            it.passwordValues().isNotEmpty() && !recordTotpValid(it)
        }
        val expiredAll = active.filter { it.expiryState(now) == ExpiryState.EXPIRED }
        val expiringAll = active.filter { it.expiryState(now) == ExpiryState.EXPIRING }
        val invalidTotpRecordsAll = active.filter { rec ->
            rec.fields.any { f ->
                f.type == FieldTypes.TOTP && f.value.isNotBlank() &&
                    (Totp.validateSecret(f.value) != null ||
                        Totp.validateParams(f.totpDigits, f.totpPeriod,
                            f.totpAlgorithm) != null)
            }
        }
        val invalidTotpEntriesAll = data.totps.filter {
            Totp.validateSecret(it.secret) != null ||
                Totp.validateParams(it.digits, it.period, it.algorithm) != null
        }
        val duplicateTotpEntriesAll = data.totps
            .groupBy { Totp.normalizeSecret(it.secret) }
            .values.filter { it.size > 1 }.flatten()
        // 历史里留着弱密码或与当前相同/重复的旧密码：泄露历史等于泄露现密码
        val currentPasswords = active.flatMap { it.passwordValues() }.toSet()
        val historyRiskRecordsAll = active.filter { rec ->
            rec.history.any { h ->
                h.fields.filter { it.type == FieldTypes.PASSWORD }
                    .map { it.value }.filter { it.isNotBlank() }
                    .any { PasswordGen.strength(it) <= 1 || it in currentPasswords }
            }
        }
        val oldPasswordsAll = active.filter { rec ->
            rec.passwordValues().isNotEmpty() &&
                rec.passwordChangedAt > 0 &&
                now - rec.passwordChangedAt >
                    OLD_PASSWORD_DAYS * 24 * 3600 * 1000
        }
        // 逐项忽略：被忽略的不进列表、不计数、不扣分（银行强制弱密码等）
        val weak = dropIgnored("weak", weakAll) { it.id }
        val reusedGroups = reusedGroupsAll.map { group ->
            dropIgnored("reused", group) { it.id }
        }.filter { it.size > 1 }
        val reused = reusedGroups.flatten().distinctBy { it.id }
        val stale = dropIgnored("stale", staleAll) { it.id }
        val oldPasswords = dropIgnored("oldpw", oldPasswordsAll) { it.id }
        val noTotp = dropIgnored("nototp", noTotpAll) { it.id }
        val expired = dropIgnored("expired", expiredAll) { it.id }
        val expiring = dropIgnored("expiring", expiringAll) { it.id }
        val invalidTotpRecords =
            dropIgnored("badtotp", invalidTotpRecordsAll) { it.id }
        val invalidTotpEntries =
            dropIgnored("totpentry", invalidTotpEntriesAll) { it.id }
        val duplicateTotpEntries =
            dropIgnored("totpentry", duplicateTotpEntriesAll) { it.id }
        val historyRiskRecords =
            dropIgnored("history", historyRiskRecordsAll) { it.id }
        val counts = listOf(
            weak.size, reused.size, stale.size, oldPasswords.size,
            noTotp.size,
            expired.size, expiring.size,
            invalidTotpRecords.size + invalidTotpEntries.size,
            duplicateTotpEntries.size, historyRiskRecords.size)
        val totalIssues = counts.sum()
        val isEmpty = active.isEmpty() && data.totps.isEmpty()
        val score = if (isEmpty) null else (100 -
            minOf(32, weak.size * 8) -
            minOf(24, reused.size * 6) -
            minOf(16, noTotp.size * 2) -
            minOf(12, stale.size * 2) -
            minOf(10, oldPasswords.size * 2) -
            minOf(12, expired.size * 6) -
            minOf(6, expiring.size * 2) -
            minOf(12, (invalidTotpRecords.size + invalidTotpEntries.size) * 6) -
            minOf(8, duplicateTotpEntries.size * 4) -
            minOf(8, historyRiskRecords.size * 2)).coerceIn(0, 100)
        return Result(weak, reusedGroups, reused, stale, oldPasswords,
            noTotp, expired, expiring, invalidTotpRecords,
            invalidTotpEntries, duplicateTotpEntries, historyRiskRecords,
            totalIssues, score, ignoredCount)
    }
}

/** 过期提醒排程决策（纯逻辑）：错过提醒时刻要补发一次，不再永不通知 */
object ReminderLogic {
    /**
     * 返回下一次触发时间；null 表示不排。
     * - 提醒时刻在未来：按提醒时刻排
     * - 提醒时刻已过但未过期且本轮未通知：尽快补发（now+10s）
     * - 已过期 7 天内且未通知：尽快补发一次过期提醒
     * - 已通知过同一 expiresAt：不重复排
     */
    fun nextTrigger(expiresAt: Long, remindDays: Int, now: Long,
                    notifiedForExpiresAt: Long,
                    dayStart9am: (Long) -> Long): Long? {
        if (expiresAt <= 0) return null
        if (notifiedForExpiresAt == expiresAt) return null
        // 统一在「到期日往前 N 天的上午 9 点」提醒：
        var remindAt = dayStart9am(
            expiresAt - remindDays.coerceIn(0, 365) * 24L * 3600 * 1000)
        if (remindAt >= expiresAt) remindAt = expiresAt - 3600_000
        return when {
            remindAt > now -> remindAt
            expiresAt > now -> now + 10_000
            now - expiresAt < 7L * 24 * 3600 * 1000 -> now + 10_000
            else -> null
        }
    }
}

/** 克隆标题：剥掉已有「副本」后缀再编号，避免「X 副本 副本 副本」无限叠 */
object CloneNaming {
    fun cloneTitle(title: String, existingTitles: Collection<String>): String {
        val base = title.trim()
            .replace(Regex("\\s*副本(\\s*\\d+)?$"), "")
            .ifBlank { "未命名" }
        val taken = existingTitles.map { it.trim() }.toSet()
        if ("$base 副本" !in taken) return "$base 副本"
        var n = 2
        while ("$base 副本 $n" in taken) n++
        return "$base 副本 $n"
    }
}

/** 导出文件名带日期时间，新旧备份一眼可分（不再固定名互相覆盖混淆） */
object ExportNaming {
    fun fileName(kind: String, now: Long = System.currentTimeMillis()): String {
        val stamp = java.text.SimpleDateFormat(
            "yyyyMMdd-HHmm", java.util.Locale.CHINA)
            .format(java.util.Date(now))
        return when (kind) {
            "csv" -> "mixia-export-$stamp.csv"
            else -> "mixia-backup-$stamp.mbx"
        }
    }
}

/**
 * 异常 -> 用户可读中文：原始英文异常/完整 URL/HTTP 代码不直接展示。
 * 已是中文的业务提示原样保留（只脱敏其中可能夹带的 URL）。
 */
object FriendlyError {
    private val urlRegex = Regex("https?://\\S+")
    fun message(e: Throwable, fallback: String = "操作失败，请重试"): String {
        val raw = e.message?.trim().orEmpty()
        val byType = when (e) {
            is java.net.UnknownHostException ->
                "无法连接服务器，请检查网络和服务器地址"
            is java.net.SocketTimeoutException -> "连接超时，请检查网络后重试"
            is javax.net.ssl.SSLException ->
                "安全连接失败，请确认服务器地址是 https 且证书有效"
            is java.net.ConnectException -> "无法连接服务器，请检查网络后重试"
            is java.io.FileNotFoundException -> "文件不存在或已被移动"
            else -> null
        }
        if (byType != null) return byType
        if (raw.isEmpty()) return fallback
        val hasChinese = raw.any { it.code in 0x4E00..0x9FFF }
        if (!hasChinese) {
            return if (e is java.io.IOException)
                "文件或网络读写失败，请重试" else fallback
        }
        return raw.replace(urlRegex, "服务器地址")
    }
}

/** 字段展示名去重：同名字段加序号（多密码字段在编辑/详情里可区分） */
object FieldLabels {
    fun disambiguated(fields: List<FieldItem>): Map<String, String> {
        val counts = fields.groupingBy { it.displayLabel() }.eachCount()
        val seen = mutableMapOf<String, Int>()
        return fields.associate { f ->
            val label = f.displayLabel()
            if ((counts[label] ?: 0) <= 1) {
                f.id to label
            } else {
                val n = (seen[label] ?: 0) + 1
                seen[label] = n
                f.id to if (n == 1) label else "$label $n"
            }
        }
    }
}

/** 字节数 -> 人类可读（存储用量提示） */
object StorageFormat {
    fun human(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        bytes < 1024L * 1024 * 1024 ->
            String.format(java.util.Locale.CHINA, "%.1f MB", bytes / 1048576.0)
        else -> String.format(
            java.util.Locale.CHINA, "%.2f GB", bytes / 1073741824.0)
    }
}

/**
 * 导航恢复状态（进程单例）：开启「后台任务中隐藏」后左右滑动切换
 * 应用，系统会结束被排除出最近任务的 Activity，进程与解锁会话
 * 还在，但 Compose 的 remember 状态全丢，回来默认跳首页——用户
 * 实测任何页面都如此。把当前页面/子页面/编辑草稿同步到这里，
 * Activity 重建时 MainScreen 及各页从这里初始化，宽限内回来停
 * 原处。只存内存、绝不落盘；锁定（手动/超时/息屏）与整库替换
 * 时 clear()，解锁后从首页开始。编辑草稿含明文，clear 时先置空
 * 字段值再断引用，与 Session.lock 同口径。
 */
object NavRestore {
    /** 底部 tab 序号（Tab 枚举在 UI 层，这里只存序号） */
    @Volatile var tabOrdinal: Int = 0
    /** 工具页：generator / security，null = 未打开 */
    @Volatile var toolPage: String? = null
    @Volatile var detailId: String? = null
    @Volatile var quickViewId: String? = null
    @Volatile var showEditor: Boolean = false
    /** 编辑页打开时的原始记录（dirty 判定基准）与当前草稿 */
    @Volatile var editingOriginal: VaultRecord? = null
    @Volatile var editingDraft: VaultRecord? = null
    /** 密码库：分类过滤（null 全部 / fav / 空串未分类 / 分类 id）、搜索词、含保密搜索、滚动位置 */
    @Volatile var vaultFilter: String? = null
    @Volatile var vaultQuery: String = ""
    @Volatile var vaultIncludeSecret: Boolean = false
    @Volatile var vaultScrollIndex: Int = 0
    @Volatile var vaultScrollOffset: Int = 0
    /** 设置子页：security/appearance/clipboard/categories/backup/data/about */
    @Volatile var settingsSub: String? = null
    /** 验证器：添加/编辑浮层是否打开、在编条目 id（null = 新增）、表单草稿 */
    @Volatile var totpShowAdd: Boolean = false
    @Volatile var totpEditingId: String? = null
    @Volatile var totpDraft: TotpEntry? = null
    /** 密码库多选模式与已选 id */
    @Volatile var vaultSelecting: Boolean = false
    @Volatile var vaultSelectedIds: List<String> = emptyList()
    /** 编辑页：粘贴整段弹窗开关与已粘文字（可能含秘密，只存内存）、滚动位置 */
    @Volatile var editorSmartPasteOpen: Boolean = false
    @Volatile var smartPasteText: String = ""
    @Volatile var editorScroll: Int = 0
    /** 首页/设置主页滚动位置 */
    @Volatile var homeScrollIndex: Int = 0
    @Volatile var homeScrollOffset: Int = 0
    @Volatile var settingsScroll: Int = 0
    /** 密码库筛选面板开关、分类管理搜索词 */
    @Volatile var vaultFilterSheetOpen: Boolean = false
    @Volatile var categoryQuery: String = ""
    /**
     * 扫码目标与待消费结果：扫码页在前台时主 Activity 可能被系统
     * 结束，scanCallback 闭包随之丢失，结果回来无处投递。目标
     * （record:<字段id> / totp）与结果暂存这里，编辑页重建后消费。
     * 结果可能是 otpauth 密钥，只存内存、锁定即清。
     */
    @Volatile var scanTarget: String? = null
    @Volatile var pendingScanContents: String? = null
    /** 编辑页待确认覆盖的二次验证（字段 id to 新条目，含密钥只存内存） */
    @Volatile var pendingTotpFieldId: String? = null
    @Volatile var pendingTotpEntry: TotpEntry? = null
    /** WebDAV 弹窗开关与非秘密草稿（密码不恢复） */
    @Volatile var webdavOpen: Boolean = false
    @Volatile var webdavUrlDraft: String? = null
    @Volatile var webdavUserDraft: String? = null
    /** 设置子页滚动位置（按标题）与未保存草稿：重建/切 tab 不静默丢弃 */
    val subPageScroll = mutableMapOf<String, Int>()
    @Volatile var secDraft: IntArray? = null
    @Volatile var appearanceDraft: LongArray? = null
    @Volatile var clipboardDraft: IntArray? = null
    /** 回收站批量模式与已选 id */
    @Volatile var trashSelecting: Boolean = false
    @Volatile var trashSelectedIds: List<String> = emptyList()

    fun clear() {
        tabOrdinal = 0
        toolPage = null
        detailId = null
        quickViewId = null
        showEditor = false
        listOfNotNull(editingOriginal, editingDraft).forEach { rec ->
            rec.title = ""
            rec.fields.forEach { it.value = ""; it.label = "" }
            rec.history.forEach { h ->
                h.title = ""
                h.fields.forEach { it.value = ""; it.label = "" }
            }
        }
        editingOriginal = null
        editingDraft = null
        vaultFilter = null
        vaultQuery = ""
        vaultIncludeSecret = false
        vaultScrollIndex = 0
        vaultScrollOffset = 0
        settingsSub = null
        totpShowAdd = false
        totpEditingId = null
        totpDraft?.let { it.secret = ""; it.issuer = ""; it.account = "" }
        totpDraft = null
        pendingTotpEntry?.let {
            it.secret = ""; it.issuer = ""; it.account = "" }
        pendingTotpEntry = null
        pendingTotpFieldId = null
        webdavOpen = false
        webdavUrlDraft = null
        webdavUserDraft = null
        subPageScroll.clear()
        secDraft = null
        appearanceDraft = null
        clipboardDraft = null
        trashSelecting = false
        trashSelectedIds = emptyList()
        vaultSelecting = false
        vaultSelectedIds = emptyList()
        editorSmartPasteOpen = false
        smartPasteText = ""
        editorScroll = 0
        homeScrollIndex = 0
        homeScrollOffset = 0
        settingsScroll = 0
        vaultFilterSheetOpen = false
        categoryQuery = ""
        scanTarget = null
        pendingScanContents = null
    }
}

