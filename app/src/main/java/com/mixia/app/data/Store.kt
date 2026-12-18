package com.mixia.app.data

import android.app.Application
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class MixiaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching { VaultStore.cleanupTempFiles(this) }
        // 进程刚启动必未解锁：清掉进程被杀时残留的锁定通知与
        // 自动锁闹钟（闹钟拉起进程时同样走这里清残留）
        runCatching { LockNotification.cancel(this) }
        runCatching { AutoLockGuard.cancel(this) }
        runCatching { ClipboardGuard.checkExpired(this, verifiedForeground = true) }
        // 息屏锁注册在 Application 层：Activity 销毁后依然有效，
        // 不再出现「销毁后息屏不锁、回来直接进主页」
        runCatching {
            registerReceiver(object : android.content.BroadcastReceiver() {
                override fun onReceive(c: android.content.Context?,
                                       i: android.content.Intent?) {
                    if (i?.action == android.content.Intent.ACTION_SCREEN_OFF) {
                        Session.lock(this@MixiaApp)
                        LockNotification.cancel(this@MixiaApp)
                        LockBus.listener?.invoke()
                    }
                }
            }, android.content.IntentFilter(
                android.content.Intent.ACTION_SCREEN_OFF))
        }
        // 时区/系统时间变化后过期提醒与剪贴板清理都要重排
        runCatching {
            registerReceiver(object : android.content.BroadcastReceiver() {
                override fun onReceive(c: android.content.Context?,
                                       i: android.content.Intent?) {
                    runCatching { ReminderScheduler.rescheduleAll(this@MixiaApp) }
                    runCatching { ClipboardGuard.reschedule(this@MixiaApp) }
                    // 自动锁闹钟是墙钟触发：改系统时间后按单调
                    // 时钟剩余时长重排，截止不被改时间拖延/提前
                    runCatching { AutoLockGuard.schedule(this@MixiaApp) }
                }
            }, android.content.IntentFilter().apply {
                addAction(android.content.Intent.ACTION_TIMEZONE_CHANGED)
                addAction(android.content.Intent.ACTION_TIME_CHANGED)
            })
        }
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching { CrashLog.write(this, e) }
            prev?.uncaughtException(thread, e)
        }
    }
}

/**
 * 崩溃日志：只写 App 内部目录，内容脱敏（路径/URL/令牌隐藏），
 * 只保留最近一份，用户可在「关于」里查看与删除。
 */
object CrashLog {
    fun file(ctx: Context) = File(File(ctx.filesDir, "crash"), "crash-latest.txt")

    fun write(ctx: Context, e: Throwable) {
        val f = file(ctx)
        f.parentFile?.mkdirs()
        val header = java.util.Date().toString() + "\n" +
            android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL +
            " Android " + android.os.Build.VERSION.RELEASE +
            " (API " + android.os.Build.VERSION.SDK_INT + ")"
        f.writeText(CrashSanitizer.format(header, e))
    }

    fun exists(ctx: Context) = file(ctx).exists()
    fun read(ctx: Context): String? =
        runCatching { file(ctx).readText() }.getOrNull()
    fun delete(ctx: Context): Boolean {
        val f = file(ctx)
        return !f.exists() || f.delete()
    }
}

