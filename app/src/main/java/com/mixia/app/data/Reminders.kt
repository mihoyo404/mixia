package com.mixia.app.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.mixia.app.MainActivity
import org.json.JSONArray
import org.json.JSONObject

/**
 * 过期提醒：AlarmManager 安排到期前通知。
 *
 * 保险箱是加密的、锁定时读不到记录，因此提醒所需的最小元数据
 * （记录 id、过期时间、提前天数——不存标题明文）单独存在
 * SharedPreferences 里，用于安排闹钟与开机后重排。通知触发时若保险箱
 * 已解锁才从内存取标题显示；锁定/锁屏时只显示通用文案。
 */
object ReminderScheduler {
    private const val PREFS = "mixia_reminders"
    private const val KEY = "items"
    const val CHANNEL_ID = "expiry"

    private data class Item(val id: String,
                            val expiresAt: Long, val remindDays: Int,
                            val notifiedFor: Long = 0)

    private fun saveItems(ctx: Context, items: List<Item>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("expiresAt", it.expiresAt); put("remindDays", it.remindDays)
                put("notifiedFor", it.notifiedFor)
            })
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).commit()
    }

    /** 稳定请求码分配：id -> code 持久化映射，hashCode 碰撞不再串闹钟/通知 */
    fun codeFor(ctx: Context, id: String): Int {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = sp.getString("codes", null)
        val map = runCatching {
            val o = JSONObject(raw ?: "{}")
            o.keys().asSequence().associateWith { o.getInt(it) }.toMutableMap()
        }.getOrDefault(mutableMapOf())
        map[id]?.let { return it }
        var next = (map.values.maxOrNull() ?: 2000) + 1
        if (next > 900_000) next = 2001
        while (next in map.values) next++
        map[id] = next
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        sp.edit().putString("codes", o.toString()).commit()
        return next
    }

    fun canExactAlarm(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun notificationsEnabled(ctx: Context): Boolean {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE)
            as NotificationManager
        if (!nm.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = nm.getNotificationChannel(CHANNEL_ID)
            if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE)
                return false
        }
        return true
    }

    /** 触发后标记本轮已通知，resync 不重复补发 */
    fun markNotified(ctx: Context, id: String, expiresAt: Long) {
        val items = load(ctx).map {
            if (it.id == id) it.copy(notifiedFor = expiresAt) else it
        }
        saveItems(ctx, items)
    }

    /** 解锁/保存后调用：同步提醒元数据并重排全部闹钟（不落标题明文） */
    fun resync(ctx: Context, records: List<VaultRecord>) {
        val old = load(ctx).associateBy { it.id }
        // 归档记录不提醒（冷藏），取消归档后 resync 会重新排
        val items = records.filter { it.expiresAt > 0 && it.archivedAt <= 0 }.map {
            // expiresAt 没变则保留已通知标记，改了过期时间则重新提醒
            val notified = old[it.id]?.takeIf { o -> o.expiresAt == it.expiresAt }
                ?.notifiedFor ?: 0
            Item(it.id, it.expiresAt, it.remindDaysBefore, notified)
        }
        val oldIds = load(ctx).map { it.id }.toSet()
        saveItems(ctx, items)
        // 取消已删除/已取消过期的闹钟
        (oldIds - items.map { it.id }.toSet()).forEach { cancel(ctx, it) }
        items.forEach { schedule(ctx, it) }
    }

    /** 清空全部提醒（恢复/导入替换整库、新建保险箱时调用，旧库提醒不残留） */
    fun clearAll(ctx: Context) {
        load(ctx).forEach { cancel(ctx, it.id) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).commit()
    }

    /** 开机后用已存元数据重排 */
    fun rescheduleAll(ctx: Context) {
        load(ctx).forEach { schedule(ctx, it) }
    }

    private fun load(ctx: Context): List<Item> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Item(o.optString("id"),
                    o.optLong("expiresAt"), o.optInt("remindDays", 3),
                    o.optLong("notifiedFor", 0))
            }
        }.getOrDefault(emptyList())
    }

    private fun pendingIntent(ctx: Context, item: Item): PendingIntent {
        val intent = Intent(ctx, ExpiryReceiver::class.java).apply {
            action = "com.mixia.app.EXPIRY_REMINDER"
            // data 含 id：PendingIntent 身份唯一，不靠 hashCode
            data = android.net.Uri.parse(
                "mixia://expiry/" + android.net.Uri.encode(item.id))
            putExtra("id", item.id)
            putExtra("expiresAt", item.expiresAt)
        }
        return PendingIntent.getBroadcast(
            ctx, codeFor(ctx, item.id), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancel(ctx: Context, id: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(ctx, ExpiryReceiver::class.java).apply {
            action = "com.mixia.app.EXPIRY_REMINDER"
            data = android.net.Uri.parse(
                "mixia://expiry/" + android.net.Uri.encode(id))
        }
        val pi = PendingIntent.getBroadcast(
            ctx, codeFor(ctx, id), intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) { am.cancel(pi); pi.cancel() }
    }

    private fun schedule(ctx: Context, item: Item) {
        val now = System.currentTimeMillis()
        val triggerAt = ReminderLogic.nextTrigger(
            item.expiresAt, item.remindDays, now, item.notifiedFor) { expiresAt ->
            java.util.Calendar.getInstance().apply {
                timeInMillis = expiresAt
                set(java.util.Calendar.HOUR_OF_DAY, 9)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
        } ?: return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(ctx, item)
        val canExact = canExactAlarm(ctx)
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                // 未授权精确闹钟（Manifest 已声明 SCHEDULE_EXACT_ALARM，
                // 设置页可引导开启）：窗口闹钟兜底，UI 会提示可能延迟
                am.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, 3600_000, pi)
            }
        }.onFailure {
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi) }
        }
    }

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // 每次都 create：已有渠道会更新名称/描述/锁屏可见性（重要性不变）
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "过期提醒",
                    NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "账号/链接临近过期时提醒"
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                }
            )
        }
    }
}

class ExpiryReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val expiresAt = intent.getLongExtra("expiresAt", 0)
        val id = intent.getStringExtra("id") ?: "expiry"
        // 标题只在保险箱已解锁时从内存取；锁定状态下通知不带任何记录信息
        val title = Session.data?.records?.firstOrNull { it.id == id }?.title
        // 与列表徽标同口径：按本地日历日算（今天到期=0，明天=1）
        val days = VaultRecord(expiresAt = expiresAt).daysLeft() ?: 0
        ReminderScheduler.ensureChannel(ctx)
        // 通知被禁用时不标记已通知，授权后 resync 还能补发
        if (ReminderScheduler.notificationsEnabled(ctx)) {
            ReminderScheduler.markNotified(ctx, id, expiresAt)
        }
        val open = PendingIntent.getActivity(
            ctx, ReminderScheduler.codeFor(ctx, id),
            Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val expired = expiresAt > 0 && System.currentTimeMillis() >= expiresAt
        val text = when {
            expired -> "已经过期，记得及时处理"
            days == 0L -> "今天到期，记得处理"
            days == 1L -> "明天到期，记得处理"
            else -> "还有 $days 天过期，记得及时处理"
        }
        // 锁屏公开版：不显示标题，只提示有一条记录临期
        val publicVersion = NotificationCompat.Builder(ctx, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(com.mixia.app.R.drawable.ic_mixia_notification)
            .setContentTitle("密匣过期提醒")
            .setContentText("有一条记录即将过期，解锁查看")
            .build()
        val notification = NotificationCompat.Builder(ctx, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(com.mixia.app.R.drawable.ic_mixia_notification)
            .setLargeIcon(MixiaIcon.largeBitmap(ctx))
            .setColor(0xFF2F7CF6.toInt())
            .setContentTitle(
                if (title.isNullOrBlank()) "密匣过期提醒"
                else if (expired) "「$title」已过期" else "「$title」即将过期")
            .setContentText(text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching {
            nm.notify(ReminderScheduler.codeFor(ctx, id), notification)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                ReminderScheduler.rescheduleAll(ctx)
                ClipboardGuard.reschedule(ctx)
                // 开机/升级后进程必未解锁：残留锁定通知与自动锁
                // 闹钟清掉；系统时间变化时进程可能还活着解锁中，
                // 按新墙钟重排截止闹钟，不让改时间拖延/提前锁定
                if (Session.unlocked) AutoLockGuard.schedule(ctx)
                else {
                    LockNotification.cancel(ctx)
                    AutoLockGuard.cancel(ctx)
                }
            }
        }
    }
}

/** 通知栏「立即锁定」与 UI 层之间的桥：接收器触发后通知 UI 回解锁页 */
object LockBus {
    var listener: (() -> Unit)? = null
}

/**
 * 解锁期间的常驻通知（低重要性，不响铃不震动）：后台/锁屏时
 * 在通知栏点「立即锁定」即可锁，不用先打开 App。不含任何记录信息。
 */
object LockNotification {
    private const val CHANNEL_ID = "lock_status"
    private const val NOTIFICATION_ID = 1001
    const val ACTION_LOCK = "com.mixia.app.LOCK_NOW"

    fun hasPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED

    /** 渠道是否被用户在系统里禁用（开关开着但通知不显示的真因） */
    fun channelEnabled(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 26) return true
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE)
            as NotificationManager
        val ch = nm.getNotificationChannel(CHANNEL_ID) ?: return true
        return ch.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** 通知此刻是否真的会显示（开关/权限/渠道全开） */
    fun wouldShow(ctx: Context): Boolean =
        with(Prefs) { ctx.lockNotificationEnabled } &&
            hasPermission(ctx) && channelEnabled(ctx)

    /**
     * 解锁后调用；返回是否真的发出了通知（开关/权限/渠道任一关
     * 都返回 false）。已锁定绝不重发（防锁定竞态下旧调用把
     * 「已解锁」通知又挂回去）。通知带超时：后台与自动锁截止
     * 对齐，前台/永不档覆盖到下一次看门狗复查，进程被杀后
     * 系统到时自动撤，不无限残留（v1.0.1 用户实测）。
     */
    fun show(ctx: Context): Boolean {
        if (!Session.unlocked) return false
        if (!wouldShow(ctx)) return false
        return runCatching {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "锁定状态",
                        NotificationManager.IMPORTANCE_LOW).apply {
                        description = "保险箱解锁期间显示，可一键锁定"
                        setShowBadge(false)
                        lockscreenVisibility =
                            android.app.Notification.VISIBILITY_PRIVATE
                    }
                )
            }
            val open = PendingIntent.getActivity(
                ctx, 1,
                Intent(ctx, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val lock = PendingIntent.getBroadcast(
                ctx, 2,
                Intent(ctx, LockReceiver::class.java).setAction(ACTION_LOCK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // 安卓 14 起常驻通知可被划掉：划掉后若仍解锁立刻重发，
            // 不会出现「以为还锁着/通知没了但库还开着」的误判
            val dismissed = PendingIntent.getBroadcast(
                ctx, 3,
                Intent(ctx, LockDismissReceiver::class.java)
                    .setAction("com.mixia.app.LOCK_NOTIF_DISMISSED"),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val publicVersion = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(com.mixia.app.R.drawable.ic_mixia_notification)
                .setContentTitle("密匣")
                .build()
            val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(com.mixia.app.R.drawable.ic_mixia_notification)
                .setLargeIcon(MixiaIcon.largeBitmap(ctx))
                .setColor(0xFF2F7CF6.toInt())
                .setContentTitle("密匣")
                .setContentText("保险箱已解锁")
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .setOngoing(true)
                .setTimeoutAfter(AutoLockPolicy.notificationTimeoutMs(
                    with(Prefs) { ctx.autoLockSeconds },
                    android.os.SystemClock.elapsedRealtime(),
                    Session.backgroundedAtElapsed,
                    Session.externalJumpActiveAt,
                    Session.lastInteractionElapsed))
                .setDeleteIntent(dismissed)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setContentIntent(open)
                .addAction(com.mixia.app.R.drawable.ic_mixia_notification,
                    "立即锁定", lock)
                .build()
            nm.notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    fun cancel(ctx: Context) {
        runCatching {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager
            nm.cancel(NOTIFICATION_ID)
        }
    }
}

/** 通知栏「立即锁定」按钮：清密钥明文、撤通知、通知 UI 回解锁页 */
class LockReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != LockNotification.ACTION_LOCK) return
        Session.lock(ctx)
        LockNotification.cancel(ctx)
        LockBus.listener?.invoke()
    }
}

/**
 * 通知大图标：把通知专用图（内缩蓝底+放大白匣，蓝只剩一圈边）矢量渲染成 Bitmap 显式塞给通知。
 * 桌面图标保持 v1.1.1 原比例，两者分开，勿再共用一张图。
 * 不设 largeIcon 时部分系统（通知栏左侧大图）会取应用图标，
 * 显式设置大图标，避免系统回退到缓存图。
 */
object MixiaIcon {
    @Volatile private var cached: android.graphics.Bitmap? = null

    fun largeBitmap(ctx: Context): android.graphics.Bitmap? {
        cached?.let { return it }
        return runCatching {
            val d = androidx.core.content.ContextCompat.getDrawable(
                ctx, com.mixia.app.R.drawable.ic_mixia_notif_large) ?: return null
            val px = 192
            val bmp = android.graphics.Bitmap.createBitmap(
                px, px, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            d.setBounds(0, 0, px, px)
            d.draw(canvas)
            cached = bmp
            bmp
        }.getOrNull()
    }
}

/** 锁定通知被划掉后：仍解锁且开关开着就重发（超时按当前状态重新对齐） */
class LockDismissReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (Session.unlocked) {
            LockNotification.show(ctx)
            AutoLockGuard.schedule(ctx)
        }
    }
}