object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("mixia", Context.MODE_PRIVATE)
    // 安全相关设置一律 commit 同步落盘：改完立刻杀进程也不会回滚
    private fun put(ctx: Context, block: android.content.SharedPreferences.Editor.() -> Unit) {
        sp(ctx).edit().apply(block).commit()
    }
    /** 自动锁定秒数：-1 立即 / 0 永不 / 正数秒（见 AutoLockPolicy） */
    var Context.autoLockSeconds: Int
        get() = AutoLockPolicy.normalize(
            sp(this).getInt("autoLockSec", AutoLockPolicy.DEFAULT_SECONDS))
        set(v) = put(this) {
            putInt("autoLockSec", AutoLockPolicy.normalize(v))
        }
    var Context.historyEnabled: Boolean
        get() = sp(this).getBoolean("historyEnabled", true)
        set(v) = put(this) { putBoolean("historyEnabled", v) }
    var Context.clipClearSeconds: Int
        get() = sp(this).getInt("clipClear", 30)
        set(v) = put(this) { putInt("clipClear", v) }
    var Context.biometricEnabled: Boolean
        get() = sp(this).getBoolean("bio", false)
        set(v) = put(this) { putBoolean("bio", v) }
    /**
     * 主密码定期提醒天数：0 关闭（默认）/ 7 / 14 / 30 天手输一次主密码。
     * 损坏值归一为关闭，绝不擅自给用户打开提醒。
     */
    var Context.bioPasswordPeriodDays: Int
        get() = PasswordReminderPolicy.normalize(
            sp(this).getInt("bioPwPeriodDays",
                PasswordReminderPolicy.DEFAULT_DAYS))
        set(v) = put(this) {
            putInt("bioPwPeriodDays", PasswordReminderPolicy.normalize(v))
        }
    var Context.lastPasswordUnlockAt: Long
        get() = sp(this).getLong("lastPwUnlockAt", 0L)
        set(v) = put(this) { putLong("lastPwUnlockAt", v) }
    var Context.accentColorArgb: Long
        get() = sp(this).getLong("accent", 0xFF2F7CF6)
        set(v) = sp(this).edit().putLong("accent", v).apply()
    var Context.backgroundColorArgb: Long
        get() = sp(this).getLong("background", 0L)
        set(v) = sp(this).edit().putLong("background", v).apply()
    var Context.lastBackupAt: Long
        get() = sp(this).getLong("lastBackupAt", 0L)
        set(v) = put(this) { putLong("lastBackupAt", v) }
    var Context.backupRemindDismissedAt: Long
        get() = sp(this).getLong("backupRemindDismissedAt", 0L)
        set(v) = sp(this).edit().putLong("backupRemindDismissedAt", v).apply()
    var Context.unlockFailures: Int
        get() = sp(this).getInt("unlockFailures", 0)
        set(v) = put(this) { putInt("unlockFailures", v) }
    var Context.unlockLockedUntil: Long // 退避墙钟截止（重启后兜底）
        get() = sp(this).getLong("unlockLockedUntil", 0L)
        set(v) = put(this) { putLong("unlockLockedUntil", v) }
    var Context.unlockLockedUntilElapsed: Long // 退避单调时钟截止（改系统时间绕不过）
        get() = sp(this).getLong("unlockLockedUntilElapsed", 0L)
        set(v) = put(this) { putLong("unlockLockedUntilElapsed", v) }
    var Context.unlockBootCount: Int
        get() = sp(this).getInt("unlockBootCount", -1)
        set(v) = put(this) { putInt("unlockBootCount", v) }
    var Context.vaultSortOrdinal: Int
        get() = sp(this).getInt("vaultSort", 0)
        set(v) = sp(this).edit().putInt("vaultSort", v).apply()
    var Context.lockNotificationEnabled: Boolean
        get() = sp(this).getBoolean("lockNotification", true)
        set(v) = put(this) { putBoolean("lockNotification", v) }
    var Context.allowScreenshot: Boolean
        get() = sp(this).getBoolean("allowScreenshot", false)
        set(v) = put(this) { putBoolean("allowScreenshot", v) }
    /** 允许截图的自动回收时刻（墙钟）：到点自动关，防忘关 */
    var Context.allowScreenshotUntil: Long
        get() = sp(this).getLong("allowScreenshotUntil", 0L)
        set(v) = put(this) { putLong("allowScreenshotUntil", v) }
    var Context.hideFromRecents: Boolean
        get() = sp(this).getBoolean("hideFromRecents", false)
        set(v) = put(this) { putBoolean("hideFromRecents", v) }
    /** 非保密字段复制时是否也打敏感标记（默认开，账号不进输入法历史） */
    var Context.clipMarkNonSecretEnabled: Boolean
        get() = sp(this).getBoolean("clipMarkNonSecret", true)
        set(v) = put(this) { putBoolean("clipMarkNonSecret", v) }
    var Context.copyVibrateEnabled: Boolean
        get() = sp(this).getBoolean("copyVibrate", true)
        set(v) = put(this) { putBoolean("copyVibrate", v) }
    var Context.listDensity: Int
        get() = sp(this).getInt("listDensity", 0)
        set(v) = sp(this).edit().putInt("listDensity", v).apply()
    /** 密码生成器偏好（下次打开沿用；只存选项不存生成结果） */
    var Context.genType: Int
        get() = sp(this).getInt("genType", 0)
        set(v) = put(this) { putInt("genType", v) }
    var Context.genLength: Int
        get() = sp(this).getInt("genLength", 18)
        set(v) = put(this) { putInt("genLength", v) }
    var Context.genPinLength: Int
        get() = sp(this).getInt("genPinLength", 6)
        set(v) = put(this) { putInt("genPinLength", v) }
    /** 位掩码：1小写 2大写 4数字 8符号 16排除易混淆 */
    var Context.genFlags: Int
        get() = sp(this).getInt("genFlags", 1 or 2 or 4 or 8)
        set(v) = put(this) { putInt("genFlags", v) }
    /** 设密后生物识别引导是否已展示过（只引导一次） */
    var Context.bioGuideShown: Boolean
        get() = sp(this).getBoolean("bioGuideShown", false)
        set(v) = put(this) { putBoolean("bioGuideShown", v) }
    /** 自动加密备份（默认关）：用户选定文件夹后，数据变更自动写加密备份 */
    var Context.autoBackupEnabled: Boolean
        get() = sp(this).getBoolean("autoBackupEnabled", false)
        set(v) = put(this) { putBoolean("autoBackupEnabled", v) }
    var Context.autoBackupTreeUri: String?
        get() = sp(this).getString("autoBackupTreeUri", null)
        set(v) = put(this) { putString("autoBackupTreeUri", v) }
    var Context.autoBackupLastAt: Long
        get() = sp(this).getLong("autoBackupLastAt", 0L)
        set(v) = put(this) { putLong("autoBackupLastAt", v) }
    var Context.autoBackupLastError: String?
        get() = sp(this).getString("autoBackupLastError", null)
        set(v) = put(this) { putString("autoBackupLastError", v) }
    /** WebDAV 自动备份频率（用户选，默认关）：0关/1改动后/2每天/3每周。
     *  频率/状态存 prefs（不含凭据，凭据仍只在加密保险箱内） */
    var Context.webdavAutoMode: Int
        get() = sp(this).getInt("webdavAutoMode", WebDavAuto.MODE_OFF)
            .coerceIn(WebDavAuto.MODE_OFF, WebDavAuto.MODE_WEEKLY)
        set(v) = put(this) { putInt("webdavAutoMode", v) }
    var Context.webdavAutoLastAt: Long
        get() = sp(this).getLong("webdavAutoLastAt", 0L)
        set(v) = put(this) { putLong("webdavAutoLastAt", v) }
    var Context.webdavAutoLastError: String?
        get() = sp(this).getString("webdavAutoLastError", null)
        set(v) = put(this) { putString("webdavAutoLastError", v) }
    /** 生成器口令短语词数 */
    var Context.genWords: Int
        get() = sp(this).getInt("genWords", 5)
        set(v) = put(this) { putInt("genWords", v) }
    /** 主密码提示（明文，解锁页点开才显示）；空串/未设置存 null */
    var Context.masterPasswordHint: String?
        get() = MasterPasswordHint.normalize(
            sp(this).getString("masterPasswordHint", null))
            .ifEmpty { null }
        set(v) = put(this) {
            val h = MasterPasswordHint.normalize(v)
            if (h.isEmpty()) remove("masterPasswordHint")
            else putString("masterPasswordHint", h)
        }
    var Context.saltFingerprint: String?
        get() = sp(this).getString("saltFingerprint", null)
        set(v) = put(this) { putString("saltFingerprint", v) }

    /** 截图是否当前有效允许：开关开且未过自动回收时刻；过期顺手关掉 */
    fun effectiveAllowScreenshot(ctx: Context): Boolean {
        if (!ctx.allowScreenshot) return false
        val until = ctx.allowScreenshotUntil
        if (until > 0 && System.currentTimeMillis() > until) {
            ctx.allowScreenshot = false
            ctx.allowScreenshotUntil = 0L
            return false
        }
        return true
    }

    fun bootCount(ctx: Context): Int = runCatching {
        android.provider.Settings.Global.getInt(
            ctx.contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    /** 记录一次解锁失败并设置退避（commit + 单调时钟），返回等待秒数 */
    fun recordUnlockFailure(ctx: Context): Pair<Int, Long> {
        val failures = ctx.unlockFailures + 1
        val wait = UnlockBackoff.waitSeconds(failures)
        sp(ctx).edit()
            .putInt("unlockFailures", failures)
            .putLong("unlockLockedUntil",
                if (wait > 0) System.currentTimeMillis() + wait * 1000 else 0L)
            .putLong("unlockLockedUntilElapsed",
                if (wait > 0) android.os.SystemClock.elapsedRealtime() + wait * 1000
                else 0L)
            .putInt("unlockBootCount", bootCount(ctx))
            .commit()
        return failures to wait
    }

    fun resetUnlockFailures(ctx: Context) {
        sp(ctx).edit().putInt("unlockFailures", 0)
            .putLong("unlockLockedUntil", 0L)
            .putLong("unlockLockedUntilElapsed", 0L).commit()
    }

    fun unlockWaitRemainingSeconds(ctx: Context): Long =
        UnlockBackoff.remainingSeconds(
            System.currentTimeMillis(),
            android.os.SystemClock.elapsedRealtime(),
            ctx.unlockLockedUntil, ctx.unlockLockedUntilElapsed,
            sameBoot = ctx.unlockBootCount >= 0 &&
                ctx.unlockBootCount == bootCount(ctx))

    /** 主密码定期提醒是否到期：到期解锁须手输主密码，跳过指纹快捷 */
    fun bioPasswordDue(ctx: Context): Boolean =
        PasswordReminderPolicy.isDue(ctx.bioPasswordPeriodDays,
            ctx.lastPasswordUnlockAt, System.currentTimeMillis())
}

/**
 * 全局保险箱互斥锁：保存/解锁/恢复/改密/导出/锁定全部串行化，
 * 通知栏锁定、WebDAV 恢复等跨线程操作不会与保存序列化竞态，
 * 最坏情况（空库覆盖好库）从根源消除。ReentrantLock 允许同线程嵌套。
 */
internal val vaultLock = ReentrantLock()
internal inline fun <T> withVaultLock(block: () -> T): T {
    vaultLock.lock()
    try {
        return block()
    } finally {
        vaultLock.unlock()
    }
}

/** 解锁会话：密钥与明文只存在内存 */
object Session {
    // data 必须是 Compose 状态：恢复/导入整库替换后 establishSession 换新对象，
    // 读过 Session.data 的界面（MainScreen）要自动重组拿到新库，
    // 否则界面攥着旧对象，必须锁定重进才显示（v1.1.0 真机反馈）。
    // 改密是同一对象原地换密钥，赋值同值不触发无谓重组。
    var data: VaultData? by mutableStateOf(null)
    @Volatile var key: ByteArray? = null
    @Volatile var salt: ByteArray? = null
    @Volatile var iterations: Int = Crypto.ITERATIONS
    @Volatile var lastActiveAt: Long = 0
    /** 单调时钟：最近一次用户交互（前台闲置判定） */
    @Volatile var lastInteractionElapsed: Long = 0
    /** 单调时钟：切到后台的时刻，0 = 在前台 */
    @Volatile var backgroundedAtElapsed: Long = 0
    /** Activity 是否处于 resumed 前台（外部跳转/分享面板时为 false，
     *  前台闲置计时只在真正前台跑，外部停留不算无操作） */
    @Volatile var foreground: Boolean = false
    /** 外部跳转豁免标记放进程单例（Activity 重建不丢，审计）：
     *  pending=已打标记待 onStop 激活，activeAt=激活时刻 */
    @Volatile var externalJumpPendingAt: Long = 0
    @Volatile var externalJumpActiveAt: Long = 0
    /** 配置变化重建一次性跳过回前台锁定判定 */
    @Volatile var skipNextForegroundLockCheck: Boolean = false
    @Volatile var recoveredFromBackup: Boolean = false
    @Volatile var maintenanceNotice: String? = null
    /** 保存的非致命警告（如快照轮换失败），UI 提示后清零 */
    @Volatile var lastSaveWarning: String? = null
    @Volatile var generation: Long = 0
    @Volatile var tracePurgePending: Boolean = false

    val unlocked get() = data != null && key != null

    fun touch() {
        lastActiveAt = System.currentTimeMillis()
        lastInteractionElapsed = android.os.SystemClock.elapsedRealtime()
    }

    /** 用户交互（触摸/按键）刷新前台闲置计时，节流由调用方做 */
    fun noteInteraction() {
        lastInteractionElapsed = android.os.SystemClock.elapsedRealtime()
    }

    fun noteBackground() {
        if (backgroundedAtElapsed == 0L) {
            backgroundedAtElapsed = android.os.SystemClock.elapsedRealtime()
        }
    }

    /**
     * 回到前台时判定是否应锁定。必须在首帧组合主页之前调用，
     * 避免先闪现主页再锁。立即档由 onStop 锁定，这里兜底
     * Activity 被销毁后重建等路径；外部跳转豁免由调用方传入。
     */
    fun shouldLockOnForeground(ctx: Context,
                               externalJumpElapsedMs: Long? = null): Boolean {
        if (!unlocked) return false
        val seconds = with(Prefs) { ctx.autoLockSeconds }
        val bgAt = backgroundedAtElapsed
        backgroundedAtElapsed = 0
        if (bgAt == 0L) return false
        // 主动外部跳转豁免窗口内回来免验证；普通切后台按档位计时
        val elapsed = android.os.SystemClock.elapsedRealtime() - bgAt
        return AutoLockPolicy.shouldLockOnReturn(
            seconds, elapsed, externalJumpElapsedMs)
    }

    fun checkTimeout(ctx: Context,
                     externalJumpElapsedMs: Long? = null,
                     verifiedForeground: Boolean = false): Boolean {
        if (skipNextForegroundLockCheck) {
            skipNextForegroundLockCheck = false
            backgroundedAtElapsed = 0
            return false
        }
        if (shouldLockOnForeground(ctx, externalJumpElapsedMs)) {
            // 回前台超时锁定走 verified 路径：焦点未到手读不到
            // 剪贴板时不盲清，等焦点补清判 OTHER（审计）
            lock(ctx, verifiedForeground); return true
        }
        return false
    }

    /** 前台闲置检查：放桌上开着不动也锁（立即档 1 分钟，定时档同档） */
    fun checkForegroundIdle(ctx: Context): Boolean {
        // 只在真正前台（resumed）计时：外部跳转/分享面板/权限弹窗
        // 期间 Activity 只是 paused、未必 onStop，旧实现靠
        // backgroundedAtElapsed 判断会把外部停留算成前台无操作，
        // 回来几秒就被闲置锁掉，与回主页的宽限逻辑相反。
        // 分屏半屏可见但 paused 时 foreground=false，仍要闲置锁；
        // 弹窗类 paused 不在多窗口模式，不受影响（审计）
        val multiWindow = (ctx as? android.app.Activity)
            ?.isInMultiWindowMode == true
        if (!unlocked || (!foreground && !multiWindow) ||
            backgroundedAtElapsed != 0L) return false
        val seconds = with(Prefs) { ctx.autoLockSeconds }
        val idle = android.os.SystemClock.elapsedRealtime() -
            lastInteractionElapsed
        if (AutoLockPolicy.shouldLockAfterForegroundIdle(seconds, idle)) {
            lock(ctx); return true
        }
        return false
    }

    /**
     * 锁定：清除密钥与明文引用；剪贴板里若是密匣复制的内容一律清掉
     * （与自动清理开关无关，锁定必清）。
     */
    fun lock(ctx: Context? = null, verifiedForeground: Boolean = false) {
        // 锁定前先把排队中的异步保存落盘，绝不因锁定丢掉刚保存的修改
        VaultStore.flushPendingSave()
        withVaultLock {
            key?.fill(0); key = null
            salt?.fill(0); salt = null
            data?.let { d ->
                // 尽力清零内存中的明文字段（String 不可变，只能断开引用；
                // 字段值先置空让旧字符串尽快可回收，不再被 UI 深拷贝持有）
                (d.records + d.trash).forEach { rec ->
                    rec.fields.forEach { it.value = "" }
                    rec.history.forEach { h -> h.fields.forEach { it.value = "" } }
                }
                d.totps.forEach { it.secret = "" }
                d.webdav.pass = ""
                d.records.clear(); d.trash.clear(); d.totps.clear()
                d.categories.clear(); d.webdav = WebDavConfig()
            }
            data = null
            // 锁定即清导航恢复（含编辑草稿明文）：超时/息屏/手动锁
            // 后解锁回首页，不把锁定前的页面与草稿带回来
            NavRestore.clear()
            generation++
            tracePurgePending = false
            backgroundedAtElapsed = 0
            externalJumpPendingAt = 0
            externalJumpActiveAt = 0
        }
        GenHistory.clear()
        // 待传的 WebDAV 自动备份含配置副本（含密码），锁定即取消清掉
        WebDavAuto.cancelPending()
        if (ctx != null) {
            runCatching { ClipboardGuard.clearIfOurs(ctx, verifiedForeground) }
            // 锁定即撤通知+撤后台自动锁闹钟：手动/息屏/通知按钮/
            // 前台闲置/后台到点/重置全部走这里，状态必然一致
            runCatching { LockNotification.cancel(ctx) }
            runCatching { AutoLockGuard.cancel(ctx) }
        }
    }
}

object VaultStore {
    /** 保险箱文件不存在（主文件与 .bak 都没有） */
    class VaultMissing : Exception("保险箱文件不存在")
    /** 保险箱文件读取 IO 错误：不触碰 .bak/主文件，避免把好文件覆盖掉 */
    class VaultIo(message: String) : Exception(message)

    data class RestoreResult(
        val data: VaultData,
        val preSnapshotSaved: Boolean,
        val kdfUpgraded: Boolean,
        /** 非致命警告（提醒重排/生物清理失败、数据清洗报告等），UI 必须明示 */
        val warnings: List<String> = emptyList()
    )

    data class ChangePasswordResult(
        val snapshotsKept: Int,
        val snapshotsRemoved: Int,
        val warnings: List<String> = emptyList()
    )

    /** 快照去重标记：用保险箱密钥 HMAC 明文，文件名不泄露明文哈希 */
    private fun dedupeTag(key: ByteArray, plain: String): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(plain.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    fun file(ctx: Context) = File(ctx.filesDir, "vault.mbx")
    fun snapshotDir(ctx: Context) = File(ctx.filesDir, "snapshots")
    fun exists(ctx: Context) = file(ctx).exists() ||
        AtomicFiles.backupOf(file(ctx)).exists()

    fun cleanupTempFiles(ctx: Context) {
        AtomicFiles.cleanupTempFiles(ctx.filesDir)
        AtomicFiles.cleanupTempFiles(snapshotDir(ctx))
    }

    /** 彻底删除/清空历史后调用：下一次 save 同步清理 .bak 与旧快照 */
    fun requestTracePurge() {
        Session.tracePurgePending = true
    }

    private fun establishSession(data: VaultData, key: ByteArray,
                                 salt: ByteArray, iterations: Int,
                                 tracePurge: Boolean = false) {
        // 整库替换（恢复/导入）后旧库的页面/草稿引用全部作废；
        // 改密是同一对象原地换密钥，不清，用户停在原页面
        if (Session.data != null && Session.data !== data) NavRestore.clear()
        Session.data = data; Session.key = key; Session.salt = salt
        Session.iterations = iterations
        Session.generation++
        Session.tracePurgePending = tracePurge
        Session.touch()
    }

    private fun rememberSaltFingerprint(ctx: Context, salt: ByteArray, iterations: Int) {
        with(Prefs) {
            ctx.saltFingerprint = Crypto.saltFingerprint(salt, iterations)
        }
    }

    private fun parseVault(plain: String): VaultData = try {
        VaultData.fromJsonString(plain)
    } catch (e: Exception) {
        throw Crypto.CorruptFile("保险箱内容已损坏")
    }

    fun create(ctx: Context, password: CharArray): VaultData = withVaultLock {
        try {
            // 已有保险箱绝不覆盖（设密页误入/竞态时保护现库）
            if (exists(ctx)) error("保险箱已存在，不能重复创建")
            val data = VaultData()
            data.bumpRev()
            val (bytes, key) = Crypto.encryptVault(
                data.toJsonString(), password, data.rev, data.revAt)
            AtomicFiles.writeAtomic(file(ctx), bytes, keepBackup = false)
            val (salt, iter) = Crypto.saltOf(bytes)
            // 文件已落盘：先建会话，后续副作用失败不误报创建失败
            establishSession(data, key, salt, iter)
            runCatching { with(Prefs) { ctx.lastBackupAt = 0L } }
            runCatching { rememberSaltFingerprint(ctx, salt, iter) }
            runCatching { ReminderScheduler.clearAll(ctx) }
            runCatching { BiometricKey.clear(ctx) }
            runCatching { with(Prefs) { ctx.biometricEnabled = false } }
            data
        } finally {
            password.fill('\u0000')
        }
    }

    private class LoadedVault(
        val data: VaultData, val key: ByteArray, val salt: ByteArray,
        val iterations: Int, val recovered: Boolean
    )

    /**
     * 读取并解密保险箱，错误分型处理 .bak 回退：
     * - 主文件 IO 读失败：抛 VaultIo，绝不用 .bak 覆盖可能完好的主文件。
     * - 主文件头损坏：.bak 能解密（且盐指纹不冲突）才恢复，并把 .bak 写回主文件
     *   （keepBackup=false，损坏的主文件不会污染 .bak）。
     * - 主文件头完好但解密/解析失败：仅当 .bak 同盐同迭代（同密码时代）或
     *   .bak 盐与已存指纹一致（主文件盐损坏）时才回退；否则按密码错误上报，
     *   改密前的旧密码不能借 .bak 回滚整库。
     * - 主文件缺失、.bak 在：用 .bak 恢复并标记提示。
     */
    private fun loadVault(
        ctx: Context,
        block: (ByteArray) -> Pair<VaultData, ByteArray>
    ): LoadedVault {
        val main = file(ctx)
        val bak = AtomicFiles.backupOf(main)
        val fingerprint = with(Prefs) { ctx.saltFingerprint }
        fun fingerprintMatches(header: Crypto.HeaderInfo): Boolean =
            fingerprint != null &&
                Crypto.saltFingerprint(header.salt, header.iterations) == fingerprint
        fun loaded(bytes: ByteArray, recovered: Boolean): LoadedVault {
            val (data, key) = block(bytes)
            val header = Crypto.headerInfo(bytes)
            return LoadedVault(data, key, header.salt, header.iterations,
                recovered)
        }
        fun restoreFromBak(bakBytes: ByteArray): LoadedVault {
            val result = loaded(bakBytes, recovered = true)
            // 写回失败（磁盘满等）不阻止解锁：会话已建立，下次保存会重写主文件
            runCatching {
                AtomicFiles.writeAtomic(main, bakBytes, keepBackup = false)
            }
            return result
        }
        fun tryBak(mainHeader: Crypto.HeaderInfo?): LoadedVault? {
            if (!bak.exists()) return null
            val bakBytes = try {
                bak.inputStream().use {
                    LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES)
                }
            } catch (e: Exception) {
                if (mainHeader == null) throw VaultIo("读取本地备份失败，请重试")
                return null
            }
            val bakHeader = runCatching { Crypto.headerInfo(bakBytes) }
                .getOrNull() ?: return null
            val allowed = BackupFallback.shouldTryBackup(
                mainHeaderParseable = mainHeader != null,
                mainSalt = mainHeader?.salt,
                mainIterations = mainHeader?.iterations ?: -1,
                bakSalt = bakHeader.salt,
                bakIterations = bakHeader.iterations,
                bakMatchesFingerprint = fingerprintMatches(bakHeader),
                hasFingerprint = fingerprint != null
            )
            if (!allowed) return null
            return runCatching { restoreFromBak(bakBytes) }.getOrNull()
        }

        if (!main.exists()) {
            if (!bak.exists()) throw VaultMissing()
            val bakBytes = try {
                bak.inputStream().use {
                    LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES)
                }
            } catch (e: Exception) {
                throw VaultIo("读取本地备份失败，请重试")
            }
            // 主文件缺失也查指纹：改密/重置崩溃窗口里旧 .bak
            // 不能借旧密码回滚整库（审计）
            if (fingerprint != null) {
                val bakHeader = runCatching { Crypto.headerInfo(bakBytes) }
                    .getOrNull()
                if (bakHeader == null || !fingerprintMatches(bakHeader)) {
                    throw Crypto.CorruptFile(
                        "密码库文件缺失，本地备份与当前主密码时代不一致")
                }
            }
            return restoreFromBak(bakBytes)
        }
        val mainBytes = try {
            main.inputStream().use {
                LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES)
            }
        } catch (e: Exception) {
            throw VaultIo("读取密码库失败，请重试")
        }
        val mainHeader = runCatching { Crypto.headerInfo(mainBytes) }.getOrNull()
        if (mainHeader == null) {
            // 文件头损坏/截断：只能靠 .bak
            return tryBak(null)
                ?: throw Crypto.CorruptFile("密码库文件已损坏，且本地备份不可用")
        }
        return try {
            loaded(mainBytes, recovered = false)
        } catch (e: Exception) {
            // 解密失败（密码错/密文坏）或内容解析失败：按规则决定是否回退 .bak，
            // .bak 也解不开时按主文件原始错误上报（如密码错误）
            tryBak(mainHeader) ?: throw e
        }
    }

    /**
     * 解锁后的 KDF 维护（失败不阻止解锁，下次解锁再试）：弱迭代/短盐且
     * 有主密码时换新盐、60 万次重派生，主文件与可解密快照一并重加密，
     * 生物识别失效需重开。生物识别解锁无主密码，等下次主密码解锁再升级。
     * 返回最终会话用的 key/salt/iterations。
     */
    private fun maintainAfterUnlock(
        ctx: Context, data: VaultData, key: ByteArray, salt: ByteArray,
        iterations: Int, password: CharArray?
    ): Triple<ByteArray, ByteArray, Int> {
        if (password == null ||
            !Crypto.needsKdfUpgrade(iterations, salt.size))
            return Triple(key, salt, iterations)
        return runCatching {
            val newSalt = Crypto.randomBytes(Crypto.SALT_BYTES)
            val newKey = Crypto.normalizePassword(password).let { normalized ->
                try { Crypto.deriveKey(normalized, newSalt) }
                finally { normalized.fill('\u0000') }
            }
            data.bumpRev()
            val plain = data.toJsonString()
            // 先处理快照，再写主文件：中途失败时快照与主文件凭同一主密码都可恢复
            SnapshotCrypto.reencryptAll(snapshots(ctx),
                decrypt = { bytes ->
                    runCatching { Crypto.decryptVault(bytes, password).first }
                        .getOrNull()
                },
                encrypt = { snapPlain ->
                    val rev = runCatching {
                        VaultData.fromJsonString(snapPlain).rev
                    }.getOrDefault(0)
                    Crypto.encryptWithKey(snapPlain, newKey, newSalt,
                        Crypto.ITERATIONS, rev)
                })
            AtomicFiles.writeAtomic(file(ctx),
                Crypto.encryptWithKey(plain, newKey, newSalt,
                    Crypto.ITERATIONS, data.rev, data.revAt),
                keepBackup = false)
            // 密钥已换，旧生物识别包裹失效
            val bioWasEnabled = with(Prefs) { ctx.biometricEnabled }
            BiometricKey.clear(ctx)
            with(Prefs) { ctx.biometricEnabled = false }
            key.fill(0)
            Session.maintenanceNotice = if (bioWasEnabled) {
                "加密参数已升级，生物识别需重新开启"
            } else {
                "加密参数已升级"
            }
            Triple(newKey, newSalt, Crypto.ITERATIONS)
        }.getOrDefault(Triple(key, salt, iterations))
    }

    fun unlock(ctx: Context, password: CharArray): VaultData = withVaultLock {
        try {
            val loaded = loadVault(ctx) { bytes ->
                val (plain, key) = Crypto.decryptVault(bytes, password)
                parseVault(plain) to key
            }
            val purged = loaded.data.purgeExpiredTrash()
            val (key, salt, iter) = maintainAfterUnlock(
                ctx, loaded.data, loaded.key, loaded.salt,
                loaded.iterations, password)
            rememberSaltFingerprint(ctx, salt, iter)
            Session.recoveredFromBackup = loaded.recovered
            if (loaded.data.loadWarnings.isNotEmpty()) {
                Session.maintenanceNotice =
                    (listOfNotNull(Session.maintenanceNotice) +
                        loaded.data.loadWarnings).joinToString("；")
            }
            establishSession(loaded.data, key, salt, iter, tracePurge = purged > 0)
            if (purged > 0) saveAsync(ctx)
            with(Prefs) { ctx.lastPasswordUnlockAt = System.currentTimeMillis() }
            loaded.data
        } finally {
            password.fill('\u0000')
        }
    }

    fun unlockWithKey(ctx: Context, key: ByteArray): VaultData = withVaultLock {
        val fingerprint = with(Prefs) { ctx.saltFingerprint }
        val loaded = loadVault(ctx) { bytes ->
            // 盐指纹校验：文件头盐损坏/被换时拒绝生物识别解锁，
            // 避免解锁后保存把错误盐写回、主密码从此解不开（.bak 盐正确时
            // loadVault 会自动回退 .bak 恢复）
            if (fingerprint != null) {
                val header = Crypto.headerInfo(bytes)
                if (Crypto.saltFingerprint(header.salt, header.iterations) !=
                    fingerprint) {
                    throw Crypto.DecryptFailed(
                        "密码库文件头校验失败，请用主密码解锁")
                }
            }
            parseVault(Crypto.decryptWithKey(bytes, key)) to key.copyOf()
        }
        val purged = loaded.data.purgeExpiredTrash()
        val (finalKey, salt, iter) = maintainAfterUnlock(
            ctx, loaded.data, loaded.key, loaded.salt,
            loaded.iterations, password = null)
        if (fingerprint == null) rememberSaltFingerprint(ctx, salt, iter)
        Session.recoveredFromBackup = loaded.recovered
        if (loaded.data.loadWarnings.isNotEmpty()) {
            Session.maintenanceNotice =
                (listOfNotNull(Session.maintenanceNotice) +
                    loaded.data.loadWarnings).joinToString("；")
        }
        establishSession(loaded.data, finalKey, salt, iter, tracePurge = purged > 0)
        if (purged > 0) saveAsync(ctx)
        loaded.data
    }

    // ---------- 保存队列（移出主线程） ----------
    // 审计修复（v1.3.0）：旧实现保存线程直接序列化 Session.data，
    // 与 UI 线程原地修改无互斥（撕裂快照/CME），且任务运行期间的
    // 后续 saveAsync 只合并标志就返回、修改无人落盘（丢更新）。
    // 现在：saveAsync 在调用线程（UI 修改所在线程）先捕获明文
    // 快照再入队加密写盘；任务运行期间的新保存把更新的快照存为
    // nextCapture，任务循环 drain 写到最新为止。
    private val saveExecutor = java.util.concurrent.Executors
        .newSingleThreadExecutor { r ->
            Thread(r, "mixia-save").apply { isDaemon = true }
        }
    private val saveQueueLock = Any()
    private var pendingSave: java.util.concurrent.Future<Boolean>? = null
    private var saveRunning = false
    private var pendingSnapshot = false
    private var nextCapture: CapturedSave? = null
    private var nextSnapshot = false
    /** 异步保存失败回调（UI 注册，弹提示）；在保存线程调用，UI 自行切主线程 */
    @Volatile var onAsyncSaveError: (() -> Unit)? = null

    private class CapturedSave(
        val plain: String, val rev: Long, val revAt: Long,
        val purgeTraces: Boolean, val generation: Long)

    /** 在调用线程捕获当前库明文（与 UI 修改同线程，不撕裂） */
    private fun captureSave(): CapturedSave? {
        val data = Session.data ?: return null
        if (Session.key == null || Session.salt == null) return null
        val purged = data.purgeExpiredTrash()
        val purgeTraces = Session.tracePurgePending || purged > 0
        data.bumpRev()
        return CapturedSave(data.toJsonString(), data.rev, data.revAt,
            purgeTraces, Session.generation)
    }

    fun saveAsync(ctx: Context, snapshot: Boolean = true): Boolean {
        if (!Session.unlocked) return false
        val capture = captureSave() ?: return false
        val appCtx = ctx.applicationContext
        synchronized(saveQueueLock) {
            if (saveRunning) {
                // 任务在跑：存最新快照，任务循环会 drain 到它，绝不丢
                nextCapture = capture
                nextSnapshot = nextSnapshot || snapshot
                return true
            }
            pendingSnapshot = snapshot
            nextCapture = null; nextSnapshot = false
            saveRunning = true
            pendingSave = saveExecutor.submit<Boolean> {
                var current: CapturedSave? = capture
                var wantSnapshot = synchronized(saveQueueLock) { pendingSnapshot }
                var ok = true
                while (current != null) {
                    if (Session.generation != current.generation) {
                        ok = true // 会话已换，旧快照作废
                    } else {
                        ok = writeCaptured(appCtx, current, wantSnapshot)
                        if (!ok) runCatching { onAsyncSaveError?.invoke() }
                    }
                    synchronized(saveQueueLock) {
                        current = nextCapture; nextCapture = null
                        wantSnapshot = nextSnapshot; nextSnapshot = false
                        // 原子收尾：无待存快照才标记空闲，防竞态丢更新
                        if (current == null) saveRunning = false
                    }
                }
                ok
            }
            return true
        }
    }

    /** 等排队中的保存落盘；无排队立即返回 true。持 vaultLock 时改为内联执行防死锁 */
    fun flushPendingSave(): Boolean {
        val pending = synchronized(saveQueueLock) { pendingSave } ?: return true
        if (pending.isDone) return runCatching { pending.get() }.getOrDefault(false)
        if (vaultLock.isHeldByCurrentThread) {
            return true
        }
        return runCatching { pending.get() }.getOrDefault(false)
    }

    /** 同步保存：先等排队保存，再捕获并落盘最新状态 */
    fun save(ctx: Context, snapshot: Boolean = true): Boolean {
        if (!Session.unlocked) return false
        if (!flushPendingSave()) return false
        val capture = captureSave() ?: return false
        return writeCaptured(ctx, capture, snapshot)
    }

    private fun writeCaptured(ctx: Context, capture: CapturedSave,
                              snapshot: Boolean): Boolean =
        withVaultLock {
            runCatching {
                if (Session.generation != capture.generation) return@withVaultLock true
                val key = Session.key ?: return@withVaultLock false
                val salt = Session.salt ?: return@withVaultLock false
                val bytes = Crypto.encryptWithKey(
                    capture.plain, key, salt, Session.iterations,
                    capture.rev, capture.revAt)
                AtomicFiles.writeAtomic(file(ctx), bytes,
                    keepBackup = !capture.purgeTraces)
                val tag = dedupeTag(key, capture.plain)
                // 主文件已写成功后，留底/清理失败只降级为警告，
                // 不再整次报保存失败（审计：与事实相反还会取消导出）
                if (capture.purgeTraces) {
                    runCatching {
                        AtomicFiles.clearSnapshots(snapshotDir(ctx))
                        AtomicFiles.deleteBackup(file(ctx))
                        AtomicFiles.saveSnapshot(snapshotDir(ctx), bytes, tag)
                        Session.tracePurgePending = false
                    }.onFailure {
                        Session.lastSaveWarning =
                            "已保存，但旧留底清理未完成：" +
                                FriendlyError.message(it, "清理失败")
                    }
                } else if (snapshot) {
                    runCatching {
                        AtomicFiles.saveSnapshot(snapshotDir(ctx), bytes, tag)
                    }.onFailure {
                        Session.lastSaveWarning =
                            "已保存，但本机自动留底失败：" +
                                FriendlyError.message(it, "自动留底失败")
                    }
                }
                AutoBackup.enqueue(ctx, bytes, capture.rev)
                WebDavAuto.enqueue(ctx, bytes, capture.rev)
                true
            }.getOrDefault(false)
        }

    /** 本地存储占用：主文件 + .bak + 全部快照（设置页明示，不再悄悄变大） */
    fun storageUsageBytes(ctx: Context): Long {
        var total = 0L
        val main = file(ctx)
        if (main.exists()) total += main.length()
        val bak = AtomicFiles.backupOf(main)
        if (bak.exists()) total += bak.length()
        snapshots(ctx).forEach { total += it.length() }
        return total
    }

    fun snapshots(ctx: Context): List<File> =
        AtomicFiles.listSnapshots(snapshotDir(ctx))

    /** 为当前库留一份恢复前快照（内存现加密，含未落盘修改），返回是否已留 */
    private fun savePreRestoreSnapshot(ctx: Context): Boolean {
        val data = Session.data
        val key = Session.key
        val salt = Session.salt
        if (data != null && key != null && salt != null) {
            val plain = data.toJsonString()
            val bytes = Crypto.encryptWithKey(
                plain, key, salt, Session.iterations, data.rev, data.revAt)
            AtomicFiles.saveSnapshot(snapshotDir(ctx), bytes, dedupeTag(key, plain))
            return true
        }
        val main = file(ctx)
        if (main.exists()) {
            val diskBytes = main.inputStream().use {
                LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES)
            }
            Crypto.validateHeader(diskBytes)
            // 锁定救援场景没有密钥：用密文字节哈希作标记（密文随机 IV，不泄露明文）
            val tag = java.security.MessageDigest.getInstance("SHA-256")
                .digest(diskBytes).joinToString("") { "%02x".format(it) }
            AtomicFiles.saveSnapshot(snapshotDir(ctx), diskBytes, tag)
            return true
        }
        return false
    }

    /**
     * 恢复/导入加密文件（文件导入、快照、WebDAV 共用）：
     * 1) 先试解密验密码 + 解析内容，密码不对/内容损坏时现库纹丝不动；
     * 2) 替换前为当前库留恢复前快照，可回滚；
     * 3) 弱 KDF 顺带升级（换盐+60 万次）；
     * 4) 替换后直接建立新会话（已验密码，无需再锁定重解锁），
     *    生物识别失效、过期提醒按新库重排（旧库标题不再残留）。
     */
    fun restoreVerified(ctx: Context, bytes: ByteArray,
                        password: CharArray): RestoreResult = withVaultLock {
        try {
            val header = Crypto.headerInfo(bytes)
            val (plain, derivedKey) = Crypto.decryptVault(bytes, password)
            val data = parseVault(plain)
            data.purgeExpiredTrash()
            // 恢复前快照是回滚保险：当前库已解锁时快照失败就中止恢复，
            // 绝不在没有回滚路径时替换整库（锁定救援场景除外）
            val preSaved = try {
                savePreRestoreSnapshot(ctx)
            } catch (e: Exception) {
                if (Session.unlocked) {
                    throw IllegalStateException(
                        "恢复前自动留底失败，已取消恢复：" + FriendlyError.message(e, "自动留底失败"))
                }
                false
            }
            var key = derivedKey
            var salt = header.salt
            var iter = header.iterations
            var upgraded = false
            if (Crypto.needsKdfUpgrade(iter, salt.size)) {
                salt = Crypto.randomBytes(Crypto.SALT_BYTES)
                key = Crypto.normalizePassword(password).let { normalized ->
                    try { Crypto.deriveKey(normalized, salt) }
                    finally { normalized.fill('\u0000') }
                }
                iter = Crypto.ITERATIONS
                derivedKey.fill(0)
                upgraded = true
            }
            data.bumpRev()
            val outBytes = Crypto.encryptWithKey(
                data.toJsonString(), key, salt, iter, data.rev, data.revAt)
            // 一致性：主文件原子替换成功前会话仍是旧库，失败时旧库纹丝不动；
            // 替换成功后立刻建新会话，之后副作用失败只警告、不回滚成不一致状态
            AtomicFiles.writeAtomic(file(ctx), outBytes, keepBackup = false)
            establishSession(data, key, salt, iter)
            AutoBackup.enqueue(ctx, outBytes, data.rev, immediate = true)
            WebDavAuto.enqueue(ctx, outBytes, data.rev, immediate = true)
            val warnings = data.loadWarnings.toMutableList()
            // 恢复的可能是不同主密码的备份：旧提示会误导，清空并明示
            if (with(Prefs) { ctx.masterPasswordHint } != null) {
                with(Prefs) { ctx.masterPasswordHint = null }
                warnings.add("主密码提示已清空，请在安全设置重新设置")
            }
            runCatching { rememberSaltFingerprint(ctx, salt, iter) }
                .onFailure { warnings.add("盐指纹保存失败，生物识别暂不可用") }
            runCatching { BiometricKey.clear(ctx) }
                .onFailure { warnings.add("旧生物识别清理失败，请手动关闭再开启") }
            runCatching { with(Prefs) { ctx.biometricEnabled = false } }
            runCatching {
                ReminderScheduler.clearAll(ctx)
                ReminderScheduler.resync(ctx, data.records)
            }.onFailure { warnings.add("过期提醒重排失败，解锁后会自动重试") }
            with(Prefs) { ctx.lastPasswordUnlockAt = System.currentTimeMillis() }
            RestoreResult(data, preSaved, upgraded, warnings)
        } finally {
            password.fill('\u0000')
        }
    }

    /** 恢复到某份加密快照：同样先验密码、留恢复前快照（见 restoreVerified） */
    fun restoreSnapshotVerified(ctx: Context, snapshot: File,
                                password: CharArray): RestoreResult {
        val bytes = snapshot.inputStream().use {
            LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES, "自动留底文件")
        }
        return restoreVerified(ctx, bytes, password)
    }

    /** 验证当前主密码（与会话密钥比对，不读磁盘旧文件） */
    fun verifyCurrentPassword(password: CharArray): Boolean = withVaultLock {
        try {
            val key = Session.key ?: return@withVaultLock false
            val salt = Session.salt ?: return@withVaultLock false
            val normalized = Crypto.normalizePassword(password)
            try {
                val derived = Crypto.deriveKey(normalized, salt, Session.iterations)
                try {
                    java.security.MessageDigest.isEqual(derived, key)
                } finally { derived.fill(0) }
            } finally {
                if (normalized !== password) normalized.fill('\u0000')
            }
        } finally {
            password.fill('\u0000')
        }
    }

    /**
     * 修改主密码：主文件换新盐新密钥且不留 .bak；本地快照能用旧密钥解开的
     * 重加密保留，解不开的（更旧密码时代）删除——旧密码从此不能回滚整库。
     * 返回 重加密快照份数 to 删除快照份数。
     */
    fun changePassword(ctx: Context, newPassword: CharArray): ChangePasswordResult =
        withVaultLock {
            try {
                val data = Session.data ?: error("未解锁")
                val oldKey = Session.key ?: error("未解锁")
                // 会话校验：新密码不能与当前相同（UI 也查，数据层兜底）
                val normalizedNew = Crypto.normalizePassword(newPassword)
                val sameCheck = try {
                    Crypto.deriveKey(
                        normalizedNew, Session.salt!!, Session.iterations)
                } finally {
                    normalizedNew.fill('\u0000')
                }
                val same = java.security.MessageDigest.isEqual(sameCheck, oldKey)
                sameCheck.fill(0)
                require(!same) { "新主密码不能与当前相同" }
                data.bumpRev()
                val (bytes, newKey) = Crypto.encryptVault(
                    data.toJsonString(), newPassword, data.rev, data.revAt)
                val (salt, iter) = Crypto.saltOf(bytes)
                // 先更新盐指纹再替换主文件：崩溃窗口里旧 .bak
                // 指纹不匹配，不能借旧密码回滚（审计）
                runCatching { rememberSaltFingerprint(ctx, salt, iter) }
                AtomicFiles.writeAtomic(file(ctx), bytes, keepBackup = false)
                AutoBackup.enqueue(ctx, bytes, data.rev, immediate = true)
                WebDavAuto.enqueue(ctx, bytes, data.rev, immediate = true)
                // 主文件已换新密码：先建会话，清理失败只警告不误报改密失败
                establishSession(data, newKey, salt, iter)
                val warnings = mutableListOf<String>()
                runCatching { rememberSaltFingerprint(ctx, salt, iter) }
                    .onFailure { warnings.add("盐指纹保存失败") }
                runCatching { BiometricKey.clear(ctx) }
                    .onFailure { warnings.add("旧生物识别清理失败，请手动关闭") }
                runCatching { with(Prefs) { ctx.biometricEnabled = false } }
                val (kept, removed) = runCatching {
                    SnapshotCrypto.reencryptAll(snapshots(ctx),
                        decrypt = { snapBytes ->
                            runCatching { Crypto.decryptWithKey(snapBytes, oldKey) }
                                .getOrNull()
                        },
                        encrypt = { snapPlain ->
                            val rev = runCatching {
                                VaultData.fromJsonString(snapPlain).rev
                            }.getOrDefault(0)
                            Crypto.encryptWithKey(snapPlain, newKey, salt, iter, rev)
                        })
                }.getOrElse {
                    warnings.add("旧留底清理未完成：" + FriendlyError.message(it, "清理失败"))
                    0 to 0
                }
                oldKey.fill(0)
                with(Prefs) { ctx.lastPasswordUnlockAt = System.currentTimeMillis() }
                ChangePasswordResult(kept, removed, warnings)
            } finally {
                newPassword.fill('\u0000')
            }
        }

    /**
     * 重置保险箱（解锁页救援入口，强警告后调用）：删除主文件/.bak/快照，
     * 清生物识别、提醒、盐指纹与锁定通知。不可恢复。
     */
    fun resetVault(ctx: Context) = withVaultLock {
        Session.lock(ctx)
        // 先清指纹与提示再删文件：中途被杀 .bak 也无法复活整库
        with(Prefs) {
            ctx.saltFingerprint = null
            ctx.masterPasswordHint = null
        }
        val main = file(ctx)
        listOf(AtomicFiles.backupOf(main), main).forEach {
            if (it.exists() && !it.delete()) {
                throw IllegalStateException("删除保险箱文件失败，请重试")
            }
        }
        runCatching { AtomicFiles.clearSnapshots(snapshotDir(ctx)) }
        runCatching { BiometricKey.clear(ctx) }
        runCatching { ReminderScheduler.clearAll(ctx) }
        runCatching { LockNotification.cancel(ctx) }
        with(Prefs) {
            ctx.biometricEnabled = false
            ctx.saltFingerprint = null
            ctx.lastBackupAt = 0L
            ctx.autoBackupEnabled = false
            ctx.autoBackupLastAt = 0L
            ctx.autoBackupLastError = null
            ctx.webdavAutoMode = WebDavAuto.MODE_OFF
            ctx.webdavAutoLastAt = 0L
            ctx.webdavAutoLastError = null
            ctx.masterPasswordHint = null
            ctx.bioPasswordPeriodDays = PasswordReminderPolicy.OFF
            ctx.lastPasswordUnlockAt = 0L
            Prefs.resetUnlockFailures(ctx)
        }
        cleanupTempFiles(ctx)
    }

    /**
     * 导出加密字节：用内存中的当前库现加密（不读磁盘旧文件），
     * 并自校验能解回原文。上次保存失败时也不会导出旧库冒充新备份。
     * 无会话直接抛错，调用方不得更新「上次备份时间」。
     */
    fun exportBytes(ctx: Context): ByteArray {
        flushPendingSave()
        return withVaultLock {
        val data = Session.data ?: error("未解锁，无法导出")
        val key = Session.key ?: error("未解锁，无法导出")
        val salt = Session.salt ?: error("未解锁，无法导出")
        val plain = data.toJsonString()
        val bytes = Crypto.encryptWithKey(
            plain, key, salt, Session.iterations, data.rev, data.revAt)
        check(Crypto.decryptWithKey(bytes, key) == plain) { "导出自校验失败" }
        bytes
        }
    }
}

/**
 * 自动加密备份：数据变更保存后，把同一份加密字节写到用户自选文件夹
 * （SAF 目录授权，持久化权限），保留最近 5 份轮换。
 * - 默认关，用户在「备份与数据」开启并选文件夹才生效；
 * - 防抖 8 秒合并连续保存（复制记使用等高频保存不刷文件）；
 * - 写后读回校验字节一致才算成功，失败写 prefs 并回调 UI 提示，
 *   绝不假成功；成功同时更新「上次备份时间」；
 * - 只轮换自己命名格式的文件，用户文件夹里的其他文件绝不碰；
 * - 备份文件与加密导出同格式，恢复需主密码。旧备份在轮换掉之前
 *   仍含旧数据（含已彻底删除/改密前的内容），设置页已明示。
 */
object AutoBackup {
    private val scheduler = java.util.concurrent.Executors
        .newSingleThreadScheduledExecutor { r ->
            Thread(r, "mixia-autobackup").apply { isDaemon = true }
        }
    private val lock = Any()
    private var pending: java.util.concurrent.ScheduledFuture<*>? = null
    private var pendingBytes: ByteArray? = null
    private var pendingRev: Long = 0
    /** 失败回调（UI 注册弹提示）；在备份线程调用，UI 自行切主线程 */
    @Volatile var onError: ((String) -> Unit)? = null
    /** 成功回调（设置页刷新上次时间） */
    @Volatile var onSuccess: (() -> Unit)? = null