/**
 * 后台自动锁闹钟 + 锁定通知看门狗（v1.0.1）。
 *
 * 旧实现只在回前台时判定后台超时：切后台超过档位后回来之前
 * 会话其实还没锁，通知一直「保险箱已解锁」，进程被杀通知还
 * 残留。现在切后台就按截止时刻（档位与外部跳转豁免取晚者）
 * 排闹钟，到点在后台真正 Session.lock 并撤通知，不等回前台；
 * 永不档/前台没有截止时刻，排 10 分钟看门狗续通知超时，
 * 仍解锁重发、已锁撤掉。单闹钟、单 PendingIntent，重排即
 * 替换旧的；触发时用纯逻辑复核当前状态，迟到闹钟绝不锁
 * 正在用的前台会话。精确闹钟未授权时降级 setAndAllowWhileIdle
 * （与 ClipboardGuard 同口径，Doze 下尽量准时，可能被系统
 * 配额拖延；回前台判定与通知超时仍兜底），不崩。
 */
object AutoLockGuard {
    private const val ACTION = "com.mixia.app.AUTO_LOCK_CHECK"
    private const val REQUEST = 4003

    private fun pendingIntent(ctx: Context): PendingIntent =
        PendingIntent.getBroadcast(ctx, REQUEST,
            Intent(ctx, AutoLockReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /**
     * 按当前会话状态排下一次复查：解锁/切后台/回前台/改档位/
     * 开关通知/系统时间变化后调用。已锁定则撤闹钟+撤通知，
     * 保证任何路径下通知与会话状态一致。
     */
    fun schedule(ctx: Context) {
        val app = ctx.applicationContext
        if (!Session.unlocked) {
            cancel(app)
            LockNotification.cancel(app)
            return
        }
        val delay = AutoLockPolicy.nextCheckDelayMs(
            with(Prefs) { app.autoLockSeconds },
            android.os.SystemClock.elapsedRealtime(),
            Session.backgroundedAtElapsed,
            Session.externalJumpActiveAt,
            Session.lastInteractionElapsed,
            LockNotification.wouldShow(app))
        if (delay == null) {
            cancel(app)
            return
        }
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + delay
        val pi = pendingIntent(app)
        runCatching {
            if (ReminderScheduler.canExactAlarm(app)) {
                am.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }.onFailure {
            runCatching {
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    fun cancel(ctx: Context) {
        runCatching {
            val am = ctx.getSystemService(Context.ALARM_SERVICE)
                as AlarmManager
            val pi = PendingIntent.getBroadcast(ctx, REQUEST,
                Intent(ctx, AutoLockReceiver::class.java).setAction(ACTION),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (pi != null) { am.cancel(pi); pi.cancel() }
        }
    }
}

class AutoLockReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (!Session.unlocked) {
            // 进程被杀后闹钟拉起新进程 / 已手动锁定：只撤残留
            LockNotification.cancel(ctx)
            AutoLockGuard.cancel(ctx)
            return
        }
        val seconds = with(Prefs) { ctx.autoLockSeconds }
        val due = AutoLockPolicy.shouldLockAtAlarm(
            seconds, android.os.SystemClock.elapsedRealtime(),
            Session.backgroundedAtElapsed,
            Session.externalJumpActiveAt,
            Session.foreground,
            Session.skipNextForegroundLockCheck)
        when {
            due -> {
                // 后台到点真锁定：清密钥明文、撤通知、UI 回解锁页
                Session.lock(ctx)
                LockNotification.cancel(ctx)
                LockBus.listener?.invoke()
            }
            // 前台闲置备份：UI 的 5 秒闲置检查通常先锁，这里
            // 兜底 Activity 异常时放桌上开着不动也锁
            Session.backgroundedAtElapsed == 0L &&
                Session.checkForegroundIdle(ctx) -> {
                LockNotification.cancel(ctx)
                LockBus.listener?.invoke()
            }
            else -> {
                // 未到期（永不档看门狗/改了档位/迟到闹钟撞上
                // 回前台）：仍解锁就重发通知续超时并重排下一次
                LockNotification.show(ctx)
                AutoLockGuard.schedule(ctx)
            }
        }
    }
}

/**
 * 剪贴板自动清理：AlarmManager 闹钟 + 进程内 Handler 双保险，
 * 不再只依赖进程存活。复制时刻与 token 持久化，改清理设置对已复制内容同样生效。
 *
 * v1.1.1 修复「等一会不清除」：旧实现清理前先读 primaryClip 验 label，
 * 但安卓10+ 后台应用读剪贴板被系统拦截（返回 null），用户复制后切到
 * 别的 App 粘贴、等清理时密匣在后台，label 验不过就直接放弃，秘密
 * 永远留在剪贴板。现在：读得到且是别人的内容才不清；读不到（后台
 * 拦截/OEM 改写 label）时只要 token 仍是最新一次复制就照样尝试清。
 * 用户在窗口内改复制其他内容时，前台剪贴板监听先作废 token 防误清。
 * 内容哈希只存内存（不落盘，避免低熵密码哈希被离线猜解），用于
 * OEM 改写 label 时仍能认出是自己复制的内容。
 *
 * v1.2.8 再修「剪切板这关过不去」：此前回前台补清只挂在
 * Application.onCreate / Activity.onStart / Compose ON_START，
 * 这些时机窗口都还没拿到焦点，安卓10+ 读剪贴板返回 null，
 * 补清要么盲写被 ROM 静默忽略、要么在能读到 OTHER 之前就把
 * 用户新复制的内容盲清掉；且写完不读回验证，state=OURS 时
 * 默认写成功就删 token，写被忽略便再也不会补清。现在：
 * 回前台检查走 verifiedForeground 模式（读不到不盲写、保留
 * 待补清标记），MainActivity 在 onWindowFocusChanged(true)
 * 焦点真正到手后再查（onResume 同模式兜底）；清理写空后
 * 读回验证，仍是 OURS 保留标记并有限次短重试，UNREADABLE
 * 保留标记有界复查，EMPTY/OTHER 才解除。闹钟/Handler/锁定
 * 等后台路径仍可盲清（秘密优先），语义不变。
 */
object ClipboardGuard {
    private const val PREFS = "mixia_clipboard"
    private const val ACTION = "com.mixia.app.CLIPBOARD_CLEAR"
    private const val REQUEST = 4001
    private const val REQUEST_RETRY = 4002
    @Volatile private var handlerToken = 0L
    @Volatile private var pendingHandler: Runnable? = null
    /** 最近一次复制内容的 SHA-256（仅内存，进程死后靠 label/token 判定） */
    @Volatile private var copiedHash: String? = null
    @Volatile private var listenerRegistered = false
    /** 自己正在清剪贴板时置位，监听回调不误判为用户改复制 */
    @Volatile private var clearing = false
    /** 已排短重试/复查链的 token，防 onResume+焦点重复排链刷屏 */
    @Volatile private var retryChainToken = 0L
    @Volatile private var recheckChainToken = 0L
    private val retryDelaysMs = longArrayOf(350L, 900L, 2000L)

    private fun sp(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun hashOf(text: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /** 复制后调用：记录时刻/token/内容哈希并排闹钟（seconds<=0 不排，但锁定仍必清） */
    fun onCopied(ctx: Context, text: String? = null) {
        val app = ctx.applicationContext
        retryChainToken = 0L; recheckChainToken = 0L
        copiedHash = text?.let { hashOf(it) }
        val token = System.nanoTime()
        sp(app).edit()
            .putLong("copiedAt", System.currentTimeMillis())
            .putLong("token", token)
            .remove("pending")
            .commit()
        ensureListener(app)
        schedule(app, token)
    }

    /**
     * 前台监听剪贴板变化：用户改复制了其他内容就作废待清理 token，
     * 避免到时把用户的新内容清掉。后台时系统不回调/读不到，靠 token
     * 时效兜底（窗口默认 30 秒，误清代价远小于秘密残留）。
     */
    private fun ensureListener(ctx: Context) {
        if (listenerRegistered) return
        listenerRegistered = true
        runCatching {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            cm.addPrimaryClipChangedListener {
                if (clearing) return@addPrimaryClipChangedListener
                if (sp(ctx).getLong("token", 0L) == 0L)
                    return@addPrimaryClipChangedListener
                val state = readState(ctx)
                // OTHER：用户改复制了其他内容，作废防误清；EMPTY：
                // 剪贴板已空（用户手动清/自己清的回调），同样解除，
                // 免得 token 挂着等闹钟盲清后来复制的内容
                if (state == ClipboardClearPolicy.ReadState.OTHER ||
                    state == ClipboardClearPolicy.ReadState.EMPTY) {
                    releaseToken(ctx)
                }
            }
        }.onFailure { listenerRegistered = false }
    }

    private fun pendingIntent(ctx: Context, token: Long,
                              request: Int = REQUEST): PendingIntent {
        val intent = Intent(ctx, ClipboardClearReceiver::class.java).apply {
            action = ACTION
            putExtra("token", token)
        }
        return PendingIntent.getBroadcast(ctx, request, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun schedule(ctx: Context, token: Long,
                         verifiedForeground: Boolean = false) {
        val app = ctx.applicationContext
        val seconds = with(Prefs) { app.clipClearSeconds }
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (seconds <= 0) {
            runCatching { am.cancel(pendingIntent(app, token)) }
            runCatching { am.cancel(pendingIntent(app, token, REQUEST_RETRY)) }
            handlerToken = 0L
            return
        }
        val copiedAt = sp(app).getLong("copiedAt", System.currentTimeMillis())
        val triggerAt = copiedAt + seconds * 1000L
        if (triggerAt <= System.currentTimeMillis()) {
            clearIfOurs(app, verifiedForeground)
            return
        }
        val pi = pendingIntent(app, token)
        runCatching {
            if (ReminderScheduler.canExactAlarm(app)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                // 未授权精确闹钟：setWindow 在 Doze/待机桶/国产 ROM
                // 后台限制下可被拖很久，改 setAndAllowWhileIdle 尽量
                // 准时（仍可能被系统配额延迟，设置页有授权引导）
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }.onFailure {
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi) }
        }
        // 兜底重试闹钟：首闹钟被系统拖延/进程被杀时，2 分钟后再
        // 触发一次（token 已解除则接收器直接忽略）
        runCatching {
            val retryPi = pendingIntent(app, token, REQUEST_RETRY)
            if (ReminderScheduler.canExactAlarm(app)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                    triggerAt + 120_000, retryPi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                    triggerAt + 120_000, retryPi)
            }
        }
        // 进程存活时 Handler 更准时；单一 Runnable，重排先取消旧的，
        // 改长清理时间后旧任务不会按旧时刻误清
        handlerToken = token
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        pendingHandler?.let { handler.removeCallbacks(it) }
        val task = Runnable { if (handlerToken == token) clearIfOurs(app) }
        pendingHandler = task
        handler.postDelayed(task,
            (triggerAt - System.currentTimeMillis()).coerceAtLeast(0))
    }

    /** 设置变更/开机/时区变化后按原复制时刻重排（后台读不到剪贴板也照排） */
    fun reschedule(ctx: Context, verifiedForeground: Boolean = false) {
        val app = ctx.applicationContext
        val token = sp(app).getLong("token", 0L)
        if (token == 0L) return
        ensureListener(app)
        schedule(app, token, verifiedForeground)
    }

    /**
     * 回到前台/解锁时兜底：已过清理时刻或有待补清标记就查。
     * verifiedForeground=true 用于 onStart/onResume/窗口焦点/
     * 设置保存等前台时机：读不到（焦点未到手）绝不盲写，保留
     * 待补清标记等焦点到手再查，免得误清用户新复制的内容；
     * 读得到 OURS 才清、OTHER/EMPTY 解除标记。
     */
    fun checkExpired(ctx: Context, verifiedForeground: Boolean = false) {
        val app = ctx.applicationContext
        ensureListener(app)
        val seconds = with(Prefs) { app.clipClearSeconds }
        val copiedAt = sp(app).getLong("copiedAt", 0L)
        val pending = sp(app).getBoolean("pending", false)
        if (ClipboardClearPolicy.shouldRecheckOnForeground(
                copiedAt, seconds, System.currentTimeMillis(), pending)) {
            clearIfOurs(app, verifiedForeground)
        }
    }

    /** 当前剪贴板与密匣复制内容的关系；后台读不到返回 UNREADABLE */
    fun readState(ctx: Context): ClipboardClearPolicy.ReadState {
        return runCatching {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            val clip = cm.primaryClip
                ?: return@runCatching ClipboardClearPolicy.ReadState.UNREADABLE
            if (clip.itemCount == 0)
                return@runCatching ClipboardClearPolicy.ReadState.EMPTY
            val text = clip.getItemAt(0)?.coerceToText(ctx)?.toString()
            when {
                text.isNullOrEmpty() ->
                    ClipboardClearPolicy.ReadState.EMPTY
                clip.description?.label == "mixia" ->
                    ClipboardClearPolicy.ReadState.OURS
                copiedHash != null && hashOf(text) == copiedHash ->
                    ClipboardClearPolicy.ReadState.OURS
                else -> ClipboardClearPolicy.ReadState.OTHER
            }
        }.getOrDefault(ClipboardClearPolicy.ReadState.UNREADABLE)
    }

    /** 解除待清理标记：已确认清掉/已空/已是用户新内容时调用 */
    private fun releaseToken(ctx: Context) {
        handlerToken = 0L; copiedHash = null
        retryChainToken = 0L; recheckChainToken = 0L
        sp(ctx).edit().remove("copiedAt").remove("token")
            .remove("pending").commit()
    }

    private fun retainPending(ctx: Context) {
        sp(ctx).edit().putBoolean("pending", true).commit()
    }

    /**
     * 读回仍是 OURS（写被静默忽略）后的有限次短重试：token 已被
     * 新复制替换/解除则不跑；同一 token 只排一条链，防
     * onResume 与焦点回调重复刷。
     */
    private fun scheduleRetry(app: Context, verifiedForeground: Boolean,
                              nextAttempt: Int) {
        val token = sp(app).getLong("token", 0L)
        if (token == 0L || retryChainToken == token) return
        retryChainToken = token
        val delay = retryDelaysMs[(nextAttempt - 1)
            .coerceIn(0, retryDelaysMs.lastIndex)]
        android.os.Handler(android.os.Looper.getMainLooper())
            .postDelayed({
                if (retryChainToken == token) retryChainToken = 0L
                if (sp(app).getLong("token", 0L) == token) {
                    clearInternal(app, verifiedForeground, nextAttempt)
                }
            }, delay)
    }

    /**
     * 焦点到手仍读不到（UNREADABLE）时的有界复查：只读判定，
     * 不盲写。焦点刚到手/生物识别弹窗刚关闭时剪贴板服务可能
     * 还没稳，稍等复查常能读到；超过上限就停，待补清标记
     * 留着等下次回前台/闹钟，绝不无限刷、绝不误清新内容。
     */
    private fun scheduleRecheck(app: Context, attempt: Int) {
        if (!ClipboardClearPolicy.shouldRecheckAfterUnreadable(attempt))
            return
        val token = sp(app).getLong("token", 0L)
        if (token == 0L || recheckChainToken == token) return
        recheckChainToken = token
        val delay = retryDelaysMs[attempt
            .coerceIn(0, retryDelaysMs.lastIndex)]
        android.os.Handler(android.os.Looper.getMainLooper())
            .postDelayed({
                if (recheckChainToken == token) recheckChainToken = 0L
                if (sp(app).getLong("token", 0L) == token) {
                    clearInternal(app, true, attempt + 1)
                }
            }, delay)
    }

    /**
     * 清掉密匣复制的内容。verifiedForeground=true（回前台/焦点/
     * 设置保存）时读不到绝不盲写，保留待补清标记等焦点复查；
     * 后台路径（闹钟/Handler/锁定）读不到也尝试清——旧实现卡死
     * 在这里。读得到且是用户后来复制的其他内容（OTHER）或已空
     * （EMPTY）一律不动并解除标记。
     *
     * 写后读回验证：先 setPrimaryClip 空文本（部分 OEM 只认
     * 这个、且能顶掉剪贴板历史里的当前条目），读回 EMPTY 才算
     * 验证清掉，再 clearPrimaryClip 收尾；读回仍是 OURS 说明
     * 写被静默忽略，改试 clearPrimaryClip 并再读回，仍是 OURS
     * 就保留标记有限次短重试；读回 UNREADABLE 无法验证，保留
     * 标记（前台有界复查，后台靠重试闹钟+回前台补清）；读回
     * OTHER 说明用户刚复制了新内容，绝不再写、解除标记。
     * 返回 true 仅表示已验证清掉或已无需清。
     */
    fun clearIfOurs(ctx: Context,
                    verifiedForeground: Boolean = false): Boolean =
        clearInternal(ctx.applicationContext, verifiedForeground, 0)

    private fun clearInternal(app: Context,
                              verifiedForeground: Boolean,
                              attempt: Int): Boolean {
        // 盲清前提是 token 仍在（密匣复制过且未解除）；从没复制
        // 或已清掉时锁定路径不得盲清用户自己的剪贴板（审计高危）
        if (sp(app).getLong("token", 0L) == 0L) return true
        val state = readState(app)
        if (state == ClipboardClearPolicy.ReadState.OTHER ||
            state == ClipboardClearPolicy.ReadState.EMPTY) {
            releaseToken(app)
            return true
        }
        if (!ClipboardClearPolicy.shouldBlindClear(
                state, verifiedForeground)) {
            // 前台时机读不到：焦点还没真正到手或剪贴板服务未稳，
            // 不盲写（会误清用户新复制的内容），保留标记有界复查，
            // 焦点到手后 onWindowFocusChanged 还会再触发一次
            retainPending(app)
            scheduleRecheck(app, attempt)
            return false
        }
        var writeOk = true
        var readback = ClipboardClearPolicy.ReadState.UNREADABLE
        clearing = true
        try {
            val cm = app.getSystemService(Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            try {
                // 清理写的空文本也打敏感标记，避免输入法把这次
                // 剪贴板变化记进自带历史、或弹出内容预览
                val empty = android.content.ClipData.newPlainText("", "")
                empty.description.extras =
                    android.os.PersistableBundle().apply {
                        putBoolean(android.content.ClipDescription
                            .EXTRA_IS_SENSITIVE, true)
                    }
                cm.setPrimaryClip(empty)
            } catch (e: Exception) {
                writeOk = false
            }
            readback = readState(app)
            when (readback) {
                ClipboardClearPolicy.ReadState.EMPTY ->
                    // 已验证为空，clearPrimaryClip 只作收尾，
                    // 失败也无妨（剪贴板里已是空文本）
                    if (Build.VERSION.SDK_INT >= 28)
                        runCatching { cm.clearPrimaryClip() }
                ClipboardClearPolicy.ReadState.OURS -> {
                    // 写空被静默忽略：换 clearPrimaryClip 再试并读回
                    if (Build.VERSION.SDK_INT >= 28)
                        runCatching { cm.clearPrimaryClip() }
                    readback = readState(app)
                }
                ClipboardClearPolicy.ReadState.UNREADABLE ->
                    // 无法验证：再盲写一次 clearPrimaryClip 兜底，
                    // 标记保留等复查/补清确认
                    if (Build.VERSION.SDK_INT >= 28)
                        runCatching { cm.clearPrimaryClip() }
                ClipboardClearPolicy.ReadState.OTHER -> Unit
                // 用户刚复制了新内容，绝不能再写
            }
        } catch (e: Exception) {
            writeOk = false
            readback = readState(app)
        } finally {
            clearing = false
        }
        if (!ClipboardClearPolicy.retainPendingAfterClear(
                writeOk, readback)) {
            releaseToken(app)
            return true
        }
        // 未验证清掉：保留 token+待补清标记。若期间用户改复制了
        // 其他内容，复查/回前台读到 OTHER 会解除标记而不清
        retainPending(app)
        when {
            ClipboardClearPolicy.shouldRetryClear(readback, attempt) ->
                scheduleRetry(app, verifiedForeground, attempt + 1)
            readback == ClipboardClearPolicy.ReadState.UNREADABLE &&
                verifiedForeground ->
                scheduleRecheck(app, attempt)
            // 后台 UNREADABLE：重试闹钟（+2 分钟）与回前台焦点
            // 补清兜底，不在这里短重试盲写
        }
        return false
    }

    fun onTokenFired(ctx: Context, token: Long) {
        if (sp(ctx).getLong("token", 0L) == token) clearIfOurs(ctx)
    }
}

class ClipboardClearReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        ClipboardGuard.onTokenFired(ctx, intent.getLongExtra("token", 0L))
    }
}