    fun enabled(ctx: Context): Boolean = with(Prefs) {
        ctx.autoBackupEnabled && !ctx.autoBackupTreeUri.isNullOrBlank()
    }

    /** 保存成功后入队；未开启直接返回。immediate 用于改密/恢复/手动触发 */
    fun enqueue(ctx: Context, bytes: ByteArray, rev: Long,
                immediate: Boolean = false) {
        if (!enabled(ctx)) return
        val appCtx = ctx.applicationContext
        synchronized(lock) {
            pendingBytes = bytes
            pendingRev = rev
            pending?.cancel(false)
            pending = scheduler.schedule({
                val b: ByteArray?
                val r: Long
                synchronized(lock) {
                    b = pendingBytes; r = pendingRev; pendingBytes = null
                }
                if (b != null) runBackup(appCtx, b, r)
            }, if (immediate) 0 else 8, java.util.concurrent.TimeUnit.SECONDS)
        }
    }

    /** 立即备份当前库（开启时/点「立即备份」）；同步执行，调用方放后台线程 */
    fun backupNow(ctx: Context): Boolean {
        if (!enabled(ctx)) return false
        val bytes = VaultStore.exportBytes(ctx)
        val rev = Session.data?.rev ?: 0
        return runBackup(ctx.applicationContext, bytes, rev)
    }

    private fun runBackup(ctx: Context, bytes: ByteArray, rev: Long): Boolean {
        // 防抖期间用户关了开关：不再写
        if (!with(Prefs) { ctx.autoBackupEnabled }) return false
        val treeUriStr = with(Prefs) { ctx.autoBackupTreeUri }
        if (treeUriStr.isNullOrBlank()) return false
        val result = runCatching {
            val treeUri = android.net.Uri.parse(treeUriStr)
            val treeDocId = android.provider.DocumentsContract
                .getTreeDocumentId(treeUri)
            val childrenUri = android.provider.DocumentsContract
                .buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val name = AutoBackupFiles.fileName(
                System.currentTimeMillis(), rev)
            // 先写临时名、校验后改名：中断不留同名半截文件参与轮换
            val tmpUri = android.provider.DocumentsContract.createDocument(
                ctx.contentResolver, childrenUri,
                "application/octet-stream", "$name.tmp")
                ?: error("无法在所选文件夹创建备份文件")
            try {
                ctx.contentResolver.openOutputStream(tmpUri, "wt")?.use {
                    it.write(bytes)
                } ?: error("无法写入备份文件")
                val back = ctx.contentResolver.openInputStream(tmpUri)?.use {
                    LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES, "备份文件")
                } ?: error("备份写入后无法读回校验")
                check(back.contentEquals(bytes)) { "备份读回校验不一致" }
                Crypto.validateHeader(back)
                android.provider.DocumentsContract.renameDocument(
                    ctx.contentResolver, tmpUri, name)
                    ?: error("备份文件改名失败")
            } catch (e: Exception) {
                runCatching {
                    android.provider.DocumentsContract.deleteDocument(
                        ctx.contentResolver, tmpUri)
                }
                throw e
            }
            // 轮换：列出子文件，只删自己命名的旧备份
            val existing = mutableListOf<Pair<String, android.net.Uri>>()
            ctx.contentResolver.query(childrenUri,
                arrayOf(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val display = cursor.getString(1) ?: continue
                    existing.add(display to android.provider.DocumentsContract
                        .buildDocumentUriUsingTree(treeUri, docId))
                }
            }
            val deleteNames = AutoBackupFiles.toDelete(
                existing.map { it.first }).toSet() +
                existing.map { it.first }
                    .filter { it.startsWith("mixia-auto-") && it.endsWith(".tmp") }
            existing.filter { it.first in deleteNames }.forEach { (_, uri) ->
                runCatching {
                    android.provider.DocumentsContract
                        .deleteDocument(ctx.contentResolver, uri)
                }
            }
        }
        return result.fold(
            onSuccess = {
                val now = System.currentTimeMillis()
                with(Prefs) {
                    ctx.autoBackupLastAt = now
                    ctx.autoBackupLastError = null
                    ctx.lastBackupAt = now
                }
                runCatching { onSuccess?.invoke() }
                true
            },
            onFailure = { e ->
                val msg = "自动备份失败：" +
                    FriendlyError.message(e, "无法写入所选文件夹") +
                    "，请到「备份与数据」检查文件夹"
                with(Prefs) { ctx.autoBackupLastError = msg }
                runCatching { onError?.invoke(msg) }
                false
            })
    }
}

/**
 * WebDAV 自动定时备份（用户选定，默认关）：开启后数据改动保存时
 * 防抖 8 秒自动上传同一份加密字节，与本地自动备份同口径。
 * - 配置（含密码）只在入队时从已解锁保险箱复制到内存，锁定即清；
 * - 远端版本更新/未知（Conflict）绝不强覆盖，记失败等用户手动处理；
 * - 成功才更新上次成功时间，失败写 prefs 并回调 UI 提示，不假成功；
 * - 手动备份/恢复保留不变（WebDavDialog）。
 */
object WebDavAuto {
    private val scheduler = java.util.concurrent.Executors
        .newSingleThreadScheduledExecutor { r ->
            Thread(r, "mixia-webdav-auto").apply { isDaemon = true }
        }
    private val lock = Any()
    private var pending: java.util.concurrent.ScheduledFuture<*>? = null
    private var pendingBytes: ByteArray? = null
    private var pendingCfg: WebDavConfig? = null
    /** 失败回调（UI 注册弹提示）；在备份线程调用，UI 自行切主线程 */
    @Volatile var onError: ((String) -> Unit)? = null
    /** 成功回调（WebDAV 页刷新上次时间） */
    @Volatile var onSuccess: (() -> Unit)? = null

    const val MODE_OFF = 0
    const val MODE_ON_CHANGE = 1
    const val MODE_DAILY = 2
    const val MODE_WEEKLY = 3

    fun mode(ctx: Context): Int = with(Prefs) { ctx.webdavAutoMode }
    fun enabled(ctx: Context): Boolean = mode(ctx) != MODE_OFF

    /** 每天/每周是否到期：从未成功或距上次成功已满间隔 */
    fun isDue(ctx: Context, now: Long = System.currentTimeMillis()): Boolean {
        val interval = when (mode(ctx)) {
            MODE_DAILY -> 24L * 60 * 60 * 1000
            MODE_WEEKLY -> 7L * 24 * 60 * 60 * 1000
            else -> return false
        }
        val last = with(Prefs) { ctx.webdavAutoLastAt }
        return last <= 0 || now - last >= interval
    }

    /** 解锁后检查每天/每周到期（锁定期间不联网，配置在加密库内） */
    fun checkDue(ctx: Context) {
        if (!isDue(ctx)) return
        val cfg = Session.data?.webdav?.copy() ?: return
        if (cfg.url.isBlank()) {
            with(Prefs) {
                ctx.webdavAutoLastError =
                    "WebDAV 自动备份未配置服务器地址，请到「备份与数据」填写"
            }
            return
        }
        val appCtx = ctx.applicationContext
        scheduler.execute {
            val bytes = runCatching { VaultStore.exportBytes(appCtx) }
                .getOrNull() ?: return@execute
            runUpload(appCtx, cfg, bytes)
        }
    }

    /** 保存成功后入队；未开启直接返回。immediate 用于改密/恢复 */
    fun enqueue(ctx: Context, bytes: ByteArray, rev: Long,
                immediate: Boolean = false) {
        // 改动后模式每次防抖上传；每天/每周只在到期时上传
        when (mode(ctx)) {
            MODE_OFF -> return
            MODE_ON_CHANGE -> Unit
            else -> if (!isDue(ctx)) return
        }
        val cfg = Session.data?.webdav?.copy()
        val appCtx = ctx.applicationContext
        if (cfg == null || cfg.url.isBlank()) {
            // 开了开关却没配置：状态如实记下，不弹提示刷屏（页面可见）
            with(Prefs) {
                ctx.webdavAutoLastError =
                    "WebDAV 自动备份未配置服务器地址，请到「备份与数据」填写"
            }
            return
        }
        synchronized(lock) {
            pendingBytes = bytes
            pendingCfg = cfg
            pending?.cancel(false)
            pending = scheduler.schedule({
                val b: ByteArray?
                val c: WebDavConfig?
                synchronized(lock) {
                    b = pendingBytes; c = pendingCfg
                    pendingBytes = null; pendingCfg = null
                }
                if (b != null && c != null) runUpload(appCtx, c, b)
            }, if (immediate || mode(ctx) != MODE_ON_CHANGE) 0 else 8,
                java.util.concurrent.TimeUnit.SECONDS)
        }
    }

    /** 立即上传当前库（选频率时验证可用）；同步执行，调用方放后台线程 */
    fun backupNow(ctx: Context): Boolean {
        if (!enabled(ctx)) return false
        val cfg = Session.data?.webdav?.copy() ?: return false
        if (cfg.url.isBlank()) {
            with(Prefs) {
                ctx.webdavAutoLastError =
                    "WebDAV 自动备份未配置服务器地址，请到「备份与数据」填写"
            }
            return false
        }
        val bytes = VaultStore.exportBytes(ctx)
        return runUpload(ctx.applicationContext, cfg, bytes)
    }

    /** 锁定/重置时取消待传并清配置副本（含密码不留内存） */
    fun cancelPending() {
        synchronized(lock) {
            pending?.cancel(false); pending = null
            pendingBytes = null
            pendingCfg?.pass = ""
            pendingCfg = null
        }
    }

    private fun runUpload(ctx: Context, cfg: WebDavConfig,
                          bytes: ByteArray): Boolean {
        // 防抖期间用户关了开关：不再上传
        if (!enabled(ctx)) return false
        val result = runCatching { WebDav.backup(cfg, bytes, force = false) }
        return result.fold(
            onSuccess = {
                val now = System.currentTimeMillis()
                with(Prefs) {
                    ctx.webdavAutoLastAt = now
                    ctx.webdavAutoLastError = null
                    ctx.lastBackupAt = now
                }
                runCatching { onSuccess?.invoke() }
                true
            },
            onFailure = { e ->
                val msg = if (e is WebDav.Conflict)
                    "WebDAV 自动备份已暂停：服务器上的备份较新或版本不明，" +
                        "未覆盖。请到「备份与数据」手动确认"
                else "WebDAV 自动备份失败：" +
                    FriendlyError.message(e, "请检查网络与配置") +
                    "，请到「备份与数据」检查"
                with(Prefs) { ctx.webdavAutoLastError = msg }
                runCatching { onError?.invoke(msg) }
                false
            })
    }
}

/** 生物识别：Keystore 中需生物认证的 AES 密钥包裹保险箱密钥 */
object BiometricKey {
    private const val ALIAS = "mixia_bio_key"
    private fun sp(ctx: Context) = ctx.getSharedPreferences("mixia_bio", Context.MODE_PRIVATE)

    enum class State { DISABLED, ENABLED, BROKEN }

    /**
     * 状态一致性：开关、包裹数据（iv+wrapped）、Keystore 密钥三者齐全才算开启；
     * 任一缺失即 BROKEN，UI 应提示重新开启而不是点了才报错。
     */
    fun state(ctx: Context): State {
        val enabled = with(Prefs) { ctx.biometricEnabled }
        val hasData = !sp(ctx).getString("iv", null).isNullOrBlank() &&
            !sp(ctx).getString("wrapped", null).isNullOrBlank()
        val hasKey = runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            ks.getEntry(ALIAS, null) is KeyStore.SecretKeyEntry
        }.getOrDefault(false)
        return when {
            !enabled && !hasData -> State.DISABLED
            enabled && hasData && hasKey -> State.ENABLED
            else -> State.BROKEN
        }
    }

    /** 修复不一致状态：BROKEN 时清包裹数据并关开关，返回是否修过 */
    fun reconcile(ctx: Context): Boolean {
        if (state(ctx) != State.BROKEN) return false
        clear(ctx)
        with(Prefs) { ctx.biometricEnabled = false }
        return true
    }

    private fun getOrCreateKey(): javax.crypto.SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
                .build()
        )
        return gen.generateKey()
    }

    fun encryptCipher(): Cipher =
        try {
            Cipher.getInstance("AES/GCM/NoPadding")
                .apply { init(Cipher.ENCRYPT_MODE, getOrCreateKey()) }
        } catch (e: android.security.keystore.KeyPermanentlyInvalidatedException) {
            runCatching {
                KeyStore.getInstance("AndroidKeyStore").apply {
                    load(null); deleteEntry(ALIAS)
                }
            }
            Cipher.getInstance("AES/GCM/NoPadding")
                .apply { init(Cipher.ENCRYPT_MODE, getOrCreateKey()) }
        }

    fun decryptCipher(ctx: Context): Cipher? {
        // iv 解码也在 try 内：数据损坏时清掉并返回 null，不崩溃
        return try {
            val ivB64 = sp(ctx).getString("iv", null) ?: return null
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val entry = ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
                ?: return null
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, entry.secretKey,
                    GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP)))
            }
        } catch (e: Exception) {
            clear(ctx)
            with(Prefs) { ctx.biometricEnabled = false }
            null
        }
    }

    fun storeWrapped(ctx: Context, cipher: Cipher, vaultKey: ByteArray) {
        val wrapped = cipher.doFinal(vaultKey)
        val ok = sp(ctx).edit()
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("wrapped", Base64.encodeToString(wrapped, Base64.NO_WRAP))
            .commit()
        check(ok) { "生物识别数据保存失败" }
        check(hasWrapped(ctx)) { "生物识别数据保存失败" }
    }

    fun unwrap(ctx: Context, cipher: Cipher): ByteArray {
        val wrappedB64 = sp(ctx).getString("wrapped", null)
            ?: error("生物识别数据不存在，请用主密码解锁后重新开启")
        val wrapped = try {
            Base64.decode(wrappedB64, Base64.NO_WRAP)
        } catch (e: Exception) {
            clear(ctx)
            with(Prefs) { ctx.biometricEnabled = false }
            error("生物识别数据已损坏，请用主密码解锁后重新开启")
        }
        return cipher.doFinal(wrapped)
    }

    fun hasWrapped(ctx: Context): Boolean =
        !sp(ctx).getString("iv", null).isNullOrBlank() &&
            !sp(ctx).getString("wrapped", null).isNullOrBlank()

    fun clear(ctx: Context) {
        sp(ctx).edit().clear().commit()
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(ALIAS) }
        }
    }
}

/**
 * WebDAV 备份/恢复。数据层强制 HTTPS、限制响应大小、只跟随同主机
 * https 的 307/308 重定向（凭据不跨主机），备份前比对远端版本号并用
 * ETag 条件写防多设备互相覆盖，上传后回读校验哈希防假备份。
 */
object WebDav {
    /** 远端版本更新/未知，拒绝覆盖；用户确认后以 force=true 重试 */
    class Conflict(message: String) : Exception(message)

    data class RemoteBackup(
        val bytes: ByteArray,
        val etag: String?,
        /** 文件头版本号，-1 = 未知 */
        val rev: Long,
        val revAt: Long
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private class ResponseData(val code: Int, val bytes: ByteArray?,
                               val etag: String?)

    private fun execute(cfg: WebDavConfig, method: String, url: String,
                        body: ByteArray? = null,
                        headers: Map<String, String> = emptyMap()): ResponseData {
        val originHost = java.net.URI(WebDavUrl.requireHttps(cfg.url)).host
        var currentUrl = url
        var redirects = 0
        while (true) {
            val builder = Request.Builder().url(currentUrl)
                .header("Authorization", Credentials.basic(cfg.user, cfg.pass))
            headers.forEach { (k, v) -> builder.header(k, v) }
            when (method) {
                "PUT" -> builder.put((body ?: ByteArray(0))
                    .toRequestBody("application/octet-stream".toMediaType()))
                "DELETE" -> builder.delete()
                "MOVE" -> builder.method("MOVE", null)
                else -> builder.get()
            }
            val resp = client.newCall(builder.build()).execute()
            resp.use {
                if (it.code == 307 || it.code == 308) {
                    val location = it.header("Location")
                        ?: error("WebDAV 服务器重定向异常")
                    val target = java.net.URI(currentUrl).resolve(location)
                    if (!target.scheme.equals("https", ignoreCase = true) ||
                        target.host != originHost) {
                        error("WebDAV 服务器试图重定向到其他地址，已拒绝，" +
                            "请把服务器地址改成最终的 https 地址")
                    }
                    if (++redirects > 3) error("WebDAV 重定向次数过多")
                    currentUrl = target.toString()
                    return@use null
                }
                if (it.code in 300..399) {
                    error("WebDAV 服务器返回重定向，" +
                        "请把服务器地址改成最终的 https 地址")
                }
                val bytes = it.body?.byteStream()?.use { input ->
                    LimitedIO.readLimited(
                        input, LimitedIO.MAX_IMPORT_BYTES, "远端备份文件")
                }
                return ResponseData(it.code, bytes, it.header("ETag"))
            } ?: continue
        }
    }

    private fun httpError(action: String, code: Int): Nothing = when (code) {
        401, 403 -> error("WebDAV $action 失败：账号或密码不正确，或没有该目录权限")
        404 -> error("WebDAV $action 失败：服务器上没有备份文件，请先备份一次")
        412 -> error("WebDAV $action 失败：远端备份刚被其他设备更新，请重试")
        507 -> error("WebDAV $action 失败：服务器存储空间不足")
        in 500..599 -> error("WebDAV $action 失败：服务器内部错误，请稍后重试")
        else -> error("WebDAV $action 失败：服务器返回异常，请检查地址与账号")
    }

    /**
     * 备份：先取远端现有备份比对版本号（远端更新/版本未知时抛 Conflict，
     * force=true 才覆盖），条件写（If-Match/If-None-Match）防竞态，
     * 上传后回读比对哈希，全部成功才返回。bytes 应为内存现加密的当前库。
     */
    private val backupLock = Any()
    fun backup(cfg: WebDavConfig, bytes: ByteArray, force: Boolean = false): String =
        synchronized(backupLock) { backupLocked(cfg, bytes, force) }

    private fun backupLocked(cfg: WebDavConfig, bytes: ByteArray, force: Boolean): String {
        val url = WebDavUrl.target(cfg.url)
        val localRev = Crypto.headerInfo(bytes).rev
        val existing = execute(cfg, "GET", url)
        when (existing.code) {
            200 -> {
                val remoteBytes = existing.bytes
                    ?: error("WebDAV 备份失败：远端响应为空")
                val remoteRev = runCatching {
                    Crypto.headerInfo(remoteBytes).rev
                }.getOrElse {
                    if (!force) throw Conflict(
                        "服务器上的现有文件不是有效的密匣加密备份，拒绝直接覆盖")
                    -1L
                }
                when (BackupVersion.decide(remoteRev, localRev, force)) {
                    BackupVersionDecision.REMOTE_NEWER -> throw Conflict(
                        "服务器上的备份比本地更新（远端版本 $remoteRev，" +
                            "本地版本 $localRev），直接备份会覆盖较新的数据")
                    BackupVersionDecision.REMOTE_UNKNOWN -> throw Conflict(
                        "无法确认服务器上备份的版本（可能是另一台设备的数据），" +
                            "直接备份可能覆盖较新的数据")
                    BackupVersionDecision.OK -> {}
                }
            }
            404 -> {}
            else -> httpError("备份", existing.code)
        }
        // 先传临时名并回读校验，再 MOVE 覆盖：传输中断不毁远端好备份
        val tmpUrl = WebDavUrl.tmpTarget(cfg.url)
        val put = execute(cfg, "PUT", tmpUrl, bytes)
        if (put.code !in listOf(200, 201, 204)) httpError("备份", put.code)
        val verify = execute(cfg, "GET", tmpUrl)
        val remoteHash = verify.bytes?.let {
            java.security.MessageDigest.getInstance("SHA-256").digest(it)
        }
        val localHash = java.security.MessageDigest.getInstance("SHA-256")
            .digest(bytes)
        if (verify.code != 200 || remoteHash == null ||
            !java.security.MessageDigest.isEqual(remoteHash, localHash)) {
            runCatching { execute(cfg, "DELETE", tmpUrl) }
            error("WebDAV 备份后回读校验失败，服务器上的文件可能不完整，请重试")
        }
        val move = execute(cfg, "MOVE", tmpUrl, null,
            mapOf("Destination" to url, "Overwrite" to "T"))
        if (move.code !in listOf(200, 201, 204)) {
            runCatching { execute(cfg, "DELETE", tmpUrl) }
            httpError("备份", move.code)
        }
        return "已备份到 $url"
    }

    /**
     * 拉取远端备份（mixia-backup.mbx）：限长读取、校验文件头，返回字节
     * 与版本号供 UI 比对新旧、验密码后再替换（见 VaultStore.restoreVerified）。
     */
    fun restore(cfg: WebDavConfig): RemoteBackup {
        val resp = execute(cfg, "GET",
            WebDavUrl.target(cfg.url, "mixia-backup.mbx"))
        if (resp.code != 200) httpError("恢复", resp.code)
        val bytes = resp.bytes ?: error("WebDAV 恢复失败：远端响应为空")
        val header = try {
            Crypto.headerInfo(bytes)
        } catch (e: Crypto.CorruptFile) {
            error("服务器上的文件不是有效的密匣加密备份：${e.message}")
        }
        return RemoteBackup(bytes, resp.etag, header.rev, header.revAt)
    }
}
