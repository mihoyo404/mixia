package com.mixia.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.icu.text.Transliterator
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.mixia.app.data.*
import com.mixia.app.data.Prefs.autoLockSeconds
import com.mixia.app.data.Prefs.historyEnabled
import com.mixia.app.data.Prefs.biometricEnabled
import com.mixia.app.data.Prefs.clipClearSeconds
import com.mixia.app.data.Prefs.accentColorArgb
import com.mixia.app.data.Prefs.backgroundColorArgb
import com.mixia.app.data.Prefs.vaultSortOrdinal
import com.mixia.app.data.Prefs.listDensity
import com.mixia.app.data.Prefs.backupRemindDismissedAt
import com.mixia.app.data.Prefs.lastBackupAt
import com.mixia.app.data.Prefs.lockNotificationEnabled
import com.mixia.app.data.Prefs.allowScreenshot
import com.mixia.app.data.Prefs.hideFromRecents
import com.mixia.app.data.Prefs.copyVibrateEnabled
import com.mixia.app.data.Prefs.clipMarkNonSecretEnabled
import com.mixia.app.data.Prefs.bioPasswordPeriodDays
import com.mixia.app.data.Prefs.lastPasswordUnlockAt
import com.mixia.app.data.Prefs.genType
import com.mixia.app.data.Prefs.genLength
import com.mixia.app.data.Prefs.genPinLength
import com.mixia.app.data.Prefs.genFlags
import com.mixia.app.data.Prefs.bioGuideShown
import com.mixia.app.data.Prefs.allowScreenshotUntil
import com.mixia.app.data.Prefs.autoBackupEnabled
import com.mixia.app.data.Prefs.autoBackupTreeUri
import com.mixia.app.data.Prefs.autoBackupLastAt
import com.mixia.app.data.Prefs.autoBackupLastError
import com.mixia.app.data.Prefs.webdavAutoMode
import com.mixia.app.data.Prefs.webdavAutoLastAt
import com.mixia.app.data.Prefs.webdavAutoLastError
import com.mixia.app.data.Prefs.genWords
import com.mixia.app.data.Prefs.masterPasswordHint
import com.mixia.app.ui.*
import com.google.zxing.integration.android.IntentIntegrator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

class MainActivity : FragmentActivity() {
    var scanCallback: ((String?) -> Unit)? = null
    var onImmediateLock: (() -> Unit)? = null
    var onForegroundLock: (() -> Unit)? = null
    /**
     * 扫码/选文件/分享/打开链接等应用内主动外部跳转标记（单调时钟）。
     * 豁免窗口见 AutoLockPolicy.externalJumpExemptMs（至少 2 分钟、
     * 与自动锁宽限取大）。标记只在真正切后台再回来（onStop 后
     * onStart）时消费：分享面板/权限弹窗等中间态的 onStart 不清
     * 标记，否则豁免被中间态吃掉、真正回来反而被锁。
     */
    // 标记存 Session 单例：Activity 被系统销毁重建（隐藏最近任务
    // 滑动切换）豁免不丢。打标记只是「待激活」，真正 onStop 时
    // 才激活且豁免从 onStop 起算：跳转失败/分享取消后标记残留
    // 不会误豁免下一次普通切后台，选择器里犹豫也不吃豁免时长。
    fun suppressLockOnce() {
        Session.externalJumpPendingAt =
            android.os.SystemClock.elapsedRealtime()
    }
    fun clearExternalJumpMark() {
        Session.externalJumpPendingAt = 0
        Session.externalJumpActiveAt = 0
    }
    /** 距外部跳转激活（onStop）的毫秒数；未激活返回 null */
    fun externalJumpElapsedMs(): Long? =
        if (Session.externalJumpActiveAt != 0L)
            android.os.SystemClock.elapsedRealtime() -
                Session.externalJumpActiveAt
        else null
    fun immediateExempt(): Boolean {
        val e = externalJumpElapsedMs() ?: return false
        return e in 0..AutoLockPolicy.externalJumpExemptMs(autoLockSeconds)
    }
    private var lastInteractionNoteAt = 0L

    private var lastExcludeFromRecents: Boolean? = null

    fun applyWindowPrefs() {
        if (Prefs.effectiveAllowScreenshot(this)) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        // 只在开关变化时下发：每次 onStart 重复 setExcludeFromRecents
        // 会反复改任务属性，部分系统上与滑动切换/任务回收相互影响，
        // 让「隐藏」看起来像在控制上锁。隐藏只管最近任务显示。
        val hide = hideFromRecents
        if (hide != lastExcludeFromRecents) {
            // 下发成功才记缓存，失败/任务为空下次 onStart 重试
            val ok = runCatching {
                val am = getSystemService(Context.ACTIVITY_SERVICE)
                    as android.app.ActivityManager
                val task = am.appTasks.firstOrNull() ?: return@runCatching false
                task.setExcludeFromRecents(hide); true
            }.getOrDefault(false)
            if (ok) lastExcludeFromRecents = hide
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyWindowPrefs()
        // 首帧前锁定判定：Activity 重建时后台超时/立即档先锁再组合，不闪现主页
        if (Session.unlocked)
            Session.checkTimeout(this, externalJumpElapsedMs(),
                verifiedForeground = true)
        setContent { MixiaAppRoot(this) }
    }

    override fun onDestroy() {
        // 不在这里锁定（用户实测）：开启「后台任务中隐藏」后左右
        // 滑动切换应用，系统会结束被排除出最近任务的 Activity
        // （isFinishing=true），旧实现在此锁定，回来就要重新验证；
        // 关闭隐藏则 Activity 还在、不锁——隐藏开关与上锁被耦合。
        // 明确退出（首页双击返回）已在退出前先锁定；其余销毁一律
        // 按切后台处理，回来按自动锁档位宽限判定，与隐藏开关无关。
        // 隐藏只影响最近任务显示。进程被系统杀掉时内存会话自然
        // 消失、必须解锁，那是安全边界，不在此列。
        if (Session.unlocked) {
            Session.noteBackground()
            VaultStore.flushPendingSave()
            // Activity 被销毁但进程还活着（隐藏最近任务滑动切换）：
            // 同样按切后台排截止闹钟，到点真锁定撤通知；
            // 配置变化重建不排，避免重建窗口误锁
            if (!isChangingConfigurations)
                AutoLockGuard.schedule(applicationContext)
        }
        super.onDestroy()
    }

    @Deprecated("zxing")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (result != null) {
            val cb = scanCallback
            scanCallback = null
            if (cb != null) {
                NavRestore.scanTarget = null
                cb.invoke(result.contents)
            } else if (result.contents != null) {
                // Activity 已被系统结束重建、回调闭包丢失：暂存结果，
                // 编辑页/验证器页重建后按 scanTarget 消费，不静默丢弃
                NavRestore.pendingScanContents = result.contents
            } else {
                NavRestore.scanTarget = null
            }
        }
    }

    override fun onStart() {
        super.onStart()
        applyWindowPrefs()
        // onStart 时窗口还没拿到焦点，读剪贴板多半返回 null：
        // 只做可读判定（读不到不盲写），焦点到手后 onWindowFocusChanged 再补查
        ClipboardGuard.checkExpired(this, verifiedForeground = true)
        // 只有真正切后台（backgroundedAtElapsed 已记）再回来才判定
        // 并消费外部跳转标记；中间态 onStart 不清标记、不误判
        val wasBackgrounded = Session.backgroundedAtElapsed != 0L
        if (Session.unlocked &&
            Session.checkTimeout(this, externalJumpElapsedMs(),
                verifiedForeground = true)) {
            onForegroundLock?.invoke()
        } else if (wasBackgrounded) {
            Session.backgroundedAtElapsed = 0
        }
        if (wasBackgrounded) clearExternalJumpMark()
        // 回前台：后台截止闹钟作废，改排前台看门狗并重发通知
        // 对齐新的超时；已超时锁定的上面已撤通知+撤闹钟
        if (Session.unlocked) {
            LockNotification.show(this)
            AutoLockGuard.schedule(this)
        }
    }

    override fun onResume() {
        super.onResume()
        Session.foreground = true
        // 回前台刷新闲置计时：外部停留/后台时间不算前台无操作，
        // 否则回来几秒就被闲置锁（与回主页宽限逻辑相反的根源之一）
        Session.noteInteraction()
        // 同 onStart：焦点可能还没到手，只认读得到的判定，
        // 读不到保留待补清标记等焦点回调，绝不盲清新内容
        ClipboardGuard.checkExpired(this, verifiedForeground = true)
    }

    override fun onPause() {
        Session.foreground = false
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // 焦点真正到手才是安卓10+ 能可靠读剪贴板的时机：回前台/
        // 生物识别弹窗关闭/扫码返回后都在这里补清。仍靠 OURS/
        // OTHER 判定，用户新复制的内容（OTHER）绝不清、只解除标记
        if (hasFocus) {
            ClipboardGuard.checkExpired(this, verifiedForeground = true)
        }
    }

    override fun onStop() {
        super.onStop()
        Session.noteBackground()
        if (isChangingConfigurations) {
            // 配置变化重建不是离开：跳过重建后 onCreate 的锁定判定
            Session.skipNextForegroundLockCheck = true
        }
        // 待激活豁免：打标记后 15 秒内真正切后台才激活
        val pendingAt = Session.externalJumpPendingAt
        if (pendingAt != 0L) {
            Session.externalJumpPendingAt = 0
            if (android.os.SystemClock.elapsedRealtime() - pendingAt <= 15_000L) {
                Session.externalJumpActiveAt =
                    android.os.SystemClock.elapsedRealtime()
            }
        }
        if (!isChangingConfigurations && Session.unlocked) {
            // 切后台就排截止闹钟（档位/外部跳转豁免取晚者）：
            // 到点在后台真锁定撤通知，不等回前台判定；重发
            // 通知让超时与截止对齐，进程被杀系统也会自动撤。
            // 立即档下面同步锁定，lock() 会撤掉刚排的闹钟；
            // 回调丢失时闹钟到点兜底锁定。
            AutoLockGuard.schedule(this)
            LockNotification.show(this)
        }
        if (!immediateExempt() && !isChangingConfigurations &&
            autoLockSeconds == AutoLockPolicy.IMMEDIATE && Session.unlocked
        ) onImmediateLock?.invoke()
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean {
        noteInteractionThrottled()
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        noteInteractionThrottled()
        return super.dispatchKeyEvent(event)
    }

    private fun noteInteractionThrottled() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastInteractionNoteAt > 1000) {
            lastInteractionNoteAt = now
            Session.noteInteraction()
        }
    }
}

/** 扫码页：与主界面一致的截图保护 */
class SecureCaptureActivity :
    com.journeyapps.barcodescanner.CaptureActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Prefs.effectiveAllowScreenshot(this)) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

/**
 * App 内悬浮提示总线：替代系统 Toast，背景/文字/图标全部跟随当前配色，
 * 切换配色方案后立即跟随。所有提示统一走这里。
 */
enum class ToastKind { SUCCESS, ERROR, INFO }

object AppToast {
    var message by mutableStateOf<String?>(null)
    var kind by mutableStateOf(ToastKind.INFO)
    var seq by mutableIntStateOf(0)
    // 已展示过的最大 seq：单例状态活得比 Activity 久，隐藏后台任务
    // 滑动切换会重建 Activity、新宿主首次组合时 LaunchedEffect(seq)
    // 会重跑，若不记消费就会把上一条提示（如「安全设置已保存」）
    // 二次弹出。宿主展示前先认领 seq，重建/回前台不重播。
    var consumedSeq = 0
    fun show(msg: String, kind: ToastKind = ToastKind.INFO) {
        message = msg; this.kind = kind; seq++
    }
}

/** 普通提示（信息图标）；成功/失败请用 toastSuccess/toastError 明确分类，
 *  不再靠文案关键词猜图标（76） */
fun toast(ctx: Context, msg: String) = AppToast.show(msg, ToastKind.INFO)
fun toastSuccess(ctx: Context, msg: String) =
    AppToast.show(msg, ToastKind.SUCCESS)
fun toastError(ctx: Context, msg: String) =
    AppToast.show(msg, ToastKind.ERROR)

/** 主题化悬浮提示条：底部居中，弹簧滑入，自动消失 */
@Composable
fun ThemedToastHost() {
    val msg = AppToast.message
    val seq = AppToast.seq
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(seq) {
        // 只展示没消费过的新提示；Activity 重建后 seq 未变则不重播
        if (msg != null && seq > AppToast.consumedSeq) {
            AppToast.consumedSeq = seq
            visible = true
            // 长文案多停一会儿读得完；短提示不挡操作
            delay(when {
                msg.length > 40 -> 4200L
                msg.length > 18 -> 3000L
                else -> 1800L
            })
            visible = false
        }
    }
    val isError = AppToast.kind == ToastKind.ERROR
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = visible && msg != null,
            enter = slideInVertically(Motion.sheet) { it / 2 } + fadeIn(Motion.fadeSpring),
            exit = slideOutVertically(Motion.sheetOut) { it / 2 } + fadeOut(Motion.fadeSpring),
            modifier = Modifier.padding(horizontal = 24.dp)
                .padding(bottom = 96.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 12.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        when (AppToast.kind) {
                            ToastKind.ERROR -> Icons.Filled.Warning
                            ToastKind.SUCCESS -> Icons.Filled.CheckCircle
                            ToastKind.INFO -> Icons.Filled.Info
                        },
                        null, Modifier.size(18.dp),
                        tint = if (isError) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(msg ?: "", fontSize = 14.sp,
                        fontWeight = FontWeight.Medium, maxLines = 3)
                }
            }
        }
    }
}

/**
 * 全应用唯一的复制入口（详情/首页/密码库/验证器/生成器/历史全走这里，
 * 无 LocalClipboardManager 旁路）。[isSecret] 为保密内容时恒打敏感
 * 标记；非保密内容按设置决定（默认打）。标记所有系统版本都写：
 * 安卓13+ 系统不显示预览、合规输入法不记入自带剪贴板历史；
 * 旧系统忽略标记，认标记的输入法仍可读。输入法自带历史不受
 * 应用控制，不认标记的输入法仍可能记录（设置页已说明）。
 */
fun copySensitive(ctx: Context, label: String, text: String,
                  isSecret: Boolean = true) {
    if (text.isEmpty()) { toastError(ctx, "$label 为空，未复制"); return }
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("mixia", text)
    if (ClipboardSensitivePolicy.shouldMark(
            isSecret, ctx.clipMarkNonSecretEnabled)) {
        clip.description.extras = android.os.PersistableBundle().apply {
            putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    cm.setPrimaryClip(clip)
    if (ctx.copyVibrateEnabled) runCatching {
        val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE)
            as android.os.Vibrator
        vib.vibrate(android.os.VibrationEffect.createOneShot(
            25, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
    }
    toastSuccess(ctx, "已复制$label")
    ClipboardGuard.onCopied(ctx, text)
}


// ================= 动效语言（弹簧物理，质感参考主流精品 App） =================
object Motion {
    // 三档统一：微交互（按压/图标/指示器）快而克制，页面（转场/入场）稳，
    // 弹窗（sheet/提示条）带一点弹性。所有动画只许用这里的令牌，
    // 不再各处手写 spring，避免时长/曲线不一致造成的突兀感。
    /** 按压缩放回弹（微交互） */
    val press = spring<Float>(dampingRatio = 0.68f, stiffness = 450f)
    /** 指示器滑动：分段控件/导航胶囊共用 */
    val indicator = spring<androidx.compose.ui.unit.Dp>(
        dampingRatio = 0.8f, stiffness = 380f)
    /** 图标变形弹出：复制对勾/收藏星 */
    val pop = spring<Float>(dampingRatio = 0.62f, stiffness = 520f)
    val popOut = spring<Float>(dampingRatio = 0.85f, stiffness = 520f)
    /** 页面滑入 */
    val slideSpring = spring<IntOffset>(dampingRatio = 0.86f, stiffness = 320f)
    /** 页面滑出（比滑入略快，方向感一致） */
    val slideOutSpring = spring<IntOffset>(dampingRatio = 0.92f, stiffness = 400f)
    /** 淡入淡出 */
    val fadeSpring = spring<Float>(dampingRatio = 0.92f, stiffness = 280f)
    /** 颜色过渡 */
    val colorSpring = spring<Color>(dampingRatio = 0.92f, stiffness = 240f)
    /** 底部弹窗/提示条弹性滑出 */
    val sheet = spring<IntOffset>(dampingRatio = 0.82f, stiffness = 340f)
    val sheetOut = spring<IntOffset>(dampingRatio = 0.92f, stiffness = 400f)
    /** 展开/折叠（字段卡、取色区、粘贴区共用）：等时长 tween 无过冲。
     *  旧弹簧 damping<1 会冲过目标高度再回落，叠加新旧字段同时伸缩，
     *  表现为卡顿跳一下+残影；等时长后总高度单调插值，不跳。 */
    val expand = tween<androidx.compose.ui.unit.IntSize>(
        durationMillis = 280, easing = FastOutSlowInEasing)
    val shrink = tween<androidx.compose.ui.unit.IntSize>(
        durationMillis = 280, easing = FastOutSlowInEasing)
    /** 列表卡片入场 */
    val entranceAlpha = spring<Float>(dampingRatio = 0.92f, stiffness = 260f)
    val entranceTy = spring<Float>(dampingRatio = 0.82f, stiffness = 260f)
    /** 拖拽卡片缩放 */
    val drag = spring<Float>(dampingRatio = 0.7f, stiffness = 400f)
    /** 倒计时环/健康分环：临界阻尼平滑跟随 */
    val ring = spring<Float>(dampingRatio = 1f, stiffness = 130f)
    /** 解锁失败摇晃：低阻尼快速回弹（原手写参数收进令牌） */
    val shake = spring<Float>(dampingRatio = 0.35f, stiffness = 700f)
}

/** 长按记录进多选的触发时长：比系统默认约 400ms 长，不易误触 */
const val LongPressTimeoutMillis = 600L

/** 带按压缩放回弹 + 克制触感反馈的点击 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressClickable(shape: Shape? = null, haptic: Boolean = true,
                            scaleDown: Float = 0.97f, ripple: Boolean = true,
                            role: Role? = Role.Button,
                            onLongClick: (() -> Unit)? = null,
                            onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) scaleDown else 1f, Motion.press, label = "pressScale")
    val haptics = LocalHapticFeedback.current
    // 先按容器形状裁剪再点击：ripple 高亮与卡片轮廓完全重合，
    // 不溢出圆角、不缺角；缩放与高亮同步，不错位。
    val base = if (shape != null) this.clip(shape) else this
    if (onLongClick != null) {
        base.scale(scale).combinedClickable(
            interactionSource = interaction,
            indication = if (ripple) ripple() else null,
            role = role,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongClick()
            }
        ) {
            if (haptic) haptics.performHapticFeedback(
                HapticFeedbackType.TextHandleMove)
            onClick()
        }
    } else {
        base.scale(scale).clickable(
            interactionSource = interaction,
            indication = if (ripple) ripple() else null,
            role = role
        ) {
            if (haptic) haptics.performHapticFeedback(
                HapticFeedbackType.TextHandleMove)
            onClick()
        }
    }
}

/** 开关行整行可点（≥48dp + Switch 语义），不再只有开关本身能点 */
fun Modifier.toggleRow(checked: Boolean, enabled: Boolean = true,
                       onToggle: (Boolean) -> Unit): Modifier = composed {
    val haptics = LocalHapticFeedback.current
    this.heightIn(min = 48.dp)
        .clip(RoundedCornerShape(12.dp))
        .semantics { selected = checked }
        .quietClickable(role = Role.Switch) {
            if (enabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle(!checked)
            }
        }
}

/** 无高亮无缩放点击（复制行用：反馈只在图标上，不闪整行） */
fun Modifier.quietClickable(role: Role? = Role.Button,
                            onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    this.clickable(interactionSource = interaction, indication = null,
        role = role) { onClick() }
}

/**
 * 复制反馈图标：复制成功后弹簧变形为主题色对勾，约 1.2 秒后变回。
 * copied 状态由调用方持有并计时复位。
 */
@Composable
fun CopyFeedbackIcon(copied: Boolean, baseIcon: ImageVector, desc: String,
                     size: Int = 20) {
    AnimatedContent(
        targetState = copied,
        transitionSpec = {
            (fadeIn(Motion.fadeSpring) +
                scaleIn(Motion.pop, initialScale = 0.6f))
                .togetherWith(fadeOut(Motion.fadeSpring) +
                    scaleOut(Motion.popOut, targetScale = 0.6f))
        },
        label = "copyIcon"
    ) { isCopied ->
        Icon(
            if (isCopied) Icons.Filled.CheckCircle else baseIcon,
            desc,
            Modifier.size(size.dp),
            tint = if (isCopied) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}


/** 状态图标切换：淡入 + 轻微缩放弹出，不再硬切（收藏星/显隐眼共用） */
@Composable
fun SwapIcon(active: Boolean, activeIcon: ImageVector, inactiveIcon: ImageVector,
             desc: String, activeTint: Color, inactiveTint: Color, size: Int = 24) {
    AnimatedContent(
        targetState = active,
        transitionSpec = {
            (fadeIn(Motion.fadeSpring) + scaleIn(Motion.pop, initialScale = 0.7f))
                .togetherWith(fadeOut(Motion.fadeSpring) +
                    scaleOut(Motion.popOut, targetScale = 0.7f))
        }, label = "swapIcon"
    ) { on ->
        Icon(if (on) activeIcon else inactiveIcon, desc,
            Modifier.size(size.dp),
            tint = if (on) activeTint else inactiveTint)
    }
}

/** 展开箭头：同一图标弹簧旋转 180°，方向与展开动作一致 */
@Composable
fun ExpandChevron(expanded: Boolean, desc: String, size: Int = 24) {
    val rotation by animateFloatAsState(
        if (expanded) 180f else 0f, Motion.pop, label = "chevron")
    Icon(Icons.Filled.ExpandMore, desc,
        Modifier.size(size.dp).graphicsLayer { rotationZ = rotation },
        tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** 卡片入场：淡入 + 轻微上滑，按 index 交错 */
fun Modifier.entrance(index: Int = 0): Modifier = composed {
    // index < 0 表示不播入场动画（如排序切换后新进入视口的列表项，避免全量重播卡顿）
    var shown by remember { mutableStateOf(index < 0 || index > 11) }
    LaunchedEffect(Unit) {
        delay(index.coerceIn(0, 8) * 45L)
        shown = true
    }
    val alpha by animateFloatAsState(
        if (shown) 1f else 0f,
        Motion.entranceAlpha, label = "inAlpha")
    val ty by animateFloatAsState(
        if (shown) 0f else 20f,
        Motion.entranceTy, label = "inTy")
    this.graphicsLayer { this.alpha = alpha; translationY = ty }
}

/** 弹性入场弹窗（底部滑出 + 轻微缩放回弹） */
@Composable
fun ElasticDialog(onDismiss: () -> Unit,
                  canDismiss: () -> Boolean = { true },
                  content: @Composable ColumnScope.() -> Unit) {
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { shown = true }
    Dialog(onDismissRequest = {
        if (!canDismiss()) {
            // 父级要先确认（如未保存修改）：不播退出、不隐藏内容，
            // 交父级弹确认；确认放弃时父级直接关闭
            onDismiss()
        } else if (!closing) {
            // 先播退出动画再真正关闭，避免弹窗硬消失
            closing = true; shown = false
            scope.launch { delay(190); onDismiss() }
        }
    }) {
        AnimatedVisibility(
            visible = shown,
            enter = slideInVertically(Motion.sheet) { it / 2 } +
                fadeIn(Motion.fadeSpring) +
                scaleIn(Motion.pop, initialScale = 0.96f),
            exit = slideOutVertically(Motion.sheetOut) { it / 3 } +
                fadeOut(Motion.fadeSpring) +
                scaleOut(Motion.popOut, targetScale = 0.97f)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 16.dp,
                // 高度上限 90% 屏高：小屏/横屏/大字体时按钮不被顶出
                modifier = Modifier.fillMaxWidth().imePadding()
                    .heightIn(max = (androidx.compose.ui.platform
                        .LocalConfiguration.current.screenHeightDp * 0.9f).dp)
            ) {
                Column(
                    Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}

private val pinyinTrans: Transliterator? by lazy {
    runCatching { Transliterator.getInstance("Han-Latin; Latin-ASCII") }.getOrNull()
}

/** 拼音首字母缓存：Transliterator 转写较贵，标题不变不重复算（名称分组/搜索共用） */
private val pinyinCache = HashMap<String, String>()

fun clearPinyinCache() { pinyinCache.clear() }

/** 拼音首字母，如「微信」-> wx */
fun pinyinInitials(s: String): String {
    pinyinCache[s]?.let { return it }
    val t = pinyinTrans ?: return ""
    val latin = runCatching { t.transliterate(s) }.getOrDefault("")
    val result = latin.split(Regex("[^A-Za-z]+")).filter { it.isNotEmpty() }
        .joinToString("") { it.first().lowercase() }
    if (pinyinCache.size > 2000) pinyinCache.clear()
    pinyinCache[s] = result
    return result
}

@Composable
fun MixiaAppRoot(activity: MainActivity) {
    val ctx = LocalContext.current
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    // 自定义背景：null = 跟随系统（默认），背景随手机深浅色自动切换
    var customBackground by remember {
        mutableStateOf<Color?>(
            if (ctx.backgroundColorArgb != 0L) Color(ctx.backgroundColorArgb)
            else null
        )
    }
    val background = customBackground
        ?: if (systemDark) Color(0xFF0B0B0D) else Color(0xFFF4F4F6)
    var accent by remember { mutableStateOf(Color(ctx.accentColorArgb)) }
    // 状态栏/导航栏与页面同色、图标明暗跟随背景（用户截图：浅色
    // 页面顶着黑状态栏割裂）。根源：主题里栏色透明 + 未开
    // edge-to-edge，系统在栏区垫黑。修法是不动窗口模式（搜索键盘
    // 检测依赖窗口高度收缩，edge-to-edge 会破坏它），直接把栏色
    // 设为当前背景色；内容区本就不进栏区，不会被遮挡，底部导航
    // 已有 navigationBarsPadding + 12dp，与手势小横条间距合理。
    LaunchedEffect(background) {
        val light = !background.isDarkBackground()
        val controller = androidx.core.view.WindowCompat
            .getInsetsController(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = light
        controller.isAppearanceLightNavigationBars = light
        val barColor = android.graphics.Color.rgb(
            (background.red * 255).toInt(),
            (background.green * 255).toInt(),
            (background.blue * 255).toInt())
        activity.window.statusBarColor = barColor
        activity.window.navigationBarColor = barColor
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            // 关系统自动对比垫色，否则透明/浅色栏会被强制压一层灰
            activity.window.isStatusBarContrastEnforced = false
            activity.window.isNavigationBarContrastEnforced = false
        }
    }
    // 切换配色时颜色弹簧过渡
    val animatedBackground by animateColorAsState(
        background, Motion.colorSpring,
        label = "bgColor")
    val animatedAccent by animateColorAsState(
        accent, Motion.colorSpring,
        label = "accentColor")
    MixiaTheme(animatedBackground, animatedAccent) {
        var screen by remember {
            mutableStateOf(
                when {
                    !VaultStore.exists(ctx) -> "setup"
                    Session.unlocked -> "main"
                    else -> "unlock"
                }
            )
        }
        // 回到前台时检查自动锁定（Activity.onStart 已首帧前判定，这里兜底）
        val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
        DisposableEffect(lifecycle) {
            val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
                if (e == androidx.lifecycle.Lifecycle.Event.ON_START) {
                    activity.applyWindowPrefs()
                    ClipboardGuard.checkExpired(ctx, verifiedForeground = true)
                    if (screen == "main" &&
                        Session.checkTimeout(ctx,
                            activity.externalJumpElapsedMs(),
                            verifiedForeground = true)
                    ) screen = "unlock"
                    if (screen == "main" && !Session.unlocked) screen = "unlock"
                }
            }
            lifecycle.lifecycle.addObserver(obs)
            onDispose { lifecycle.lifecycle.removeObserver(obs) }
        }
        // 前台闲置自动锁 + 允许截图到期自动回收
        LaunchedEffect(screen) {
            if (screen == "unlock") clearPinyinCache()
            if (screen != "main") return@LaunchedEffect
            Session.noteInteraction()
            while (true) {
                delay(5000)
                if (!Session.unlocked) { screen = "unlock"; break }
                if (ctx.allowScreenshot &&
                    !Prefs.effectiveAllowScreenshot(ctx)) {
                    activity.applyWindowPrefs()
                    toast(ctx, "允许截图已自动关闭")
                }
                Session.lastSaveWarning?.let { w ->
                    Session.lastSaveWarning = null
                    toastError(ctx, w)
                }
                if (Session.checkForegroundIdle(ctx)) {
                    screen = "unlock"
                    toast(ctx, "长时间无操作，已自动锁定")
                    break
                }
            }
        }
        // 息屏即锁；自动锁定=立即 时切后台也锁
        DisposableEffect(activity) {
            val lockNow = {
                if (Session.unlocked) {
                    Session.lock(ctx); screen = "unlock"
                }
            }
            activity.onImmediateLock = lockNow
            activity.onForegroundLock = { screen = "unlock" }
            val lockListener: () -> Unit = { screen = "unlock" }
            LockBus.listener = lockListener
            onDispose {
                activity.onImmediateLock = null
                activity.onForegroundLock = null
                // 只注销自己注册的，防旧组合 dispose 清掉新组合的
                if (LockBus.listener === lockListener) LockBus.listener = null
            }
        }
        // 解锁期间常驻锁定通知，锁定后自动消失；无权限时申请一次
        val notifPermLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()) { granted ->
            if (granted && Session.unlocked) {
                LockNotification.show(ctx); AutoLockGuard.schedule(ctx)
            }
        }
        LaunchedEffect(screen) {
            if (screen == "main") {
                if (ctx.lockNotificationEnabled &&
                    !LockNotification.hasPermission(ctx)) {
                    notifPermLauncher.launch(
                        android.Manifest.permission.POST_NOTIFICATIONS)
                } else LockNotification.show(ctx)
                // 解锁进主界面：排前台看门狗续通知超时
                AutoLockGuard.schedule(ctx)
            } else LockNotification.cancel(ctx)
        }
        // 主文件损坏已从 .bak 恢复时提示
        LaunchedEffect(screen) {
            if (screen == "main" && Session.recoveredFromBackup) {
                Session.recoveredFromBackup = false
                toastSuccess(ctx, "密码库文件曾损坏，已从本地备份恢复")
            }
            if (screen == "main") {
                Session.maintenanceNotice?.let { notice ->
                    Session.maintenanceNotice = null
                    toast(ctx, notice)
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                // 解锁进主界面向右推进，锁定回解锁页向左退回，方向与操作一致
                val dir = if (targetState == "main") 1 else -1
                (fadeIn(Motion.fadeSpring) +
                    slideInHorizontally(Motion.slideSpring) { dir * it / 6 })
                    .togetherWith(fadeOut(Motion.fadeSpring) +
                        slideOutHorizontally(Motion.slideOutSpring) { -dir * it / 10 })
            },
            label = "screen"
        ) { s ->
            when (s) {
                "setup" -> SetupScreen(activity) { screen = "main" }
                "unlock" -> UnlockScreen(activity,
                    onDone = { screen = "main" },
                    onReset = { screen = "setup" })
                else -> MainScreen(
                    activity,
                    background = background,
                    followSystem = customBackground == null,
                    onBackgroundChange = {
                        customBackground = it
                        ctx.backgroundColorArgb = it?.toArgbLong() ?: 0L
                    },
                    accent = accent,
                    onAccentChange = { accent = it; ctx.accentColorArgb = it.toArgbLong() },
                    onLock = { Session.lock(ctx); screen = "unlock" }
                )
            }
        }
        ThemedToastHost()
        }
    }
}

@Composable
fun BrandHeader(subtitle: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.ic_mixia_large3), null,
            Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)))
        Spacer(Modifier.height(16.dp))
        Text("密匣", fontSize = 34.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    }
}

@Composable
fun PasswordField(value: String, onChange: (String) -> Unit, label: String,
                  modifier: Modifier = Modifier, isError: Boolean = false,
                  imeAction: ImeAction = ImeAction.Done,
                  onImeAction: (() -> Unit)? = null) {
    var visible by remember { mutableStateOf(false) }
    // 明文显示 20 秒自动重新打码，防旁窥/忘关（误触审计）
    LaunchedEffect(visible) {
        if (visible) { delay(20_000); visible = false }
    }
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = { Session.noteInteraction(); onChange(it) },
        label = { Text(label) },
        singleLine = true, shape = RoundedCornerShape(18.dp),
        isError = isError,
        // 密码键盘类型：键盘不学习/不联想密码内容（56）
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction?.invoke()
                ?: focusManager.moveFocus(
                    androidx.compose.ui.focus.FocusDirection.Down) },
            onDone = { onImeAction?.invoke()
                ?: focusManager.clearFocus() },
            onGo = { onImeAction?.invoke() },
            onSearch = { onImeAction?.invoke() }
        ),
        colors = fieldColors(),
        visualTransformation = if (visible) VisualTransformation.None
            else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                SwapIcon(visible, Icons.Filled.VisibilityOff,
                    Icons.Filled.Visibility, if (visible) "隐藏" else "显示",
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp)
    )
}

@Composable
fun StrengthMeter(password: String) {
    val score = PasswordGen.strength(password)
    val labels = listOf("太弱", "弱", "一般", "强", "很强")
    val colors = listOf(Color(0xFFFF6B6B), Color(0xFFFFB74D), MaterialTheme.colorScheme.primary, statusGreenFor(MaterialTheme.colorScheme.background), statusGreenFor(MaterialTheme.colorScheme.background))
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(4) { i ->
                val filled = i < score
                val w by animateFloatAsState(if (filled) 1f else 0.25f,
                Motion.pop, label = "seg")
                Box(
                    Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp))
                        .background(
                            if (filled) colors[score].copy(alpha = w)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
            }
        }
        // 高度恒定：空密码也占位，敲第一个字时下方内容不跳
        Spacer(Modifier.height(4.dp))
        Text(if (password.isEmpty()) "强度：—" else "强度：${labels[score]}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SetupScreen(activity: MainActivity, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showBioGuide by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun submit() {
        if (busy) return
        val policyError = MasterPasswordPolicy.validate(pw)
        val hintError = MasterPasswordHint.validate(hint, pw)
        when {
            policyError != null -> error = policyError
            pw != pw2 -> error = "两次输入不一致"
            hintError != null -> error = hintError
            else -> {
                busy = true
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.Default) {
                            runCatching {
                                VaultStore.create(ctx, pw.toCharArray())
                            }
                        }
                        result.onSuccess {
                            ctx.masterPasswordHint = hint
                            pw = ""; pw2 = ""; hint = ""
                            // 设密后引导开启生物识别（只引导一次，可跳过）
                            if (!ctx.bioGuideShown &&
                                biometricUnavailableReason(ctx) == null) {
                                showBioGuide = true
                            } else onDone()
                        }.onFailure {
                            error = "创建失败：" +
                                FriendlyError.message(it, "请重试")
                        }
                    } finally {
                        busy = false
                    }
                }
            }
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().imePadding().padding(28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandHeader("本地加密 · 无账号 · 数据只属于你")
            Spacer(Modifier.height(32.dp))
            PasswordField(pw, { pw = it; error = "" }, "设置主密码",
                imeAction = ImeAction.Next)
            Spacer(Modifier.height(10.dp))
            StrengthMeter(pw)
            Spacer(Modifier.height(10.dp))
            PasswordField(pw2, { pw2 = it; error = "" }, "再次输入主密码",
                imeAction = ImeAction.Next)
            Spacer(Modifier.height(10.dp))
            EditorField(hint, {
                    hint = it.take(MasterPasswordHint.MAX_LENGTH); error = ""
                }, "主密码提示（可选）",
                imeAction = ImeAction.Done, onImeAction = { submit() })
            Spacer(Modifier.height(12.dp))
            Text("主密码至少 10 位，建议用一句好记的长口令。它是保险箱的唯一钥匙，" +
                "忘记后无法找回。建议同时导出加密备份妥善保管。" +
                "提示明文保存在本机、解锁页点开可见，不要把密码本身写进提示。",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (error.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(error, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(24.dp))
            Button(
                enabled = !busy, shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                onClick = { submit() }
            ) { Text(if (busy) "创建中…" else "创建保险箱", fontSize = 16.sp) }
        }
    }
    if (showBioGuide) {
        AlertDialog(
            onDismissRequest = {
                ctx.bioGuideShown = true; showBioGuide = false; onDone()
            },
            title = { Text("开启生物识别解锁？") },
            text = { Text("以后可用指纹 / 人脸解锁，不用每次输主密码。" +
                "主密码仍是保险箱的唯一钥匙，忘记后生物识别也无法恢复数据。" +
                "之后可在「设置 → 安全」里随时开关。") },
            confirmButton = {
                TextButton(onClick = {
                    ctx.bioGuideShown = true
                    val cipher = runCatching {
                        BiometricKey.encryptCipher() }.getOrNull()
                    if (cipher == null) {
                        showBioGuide = false
                        toastError(ctx, "生物识别初始化失败，可稍后在设置里开启")
                        onDone()
                    } else promptBiometric(activity, "开启生物识别解锁", cipher,
                        onSuccess = { c ->
                            val key = Session.key
                            if (key != null) {
                                runCatching {
                                    BiometricKey.storeWrapped(ctx, c, key)
                                }.onSuccess {
                                    ctx.biometricEnabled = true
                                    toastSuccess(ctx, "生物识别已开启")
                                }.onFailure {
                                    toastError(ctx,
                                        "生物识别开启失败，可稍后在设置里开启")
                                }
                            }
                            showBioGuide = false; onDone()
                        },
                        onError = { msg ->
                            showBioGuide = false
                            toastError(ctx, msg)
                            onDone()
                        })
                }) { Text("开启") }
            },
            dismissButton = {
                TextButton(onClick = {
                    ctx.bioGuideShown = true
                    showBioGuide = false; onDone()
                }) { Text("以后再说") }
            }
        )
    }
}

/** 生物识别不可用原因（中文），可用返回 null */
fun biometricUnavailableReason(ctx: Context): String? {
    val bm = BiometricManager.from(ctx)
    return when (bm.canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
        BiometricManager.BIOMETRIC_SUCCESS -> null
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "此设备没有生物识别硬件"
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "生物识别硬件暂不可用"
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
            "未录入指纹或人脸，请先在系统设置中录入"
        BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
            "系统需要安全更新后才能使用生物识别"
        else -> "生物识别暂不可用"
    }
}

fun promptBiometric(activity: FragmentActivity, title: String,
                    cipher: javax.crypto.Cipher,
                    onSuccess: (javax.crypto.Cipher) -> Unit,
                    onError: (String) -> Unit,
                    onFailed: () -> Unit = {}) {
    val prompt = BiometricPrompt(activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val c = result.cryptoObject?.cipher
                if (c != null) onSuccess(c) else onError("生物识别验证失败，请用主密码解锁")
            }
            override fun onAuthenticationFailed() {
                onFailed()
            }
            override fun onAuthenticationError(code: Int, msg: CharSequence) {
                // 取消也给反馈（调用方决定是否显示），错误文案统一中文映射
                onError(BiometricErrors.message(code))
            }
        })
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setNegativeButtonText("使用主密码")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build(),
        BiometricPrompt.CryptoObject(cipher)
    )
}

@Composable
fun UnlockScreen(activity: MainActivity, onDone: () -> Unit,
                 onReset: () -> Unit = {}) {
    val ctx = LocalContext.current
    var pw by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var shake by remember { mutableIntStateOf(0) }
    var waitLeft by remember { mutableLongStateOf(0L) }
    var showRecovery by remember { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(false) }
    val savedHint = remember { ctx.masterPasswordHint }
    var confirmReset by remember { mutableStateOf(false) }
    var resetConfirmText by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<ByteArray?>(null) }
    val scope = rememberCoroutineScope()
    // 进入解锁页先修复生物识别不一致状态（开关/包裹/密钥缺一即关）
    val bioReconciled = remember { BiometricKey.reconcile(ctx) }
    val bioState = remember { BiometricKey.state(ctx) }
    val bioUnavailable = remember { biometricUnavailableReason(ctx) }
    var bioDue by remember { mutableStateOf(Prefs.bioPasswordDue(ctx)) }
    val bioUsable = bioState == BiometricKey.State.ENABLED &&
        bioUnavailable == null && !bioDue
    LaunchedEffect(Unit) {
        if (bioReconciled) error = "生物识别状态异常已自动关闭，请用主密码解锁后重新开启"
        while (true) {
            waitLeft = Prefs.unlockWaitRemainingSeconds(ctx)
            delay(500)
        }
    }
    val shakeOffset by animateFloatAsState(
        targetValue = if (shake % 2 == 1) 8f else 0f,
        animationSpec = Motion.shake, label = "shake"
    )
    fun recordFailure(kind: String) {
        val (failures, wait) = Prefs.recordUnlockFailure(ctx)
        error = if (wait > 0) "$kind，已连续失败 $failures 次，请稍后再试"
            else kind + if (failures >= 3) "（连续失败 $failures 次）" else ""
        shake++
    }
    fun tryBiometric(manual: Boolean = false) {
        // 到期判定不靠 remember 缓存：解锁页在后台放过周期后回来，
        // 这里复查，防指纹绕过主密码定期提醒（审计）
        bioDue = Prefs.bioPasswordDue(ctx)
        if (bioDue) {
            if (manual) error = "主密码定期提醒到期，请手输主密码解锁"
            return
        }
        if (waitLeft > 0) {
            if (manual) error = "尝试次数过多，请 $waitLeft 秒后再试"
            return
        }
        val cipher = runCatching { BiometricKey.decryptCipher(ctx) }.getOrNull()
        if (cipher == null) {
            error = "生物识别密钥失效，请用主密码解锁后重新开启"
            return
        }
        promptBiometric(activity, "解锁密匣", cipher,
            onSuccess = { c ->
                scope.launch {
                    val result = withContext(Dispatchers.Default) {
                        runCatching {
                            val key = BiometricKey.unwrap(ctx, c)
                            VaultStore.unlockWithKey(ctx, key)
                        }
                    }
                    if (result.isSuccess) {
                        Prefs.resetUnlockFailures(ctx)
                        if (Session.backgroundedAtElapsed != 0L) {
                            Session.lock(ctx)
                            error = "已锁定，请重新解锁"
                        } else onDone()
                    } else {
                        error = FriendlyError.message(
                            result.exceptionOrNull() ?: Exception(),
                            "生物识别解锁失败，请用主密码解锁")
                    }
                }
            },
            onError = { msg ->
                // 手动点击的取消给反馈；自动弹窗取消不打扰
                if (manual || !msg.contains("取消")) error = msg
            },
            onFailed = {
                // 生物识别失败同样计入退避，防绕过密码退避反复尝试
                recordFailure("生物识别未通过")
            })
    }
    var autoPrompted by remember { mutableStateOf(false) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            when (e) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> autoPrompted = false
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    bioDue = Prefs.bioPasswordDue(ctx)
                    if (!autoPrompted && bioUsable && !bioDue &&
                        Prefs.unlockWaitRemainingSeconds(ctx) <= 0) {
                        autoPrompted = true
                        scope.launch { delay(320); tryBiometric() }
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val importBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    val b = ctx.contentResolver.openInputStream(uri)?.use {
                        LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES,
                            "加密文件")
                    } ?: error("读取失败")
                    Crypto.validateHeader(b)
                    b
                }
            }
            bytes.onSuccess { pendingRestore = it }
                .onFailure { error = "不是有效的加密文件：" + FriendlyError.message(it, "文件已损坏") }
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .imePadding().padding(28.dp)
                .offset(x = shakeOffset.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandHeader("输入主密码解锁保险箱")
            Spacer(Modifier.height(32.dp))
            PasswordField(pw, { pw = it; error = "" }, "主密码",
                imeAction = ImeAction.Go,
                onImeAction = { if (!busy && pw.isNotEmpty() && waitLeft <= 0) {
                    // 与点「解锁」按钮同一路径
                    busy = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.Default) {
                                runCatching { VaultStore.unlock(ctx, pw.toCharArray()) }
                            }
                            if (result.isSuccess) {
                                Prefs.resetUnlockFailures(ctx)
                                pw = ""
                                if (Session.backgroundedAtElapsed != 0L) {
                                    // 解密期间息屏/切后台：不绕过息屏锁
                                    Session.lock(ctx)
                                    error = "已锁定，请重新解锁"
                                } else onDone()
                            } else if (result.exceptionOrNull()
                                    !is Crypto.WrongPassword) {
                                error = FriendlyError.message(
                                    result.exceptionOrNull()
                                        ?: Exception(), "解锁失败，请重试")
                                shake++
                            } else {
                                recordFailure("主密码不正确")
                            }
                        } finally {
                            busy = false
                        }
                    }
                } })
            Box(Modifier.fillMaxWidth().height(36.dp),
                contentAlignment = Alignment.Center) {
                when {
                    waitLeft > 0 -> Text("尝试次数过多，请 $waitLeft 秒后再试",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error)
                    error.isNotBlank() -> Text(error, fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = !busy && pw.isNotEmpty() && waitLeft <= 0,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.Default) {
                                runCatching { VaultStore.unlock(ctx, pw.toCharArray()) }
                            }
                            if (result.isSuccess) {
                                Prefs.resetUnlockFailures(ctx)
                                pw = ""
                                if (Session.backgroundedAtElapsed != 0L) {
                                    // 解密期间息屏/切后台：不绕过息屏锁
                                    Session.lock(ctx)
                                    error = "已锁定，请重新解锁"
                                } else onDone()
                            } else if (result.exceptionOrNull()
                                    !is Crypto.WrongPassword) {
                                // 文件损坏/读取失败不是密码错误：不计退避
                                error = FriendlyError.message(
                                    result.exceptionOrNull()
                                        ?: Exception(), "解锁失败，请重试")
                                shake++
                            } else {
                                recordFailure("主密码不正确")
                            }
                        } finally {
                            busy = false
                        }
                    }
                }
            ) { Text(if (busy) "解锁中…" else "解锁", fontSize = 16.sp) }
            if (bioState == BiometricKey.State.ENABLED) {
                Spacer(Modifier.height(12.dp))
                when {
                    bioDue -> Text(
                        "主密码定期提醒到期（每 ${ctx.bioPasswordPeriodDays} 天手输一次，" +
                            "防长期只靠指纹把主密码忘了）。" +
                            "请手输主密码解锁，输对后恢复生物识别；" +
                            "想不起来可点下方「忘记密码？查看提示」",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    bioUnavailable != null -> Text(
                        "生物识别不可用：$bioUnavailable，请用主密码解锁",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> OutlinedButton(
                        enabled = waitLeft <= 0,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        onClick = { tryBiometric(manual = true) }
                    ) {
                        Icon(Icons.Filled.Fingerprint, null)
                        Spacer(Modifier.width(8.dp)); Text("生物识别解锁")
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = { showHint = !showHint }) {
                Text("忘记密码？查看提示", fontSize = 13.sp)
            }
            AnimatedVisibility(visible = showHint) {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (savedHint != null) {
                        Text("主密码提示", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(savedHint, fontSize = 15.sp)
                    } else {
                        Text("没有设置主密码提示。主密码忘了无法恢复，" +
                            "只能靠加密备份加记住的主密码；" +
                            "解锁后可在「设置 → 安全 → 主密码提示」里补上。",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TextButton(onClick = { showRecovery = !showRecovery }) {
                Text("保险箱损坏 / 导入备份？", fontSize = 13.sp)
            }
            AnimatedVisibility(visible = showRecovery) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("主密码无法找回，这是加密设计本身。" +
                        "有加密备份可以导入恢复；没有备份只能重置，数据将全部丢失。",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        onClick = {
                            activity.suppressLockOnce()
                            importBackup.launch(arrayOf("*/*"))
                        }
                    ) { Text("导入加密备份恢复") }
                    OutlinedButton(
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        onClick = { confirmReset = true }
                    ) { Text("重置保险箱（删除全部数据）") }
                }
            }
        }
    }
    pendingRestore?.let { bytes ->
        RestorePasswordDialog(
            title = "导入加密备份？",
            description = "当前保险箱将被备份替换。恢复前会自动为当前库留底，" +
                "请输入备份的主密码验证，密码不对不会做任何更改。",
            onDismiss = { pendingRestore = null },
            onRestore = { restorePw ->
                restoreResultMessage(
                    VaultStore.restoreVerified(ctx, bytes, restorePw))
            },
            onSuccess = { msg ->
                pendingRestore = null
                Prefs.resetUnlockFailures(ctx)
                toastSuccess(ctx, msg)
                onDone()
            }
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false; resetConfirmText = "" },
            title = { Text("重置保险箱？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("警告：全部记录、验证器和本机自动留底将被永久删除，无法恢复。" +
                        "如果只是忘了主密码但还有加密备份，请先取消并导入备份。",
                        color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                    EditorField(resetConfirmText, { resetConfirmText = it },
                        "输入「重置」确认", imeAction = ImeAction.Done)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = resetConfirmText.trim() == "重置",
                    onClick = {
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { VaultStore.resetVault(ctx) }
                            }
                            confirmReset = false; resetConfirmText = ""
                            result.onSuccess {
                                toastSuccess(ctx, "保险箱已重置")
                                onReset()
                            }.onFailure {
                                error = "重置失败：" + FriendlyError.message(it, "请重试")
                            }
                        }
                    }) {
                    Text("永久删除并重置",
                        color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmReset = false; resetConfirmText = ""
                }) { Text("取消") }
            }
        )
    }
}

enum class Tab(val label: String, val icon: ImageVector, val iconOutlined: ImageVector) {
    Home("首页", Icons.Filled.Home, Icons.Outlined.Home),
    Vault("密码库", Icons.Filled.VpnKey, Icons.Outlined.VpnKey),
    Totp("验证器", Icons.Filled.VerifiedUser, Icons.Outlined.VerifiedUser),
    Settings("设置", Icons.Filled.Settings, Icons.Outlined.Settings)
}

/** 填充式输入框配色：深灰底、无边框、聚焦蓝框 */
@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = Color.Transparent,
    focusedLabelColor = MaterialTheme.colorScheme.primary
)

/** 胶囊分段选择器：深灰轨道，选中指示器弹簧滑动 */
@Composable
fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit,
                     modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp)
    ) {
        val itemWidth = (maxWidth - 8.dp) / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = itemWidth * selected,
            animationSpec = Motion.indicator, label = "segIndicator")
        Box(
            Modifier.offset(x = indicatorOffset)
                .width(itemWidth)
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary)
        )
        Row {
            options.forEachIndexed { i, label ->
                val sel = i == selected
                val fg by animateColorAsState(
                    if (sel) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    Motion.colorSpring, label = "segFg")
                Box(
                    Modifier.width(itemWidth).heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(50))
                        .semantics { this.selected = sel }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.RadioButton
                        ) {
                            if (!sel) haptics.performHapticFeedback(
                                HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = fg,
                        fontSize = if (options.size > 5) 12.sp else 13.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp))
                }
            }
        }
    }
}

/** 绿色状态胶囊 */
@Composable
fun StatusPill(text: String) {
    val bg = MaterialTheme.colorScheme.background
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(statusGreenBgFor(bg))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape)
            .background(statusGreenFor(bg)))
        Spacer(Modifier.width(6.dp))
        Text(text, color = statusGreenFor(bg), fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold)
    }
}

/**
 * 键盘是否弹起。不能只看 WindowInsets.ime：未开 edge-to-edge +
 * adjustResize 时系统消费 IME inset，Compose 读到恒为 0（v1.2.0
 * 真机截图根因，页头/分类/排序/底栏全没收起）。主信号改看窗口
 * 被键盘压矮的高度（见 KeyboardVisibilityPolicy），IME inset
 * 作为或条件保留（将来若切 edge-to-edge 仍成立）。
 */
@Composable
fun rememberKeyboardVisible(): Boolean {
    val view = LocalView.current
    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    val shrunkState = remember { mutableStateOf(false) }
    DisposableEffect(view, density) {
        val root = view.rootView
        var baselineWidth = 0
        var baselineHeight = 0
        val minShrinkPx = with(density) { 120.dp.roundToPx() }
        fun check() {
            val w = root.width; val h = root.height
            if (w <= 0 || h <= 0) return
            val updated = KeyboardVisibilityPolicy.updatedBaseline(
                baselineWidth, baselineHeight, w, h)
            baselineWidth = updated.first; baselineHeight = updated.second
            val visible = KeyboardVisibilityPolicy.isVisible(
                baselineHeight, h, minShrinkPx)
            if (visible != shrunkState.value) shrunkState.value = visible
        }
        val listener = ViewTreeObserver.OnGlobalLayoutListener { check() }
        root.viewTreeObserver.addOnGlobalLayoutListener(listener)
        check()
        onDispose {
            if (root.viewTreeObserver.isAlive)
                root.viewTreeObserver.removeOnGlobalLayoutListener(listener)
        }
    }
    return shrunkState.value || ClipboardClearPolicy.imeVisible(imeBottom)
}

// ================= 主界面 =================
@Composable
fun MainScreen(activity: MainActivity, background: Color,
               followSystem: Boolean,
               onBackgroundChange: (Color?) -> Unit,
               accent: Color, onAccentChange: (Color) -> Unit,
               onLock: () -> Unit) {
    val ctx = LocalContext.current
    // Session.data 是 Compose 状态：恢复/导入整库替换后这里自动重组拿到新库，
    // 立即显示、无需锁定重进（v1.1.0 真机反馈）。锁定瞬间 data 置空时
    // 直接空渲染，根组合随即切到解锁页，避免 !! 崩溃。
    val data = Session.data ?: run { Box(Modifier.fillMaxSize()); return }
    // 键盘弹起时隐藏底部导航：不再被顶到屏幕中间遮挡搜索结果（真机反馈）。
    // 必须用窗口收缩检测，WindowInsets.ime 在本 App 窗口模式下恒为 0
    val imeVisible = rememberKeyboardVisible()
    // 导航状态从 NavRestore（进程单例）初始化：隐藏后台任务滑动
    // 切换会结束 Activity、remember 全丢，但进程与解锁会话还在，
    // 重建后按这里恢复到原 tab/原页面/原操作，不再默认跳首页。
    // 锁定与整库替换时 NavRestore 已清，解锁自然从首页开始。
    var tab by remember {
        mutableStateOf(Tab.values().getOrElse(NavRestore.tabOrdinal) { Tab.Home })
    }
    var version by remember { mutableIntStateOf(0) } // 数据变更后刷新
    fun recordById(id: String?) = id?.let {
        data.records.firstOrNull { r -> r.id == it }
            ?: data.trash.firstOrNull { r -> r.id == it }
    }
    var detail by remember { mutableStateOf(recordById(NavRestore.detailId)) }
    var quickView by remember {
        mutableStateOf(recordById(NavRestore.quickViewId)) }
    var editing by remember { mutableStateOf(NavRestore.editingOriginal) }
    var showEditor by remember {
        mutableStateOf(NavRestore.showEditor &&
            NavRestore.editingOriginal != null)
    }
    // 工具拆为两个独立页面："generator" / "security"
    var toolPage by remember { mutableStateOf(NavRestore.toolPage) }
    var totpTrigger by remember { mutableIntStateOf(0) }
    var totpEditEntryId by remember { mutableStateOf<String?>(null) }
    var totpAutoScan by remember { mutableStateOf(false) }
    var lastBackAt by remember { mutableLongStateOf(0L) }
    // 保险箱分类过滤：null 全部 / "fav" 收藏 / "" 未分类 / 其他为分类 id
    var vaultFilter by remember { mutableStateOf(NavRestore.vaultFilter) }
    var settingsInitialSub by remember { mutableStateOf<String?>(null) }
    // 切 tab 保留密码库搜索词与滚动位置（状态提升到主界面层）
    var vaultQuery by remember { mutableStateOf(NavRestore.vaultQuery) }
    var vaultIncludeSecret by remember {
        mutableStateOf(NavRestore.vaultIncludeSecret) }
    // 离开密码库（含返回键回首页）即关保密搜索，不留后门
    LaunchedEffect(tab) { if (tab != Tab.Vault) vaultIncludeSecret = false }
    val vaultListState = rememberLazyListState(
        NavRestore.vaultScrollIndex, NavRestore.vaultScrollOffset)
    // 当前导航状态持续同步回 NavRestore，Activity 被系统结束的
    // 那一刻存的即最新页面。编辑草稿由编辑器自己同步，这里只管
    // 开关与原始记录；编辑关闭即清草稿，不留明文残留。
    SideEffect {
        // 已锁定时绝不回写：锁定已清 NavRestore，退出动画期间的
        // 旧组合不能把锁定前的页面/草稿又同步回来
        if (!Session.unlocked) return@SideEffect
        NavRestore.tabOrdinal = tab.ordinal
        NavRestore.toolPage = toolPage
        NavRestore.detailId = detail?.id
        NavRestore.quickViewId = quickView?.id
        NavRestore.showEditor = showEditor
        if (showEditor) {
            NavRestore.editingOriginal = editing
        } else {
            NavRestore.editingOriginal = null
            NavRestore.editingDraft = null
        }
        NavRestore.vaultFilter = vaultFilter
        NavRestore.vaultQuery = vaultQuery
        NavRestore.vaultIncludeSecret = vaultIncludeSecret
    }
    LaunchedEffect(vaultListState) {
        snapshotFlow {
            vaultListState.firstVisibleItemIndex to
                vaultListState.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            if (Session.unlocked) {
                NavRestore.vaultScrollIndex = index
                NavRestore.vaultScrollOffset = offset
            }
        }
    }
    // 编辑关闭后释放记录深拷贝（含历史），不长期驻留明文；
    // 延迟到退出动画结束，避免动画中内容变空
    LaunchedEffect(showEditor) {
        if (!showEditor) {
            delay(400)
            if (!showEditor) editing = null
        }
    }
    // 异步保存失败时在主线程提示（保存本身在后台线程，不卡界面）
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    DisposableEffect(Unit) {
        VaultStore.onAsyncSaveError = {
            mainHandler.post {
                toastError(ctx, "保存失败，请检查存储空间后重试")
            }
        }
        AutoBackup.onError = { msg ->
            mainHandler.post { toastError(ctx, msg) }
        }
        WebDavAuto.onError = { msg ->
            mainHandler.post { toastError(ctx, msg) }
        }
        // 每天/每周自动备份：解锁后检查到期（锁定期间不联网）
        Thread { WebDavAuto.checkDue(ctx) }.start()
        onDispose {
            VaultStore.onAsyncSaveError = null
            AutoBackup.onError = null
            WebDavAuto.onError = null
        }
    }
    fun save() {
        // 入队后台落盘（序列化+加密+写盘移出主线程）；无会话才立即报错，
        // 落盘失败经 onAsyncSaveError 提示，不假装成功
        if (!VaultStore.saveAsync(ctx)) {
            toastError(ctx, "保存失败：保险箱已锁定")
        }
        version++
    }
    fun openEditor(rec: VaultRecord) {
        editing = rec.deepCopy()
        // 草稿先与原始一致，编辑器打开后随输入持续同步最新内容
        NavRestore.editingOriginal = editing
        NavRestore.editingDraft = editing?.deepCopy()
        showEditor = true
    }
    // 复制即记一次使用（最近使用置顶）；不触发整页刷新，避免列表滚动位置丢失
    var lastMarkUsedSaveAt by remember { mutableLongStateOf(0L) }
    fun markUsed(rec: VaultRecord) {
        // 按 id 改库中记录：详情页持有副本时复制也要记上（审计）
        (data.records.firstOrNull { it.id == rec.id } ?: rec)
            .lastUsedAt = System.currentTimeMillis()
        // 不 version++：复制后按最近使用立刻重排，卡片跳到顶部，
        // 下一次点原位置会复制到另一条的密码（误触审计高危）。
        // 首页最近使用在切回首页时按 lastUsedAt 重新计算
        // 节流落盘：复制频繁时不每次全库加密写盘，内存值下次保存自然带上
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastMarkUsedSaveAt > 30_000) {
            lastMarkUsedSaveAt = nowMs
            VaultStore.saveAsync(ctx, snapshot = false)
        }
    }

    // 过期提醒：过期相关数据变更后才重排闹钟（复制刷新 version 不触发）
    val expirySignature = data.records.fold(0L) { acc, r ->
        acc * 31 + r.expiresAt + r.remindDaysBefore * 1_000_003L +
            if (r.archivedAt > 0) 7L else 0L
    } + data.records.size
    LaunchedEffect(expirySignature) {
        ReminderScheduler.resync(ctx, data.records)
    }
    // Android 13+ 通知权限：已有带过期时间的记录时申请
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            toastError(ctx, "通知权限未授予，过期提醒和锁定通知不会显示，" +
                "可在系统设置中开启")
        } else {
            ReminderScheduler.resync(ctx, data.records)
            LockNotification.show(ctx); AutoLockGuard.schedule(ctx)
        }
    }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            data.records.any { it.expiresAt > 0 } &&
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        // 回收站到期清理不只靠解锁/保存：进主界面也查一次
        if (data.purgeExpiredTrash() > 0) {
            VaultStore.requestTracePurge()
            save()
            toastSuccess(ctx, "回收站中过期记录已自动彻底清理")
        }
    }

    // 系统返回（边缘滑动手势同理）层级：
    // 各浮层页面（详情/编辑/生成器/安全检查/二次验证编辑/设置子页）自带 BackHandler，
    // 它们后注册、优先触发，先关最上层；这里只兜底主导航层级：
    // 非首页 tab 返回先回首页，首页双击返回才退出。
    BackHandler {
        when {
            showEditor -> showEditor = false
            quickView != null -> quickView = null
            detail != null -> detail = null
            toolPage != null -> toolPage = null
            tab != Tab.Home -> tab = Tab.Home
            else -> {
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastBackAt < 2000) {
                    // 双击返回先锁定再退出，进程存活重开也要解锁
                    Session.lock(ctx)
                    LockNotification.cancel(ctx)
                    activity.finish()
                } else {
                    lastBackAt = nowMs
                    toast(ctx, "再按一次退出并锁定密匣")
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                AnimatedVisibility(
                    visible = !imeVisible,
                    enter = slideInVertically(Motion.sheet) { it } +
                        fadeIn(Motion.fadeSpring),
                    exit = slideOutVertically(Motion.sheetOut) { it } +
                        fadeOut(Motion.fadeSpring)
                ) { FloatingNav(tab) {
                    if (it != Tab.Vault) vaultIncludeSecret = false
                    tab = it
                } }
            }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        (fadeIn(Motion.fadeSpring) +
                            slideInHorizontally(Motion.slideSpring) { dir * it / 8 })
                            .togetherWith(
                                fadeOut(Motion.fadeSpring) +
                                    slideOutHorizontally(Motion.slideOutSpring) {
                                        -dir * it / 14
                                    })
                    },
                    label = "tab"
                ) { t ->
                    run {
                        when (t) {
                            Tab.Home -> HomePage(
                                data = data, version = version,
                                onAddRecord = { openEditor(VaultRecord.newRecord()) },
                                onScanTotp = {
                                    totpAutoScan = true; totpTrigger++; tab = Tab.Totp
                                },
                                onOpenGenerator = { toolPage = "generator" },
                                onOpenSecurity = { toolPage = "security" },
                                onRecordClick = { quickView = it },
                                onCategoryClick = { filter ->
                                    vaultFilter = filter; tab = Tab.Vault
                                },
                                onOpenVault = { vaultFilter = null; tab = Tab.Vault },
                                onLock = onLock,
                                onOpenData = { settingsInitialSub = "data"; tab = Tab.Settings },
                                onUsed = ::markUsed
                            )
                            Tab.Vault -> VaultPage(
                                data = data, version = version,
                                filter = vaultFilter,
                                query = vaultQuery,
                                onQueryChange = {
                                    vaultQuery = it
                                    if (it.isBlank()) vaultIncludeSecret = false
                                },
                                includeSecret = vaultIncludeSecret,
                                onIncludeSecretChange = {
                                    vaultIncludeSecret = it },
                                listState = vaultListState,
                                onFilterChange = { vaultFilter = it },
                                onAddRecord = { openEditor(VaultRecord.newRecord()) },
                                onRecordClick = { quickView = it },
                                onUsed = ::markUsed,
                                onArchiveBatch = { ids, archived ->
                                    val n = data.setArchivedBatch(ids, archived)
                                    if (n == 0) {
                                        toast(ctx, "所选记录状态未变化")
                                    } else if (n > 0) {
                                        save()
                                        ReminderScheduler.resync(ctx, data.records)
                                        toastSuccess(ctx, if (archived)
                                            "已归档 $n 条，可在「归档」分区恢复"
                                        else "已取消归档 $n 条")
                                    }
                                },
                                onDeleteBatch = { ids ->
                                    val n = ids.count { data.moveToTrash(it) }
                                    if (n > 0) {
                                        save()
                                        ReminderScheduler.resync(ctx, data.records)
                                        toastSuccess(ctx,
                                            "已移入回收站 $n 条，30 天内可恢复")
                                    } else toast(ctx, "所选记录已不存在")
                                }
                            )
                            Tab.Totp -> TotpPage(
                                activity, data, ::save, version = version,
                                addTrigger = totpTrigger, autoScan = totpAutoScan,
                                onTriggerConsumed = { totpTrigger = 0; totpAutoScan = false },
                                onEditRecord = { recId ->
                                    data.records.firstOrNull { it.id == recId }
                                        ?.let { openEditor(it) }
                                },
                                editEntryId = totpEditEntryId,
                                onEditEntryConsumed = {
                                    totpEditEntryId = null }
                            )
                            Tab.Settings -> SettingsPage(
                                activity, data, ::save, background, followSystem, onBackgroundChange,
                                version = version,
                                accent, onAccentChange, onLock,
                                onOpenGenerator = { toolPage = "generator" },
                                onOpenSecurity = { toolPage = "security" },
                                initialSub = settingsInitialSub,
                                onInitialSubConsumed = {
                                    settingsInitialSub = null },
                                // 恢复/导入替换整库后：刷新全部页面，关掉旧库的详情/编辑
                                onDataReplaced = {
                                    detail = null; quickView = null; editing = null
                                    showEditor = false
                                    vaultQuery = ""; vaultFilter = null
                                    vaultIncludeSecret = false
                                    version++
                                })
                        }
                    }
                }
            }
        }

        // 密码生成器（独立页面）
        AnimatedVisibility(
            visible = toolPage == "generator",
            enter = slideInHorizontally(Motion.slideSpring) { it / 4 } + fadeIn(Motion.fadeSpring),
            exit = slideOutHorizontally(Motion.slideOutSpring) { it / 4 } + fadeOut(Motion.fadeSpring)
        ) {
            PasswordGeneratorPage(onClose = { toolPage = null })
        }

        // 安全检查（独立页面）
        AnimatedVisibility(
            visible = toolPage == "security",
            enter = slideInHorizontally(Motion.slideSpring) { it / 4 } + fadeIn(Motion.fadeSpring),
            exit = slideOutHorizontally(Motion.slideOutSpring) { it / 4 } + fadeOut(Motion.fadeSpring)
        ) {
            SecurityCheckPage(
                data = data,
                version = version,
                onIgnore = { key ->
                    data.auditIgnores.add(key); save()
                    toastSuccess(ctx, "已忽略此项，可在安全检查底部恢复")
                },
                onClearIgnores = {
                    data.auditIgnores.clear(); save()
                    toastSuccess(ctx, "已恢复全部忽略项")
                },
                onClose = { toolPage = null },
                // 问题行直达编辑，改完保存即回密码库（不再绕详情页）
                onRecordClick = { toolPage = null; openEditor(it) },
                onTotpEntryClick = { entry ->
                    toolPage = null
                    totpEditEntryId = entry.id
                    tab = Tab.Totp
                }
            )
        }

        // 记录详情
        AnimatedVisibility(
            visible = detail != null,
            enter = slideInHorizontally(Motion.slideSpring) { it / 4 } + fadeIn(Motion.fadeSpring),
            exit = slideOutHorizontally(Motion.slideOutSpring) { it / 4 } + fadeOut(Motion.fadeSpring)
        ) {
            detail?.let { rec ->
                RecordDetail(
                    rec = rec,
                    data = data,
                    onClose = { detail = null },
                    onEdit = { detail = null; openEditor(rec) },
                    onDelete = {
                        data.moveToTrash(rec.id)
                        save(); detail = null
                        toastSuccess(ctx, "已移入回收站，30 天内可恢复")
                    },
                    onClone = {
                        val nowMs = System.currentTimeMillis()
                        val clone = rec.deepCopy().copy(
                            id = UUID.randomUUID().toString(),
                            title = CloneNaming.cloneTitle(rec.title,
                                data.records.map { it.title }),
                            createdAt = nowMs, updatedAt = nowMs,
                            lastUsedAt = 0, deletedAt = 0, archivedAt = rec.archivedAt,
                            passwordChangedAt = nowMs,
                            fields = rec.fields.map {
                                it.copy(id = UUID.randomUUID().toString())
                            }.toMutableList(),
                            history = mutableListOf())
                        data.records.add(clone); save()
                        detail = clone
                        toastSuccess(ctx, "已复制一份")
                    },
                    onToggleArchive = {
                        val stored = data.records.firstOrNull { it.id == rec.id }
                        if (stored != null) {
                            val archived = stored.archivedAt <= 0
                            data.setArchived(stored.id, archived)
                            save()
                            ReminderScheduler.resync(ctx, data.records)
                            detail = null
                            toastSuccess(ctx, if (archived)
                                "已归档，可在密码库「归档」分区恢复"
                            else "已取消归档")
                        }
                    },
                    onToggleFavorite = {
                        val stored = data.records.firstOrNull { it.id == rec.id }
                        if (stored != null) {
                            stored.favorite = !stored.favorite; save()
                            detail = stored.deepCopy()
                        }
                    },
                    onRestoreHistory = { entryId ->
                        val stored = data.records.firstOrNull { it.id == rec.id }
                        if (stored != null && stored.restoreHistory(
                                entryId, keepCurrent = ctx.historyEnabled)) {
                            save(); detail = stored.deepCopy()
                            ReminderScheduler.resync(ctx, data.records)
                            toastSuccess(ctx, "已恢复到该版本")
                        }
                    },
                    onDeleteHistory = { entryId ->
                        val stored = data.records.firstOrNull { it.id == rec.id }
                        if (stored != null && stored.deleteHistory(entryId)) {
                            // 彻底删除同步清 .bak/旧快照，删掉的版本不能再从自动留底恢复
                            VaultStore.requestTracePurge()
                            save(); detail = stored.deepCopy()
                            toastSuccess(ctx, "已删除该旧版本")
                        }
                    },
                    onClearHistory = {
                        val stored = data.records.firstOrNull { it.id == rec.id }
                        if (stored != null) {
                            stored.history.clear()
                            VaultStore.requestTracePurge()
                            save()
                            detail = stored.deepCopy()
                            toastSuccess(ctx, "更改记录已清空")
                        }
                    },
                    onUsed = ::markUsed
                )
            }
        }

        // 卡片式快速查看（点记录弹出）：字段复制/打码/TOTP/编辑/删除；
        // 详情页保留更改记录/归档/副本等完整操作，从卡内「详情」进。
        // 长按仍是密码库多选，不与卡片打架。
        quickView?.let { rec ->
            QuickViewSheet(
                rec = rec, data = data,
                onDismiss = { quickView = null },
                onEdit = { quickView = null; openEditor(rec) },
                onDetail = { quickView = null; detail = rec },
                onDelete = {
                    data.moveToTrash(rec.id)
                    save(); quickView = null
                    ReminderScheduler.resync(ctx, data.records)
                    toastSuccess(ctx, "已移入回收站，30 天内可恢复")
                },
                onUsed = ::markUsed)
        }

        // 记录编辑
        AnimatedVisibility(
            visible = showEditor,
            enter = slideInHorizontally(Motion.slideSpring) { it / 4 } + fadeIn(Motion.fadeSpring),
            exit = slideOutHorizontally(Motion.slideOutSpring) { it / 4 } + fadeOut(Motion.fadeSpring)
        ) {
            editing?.let { rec ->
              key(rec.id) {
                RecordEditor(
                    activity = activity,
                    initial = rec,
                    data = data,
                    isNew = data.records.none { it.id == rec.id },
                    onClose = { showEditor = false },
                    onSave = { saved ->
                        // 内容有变化时把修改前状态存为旧版本（开关在安全设置）
                        data.applyEdit(saved, ctx.historyEnabled)
                        save(); showEditor = false
                        toastSuccess(ctx, "已保存")
                    },
                    onDelete = {
                        data.moveToTrash(rec.id)
                        save(); showEditor = false
                        toastSuccess(ctx, "已移入回收站，30 天内可恢复")
                    },
                    onCategoriesChanged = { save() },
                    draft = NavRestore.editingDraft,
                    onDraftChange = { NavRestore.editingDraft = it }
                )
              }
            }
        }
    }
}


/** 主题色圆形 FAB，带按压缩放回弹 */
@Composable
fun PressFab(icon: ImageVector, desc: String, modifier: Modifier = Modifier,
             onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.94f else 1f, Motion.press, label = "fabScale")
    val haptics = LocalHapticFeedback.current
    FloatingActionButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = CircleShape,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        interactionSource = interaction,
        modifier = modifier.size(60.dp).scale(scale)
    ) {
        Icon(icon, desc, Modifier.size(30.dp))
    }
}

/** 底部悬浮胶囊导航：指示器胶囊弹簧滑动（轻微过冲），图标填充/描边交叉淡入+缩放 */
@Composable
fun FloatingNav(tab: Tab, onSelect: (Tab) -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .navigationBarsPadding()
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            BoxWithConstraints(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                val itemWidth = maxWidth / Tab.values().size
                val indicatorOffset by animateDpAsState(
                    targetValue = itemWidth * tab.ordinal,
                    // 阻尼略低带来轻微过冲回弹，克制不花哨
                    animationSpec = Motion.indicator,
                    label = "navIndicator")
                // 滑动指示器胶囊
                Box(
                    Modifier.offset(x = indicatorOffset)
                        .width(itemWidth)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Tab.values().forEach { t ->
                        val sel = tab == t
                        val fg by animateColorAsState(
                            if (sel) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            Motion.colorSpring, label = "navFg")
                        // 选中进度 0->1，驱动图标交叉淡入与缩放回弹
                        val selProgress by animateFloatAsState(
                            if (sel) 1f else 0f,
                            Motion.pop,
                            label = "navSel")
                        Column(
                            Modifier.width(itemWidth).heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(50))
                                .semantics(mergeDescendants = true) {
                                    selected = sel
                                    contentDescription = t.label
                                }
                                .pressClickable(scaleDown = 0.92f, ripple = false,
                                    role = Role.Tab) { onSelect(t) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                Icon(t.iconOutlined, null, tint = fg,
                                    modifier = Modifier.size(24.dp).graphicsLayer {
                                        alpha = 1f - selProgress.coerceIn(0f, 1f)
                                        val sc = 1f - 0.12f * selProgress
                                        scaleX = sc; scaleY = sc
                                    })
                                Icon(t.icon, null, tint = fg,
                                    modifier = Modifier.size(24.dp).graphicsLayer {
                                        alpha = selProgress.coerceIn(0f, 1f)
                                        val sc = 0.88f + 0.16f * selProgress
                                        scaleX = sc; scaleY = sc
                                    })
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(t.label, color = fg, fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

// ================= 首页仪表盘 =================
/** 分类图标渲染：emoji 或 1-2 个文字（旧图标名先归一为 emoji） */
@Composable
fun CategoryIconText(icon: String, color: Color, fontSize: Int = 19) {
    val sizeDp = (fontSize * 1.45f).dp
    when {
        icon.startsWith("img:") -> {
            val bmp = remember(icon) { decodeIconBitmap(icon.removePrefix("img:")) }
            if (bmp != null) {
                Image(bmp.asImageBitmap(), null,
                    Modifier.size(sizeDp).clip(RoundedCornerShape(30)),
                    contentScale = ContentScale.Crop)
            } else Icon(Icons.Filled.Label, null,
                Modifier.size(sizeDp), tint = color)
        }
        icon.startsWith("svg:") -> {
            val svg = remember(icon) {
                runCatching {
                    parseSvgText(String(Base64.decode(
                        icon.removePrefix("svg:"), Base64.DEFAULT), Charsets.UTF_8))
                }.getOrNull()
            }
            if (svg != null) {
                Canvas(Modifier.size(sizeDp)) { drawSvgIcon(svg, color) }
            } else Icon(Icons.Filled.Label, null,
                Modifier.size(sizeDp), tint = color)
        }
        else -> Text(
            CategoryIcons.normalize(icon),
            fontSize = fontSize.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1
        )
    }
}

fun decodeIconBitmap(b64: String): Bitmap? = runCatching {
    if (b64.length > 200_000) return@runCatching null
    val bytes = Base64.decode(b64, Base64.DEFAULT)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    // 超宽/超高图按最长边采样，解码内存有上限
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 256) {
        sample *= 2
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

// ---------- 自定义分类图标：SVG 基本元素解析与渲染 ----------
class SvgShape(
    val path: Path? = null,
    val kind: String = "path",
    val nums: FloatArray = FloatArray(0),
    val fill: Color? = null,
    val fillNone: Boolean = false,
    val stroke: Color? = null,
    val strokeWidth: Float = 1f,
    val opacity: Float = 1f,
    // transform: [translateX, translateY, scaleX, scaleY, rotateDeg, cx, cy]
    val transform: FloatArray = floatArrayOf(0f, 0f, 1f, 1f, 0f, 0f, 0f)
)

class SvgIcon(val vbX: Float, val vbY: Float, val vbW: Float, val vbH: Float,
              val shapes: List<SvgShape>)

fun parseSvgColor(v: String?): Color? {
    val t = v?.trim()?.lowercase() ?: return null
    if (t.isEmpty() || t == "none" || t == "currentcolor" ||
        t.startsWith("url(")) return null
    if (t.startsWith("#")) {
        val hex = t.removePrefix("#")
        val argb = when (hex.length) {
            3 -> "ff" + hex.map { "$it$it" }.joinToString("")
            6 -> "ff$hex"
            8 -> hex
            else -> return null
        }
        return argb.toLongOrNull(16)?.let { Color(it) }
    }
    val rgb = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""")
        .find(t)
    if (rgb != null) return Color(
        rgb.groupValues[1].toInt(), rgb.groupValues[2].toInt(),
        rgb.groupValues[3].toInt())
    return when (t) {
        "black" -> Color.Black; "white" -> Color.White
        "red" -> Color.Red; "green" -> Color(0xFF008000)
        "blue" -> Color.Blue; "yellow" -> Color.Yellow
        "orange" -> Color(0xFFFFA500); "purple" -> Color(0xFF800080)
        "pink" -> Color(0xFFFFC0CB); "gray", "grey" -> Color.Gray
        else -> null
    }
}

/** 解析 SVG 基本元素，支持 g 继承、transform、opacity、单引号属性 */
fun parseSvgText(text: String): SvgIcon? {
    if (text.length > 256 * 1024) return null
    fun attr(tagText: String, name: String): String? =
        Regex("""$name\s*=\s*"([^"]*)"|$name\s*=\s*'([^']*)'""")
            .find(tagText)?.let { it.groupValues[1].ifEmpty { it.groupValues[2] } }
    val svgTag = Regex("""<svg\b[^>]*>""").find(text)?.value ?: ""
    val vb = attr(svgTag, "viewBox")?.trim()?.split(Regex("[\\s,]+"))
        ?.mapNotNull { it.toFloatOrNull() }
    fun dim(name: String): Float? = attr(svgTag, name)
        ?.removeSuffix("px")?.toFloatOrNull()
    val vbX = vb?.getOrNull(0) ?: 0f
    val vbY = vb?.getOrNull(1) ?: 0f
    val vbW = vb?.getOrNull(2) ?: dim("width") ?: 24f
    val vbH = vb?.getOrNull(3) ?: dim("height") ?: 24f
    if (vbW <= 0 || vbH <= 0 || vbW > 100000 || vbH > 100000) return null

    fun parseTransform(raw: String?): FloatArray {
        val t = floatArrayOf(0f, 0f, 1f, 1f, 0f, 0f, 0f)
        if (raw.isNullOrBlank()) return t
        Regex("""(translate|scale|rotate)\s*\(([^)]*)\)""")
            .findAll(raw).forEach { m ->
                val nums = m.groupValues[2].trim().split(Regex("[\\s,]+"))
                    .mapNotNull { it.toFloatOrNull() }
                when (m.groupValues[1]) {
                    "translate" -> {
                        t[0] += nums.getOrElse(0) { 0f }
                        t[1] += nums.getOrElse(1) { 0f }
                    }
                    "scale" -> {
                        t[2] *= nums.getOrElse(0) { 1f }
                        t[3] *= nums.getOrElse(1) { nums.getOrElse(0) { 1f } }
                    }
                    "rotate" -> {
                        t[4] += nums.getOrElse(0) { 0f }
                        t[5] = nums.getOrElse(1) { 0f }
                        t[6] = nums.getOrElse(2) { 0f }
                    }
                }
            }
        return t
    }
    fun combineTransform(parent: FloatArray, child: FloatArray): FloatArray =
        floatArrayOf(
            parent[0] + child[0] * parent[2],
            parent[1] + child[1] * parent[3],
            parent[2] * child[2], parent[3] * child[3],
            parent[4] + child[4], child[5], child[6])

    data class Inherited(val fill: String?, val stroke: String?,
                         val opacity: Float, val transform: FloatArray)
    val shapes = mutableListOf<SvgShape>()
    // 线性扫描标签，维护 g 继承栈
    val tagRe = Regex("""<(/?)(g|path|circle|rect|ellipse|line|polyline|polygon)\b([^>]*?)(/?)>""")
    val stack = mutableListOf<Inherited>()
    for (m in tagRe.findAll(text)) {
        if (shapes.size > 500) return null
        val closing = m.groupValues[1] == "/"
        val tag = m.groupValues[2]
        val attrText = m.groupValues[3]
        val selfClose = m.groupValues[4] == "/"
        fun a(name: String) = attr(attrText, name)
        val style = a("style") ?: ""
        fun styleVal(k: String) = Regex("""$k\s*:\s*([^;]+)""")
            .find(style)?.groupValues?.get(1)?.trim()
        val parent = stack.lastOrNull()
        if (tag == "g") {
            if (closing) {
                if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
            } else if (!selfClose) {
                val own = parseTransform(a("transform"))
                stack.add(Inherited(
                    fill = a("fill") ?: styleVal("fill") ?: parent?.fill,
                    stroke = a("stroke") ?: styleVal("stroke") ?: parent?.stroke,
                    opacity = (a("opacity")?.toFloatOrNull() ?: 1f) *
                        (parent?.opacity ?: 1f),
                    transform = if (parent == null) own
                        else combineTransform(parent.transform, own)))
            }
            continue
        }
        if (closing) continue
        val fillRaw = a("fill") ?: styleVal("fill") ?: parent?.fill
        val strokeRaw = a("stroke") ?: styleVal("stroke") ?: parent?.stroke
        val fill = parseSvgColor(fillRaw)
        val fillNone = fillRaw?.trim()?.lowercase() == "none"
        val stroke = parseSvgColor(strokeRaw)
        val sw = (a("stroke-width") ?: styleVal("stroke-width"))
            ?.toFloatOrNull() ?: 1f
        val opacity = ((a("opacity")?.toFloatOrNull() ?: 1f) *
            (a("fill-opacity")?.toFloatOrNull() ?: 1f) *
            (parent?.opacity ?: 1f)).coerceIn(0f, 1f)
        val ownTransform = parseTransform(a("transform"))
        val transform = if (parent == null) ownTransform
            else combineTransform(parent.transform, ownTransform)
        fun f(k: String, d: Float = 0f) = a(k)?.toFloatOrNull() ?: d
        when (tag) {
            "path" -> {
                val d = a("d") ?: continue
                if (d.length > 100_000) continue
                val path = runCatching {
                    PathParser().parsePathString(d).toPath()
                }.getOrNull() ?: continue
                shapes.add(SvgShape(path, "path", fill = fill,
                    fillNone = fillNone, stroke = stroke, strokeWidth = sw,
                    opacity = opacity, transform = transform))
            }
            "circle" -> shapes.add(SvgShape(kind = "circle",
                nums = floatArrayOf(f("cx"), f("cy"), f("r")),
                fill = fill, fillNone = fillNone, stroke = stroke,
                strokeWidth = sw, opacity = opacity, transform = transform))
            "ellipse" -> shapes.add(SvgShape(kind = "ellipse",
                nums = floatArrayOf(f("cx"), f("cy"), f("rx"), f("ry")),
                fill = fill, fillNone = fillNone, stroke = stroke,
                strokeWidth = sw, opacity = opacity, transform = transform))
            "rect" -> shapes.add(SvgShape(kind = "rect",
                nums = floatArrayOf(f("x"), f("y"), f("width"), f("height"),
                    f("rx")),
                fill = fill, fillNone = fillNone, stroke = stroke,
                strokeWidth = sw, opacity = opacity, transform = transform))
            "line" -> shapes.add(SvgShape(kind = "line",
                nums = floatArrayOf(f("x1"), f("y1"), f("x2"), f("y2")),
                fill = fill, fillNone = true,
                stroke = stroke ?: fill, strokeWidth = sw,
                opacity = opacity, transform = transform))
            "polyline", "polygon" -> {
                val pts = (a("points") ?: "").trim()
                    .split(Regex("[\\s,]+")).mapNotNull { it.toFloatOrNull() }
                if (pts.size < 4 || pts.size > 4000) continue
                val path = Path().apply {
                    moveTo(pts[0], pts[1])
                    var i = 2
                    while (i + 1 < pts.size) { lineTo(pts[i], pts[i + 1]); i += 2 }
                    if (tag == "polygon") close()
                }
                shapes.add(SvgShape(path, "path", fill = fill,
                    fillNone = fillNone || tag == "polyline",
                    stroke = stroke, strokeWidth = sw,
                    opacity = opacity, transform = transform))
            }
        }
    }
    if (shapes.isEmpty()) return null
    return SvgIcon(vbX, vbY, vbW, vbH, shapes)
}

fun DrawScope.drawSvgIcon(svg: SvgIcon, tint: Color) {
    val scale = minOf(size.width / svg.vbW, size.height / svg.vbH)
    val dx = (size.width - svg.vbW * scale) / 2f - svg.vbX * scale
    val dy = (size.height - svg.vbH * scale) / 2f - svg.vbY * scale
    withTransform({
        translate(dx, dy)
        scale(scale, scale, Offset.Zero)
    }) {
        for (sh in svg.shapes) {
          withTransform({
            val t = sh.transform
            if (t[4] != 0f) rotate(t[4], Offset(t[5], t[6]))
            translate(t[0], t[1])
            scale(t[2], t[3], Offset.Zero)
          }) {
            val fillColor = (sh.fill ?: tint).copy(
                alpha = (sh.fill ?: tint).alpha * sh.opacity)
            when (sh.kind) {
                "path" -> sh.path?.let { p ->
                    if (!sh.fillNone) drawPath(p, fillColor, style = Fill)
                    if (sh.stroke != null) drawPath(p, sh.stroke,
                        style = Stroke(width = sh.strokeWidth))
                }
                "circle" -> {
                    if (!sh.fillNone) drawCircle(fillColor, sh.nums[2],
                        Offset(sh.nums[0], sh.nums[1]))
                    if (sh.stroke != null) drawCircle(sh.stroke, sh.nums[2],
                        Offset(sh.nums[0], sh.nums[1]),
                        style = Stroke(width = sh.strokeWidth))
                }
                "ellipse" -> {
                    val tl = Offset(sh.nums[0] - sh.nums[2], sh.nums[1] - sh.nums[3])
                    val sz = Size(sh.nums[2] * 2, sh.nums[3] * 2)
                    if (!sh.fillNone) drawOval(fillColor, tl, sz)
                    if (sh.stroke != null) drawOval(sh.stroke, tl, sz,
                        style = Stroke(width = sh.strokeWidth))
                }
                "rect" -> {
                    val tl = Offset(sh.nums[0], sh.nums[1])
                    val sz = Size(sh.nums[2], sh.nums[3])
                    val cr = CornerRadius(sh.nums[4], sh.nums[4])
                    if (!sh.fillNone) drawRoundRect(fillColor, tl, sz, cr)
                    if (sh.stroke != null) drawRoundRect(sh.stroke, tl, sz, cr,
                        style = Stroke(width = sh.strokeWidth))
                }
                "line" -> drawLine(
                    (sh.stroke ?: fillColor).copy(alpha = sh.opacity),
                    Offset(sh.nums[0], sh.nums[1]),
                    Offset(sh.nums[2], sh.nums[3]),
                    strokeWidth = sh.strokeWidth)
            }
          }
        }
    }
}

/**
 * 处理上传的分类图标，返回存入保险箱的图标串（img:/svg: + Base64）。
 * 位图缩放压缩到约 128px；SVG 校验基本元素，复杂 SVG 报错建议转 PNG。
 */
fun processIconUpload(ctx: Context, uri: Uri): String {
    val bytes = ctx.contentResolver.openInputStream(uri)?.use {
        LimitedIO.readLimited(it, LimitedIO.MAX_ICON_BYTES, "图标文件")
    } ?: error("读取文件失败")
    val mime = ctx.contentResolver.getType(uri) ?: ""
    val head = String(bytes.copyOf(minOf(bytes.size, 2048)), Charsets.UTF_8)
    val isSvg = mime.contains("svg") || head.contains("<svg")
    if (isSvg) {
        if (bytes.size > 64 * 1024) error("SVG 文件太大（超过 64KB），请简化或转 PNG 上传")
        val text = String(bytes, Charsets.UTF_8)
        val unsupported = listOf(
            "<image" to "内嵌图片", "<filter" to "滤镜",
            "<linearGradient" to "渐变", "<radialGradient" to "渐变",
            "<use" to "引用元素", "<text" to "文字元素",
            "<mask" to "遮罩", "<pattern" to "图案填充",
            "<foreignObject" to "外部对象", "<animate" to "动画",
            "<script" to "脚本"
        ).filter { text.contains(it.first) }.map { it.second }.distinct()
        if (unsupported.isNotEmpty()) {
            error("这个 SVG 含暂不支持的${unsupported.joinToString("、")}，" +
                "请简化或转成 PNG 再上传")
        }
        if (parseSvgText(text) == null) {
            error("没能解析这个 SVG 的图形（可能没有 path/circle 等基本元素），" +
                "请转成 PNG 再上传")
        }
        return "svg:" + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
    // 位图：采样解码 -> 居中裁方 -> 缩到 128 -> WebP 压缩
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0)
        error("无法识别这张图片，支持 PNG/JPG/WebP/SVG")
    // 按最长边采样：超宽/超高图也不会整图解码爆内存
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 256) {
        sample *= 2
    }
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample })
        ?: error("图片解码失败")
    val side = minOf(decoded.width, decoded.height)
    val cropped = Bitmap.createBitmap(decoded,
        (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
    for ((px, quality) in listOf(128 to 85, 96 to 75, 64 to 70)) {
        val scaled = Bitmap.createScaledBitmap(cropped, px, px, true)
        val out = java.io.ByteArrayOutputStream()
        val format = if (android.os.Build.VERSION.SDK_INT >= 30)
            Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        scaled.compress(format, quality, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        if (b64.length <= 90_000) return "img:$b64"
    }
    error("图片压缩后仍太大，请换一张更简单的")
}

/** 分类 emoji 图标库（分组，共 150+） */
val categoryEmojiGroups: List<Pair<String, List<String>>> = listOf(
    "常用" to listOf("🏷️","⭐","❤️","🔥","✨","📌","🔖","💡","🎯","✅","🗂️","📁","🧩","🎁","💎","👑","🚀","🌈"),
    "社交" to listOf("👥","💬","📱","📧","✉️","📞","🎤","📸","🎥","👋","🤝","💌","🗣️","👤","🧑‍🤝‍🧑","📲","🔔","💭"),
    "金融" to listOf("🏦","💳","💰","💵","🪙","📈","📊","🧾","💹","🏧","💸","🤑","👛","💼","⚖️","🔢","💱","🛡️"),
    "购物" to listOf("🛍️","🛒","🏬","👗","👟","⌚","💄","🧴","🍔","☕","🍰","🥤","🍎","🥦","🧺","🎀","🏷️","📦"),
    "工作" to listOf("💼","💻","🖥️","⌨️","🖱️","📄","📋","🗓️","⏰","📎","✏️","🖊️","📐","🧑‍💼","🏢","📇","🗄️","🔧"),
    "娱乐" to listOf("🎮","🎬","🎵","🎧","📺","🍿","🎲","🃏","⚽","🏀","🎾","🏸","🎤","🎸","📚","🎨","🧸","🎢"),
    "生活" to listOf("🏠","🛋️","🍳","🧹","🚿","🛏️","🌿","🐱","🐶","👶","👨‍👩‍👧","💊","🏥","🦷","👓","🔑","🚪","💡"),
    "出行" to listOf("✈️","🚗","🚕","🚌","🚄","🚲","🛵","⛽","🗺️","🧳","🏨","🎫","⛺","🏖️","🛳️","🚁","📍","🧭"),
    "学习" to listOf("🎓","📚","✏️","📝","🔬","🧪","🌍","🗣️","💻","🎒","📖","🧮","🔭","🎼","🏫","📐","🖍️","💡"),
    "安全" to listOf("🔐","🔒","🛡️","🗝️","👁️","🧬","📷","🚨","⚠️","🔏","🪪","📇","✍️","🔑","🧾","✅","🕵️","🏰")
)

val categoryColorChoices = listOf(
    0xFF2F7CF6, 0xFF3DD68C, 0xFFFFB74D, 0xFF8B7CF6,
    0xFFFF6B9D, 0xFF14B8C4, 0xFFF0506E, 0xFF9A9AA3,
    0xFF00B4A6, 0xFFE07A5F, 0xFFC9A84C, 0xFF7FB069,
    0xFF5B8DEF, 0xFFB565D8, 0xFFFF8A5B, 0xFF4ECDC4
)

fun formatDate(millis: Long): String =
    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA)
        .format(java.util.Date(millis))

/** 过期徽标：临期橙 / 已过期红，显示剩余天数 */
@Composable
fun ExpiryBadge(rec: VaultRecord) {
    val state = rec.expiryState()
    if (state == ExpiryState.NONE || state == ExpiryState.OK) return
    val days = rec.daysLeft() ?: return
    val warn = warnOrangeFor(MaterialTheme.colorScheme.background)
    val (bg, fg, text) = if (state == ExpiryState.EXPIRED) {
        Triple(MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
            MaterialTheme.colorScheme.error,
            if (days < 0) "已过期 ${-days} 天" else "已过期")
    } else {
        Triple(warn.copy(alpha = 0.18f), warn, when (days) {
            0L -> "今天到期"
            1L -> "明天到期"
            else -> "$days 天后过期"
        })
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Schedule, null, Modifier.size(12.dp), tint = fg)
        Spacer(Modifier.width(4.dp))
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun HomePage(data: VaultData, version: Int = 0, onAddRecord: () -> Unit, onScanTotp: () -> Unit,
             onLock: () -> Unit,
             onOpenGenerator: () -> Unit, onOpenSecurity: () -> Unit,
             onRecordClick: (VaultRecord) -> Unit,
             onCategoryClick: (String?) -> Unit,
             onOpenVault: () -> Unit,
             onOpenData: () -> Unit,
             onUsed: (VaultRecord) -> Unit) {
    val ctx = LocalContext.current
    val totpCount = data.totps.size + data.activeRecords.count { it.hasTotp() }
    val favCount = data.activeRecords.count { it.favorite }
    val recentKey = data.activeRecords.maxOfOrNull { maxOf(it.lastUsedAt, it.updatedAt) } ?: 0L
    // 收藏与最近使用分开两区：收藏不再霸榜最近使用（63）
    val favorites = remember(version, recentKey) {
        data.activeRecords.filter { it.favorite }
            .sortedByDescending { maxOf(it.lastUsedAt, it.updatedAt) }.take(6)
    }
    val recent = remember(version, recentKey) {
        data.activeRecords.filter { it.lastUsedAt > 0 && !it.favorite }
            .sortedByDescending { it.lastUsedAt }.take(6)
    }
    val categoryCounts = remember(version) {
        data.activeRecords.groupingBy { it.categoryId }.eachCount()
    }
    // 临期 / 已过期汇总
    val expiring = remember(version, recentKey) {
        data.activeRecords.filter {
            val st = it.expiryState()
            st == ExpiryState.EXPIRING || st == ExpiryState.EXPIRED
        }.sortedBy { it.expiresAt }
    }
    val weakCount = remember(version) {
        data.activeRecords.count { rec ->
            rec.passwordValues().any { PasswordGen.strength(it) <= 1 }
        }
    }
    // 与安全检查同口径：按记录数计（同一记录内重复不算跨记录复用）
    val reusedCount = remember(version) {
        val byPassword = mutableMapOf<String, MutableSet<String>>()
        data.activeRecords.forEach { rec ->
            rec.passwordValues().forEach { pw ->
                byPassword.getOrPut(pw) { mutableSetOf() }.add(rec.id)
            }
        }
        byPassword.values.filter { it.size > 1 }.flatMap { it }.distinct().size
    }
    val uncategorized = data.activeRecords.count { it.categoryId.isBlank() }
    var backupDismissed by remember { mutableStateOf(false) }
    val showBackupReminder = !backupDismissed && data.records.isNotEmpty() &&
        BackupReminder.shouldRemind(ctx.lastBackupAt, ctx.backupRemindDismissedAt)

    val homeListState = rememberLazyListState(
        NavRestore.homeScrollIndex, NavRestore.homeScrollOffset)
    LaunchedEffect(homeListState) {
        snapshotFlow {
            homeListState.firstVisibleItemIndex to
                homeListState.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            if (Session.unlocked) {
                NavRestore.homeScrollIndex = index
                NavRestore.homeScrollOffset = offset
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = homeListState,
            contentPadding = PaddingValues(
                start = 18.dp, end = 18.dp, top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("密匣", fontSize = 34.sp, fontWeight = FontWeight.Bold)
            }
            // 状态卡（右上角立刻锁定；添加入口在下方快捷工具第一格）
            // 纯色干净卡面，不用渐变
            // 灰色主题色下会晕成发脏的灰雾（用户截图反馈）。主题色
            // 只出现在小面积图标底上，色相与对比受控，数字靠字重分层。
            // 压平：不加边框、阴影归零，与下方分类/快捷工具卡同一
            // 层级语言；此前独一份 1dp 边框+默认阴影在深色下显厚重
            // 立体（用户 v1.3.0 实测）。
            item {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme
                                        .primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Shield, null,
                                    tint = MaterialTheme.colorScheme
                                        .onPrimaryContainer,
                                    modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("密码库状态", fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(10.dp))
                            StatusPill("已解锁")
                            Spacer(Modifier.weight(1f))
                            // 立刻锁定：胶囊带「锁定」小字，裸锁易被看成
                            // 状态指示而非按钮（审计）
                            Row(
                                Modifier.height(40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme
                                        .surfaceVariant.copy(alpha = 0.55f))
                                    .pressClickable { onLock() }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Lock, null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("锁定", fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, softWrap = false)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant
                                .copy(alpha = 0.55f))
                        Spacer(Modifier.height(16.dp))
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text("${data.activeRecords.size}", fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface)
                                Text("账号记录", fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("$totpCount", fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface)
                                Text("验证码", fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("$favCount", fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface)
                                Text("收藏", fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            // 首次使用三步引导（有数据后消失）
            if (data.activeRecords.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text("三步开始使用", fontSize = 17.sp,
                                fontWeight = FontWeight.Bold)
                            listOf(
                                "1" to ("添加记录" to "把账号、密码、链接、二次验证存进来"),
                                "2" to ("分好类" to "社交、金融、购物……以后找起来不乱"),
                                "3" to ("加密备份" to "定期导出加密备份并记住主密码；主密码忘记后备份也无法打开")
                            ).forEach { (num, pair) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.size(34.dp).clip(CircleShape)
                                            .background(MaterialTheme.colorScheme
                                                .primary.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(num, fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(pair.first, fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp)
                                        Text(pair.second, fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant)
                                    }
                                }
                            }
                            Button(
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                onClick = onAddRecord
                            ) { Text("添加第一条记录", fontSize = 15.sp) }
                        }
                    }
                }
            }
            // 备份提醒（超过 30 天未备份，可关闭本次）
            if (showBackupReminder) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Backup, null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("该备份了", fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp)
                                Text("超过 30 天没有导出备份或 WebDAV 备份，" +
                                    "建议现在备份一份",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                            }
                            TextButton(onClick = onOpenData) { Text("去备份") }
                            Spacer(Modifier.width(4.dp))
                            IconButton(onClick = {
                                ctx.backupRemindDismissedAt =
                                    System.currentTimeMillis()
                                backupDismissed = true
                                toast(ctx, "已关闭，7 天后再提醒备份")
                            }) {
                                Icon(Icons.Filled.Close, "关闭提醒",
                                    tint = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            // 过期提醒卡（有临期/已过期才出现）
            if (expiring.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Schedule, null,
                                        tint = warnOrangeFor(MaterialTheme.colorScheme.background),
                                    modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("过期提醒", fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f))
                                Text("${expiring.size} 条", fontSize = 13.sp,
                                    color = warnOrangeFor(MaterialTheme.colorScheme.background),
                                    fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(6.dp))
                            expiring.take(4).forEach { rec ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .pressClickable(haptic = false, scaleDown = 0.99f) {
                                            onRecordClick(rec) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Avatar(rec.title)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(rec.title, fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        Text("到期 ${formatDate(rec.expiresAt)}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant)
                                    }
                                    ExpiryBadge(rec)
                                }
                            }
                            if (expiring.size > 4) {
                                Text("还有 ${expiring.size - 4} 条…",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            // 分类横滑宫格
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("分类", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = onOpenVault) {
                        Text("全部记录")
                        Icon(Icons.Filled.ChevronRight, null, Modifier.size(17.dp))
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(data.categories, key = { it.id }) { cat ->
                        val count = categoryCounts[cat.id] ?: 0
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.width(104.dp)
                                .pressClickable(shape = RoundedCornerShape(24.dp)) {
                                    onCategoryClick(cat.id) }
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Box(
                                    Modifier.size(38.dp).clip(CircleShape)
                                        .background(Color(cat.colorArgb)
                                            .copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CategoryIconText(cat.icon, Color(cat.colorArgb))
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(cat.name, fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text("$count 条", fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (uncategorized > 0) {
                        item(key = "uncat") {
                            Card(
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.width(104.dp)
                                    .pressClickable(shape = RoundedCornerShape(24.dp)) {
                                        onCategoryClick("") }
                            ) {
                                Column(Modifier.padding(14.dp)) {
                                    Box(
                                        Modifier.size(38.dp).clip(CircleShape)
                                            .background(MaterialTheme.colorScheme
                                                .surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.LabelOff, "未分类",
                                            tint = MaterialTheme.colorScheme
                                                .onSurfaceVariant,
                                            modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text("未分类", fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("$uncategorized 条", fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            // 快捷工具四宫格（添加记录为第一格，首页不再放悬浮加号）
            item {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text("快捷工具", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickAction(Icons.Filled.Add, "添加记录",
                                Modifier.weight(1f), onAddRecord)
                            QuickAction(Icons.Filled.QrCodeScanner, "扫码验证",
                                Modifier.weight(1f), onScanTotp)
                            QuickAction(Icons.Filled.Password, "生成器",
                                Modifier.weight(1f), onOpenGenerator)
                            QuickAction(Icons.Filled.Security, "安全检查",
                                Modifier.weight(1f), onOpenSecurity)
                        }
                    }
                }
            }
            // 安全提醒条（有弱/重复密码时才出现）
            if (weakCount + reusedCount > 0) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                            .pressClickable(shape = RoundedCornerShape(24.dp),
                                scaleDown = 0.985f) { onOpenSecurity() }
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, null,
                                tint = warnOrangeFor(MaterialTheme.colorScheme.background), modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("安全提醒", fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp)
                                Text(
                                    listOfNotNull(
                                        if (weakCount > 0) "$weakCount 条弱密码" else null,
                                        if (reusedCount > 0) "$reusedCount 条重复密码" else null
                                    ).joinToString(" · ") + "，点此查看",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Filled.ChevronRight, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            // 收藏区与最近使用区（口径分开，复制后最近区立即刷新）
            if (data.activeRecords.isEmpty()) {
                item {
                    Text("收藏与最近使用", fontSize = 17.sp,
                        fontWeight = FontWeight.Bold)
                }
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.padding(26.dp).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Outlined.Lock, null, Modifier.size(44.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(10.dp))
                            Text("暂无记录", fontWeight = FontWeight.SemiBold)
                            Text("点上方快捷工具「添加记录」存第一条账号密码",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (favorites.isNotEmpty()) {
                item {
                    Text("收藏", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                itemsIndexed(favorites, key = { _, it -> "fav-" + it.id }) {
                        index, rec ->
                    RecordCard(rec, data, index = index,
                        compact = ctx.listDensity == 0,
                        modifier = Modifier.animateItem(
                                    fadeInSpec = Motion.fadeSpring,
                                    fadeOutSpec = Motion.fadeSpring),
                        onClick = { onRecordClick(rec) },
                        onCopy = { field ->
                            copySensitive(ctx, field.displayLabel(), field.value,
                                ClipboardSensitivePolicy.isSecretField(field))
                            onUsed(rec)
                        })
                }
            }
            if (recent.isNotEmpty()) {
                item {
                    Text("最近使用", fontSize = 17.sp,
                        fontWeight = FontWeight.Bold)
                }
                itemsIndexed(recent, key = { _, it -> "recent-" + it.id }) {
                        index, rec ->
                    RecordCard(rec, data, index = index,
                        compact = ctx.listDensity == 0,
                        modifier = Modifier.animateItem(
                                    fadeInSpec = Motion.fadeSpring,
                                    fadeOutSpec = Motion.fadeSpring),
                        onClick = { onRecordClick(rec) },
                        onCopy = { field ->
                            copySensitive(ctx, field.displayLabel(), field.value,
                                ClipboardSensitivePolicy.isSecretField(field))
                            onUsed(rec)
                        })
                }
            } else if (data.activeRecords.isNotEmpty() && favorites.isEmpty()) {
                item {
                    Text("最近使用", fontSize = 17.sp,
                        fontWeight = FontWeight.Bold)
                }
                item {
                    Text("复制任意账号或密码后，这里会显示最近用过的记录",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun QuickAction(icon: ImageVector, label: String, modifier: Modifier = Modifier,
                onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pressClickable { onClick() }
            .padding(vertical = 14.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(25.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
fun PageHeader(title: String, subtitle: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        // 页头与搜索/分类/列表卡片同一 18dp 边距网格，上下严格对齐
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        actions()
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun VaultPage(data: VaultData, version: Int = 0, filter: String?,
              query: String = "",
              onQueryChange: (String) -> Unit = {},
              includeSecret: Boolean = false,
              onIncludeSecretChange: (Boolean) -> Unit = {},
              listState: androidx.compose.foundation.lazy.LazyListState =
                  rememberLazyListState(),
              onFilterChange: (String?) -> Unit,
              onAddRecord: () -> Unit,
              onRecordClick: (VaultRecord) -> Unit,
              onUsed: (VaultRecord) -> Unit,
              onArchiveBatch: (List<String>, Boolean) -> Unit = { _, _ -> },
              onDeleteBatch: (List<String>) -> Unit = {}) {
    val ctx = LocalContext.current
    var sort by remember {
        mutableStateOf(RecordSort.values()
            .getOrElse(ctx.vaultSortOrdinal) { RecordSort.RECENT })
    }

    // 搜索防抖：停顿 180ms 才过滤，逐字输入不反复全量扫描/打断浏览（64/84）
    var debouncedQuery by remember { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (query.isBlank()) debouncedQuery = query
        else {
            delay(180)
            debouncedQuery = query
        }
    }
    // 搜索索引缓存：每条记录的可搜文本只随数据版本重建，
    // 过滤时只做 contains，不再逐字扫全部字段+算拼音
    val searchIndex = remember(version, includeSecret) {
        data.records.associate { rec ->
            rec.id to buildString {
                append(rec.title.lowercase()); append('\n')
                append(data.categoryName(rec.categoryId).lowercase())
                append('\n')
                append(pinyinInitials(data.categoryName(rec.categoryId)))
                append('\n'); append(pinyinInitials(rec.title))
                rec.fields.forEach { f ->
                    // 默认标签（账号/密码…）不索引，搜它会命中全部；
                    // 只索引用户自定义标签
                    if (f.label.isNotBlank() &&
                        f.label != FieldTypes.defaultLabel(f.type)) {
                        append('\n'); append(f.label.lowercase())
                    }
                    if (includeSecret || !rec.isSecretField(f)) {
                        append('\n'); append(f.value.lowercase())
                    }
                }
            }
        }
    }
    // 多选模式（批量归档/删除）：只由长按记录进入（用户实测）；
    // 正常状态页头不摆「多选」按钮，进多选后才出现操作栏/完成
    var selecting by remember { mutableStateOf(NavRestore.vaultSelecting) }
    val selectedIds = remember {
        mutableStateListOf<String>().apply {
            addAll(NavRestore.vaultSelectedIds.filter { id ->
                data.records.any { it.id == id } })
        }
    }
    SideEffect {
        if (Session.unlocked) {
            NavRestore.vaultSelecting = selecting
            NavRestore.vaultSelectedIds = selectedIds.toList()
        }
    }
    fun exitSelecting() { selecting = false; selectedIds.clear() }
    BackHandler(enabled = selecting) { exitSelecting() }
    val archivedCount = data.archivedRecords.size
    val filtered = remember(debouncedQuery, filter, sort, version, searchIndex) {
        val byCategory = when (filter) {
            null -> data.activeRecords
            "fav" -> data.activeRecords.filter { it.favorite }
            // 归档分区：只在这里看得到归档记录，搜索也只搜分区内
            "archived" -> data.archivedRecords
            else -> data.activeRecords.filter { it.categoryId == filter }
        }
        val q = debouncedQuery.trim().lowercase()
        val searched = if (q.isEmpty()) byCategory else byCategory.filter { rec ->
            val index = searchIndex[rec.id] ?: return@filter false
            q.split(Regex("\\s+")).all { index.contains(it) }
        }
        // 搜索时按相关度分档（标题完全/前缀 > 标题包含/拼音 >
        // 分类 > 字段），同档保持用户排序；不搜索完全不变
        SearchRelevance.sortResults(searched, debouncedQuery, sort,
            nameKey = { pinyinInitials(it.title) + it.title.lowercase() },
            categoryName = { data.categoryName(it.categoryId) },
            titlePinyin = { pinyinInitials(it.title) },
            categoryPinyin = {
                pinyinInitials(data.categoryName(it.categoryId)) },
            includeSecretValues = includeSecret)
    }
    // 名称排序 + 全部 + 未搜索时按首字母/拼音首字母分组
    val grouped = remember(filtered, filter, debouncedQuery, sort) {
        if (filter == null && debouncedQuery.isBlank() && sort == RecordSort.NAME)
            filtered.groupBy { groupKey(it.title) }
                .toSortedMap(compareBy<String> { it == "#" }.thenBy { it })
        else null
    }
    val uncategorized = data.activeRecords.count { it.categoryId.isBlank() }
    // 正按已删除分类过滤时自动回「全部」，避免空列表且无选中胶囊
    LaunchedEffect(filter, data.categories.size) {
        if (filter != null && filter != "fav" && filter != "archived" &&
            filter.isNotEmpty() &&
            data.categoryById(filter) == null) onFilterChange(null)
    }
    // 排序/分类切换动效：放弃逐项 placement 位移（多次调校仍割裂），
    // 改为与导航切页同款——整表按 sort+filter 重新组合，可见卡片
    // 交错淡入上滑（entrance），瞬时回顶部。用户已验证切页入场好看。
    // 切换排序/分类/搜索后滚回顶部，不停在列表中间或底部。
    // 用瞬时定位而非 animateScrollToItem：从底部长距离动画滚动会逐项
    // 组合渲染中间所有卡片，是名称排序明显卡顿的主因。
    var sortFilterFirstRun by remember { mutableStateOf(true) }
    LaunchedEffect(sort, filter) {
        // 首次组合（切 tab 回来）不回顶，保留滚动位置（审计）
        if (sortFilterFirstRun) { sortFilterFirstRun = false; return@LaunchedEffect }
        if (listState.firstVisibleItemIndex > 0 ||
            listState.firstVisibleItemScrollOffset > 0)
            listState.scrollToItem(0)
    }
    // 搜索只在防抖后的结果变化时回顶一次，不再逐字打断浏览位置
    var lastDebouncedQuery by remember { mutableStateOf(debouncedQuery) }
    LaunchedEffect(debouncedQuery) {
        if (debouncedQuery != lastDebouncedQuery) {
            lastDebouncedQuery = debouncedQuery
            if (listState.firstVisibleItemIndex > 0 ||
                listState.firstVisibleItemScrollOffset > 0)
                listState.scrollToItem(0)
        }
    }

    // 键盘弹起时收起页头/分类/FAB，搜索框+筛选按钮吸顶，
    // 结果整屏可见可滚动（v1.1.0/v1.2.0 真机反馈；检测见
    // rememberKeyboardVisible，旧 IME inset 判定恒为 0 从未生效）
    val imeVisible = rememberKeyboardVisible()
    // 筛选面板（方案一）：排序与含保密字段收进底部面板，顶部只留
    // 搜索+筛选按钮、分类一行，不再三行胶囊堆叠
    var showFilterSheet by remember {
        mutableStateOf(NavRestore.vaultFilterSheetOpen) }
    SideEffect {
        if (Session.unlocked) NavRestore.vaultFilterSheetOpen = showFilterSheet
    }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var confirmBatchArchive by remember { mutableStateOf(false) }
    // 排序是个人偏好、不是异常状态：不挂生效指示（真机反馈红点别扭，
    // 像强制默认排序）。只有「含保密字段搜索」这种临时状态给轻量提示。
    val secretSearchActive = includeSecret
    Box(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = !imeVisible,
                enter = expandVertically(Motion.expand) + fadeIn(Motion.fadeSpring),
                exit = shrinkVertically(Motion.shrink) + fadeOut(Motion.fadeSpring)
            ) {
                PageHeader("密码库",
                    "共 ${data.activeRecords.size} 条" +
                        if (archivedCount > 0) " · 归档 $archivedCount 条"
                        else "") {
                    // 正常状态不显示多选按钮（用户：长按触发了才显示）；
                    // 多选态页头只留「完成」出口，批量操作在底部操作栏
                    AnimatedVisibility(
                        visible = selecting,
                        enter = fadeIn(Motion.fadeSpring) +
                            slideInHorizontally(Motion.slideSpring) { it / 2 },
                        exit = fadeOut(Motion.fadeSpring) +
                            slideOutHorizontally(Motion.slideOutSpring) { it / 2 }
                    ) {
                        Row(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary)
                                .semantics { selected = true }
                                .pressClickable(scaleDown = 0.94f,
                                    role = Role.Button) { exitSelecting() }
                                .heightIn(min = 40.dp)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.CheckCircle, null,
                                Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(5.dp))
                            Text("完成",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (imeVisible) Spacer(Modifier.height(12.dp))
            val keyboardController = LocalSoftwareKeyboardController.current
            val focusManager = LocalFocusManager.current
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            OutlinedTextField(
                value = query, onValueChange = {
                    Session.noteInteraction()
                    if (selecting) exitSelecting()
                    onQueryChange(it) },
                // 占位短文案单行省略：长占位换行会把框撑成两行高（真机反馈）
                placeholder = { Text("搜索标题、账号或拼音首字母", maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    }),
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, "清空搜索")
                        }
                    }
                } else null,
                singleLine = true, shape = RoundedCornerShape(50),
                colors = fieldColors(),
                modifier = Modifier.weight(1f).height(52.dp)
            )
            Spacer(Modifier.width(10.dp))
            // 筛选按钮：与搜索框同高。排序选择不触发任何指示；
            // 含保密字段搜索开启时底色轻变 + 主题色小点（不用红色，
            // 红点像报错/未读，排序偏好更不该被标成异常）
            val filterBg by animateColorAsState(
                if (secretSearchActive)
                    MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
                Motion.colorSpring, label = "filterBtnBg")
            val filterFg by animateColorAsState(
                if (secretSearchActive)
                    MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                Motion.colorSpring, label = "filterBtnFg")
            Row(
                Modifier.height(52.dp).clip(RoundedCornerShape(50))
                    .background(filterBg)
                    .semantics {
                        contentDescription =
                            if (secretSearchActive) "筛选，含保密字段搜索已开启"
                            else "筛选"
                    }
                    .pressClickable(scaleDown = 0.92f, role = Role.Button) {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        showFilterSheet = true
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(14.dp))
                Icon(Icons.Filled.Tune, null, Modifier.size(20.dp),
                    tint = filterFg)
                Spacer(Modifier.width(4.dp))
                // 带「筛选」小字：裸滑杆图标看不出里面有排序（审计）
                Text("筛选", color = filterFg, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false)
                if (secretSearchActive) {
                    Spacer(Modifier.width(5.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary))
                }
                Spacer(Modifier.width(14.dp))
            }
            }
            AnimatedVisibility(
                visible = !imeVisible,
                enter = expandVertically(Motion.expand) + fadeIn(Motion.fadeSpring),
                exit = shrinkVertically(Motion.shrink) + fadeOut(Motion.fadeSpring)
            ) {
            Column {
            // 分类行：全部/收藏固定露出不横滑，其余分类横滑；
            // 胶囊统一紧凑高度，不再一排高矮长短乱糟糟
            Row(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryChip("全部", null, filter == null, compact = true) {
                    exitSelecting(); onFilterChange(null)
                }
                Spacer(Modifier.width(8.dp))
                CategoryChip("收藏", null, filter == "fav", compact = true) {
                    exitSelecting(); onFilterChange("fav")
                }
                LazyRow(
                    // 横滑区右端收在 18dp 边距内裁切，与搜索行/卡片
                    // 右边缘对齐，不出血到屏幕边缘像没对齐
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 8.dp, end = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(data.categories, key = { it.id }) { cat ->
                        CategoryChip(cat.name, Color(cat.colorArgb),
                            filter == cat.id, compact = true) {
                            exitSelecting(); onFilterChange(cat.id)
                        }
                    }
                    if (uncategorized > 0 || filter == "") {
                        item(key = "uncat") {
                            CategoryChip("未分类", null, filter == "",
                                compact = true) {
                                exitSelecting(); onFilterChange("")
                            }
                        }
                    }
                    if (archivedCount > 0 || filter == "archived") {
                        item(key = "archived") {
                            CategoryChip("归档 $archivedCount", null,
                                filter == "archived", compact = true) {
                                exitSelecting(); onFilterChange("archived") }
                        }
                    }
                }
            }
            }
            }
            val compact = ctx.listDensity == 0
            if (filtered.isEmpty()) {
                EmptyHint(
                    Icons.Outlined.Lock,
                    when {
                        query.isNotBlank() -> "没有匹配的记录"
                        filter == "archived" -> "归档是空的"
                        filter == "fav" -> "暂无收藏"
                        filter != null -> "这个分类暂无记录"
                        else -> "暂无记录"
                    },
                    when {
                        query.isNotBlank() && filter != null ->
                            "当前分区内没有，点「全部」搜全部记录"
                        query.isNotBlank() -> "换个关键词试试"
                        filter == "archived" ->
                            "不常用的记录可在详情里归档冷藏"
                        filter == "fav" -> "在记录详情里点星标即可收藏"
                        filter != null -> "编辑记录时可选择分类"
                        else -> "点右下角 + 添加第一条账号密码"
                    },
                    topPadding = if (imeVisible) 24.dp else 70.dp)
            } else {
              key(sort, filter) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 18.dp, end = 18.dp, top = 4.dp,
                        bottom = if (imeVisible) 16.dp else 96.dp),
                    verticalArrangement = Arrangement.spacedBy(
                        if (compact) 8.dp else 10.dp)
                ) {
                    if (grouped != null) {
                        var entranceBase = 0
                        grouped.forEach { (letter, records) ->
                            stickyHeader(key = "h-$letter", contentType = "header") {
                                Text(
                                    letter, fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth()
                                        .background(
                                            MaterialTheme.colorScheme.background
                                                .copy(alpha = 0.92f))
                                        .padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                                )
                            }
                            val base = entranceBase
                            entranceBase += records.size
                            itemsIndexed(records, key = { _, it -> it.id },
                                contentType = { _, _ -> "record" }) { index, rec ->
                                RecordCard(rec, data,
                                    // 全局序号：多组不再各自重播入场动画
                                    index = base + index,
                                    highlight = debouncedQuery, compact = compact,
                                    onClick = {
                                        if (selecting) {
                                            if (rec.id in selectedIds)
                                                selectedIds.remove(rec.id)
                                            else selectedIds.add(rec.id)
                                        } else onRecordClick(rec)
                                    },
                                    selected = if (selecting)
                                        rec.id in selectedIds else null,
                                    onCopy = { field ->
                                        copySensitive(ctx, field.displayLabel(), field.value,
                                ClipboardSensitivePolicy.isSecretField(field))
                                        onUsed(rec)
                                    },
                                    onLongClick = {
                                        if (!selecting) {
                                            selecting = true
                                            if (rec.id !in selectedIds)
                                                selectedIds.add(rec.id)
                                        }
                                    })
                            }
                        }
                    } else {
                        itemsIndexed(filtered, key = { _, it -> it.id },
                            contentType = { _, _ -> "record" }) { index, rec ->
                            RecordCard(rec, data,
                                // 搜索结果不播入场，避免逐字闪烁
                                index = if (debouncedQuery.isBlank()) index
                                    else -1,
                                highlight = debouncedQuery, compact = compact,
                                onClick = {
                                    if (selecting) {
                                        if (rec.id in selectedIds)
                                            selectedIds.remove(rec.id)
                                        else selectedIds.add(rec.id)
                                    } else onRecordClick(rec)
                                },
                                selected = if (selecting)
                                    rec.id in selectedIds else null,
                                onCopy = { field ->
                                    copySensitive(ctx, field.displayLabel(), field.value,
                                ClipboardSensitivePolicy.isSecretField(field))
                                    onUsed(rec)
                                },
                                onLongClick = {
                                    if (!selecting) {
                                        selecting = true
                                        if (rec.id !in selectedIds)
                                            selectedIds.add(rec.id)
                                    }
                                })
                        }
                    }
                }
              }
            }
        }
        if (selecting) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shadowElevation = 10.dp,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .navigationBarsPadding()
            ) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("已选 ${selectedIds.size}", fontSize = 13.sp, maxLines = 1, softWrap = false,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp))
                    TextButton(onClick = {
                        selectedIds.clear()
                        selectedIds.addAll(filtered.map { it.id })
                    }) { Text("全选") }
                    TextButton(
                        enabled = selectedIds.isNotEmpty(),
                        onClick = {
                            // 批量归档与全选相邻：多条时先确认，防整库误归档
                            if (selectedIds.size > 1)
                                confirmBatchArchive = true
                            else {
                                onArchiveBatch(selectedIds.toList(),
                                    filter != "archived")
                                exitSelecting()
                            }
                        }) {
                        Icon(if (filter == "archived")
                            Icons.Filled.Unarchive else Icons.Filled.Archive,
                            null, Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (filter == "archived") "取消归档" else "归档")
                    }
                    TextButton(
                        enabled = selectedIds.isNotEmpty(),
                        onClick = { confirmBatchDelete = true }) {
                        Text("删除",
                            color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        if (confirmBatchDelete) {
            AlertDialog(
                onDismissRequest = { confirmBatchDelete = false },
                title = { Text("删除所选 ${selectedIds.size} 条记录？") },
                text = { Text("将移入回收站，30 天内可恢复。") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmBatchDelete = false
                        onDeleteBatch(selectedIds.toList())
                        exitSelecting()
                    }) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmBatchDelete = false }) {
                        Text("取消")
                    }
                })
        }
        if (confirmBatchArchive) {
            AlertDialog(
                onDismissRequest = { confirmBatchArchive = false },
                title = { Text(if (filter == "archived")
                    "取消归档所选 ${selectedIds.size} 条记录？"
                    else "归档所选 ${selectedIds.size} 条记录？") },
                text = { Text(if (filter == "archived")
                    "将回到密码库列表。" else
                    "归档后不在列表与搜索中显示，可在「归档」分区恢复。") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmBatchArchive = false
                        onArchiveBatch(selectedIds.toList(),
                            filter != "archived")
                        exitSelecting()
                    }) { Text(if (filter == "archived") "取消归档" else "归档") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmBatchArchive = false }) {
                        Text("取消")
                    }
                })
        }
        AnimatedVisibility(
            visible = !imeVisible && !selecting,
            enter = fadeIn(Motion.fadeSpring) +
                slideInVertically(Motion.sheet) { it / 2 },
            exit = fadeOut(Motion.fadeSpring) +
                slideOutVertically(Motion.sheetOut) { it / 2 },
            modifier = Modifier.align(Alignment.BottomEnd)
        ) {
            PressFab(Icons.Filled.Add, "添加记录",
                Modifier.padding(end = 20.dp, bottom = 20.dp)) { onAddRecord() }
        }
        if (showFilterSheet) {
            ModalBottomSheet(
                onDismissRequest = { showFilterSheet = false },
                sheetState = rememberModalBottomSheetState(),
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(bottom = 28.dp)
                        .navigationBarsPadding()
                ) {
                    Text("筛选", fontSize = 19.sp,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(18.dp))
                    Text("排序", fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    val sortOptions = listOf(
                        RecordSort.RECENT, RecordSort.NAME,
                        RecordSort.CREATED, RecordSort.EXPIRY)
                    SegmentedControl(
                        options = listOf("最近使用", "名称",
                            "创建时间", "过期时间"),
                        selected = sortOptions.indexOf(sort)
                            .coerceAtLeast(0),
                        onSelect = { i ->
                            sort = sortOptions[i]
                            ctx.vaultSortOrdinal = sortOptions[i].ordinal
                        },
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(20.dp))
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant)
                            .pressClickable(scaleDown = 0.99f,
                                role = Role.Switch) {
                                onIncludeSecretChange(!includeSecret)
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("含保密字段搜索", fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold)
                            Text(if (includeSecret)
                                "正在搜索密码/二次验证等保密值，注意旁观"
                                else "默认不搜密码、二次验证等保密值",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(checked = includeSecret,
                            onCheckedChange = null)
                    }
                    Spacer(Modifier.height(20.dp))
                    // 不设「恢复默认」：排序是个人偏好，面板里四档
                    // 选中态一目了然，想换直接点；含保密开关也明示。
                    Row(Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = { showFilterSheet = false },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.height(50.dp),
                            contentPadding = PaddingValues(
                                horizontal = 28.dp, vertical = 8.dp)
                        ) { Text("完成", fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}

/** 分类过滤胶囊，带颜色点 */
@Composable
fun CategoryChip(label: String, dotColor: Color?, selected: Boolean,
                 compact: Boolean = false, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant,
        Motion.colorSpring, label = "chipBg")
    val fg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        Motion.colorSpring, label = "chipFg")
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg)
            .semantics { this.selected = selected }
            .pressClickable(scaleDown = 0.94f, role = Role.RadioButton) {
                onClick() }
            .heightIn(min = if (compact) 40.dp else 48.dp)
            .padding(horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dotColor != null) {
            Box(Modifier.size(8.dp).clip(CircleShape)
                .background(if (selected) fg else dotColor))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = fg, fontSize = 13.sp, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** 分组键：英文取首字母大写，中文取拼音首字母，其他归 # */
fun groupKey(title: String): String {
    val first = title.trim().firstOrNull() ?: return "#"
    if (first.isLetter() && first.code < 128) return first.uppercase()
    val py = pinyinInitials(title)
    return if (py.isNotEmpty()) py.first().uppercase() else "#"
}

@Composable
fun EmptyHint(icon: ImageVector, title: String, sub: String,
              topPadding: androidx.compose.ui.unit.Dp = 70.dp) {
    Column(
        Modifier.fillMaxWidth().padding(top = topPadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Avatar(title: String, size: Int = 48) {
    val hues = listOf(MaterialTheme.colorScheme.primary, Color(0xFF4A7FC4), Color(0xFF5B6B7F),
        Color(0xFF2E9CCA), Color(0xFF6C7A89), Color(0xFF3E6FB5))
    val color = hues[(title.hashCode() and 0x7fffffff) % hues.size]
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp))
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.65f)))),
        contentAlignment = Alignment.Center
    ) {
        Text(title.firstOrNull()?.uppercase() ?: "?", color = color.onAccent(),
            fontWeight = FontWeight.Bold, fontSize = (size * 0.4f).sp)
    }
}

/** 搜索关键词高亮文本 */
@Composable
fun HighlightText(text: String, query: String, fontSize: Int,
                  fontWeight: FontWeight = FontWeight.Normal,
                  color: Color = MaterialTheme.colorScheme.onSurface,
                  modifier: Modifier = Modifier) {
    val q = query.trim()
    if (q.isEmpty() || !text.contains(q, ignoreCase = true)) {
        Text(text, fontSize = fontSize.sp, fontWeight = fontWeight,
            color = color, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = modifier)
        return
    }
    val annotated = androidx.compose.ui.text.buildAnnotatedString {
        var start = 0
        while (true) {
            val idx = text.indexOf(q, start, ignoreCase = true)
            if (idx < 0) { append(text.substring(start)); break }
            append(text.substring(start, idx))
            pushStyle(androidx.compose.ui.text.SpanStyle(
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                background = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)))
            append(text.substring(idx, idx + q.length))
            pop()
            start = idx + q.length
        }
    }
    Text(annotated, fontSize = fontSize.sp, fontWeight = fontWeight,
        color = color, maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = modifier)
}

@Composable
fun RecordCard(rec: VaultRecord, data: VaultData, modifier: Modifier = Modifier,
               index: Int = 0, highlight: String = "", compact: Boolean = true,
               onClick: () -> Unit, onCopy: (FieldItem) -> Unit,
               selected: Boolean? = null,
               onLongClick: (() -> Unit)? = null) {
    val userField = rec.firstField(FieldTypes.USERNAME)
        ?.takeIf { it.value.isNotBlank() }
    val passField = rec.firstField(FieldTypes.PASSWORD)
        ?.takeIf { it.value.isNotBlank() }
    val category = data.categoryById(rec.categoryId)
    val haptics = LocalHapticFeedback.current
    val ctx = LocalContext.current
    var copiedUser by remember(rec.id) { mutableStateOf(false) }
    var copiedPass by remember(rec.id) { mutableStateOf(false) }
    LaunchedEffect(copiedUser) {
        if (copiedUser) { delay(1200); copiedUser = false }
    }
    LaunchedEffect(copiedPass) {
        if (copiedPass) { delay(1200); copiedPass = false }
    }
    // 长按进多选调长到 600ms 防误触（系统默认约 400ms，用户实测太短）；
    // 只覆盖本卡的 ViewConfiguration，其余手势（滚动/点按/复制按钮）不变，
    // 触发时 pressClickable 已有 LongPress 震动确认。无长按的卡（首页）不覆盖。
    val baseViewConfig = LocalViewConfiguration.current
    val cardViewConfig = remember(baseViewConfig, onLongClick != null) {
        if (onLongClick == null) baseViewConfig
        else object : ViewConfiguration by baseViewConfig {
            override val longPressTimeoutMillis: Long =
                LongPressTimeoutMillis
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides cardViewConfig) {
    Card(
        modifier = modifier.fillMaxWidth().entrance(index)
            .pressClickable(shape = RoundedCornerShape(24.dp),
                haptic = false, scaleDown = 0.985f,
                onLongClick = onLongClick) { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            Modifier.padding(
                horizontal = if (compact) 14.dp else 16.dp,
                vertical = if (compact) 9.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 收藏星固定在头像右下角标：位置永远一致，长标题挤不动它，
            // 也不会跑到右侧复制按钮上
            if (selected != null) {
                Checkbox(checked = selected, onCheckedChange = { onClick() },
                    modifier = Modifier.semantics {
                        contentDescription = "选择「${rec.title}」" })
            }
            Box {
                Avatar(rec.title, size = if (compact) 40 else 48)
                if (rec.favorite) {
                    Box(
                        Modifier.align(Alignment.BottomEnd)
                            .offset(x = 3.dp, y = 3.dp)
                            .size(17.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(1.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Star, "收藏",
                            Modifier.size(14.dp),
                            tint = favoriteGoldFor(MaterialTheme.colorScheme.background))
                    }
                }
            }
            Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HighlightText(rec.title, highlight,
                        fontSize = if (compact) 15 else 16,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    if (rec.hasTotp()) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.Timer, null, Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
                if (compact) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HighlightText(rec.subtitle().ifBlank { "—" }, highlight,
                            fontSize = 12,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f, fill = false))
                        if (category != null) {
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.size(6.dp).clip(CircleShape)
                                .background(Color(category.colorArgb)))
                            Spacer(Modifier.width(3.dp))
                            Text(category.name, fontSize = 11.sp, maxLines = 1,
                                overflow = androidx.compose.ui.text.style
                                    .TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 90.dp),
                                color = categoryTextColor(
                                    Color(category.colorArgb),
                                    MaterialTheme.colorScheme.surface),
                                fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(6.dp))
                        ExpiryBadge(rec)
                    }
                } else {
                HighlightText(rec.subtitle().ifBlank { "—" }, highlight,
                    fontSize = 13,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (category != null) {
                        Row(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(Color(category.colorArgb).copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape)
                                .background(Color(category.colorArgb)))
                            Spacer(Modifier.width(5.dp))
                            Text(category.name, fontSize = 11.sp, maxLines = 1,
                                overflow = androidx.compose.ui.text.style
                                    .TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 110.dp),
                                color = categoryTextColor(
                                    Color(category.colorArgb),
                                    MaterialTheme.colorScheme.surface),
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                    ExpiryBadge(rec)
                }
                }
            }
            // 复制按钮带小字标签：裸人形/密码图标像指示标不像可点（审计）。
            // 多选时隐藏：点右侧应切换选择，不能误复制（误触审计）
            if (selected == null && userField != null) {
                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = {
                    onCopy(userField); copiedUser = true
                }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CopyFeedbackIcon(copiedUser, Icons.Filled.Person,
                            "复制账号")
                        Text("账号", fontSize = 9.sp, lineHeight = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (selected == null && userField != null && passField != null)
                Spacer(Modifier.width(4.dp))
            if (selected == null && passField != null) {
                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = {
                    onCopy(passField); copiedPass = true
                }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CopyFeedbackIcon(copiedPass,
                            Icons.Filled.Password, "复制密码")
                        Text("密码", fontSize = 9.sp, lineHeight = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    }
}


/**
 * 卡片式快速查看（用户选定）：底部弹层，字段多时内部滚动不撑爆，
 * 每行复制按钮固定右侧，保密字段默认打码点眼睛临时显示，
 * 二次验证实时码，底部操作区编辑为主、删除弱化防误触。
 * 不做填充功能，复制后自己粘贴。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickViewSheet(rec: VaultRecord, data: VaultData,
                   onDismiss: () -> Unit, onEdit: () -> Unit,
                   onDetail: () -> Unit, onDelete: () -> Unit,
                   onUsed: (VaultRecord) -> Unit) {
    val ctx = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(rec.hasTotp()) {
        if (rec.hasTotp()) {
            while (true) { now = System.currentTimeMillis(); delay(1000) }
        }
    }
    val fieldLabels = remember(rec.fields) {
        FieldLabels.disambiguated(rec.fields) }
    val category = data.categoryById(rec.categoryId)
    fun copyField(field: FieldItem, text: String = field.value) {
        copySensitive(ctx, field.displayLabel(), text,
            ClipboardSensitivePolicy.isSecretField(field))
        onUsed(rec)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // 跳过半展开：内容多高弹多高（上限见下），不用自己往上拉；
        // 长备注/长链接不再占满后把底部操作顶出屏幕
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        val maxSheetHeight = (androidx.compose.ui.platform
            .LocalConfiguration.current.screenHeightDp * 0.85f).dp
        Column(
            Modifier.fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(rec.title, size = 44)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(rec.title, fontSize = 19.sp,
                        fontWeight = FontWeight.Bold, maxLines = 2,
                        overflow = androidx.compose.ui.text.style
                            .TextOverflow.Ellipsis)
                    val sub = listOfNotNull(
                        category?.name,
                        if (rec.archivedAt > 0) "已归档" else null,
                        if (rec.favorite) "收藏" else null
                    ).joinToString(" · ")
                    if (sub.isNotBlank()) Text(sub, fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style
                            .TextOverflow.Ellipsis)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, "关闭",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (rec.fields.isEmpty()) {
                Text("这条记录还没有字段，点编辑添加",
                    Modifier.padding(vertical = 16.dp), fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                // 字段区弹性占满剩余高度内部滚动：卡片按内容展开到
                // 85% 屏高上限，底部操作区始终固定可见不用拉
                Column(
                    Modifier.fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    rec.fields.forEachIndexed { i, field ->
                        if (i > 0) HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant)
                        DetailFieldRow(field, now,
                            label = fieldLabels[field.id]
                                ?: field.displayLabel(),
                            collapsible = true,
                            onCopy = { text -> copyField(field, text) })
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            // 编辑独占主按钮行；复制全部（含密码）降到次级行，
            // 与编辑拉开距离防误触把全部字段放进剪贴板
            Button(
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                onClick = onEdit
            ) {
                Icon(Icons.Filled.Edit, null, Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("编辑", maxLines = 1, softWrap = false)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDetail) { Text("查看详情") }
                TextButton(onClick = {
                    val text = rec.fields
                        .filter { it.value.isNotBlank() }
                        .joinToString("\n") { f ->
                            val v = if (f.type == FieldTypes.TOTP) {
                                runCatching {
                                    Totp.code(f.value, f.totpDigits,
                                        f.totpPeriod, f.totpAlgorithm,
                                        System.currentTimeMillis())
                                }.getOrNull() ?: "密钥无效"
                            } else f.value
                            "${fieldLabels[f.id] ?: f.displayLabel()}：$v"
                        }
                    if (text.isBlank()) {
                        toastError(ctx, "没有可复制的字段")
                    } else {
                        copySensitive(ctx, "全部字段", text, true)
                        onUsed(rec)
                    }
                }) { Text("复制全部") }
                Spacer(Modifier.weight(1f))
                // 删除弱化：小字错误色、无底色，防误触且带确认
                TextButton(onClick = { confirmDelete = true }) {
                    Text("删除", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除这条记录？") },
            text = { Text("将移入回收站，30 天内可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false; onDelete()
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("取消")
                }
            })
    }
}

@Composable
fun RecordDetail(rec: VaultRecord, data: VaultData, onClose: () -> Unit,
                 onEdit: () -> Unit, onDelete: () -> Unit,
                 onClone: () -> Unit = {},
                 onToggleArchive: () -> Unit = {},
                 onToggleFavorite: () -> Unit, onUsed: (VaultRecord) -> Unit,
                 onRestoreHistory: (String) -> Unit = {},
                 onDeleteHistory: (String) -> Unit = {},
                 onClearHistory: () -> Unit = {}) {
    val ctx = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmClone by remember { mutableStateOf(false) }
    var showFullTitle by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // 只有含二次验证字段时才每秒刷新倒计时，无 TOTP 不空转重组
    LaunchedEffect(rec.hasTotp()) {
        if (rec.hasTotp()) {
            while (true) { now = System.currentTimeMillis(); delay(1000) }
        }
    }
    val fieldLabels = remember(rec.fields) { FieldLabels.disambiguated(rec.fields) }
    BackHandler { onClose() }
    val category = data.categoryById(rec.categoryId)

    fun copyField(field: FieldItem, text: String = field.value) {
        copySensitive(ctx, field.displayLabel(), text,
            ClipboardSensitivePolicy.isSecretField(field))
        onUsed(rec)
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.ArrowBack, "返回") }
                Text("记录详情", fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = onToggleFavorite) {
                    SwapIcon(rec.favorite, Icons.Filled.Star,
                        Icons.Outlined.StarBorder, "收藏",
                        favoriteGoldFor(MaterialTheme.colorScheme.background),
                        MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(shape = RoundedCornerShape(50), onClick = onEdit) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("编辑", maxLines = 1, softWrap = false)
                }
            }
            Column(
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 头部卡：标题 / 分类 / 过期
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        Modifier.background(
                            Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                    Color.Transparent),
                                radius = 650f))
                    ) {
                        Row(
                            Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                Avatar(rec.title)
                                if (rec.favorite) {
                                    Box(
                                        Modifier.align(Alignment.BottomEnd)
                                            .offset(x = 3.dp, y = 3.dp)
                                            .size(19.dp).clip(CircleShape)
                                            .background(
                                                MaterialTheme.colorScheme.surface)
                                            .padding(1.5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Star, "收藏",
                                            Modifier.size(16.dp),
                                            tint = favoriteGoldFor(
                                                MaterialTheme.colorScheme.background))
                                    }
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                // 长标题最多显示 3 行，点按看全文（71）
                                Text(rec.title, fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 3,
                                    overflow = androidx.compose.ui.text.style
                                        .TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .quietClickable { showFullTitle = true })
                                Text(rec.subtitle().ifBlank { "—" }, fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style
                                        .TextOverflow.Ellipsis)
                                Row(
                                    Modifier.padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (category != null) {
                                        Row(
                                            Modifier.clip(RoundedCornerShape(50))
                                                .background(Color(category.colorArgb)
                                                    .copy(alpha = 0.16f))
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CategoryIconText(category.icon,
                                                Color(category.colorArgb), fontSize = 12)
                                            Spacer(Modifier.width(5.dp))
                                            Text(category.name, fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text
                                                    .style.TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .widthIn(max = 140.dp),
                                                color = categoryTextColor(
                                                    Color(category.colorArgb),
                                                    MaterialTheme.colorScheme.surface),
                                                fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    ExpiryBadge(rec)
                                    if (rec.archivedAt > 0) {
                                        Row(
                                            Modifier.clip(RoundedCornerShape(50))
                                                .background(MaterialTheme
                                                    .colorScheme.surfaceVariant)
                                                .padding(horizontal = 10.dp,
                                                    vertical = 4.dp),
                                            verticalAlignment =
                                                Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.Archive, null,
                                                Modifier.size(13.dp),
                                                tint = MaterialTheme
                                                    .colorScheme
                                                    .onSurfaceVariant)
                                            Spacer(Modifier.width(4.dp))
                                            Text("已归档", fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme
                                                    .colorScheme
                                                    .onSurfaceVariant)
                                        }
                                    }
                                }
                                if (rec.expiresAt > 0) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("过期时间：${formatDate(rec.expiresAt)}" +
                                        "（提前 ${rec.remindDaysBefore} 天提醒）",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                // 字段列表：按保存顺序展示，点按即复制
                if (rec.fields.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("这条记录还没有字段，点编辑添加",
                            Modifier.padding(20.dp), fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                            rec.fields.forEachIndexed { i, field ->
                                if (i > 0) HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant)
                                DetailFieldRow(field, now,
                                    label = fieldLabels[field.id]
                                        ?: field.displayLabel(),
                                    onCopy = { text -> copyField(field, text) })
                            }
                        }
                    }
                }
                // 创建副本是低频操作：不在页头常驻（图标还与复制字段
                // 同形易误解），与更改记录/归档同列底部带文字按钮
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    onClick = { confirmClone = true }
                ) {
                    Icon(Icons.Filled.ContentCopy, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("创建副本")
                }
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    onClick = { showHistory = true }
                ) {
                    Icon(Icons.Filled.History, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("更改记录" +
                        if (rec.history.isEmpty()) "" else "（${rec.history.size}）")
                }
                if (rec.updatedAt > 0) {
                    Text(
                        "最后更新：" + java.text.SimpleDateFormat(
                            "yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                            .format(java.util.Date(rec.updatedAt)),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp))
                }
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    onClick = onToggleArchive
                ) {
                    Icon(if (rec.archivedAt > 0) Icons.Filled.Unarchive
                        else Icons.Filled.Archive, null,
                        Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (rec.archivedAt > 0) "取消归档"
                        else "归档这条记录")
                }
                Text(if (rec.archivedAt > 0)
                        "取消归档后回到密码库主列表，提醒与安全检查恢复"
                    else "归档后不进主列表与提醒，只能在归档分区找到，数据不删",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp))
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    onClick = { confirmDelete = true }
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp)); Text("删除这条记录")
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
    AnimatedVisibility(
        visible = showHistory,
        enter = slideInHorizontally(Motion.slideSpring) { it } +
            fadeIn(Motion.fadeSpring),
        exit = slideOutHorizontally(Motion.slideOutSpring) { it } +
            fadeOut(Motion.fadeSpring)
    ) {
        RecordHistoryPage(
            rec = rec, data = data, now = now,
            onClose = { showHistory = false },
            onRestore = { entryId ->
                onRestoreHistory(entryId); showHistory = false
            },
            onDeleteEntry = onDeleteHistory,
            onClearAll = onClearHistory,
            onCopyField = { field, text -> copyField(field, text) }
        )
    }
    if (confirmClone) {
        AlertDialog(
            onDismissRequest = { confirmClone = false },
            title = { Text("创建副本？") },
            text = { Text("将复制「${rec.title}」的全部字段为一条新记录" +
                "（不含更改记录），副本标题自动编号，不会叠成「副本 副本」。") },
            confirmButton = {
                TextButton(onClick = { confirmClone = false; onClone() }) {
                    Text("创建副本")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClone = false }) { Text("取消") }
            }
        )
    }
    if (showFullTitle) {
        AlertDialog(
            onDismissRequest = { showFullTitle = false },
            title = { Text("完整标题") },
            text = {
                Column(
                    Modifier.heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // 不用 SelectionContainer：长按选字复制绕过敏感标记
                    // 与自动清理，副标题可能是账号。复制走字段行入口。
                    Text(rec.title, fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold)
                    if (rec.subtitle().isNotBlank()) {
                        Text(rec.subtitle(), fontSize = 14.sp,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFullTitle = false }) {
                    Text("关闭")
                }
            }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("删除记录？") },
            text = { Text("「${rec.title}」将移入回收站，30 天内可在「备份与数据」里恢复。") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            }
        )
    }
}

/**
 * 更改记录页：按时间倒序看旧版本，可展开看完整字段（保密掩码、可复制），
 * 可恢复到某版本（当前状态会先存入更改记录）、删单条或清空全部。
 */
@Composable
fun RecordHistoryPage(rec: VaultRecord, data: VaultData, now: Long,
                      onClose: () -> Unit,
                      onRestore: (String) -> Unit,
                      onDeleteEntry: (String) -> Unit,
                      onClearAll: () -> Unit,
                      onCopyField: (FieldItem, String) -> Unit) {
    val ctx = LocalContext.current
    var expandedId by remember { mutableStateOf<String?>(null) }
    var confirmRestore by remember { mutableStateOf<RecordHistoryEntry?>(null) }
    var confirmDeleteEntry by remember { mutableStateOf<RecordHistoryEntry?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    BackHandler { onClose() }
    // 内部旧→新，展示新→旧；每条的摘要是它到下一个更新状态的变更
    val entries = rec.history
    val current = remember(rec) { rec.snapshot(rec.updatedAt) }
    val fmt = remember {
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.ArrowBack, "返回") }
                Column(Modifier.weight(1f)) {
                    Text("更改记录", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("「${rec.title}」的旧版本，最多保留 $HISTORY_LIMIT 条",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text("清空", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Column(
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (entries.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("还没有更改记录", fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold)
                            Text(if (ctx.historyEnabled)
                                "修改这条记录并保存后，修改前的内容会出现在这里"
                                else "更改记录已在「设置 → 安全」中关闭，" +
                                    "开启后修改记录会保留旧版本",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    entries.indices.reversed().forEach { idx ->
                        val entry = entries[idx]
                        val newer = if (idx == entries.lastIndex) current
                            else entries[idx + 1]
                        val expanded = expandedId == entry.id
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(horizontal = 16.dp,
                                vertical = 6.dp)) {
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .quietClickable {
                                            expandedId =
                                                if (expanded) null else entry.id
                                        }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(fmt.format(java.util.Date(entry.savedAt)),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold)
                                        Text(entry.changeSummaryTo(newer),
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant)
                                    }
                                    ExpandChevron(expanded, if (expanded) "收起" else "展开")
                                }
                                AnimatedVisibility(
                                    visible = expanded,
                                    enter = expandVertically(Motion.expand) +
                                        fadeIn(Motion.fadeSpring),
                                    exit = shrinkVertically(Motion.shrink) +
                                        fadeOut(Motion.fadeSpring)
                                ) {
                                    Column {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme
                                                .outlineVariant)
                                        if (entry.title != rec.title) {
                                            Text("当时标题：${entry.title}",
                                                fontSize = 13.sp,
                                                modifier = Modifier
                                                    .padding(top = 10.dp))
                                        }
                                        Text("分类：${data.categoryName(entry.categoryId)}" +
                                            if (entry.expiresAt > 0)
                                                " · 过期：${formatDate(entry.expiresAt)}"
                                            else "",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant,
                                            modifier = Modifier.padding(top = 6.dp))
                                        if (entry.fields.isEmpty()) {
                                            Text("该版本没有字段", fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme
                                                    .onSurfaceVariant,
                                                modifier = Modifier
                                                    .padding(vertical = 10.dp))
                                        } else {
                                            entry.fields.forEachIndexed { i, field ->
                                                if (i > 0) HorizontalDivider(
                                                    color = MaterialTheme.colorScheme
                                                        .outlineVariant)
                                                DetailFieldRow(field, now,
                                                    onCopy = { text ->
                                                        onCopyField(field, text)
                                                    })
                                            }
                                        }
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .padding(top = 6.dp, bottom = 12.dp),
                                            horizontalArrangement =
                                                Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.weight(1f)
                                                    .height(50.dp),
                                                onClick = {
                                                    confirmRestore = entry
                                                }
                                            ) {
                                                Icon(Icons.Filled.Restore, null,
                                                    Modifier.size(17.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("恢复到此版本")
                                            }
                                            OutlinedButton(
                                                shape = RoundedCornerShape(50),
                                                colors = ButtonDefaults
                                                    .outlinedButtonColors(
                                                        contentColor = MaterialTheme
                                                            .colorScheme.error),
                                                modifier = Modifier.height(50.dp),
                                                onClick = {
                                                    confirmDeleteEntry = entry
                                                }
                                            ) {
                                                Icon(Icons.Filled.Delete, null,
                                                    Modifier.size(17.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("删除")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text("恢复前当前内容会先存入更改记录，不用担心恢复错了回不来",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp))
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
    confirmRestore?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("恢复到此版本？") },
            text = { Text("记录将回到 ${fmt.format(java.util.Date(entry.savedAt))} " +
                "之前的样子。" + if (ctx.historyEnabled)
                    "当前内容会先存入更改记录。" else
                    "注意：更改记录已关闭，当前内容不会被保留。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = null; onRestore(entry.id)
                }) { Text("恢复") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = null }) { Text("取消") }
            }
        )
    }
    confirmDeleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmDeleteEntry = null },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("删除这条更改记录？") },
            text = { Text("${fmt.format(java.util.Date(entry.savedAt))} 的版本" +
                "将被删除，无法恢复。同时清理本地旧留底。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteEntry = null; onDeleteEntry(entry.id)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteEntry = null }) {
                    Text("取消") }
            }
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("清空更改记录？") },
            text = { Text("这条记录的 ${entries.size} 个旧版本将被全部删除，" +
                "无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false; onClearAll()
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            }
        )
    }
}

/** 详情页字段行：整行点按复制；保密字段可显隐；链接可打开；TOTP 显示实时码 */
@Composable
fun DetailFieldRow(field: FieldItem, now: Long,
                   label: String = field.displayLabel(),
                   collapsible: Boolean = false,
                   onCopy: (String) -> Unit) {
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var visible by remember(field.id) { mutableStateOf(!field.secret) }
    var copied by remember(field.id) { mutableStateOf(false) }
    // 长字段折叠（快速查看卡片）：默认最多 3 行，点展开看全
    var expanded by remember(field.id) { mutableStateOf(false) }
    var overflow by remember(field.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) { delay(1200); copied = false }
    }
    // 保密字段明文显示 20 秒自动重新打码
    LaunchedEffect(visible) {
        if (visible && field.secret) { delay(20_000); visible = false }
    }
    fun doCopy(text: String) { onCopy(text); copied = true }
    if (field.type == FieldTypes.TOTP) {
        val code = runCatching {
            Totp.code(field.value, field.totpDigits, field.totpPeriod,
                field.totpAlgorithm, now)
        }.getOrNull()
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .semantics {
                    contentDescription = if (code != null)
                        "$label 验证码，点按复制" else "$label 密钥无效"
                }
                .quietClickable {
                    if (code != null) doCopy(code)
                    else toastError(ctx, "「$label」密钥无效，" +
                        "请编辑修正后再复制")
                }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (code != null) "$label（点击复制）"
                    else label, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (code != null) {
                    AnimatedContent(
                        targetState = code,
                        transitionSpec = {
                            (fadeIn(Motion.fadeSpring) +
                                slideInVertically(Motion.slideSpring) { it / 4 })
                                .togetherWith(fadeOut(Motion.fadeSpring))
                        }, label = "detailCode"
                    ) { c ->
                        Text(c.chunked(if (c.length == 8) 4 else 3).joinToString(" "),
                            fontSize = 30.sp, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (Totp.remainingSeconds(
                                    field.totpPeriod, now) <= 5)
                                MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary)
                    }
                } else {
                    Text("密钥无效，点按查看原因", fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.error)
                }
            }
            if (code != null) {
                CopyFeedbackIcon(copied, Icons.Filled.ContentCopy,
                    "复制验证码", size = 19)
                Spacer(Modifier.width(10.dp))
                CountdownRing(Totp.remainingSeconds(field.totpPeriod, now),
                    field.totpPeriod)
            } else {
                Icon(Icons.Filled.Warning, "密钥无效", Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(10.dp))
            }
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .semantics {
                contentDescription = if (field.value.isBlank())
                    "$label 为空" else "$label，点按复制"
            }
            .quietClickable {
                if (field.value.isBlank()) {
                    toastError(ctx, "「$label」为空，未复制")
                } else doCopy(field.value)
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (visible) field.value.ifBlank { "—" } else "••••••••",
                // 掩码不逐点朗读；明文时正常读出
                modifier = if (visible) Modifier
                    else Modifier.clearAndSetSemantics {
                        contentDescription = "已隐藏"
                    },
                fontSize = 16.sp, fontWeight = FontWeight.Medium,
                maxLines = if (collapsible && visible && !expanded) 3
                    else Int.MAX_VALUE,
                overflow = androidx.compose.ui.text.style
                    .TextOverflow.Ellipsis,
                onTextLayout = { layout ->
                    if (collapsible && visible && !expanded &&
                        layout.hasVisualOverflow) overflow = true
                },
                color = if (field.type == FieldTypes.URL)
                    MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
            if (collapsible && visible && (overflow || expanded)) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(
                        horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 32.dp)
                ) {
                    Text(if (expanded) "收起" else "展开全部",
                        fontSize = 13.sp, maxLines = 1, softWrap = false)
                }
            }
        }
        if (field.type == FieldTypes.URL && field.value.isNotBlank()) {
            IconButton(onClick = {
                val url = field.value.trim().let {
                    if (it.startsWith("http://") || it.startsWith("https://")) it
                    else "https://$it"
                }
                runCatching {
                    (ctx as? MainActivity)?.suppressLockOnce()
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }.onFailure { toastError(ctx, "无法打开链接") }
            }) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.OpenInBrowser, "打开链接",
                        Modifier.size(19.dp),
                        tint = MaterialTheme.colorScheme.primary)
                    Text("打开", fontSize = 9.sp, lineHeight = 10.sp,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (field.secret) {
            IconButton(onClick = { visible = !visible }) {
                SwapIcon(visible, Icons.Filled.VisibilityOff,
                    Icons.Filled.Visibility, if (visible) "隐藏" else "显示",
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.onSurfaceVariant, size = 20)
            }
        }
        if (field.value.isNotBlank()) {
            CopyFeedbackIcon(copied, Icons.Filled.ContentCopy,
                "复制$label", size = 19)
        }
    }
}

@Composable
fun EditorSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

/** 字段类型图标 */
fun fieldTypeIcon(type: String): ImageVector = when (type) {
    FieldTypes.USERNAME -> Icons.Filled.Person
    FieldTypes.PASSWORD -> Icons.Filled.Password
    FieldTypes.URL -> Icons.Filled.Link
    FieldTypes.TOTP -> Icons.Filled.Timer
    FieldTypes.NOTE -> Icons.Filled.Notes
    else -> Icons.Filled.TextFields
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordEditor(activity: MainActivity, initial: VaultRecord, data: VaultData,
                 isNew: Boolean, onClose: () -> Unit,
                 onSave: (VaultRecord) -> Unit, onDelete: () -> Unit,
                 onCategoriesChanged: () -> Unit = {},
                 draft: VaultRecord? = null,
                 onDraftChange: (VaultRecord) -> Unit = {}) {
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // Activity 重建恢复：表单从草稿初始化（已输入内容不丢），
    // initial 仍是打开时的原始记录，dirty 判定口径不变
    val start = draft?.takeIf { it.id == initial.id } ?: initial
    var title by remember { mutableStateOf(start.title) }
    var categoryId by remember { mutableStateOf(start.categoryId) }
    var expiresAt by remember { mutableLongStateOf(start.expiresAt) }
    // 非标准 remindDays 原样保留（选项里动态加一项），不假 dirty 不擅自改
    var remindDays by remember {
        mutableIntStateOf(start.remindDaysBefore.coerceIn(0, 365)) }
    // 过期快捷选择：0 无 / 1 七天 / 2 三十天 / 3 九十天 / 4 一年 / 5 自定义日期
    var expiryChoice by remember {
        mutableIntStateOf(if (start.expiresAt > 0) 5 else 0)
    }
    var favorite by remember { mutableStateOf(start.favorite) }
    val fields = remember {
        mutableStateListOf<FieldItem>().apply {
            addAll(start.fields.map { it.copy() })
        }
    }
    // 表单内容持续同步为草稿（进程单例）：滑动切换结束 Activity
    // 后回来，编辑到一半的内容还在。已锁定时不回写，防锁定清除
    // 后被退出动画中的旧组合复活草稿明文。
    LaunchedEffect(title, categoryId, expiresAt, remindDays, favorite,
        fields.toList()) {
        if (Session.unlocked) {
            onDraftChange(initial.copy(
                title = title, favorite = favorite,
                categoryId = categoryId, expiresAt = expiresAt,
                remindDaysBefore = remindDays,
                fields = fields.map { it.copy() }.toMutableList()))
        }
    }
    var showAddField by remember { mutableStateOf(false) }
    var showSmartPaste by remember {
        mutableStateOf(NavRestore.editorSmartPasteOpen) }
    SideEffect {
        if (Session.unlocked) NavRestore.editorSmartPasteOpen = showSmartPaste
    }
    // 每栏输入框常驻可见：点哪栏直接聚焦输入，键盘不收回、不二次点击
    val editorScrollState = rememberScrollState(NavRestore.editorScroll)
    LaunchedEffect(editorScrollState) {
        snapshotFlow { editorScrollState.value }.collect {
            if (Session.unlocked) NavRestore.editorScroll = it
        }
    }
    // 新增字段后自动聚焦其标签框，方便立刻改名（如把「文本」改成「手机号」）
    var focusFieldId by remember { mutableStateOf<String?>(null) }
    // 字段名默认收起为小标签，点编辑才展开改名框（防误触、防占位）
    var editingLabelId by remember { mutableStateOf<String?>(null) }
    val labelFocusers = remember { mutableMapOf<String, FocusRequester>() }
    val valueFocusers = remember { mutableMapOf<String, FocusRequester>() }
    LaunchedEffect(focusFieldId) {
        val id = focusFieldId ?: return@LaunchedEffect
        // 无展开动画：等新卡片完成一次布局即可滚到底+聚焦
        delay(80)
        runCatching {
            editorScrollState.animateScrollTo(editorScrollState.maxValue,
                tween(280, easing = FastOutSlowInEasing))
        }
        runCatching {
            (if (editingLabelId == id) labelFocusers[id]
             else valueFocusers[id])?.requestFocus()
        }
        focusFieldId = null
    }
    LaunchedEffect(editingLabelId) {
        val id = editingLabelId ?: return@LaunchedEffect
        delay(60)
        runCatching { labelFocusers[id]?.requestFocus() }
    }
    var showNewCategory by remember { mutableStateOf(false) }
    var generatorForId by remember { mutableStateOf<String?>(null) }
    // 生成器覆盖已有密码前的确认（字段 id to 生成值）
    var pendingGenerated by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pasteForId by remember { mutableStateOf<String?>(null) }
    // otpauth 粘贴框按字段隔离，多字段不串话；解析成功即清空该字段的粘贴内容
    val pasteTexts = remember { mutableStateMapOf<String, String>() }
    // 删字段撤销栈：连删多个字段时逐个可撤销，不互相覆盖
    val deletedFields = remember {
        mutableStateListOf<Pair<FieldItem, Int>>() }
    LaunchedEffect(deletedFields.size) {
        if (deletedFields.isNotEmpty()) {
            delay(6000)
            if (deletedFields.isNotEmpty()) deletedFields.removeAt(0)
        }
    }
    // 拖拽排序状态
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    // 拖拽边缘自动滚动（66）：手指位置与编辑区范围（窗口坐标）
    var dragPointerY by remember { mutableFloatStateOf(Float.NaN) }
    var editorTopPx by remember { mutableFloatStateOf(0f) }
    var editorHeightPx by remember { mutableIntStateOf(0) }
    val fieldLabels = FieldLabels.disambiguated(fields)
    fun labelOf(field: FieldItem): String =
        fieldLabels[field.id] ?: field.displayLabel()
    // 键盘流转（56）：标题 -> 按字段顺序逐栏 -> 末栏完成收键盘
    val keyboardController = LocalSoftwareKeyboardController.current
    fun focusFieldAt(index: Int) {
        val target = fields.getOrNull(index)
        if (target == null) keyboardController?.hide()
        else runCatching { valueFocusers[target.id]?.requestFocus() }
    }
    fun imeActionFor(index: Int): ImeAction =
        if (index >= fields.lastIndex) ImeAction.Done else ImeAction.Next
    // 普通 Map：展开动画每帧 onSizeChanged 写快照状态会触发整页重组卡顿
    val fieldHeights = remember { mutableMapOf<String, Int>() }
    val fieldSpacingPx = with(LocalDensity.current) { 8.dp.roundToPx() }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmEmptySave by remember { mutableStateOf(false) }
    // 保存校验定位：出错字段 id / 标题错误，聚焦并滚动到该字段
    var errorFieldId by remember { mutableStateOf<String?>(null) }
    var titleError by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }
    val fieldPositions = remember { mutableMapOf<String, Int>() }
    // 扫码/粘贴覆盖已有密钥前的确认（字段 id to 解析结果）
    var pendingTotpOverwrite by remember {
        mutableStateOf(
            NavRestore.pendingTotpFieldId?.let { fid ->
                NavRestore.pendingTotpEntry?.let { fid to it }
            }) }
    SideEffect {
        if (Session.unlocked) {
            NavRestore.pendingTotpFieldId = pendingTotpOverwrite?.first
            NavRestore.pendingTotpEntry = pendingTotpOverwrite?.second
        }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val hasTotpField = fields.any { it.type == FieldTypes.TOTP }
    LaunchedEffect(hasTotpField) {
        if (hasTotpField) {
            while (true) { now = System.currentTimeMillis(); delay(1000) }
        }
    }
    // 未保存修改时返回先确认，误滑不丢编辑
    fun isDirty() = title != initial.title || categoryId != initial.categoryId ||
        expiresAt != initial.expiresAt || remindDays != initial.remindDaysBefore ||
        favorite != initial.favorite || fields.toList() != initial.fields
    fun requestClose() { if (isDirty()) confirmDiscard = true else onClose() }
    BackHandler(enabled = generatorForId == null) { requestClose() }

    // 设置过期时间时申请通知权限（Android 13+）
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toastError(ctx, "通知权限未授予，过期提醒不会显示，" +
            "可在系统设置中开启")
    }
    fun ensureNotifPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        if (!ReminderScheduler.canExactAlarm(ctx)) {
            toastError(ctx, "精确闹钟未授权，过期提醒可能延迟，保存后可在备份与数据页开启")
        }
    }

    fun updateField(id: String, transform: (FieldItem) -> FieldItem) {
        val i = fields.indexOfFirst { it.id == id }
        if (i >= 0) fields[i] = transform(fields[i])
    }

    // 智能填充落位：只填空字段/新增字段，绝不覆盖已有内容
    fun applySmartPaste(items: List<SmartPaste.Item>) {
        var filled = 0
        var added = 0
        items.forEach { item ->
            if (item.isTitle) {
                if (title.isBlank()) { title = item.value; filled++ }
                return@forEach
            }
            val blank = fields.firstOrNull {
                it.type == item.type && it.value.isBlank() &&
                    (item.type != FieldTypes.TEXT ||
                        it.label.trim() == item.label || it.label.isBlank())
            }
            if (blank != null) {
                updateField(blank.id) {
                    it.copy(
                        label = it.label.ifBlank { item.label },
                        value = item.value,
                        secret = it.secret || item.secret,
                        totpDigits = item.totpDigits,
                        totpPeriod = item.totpPeriod,
                        totpAlgorithm = item.totpAlgorithm)
                }
                filled++
            } else {
                fields.add(FieldItem(
                    type = item.type, label = item.label,
                    value = item.value, secret = item.secret,
                    totpDigits = item.totpDigits,
                    totpPeriod = item.totpPeriod,
                    totpAlgorithm = item.totpAlgorithm))
                added++
            }
        }
        showSmartPaste = false
        NavRestore.smartPasteText = ""
        toastSuccess(ctx, "已智能填入 ${filled + added} 项" +
            (if (added > 0) "（新增 $added 个字段）" else "") +
            "，检查无误后点保存")
    }
    fun applyTotpEntry(fieldId: String, entry: TotpEntry) {
        updateField(fieldId) {
            it.copy(value = entry.secret, totpDigits = entry.digits,
                totpPeriod = entry.period, totpAlgorithm = entry.algorithm)
        }
        if (title.isBlank() && entry.issuer.isNotBlank()) title = entry.issuer
        if (entry.account.isNotBlank()) {
            fields.firstOrNull {
                it.type == FieldTypes.USERNAME && it.value.isBlank()
            }?.let { u -> updateField(u.id) { it.copy(value = entry.account) } }
        }
        pasteForId = null; pasteTexts.remove(fieldId)
        toastSuccess(ctx, "已绑定二次验证")
    }
    fun applyOtpauth(fieldId: String, text: String) {
        runCatching { Totp.parseOtpauth(text.trim()) }
            .onSuccess { entry ->
                val current = fields.firstOrNull { it.id == fieldId }?.value
                if (!current.isNullOrBlank() &&
                    Totp.normalizeSecret(current) != entry.secret) {
                    pendingTotpOverwrite = fieldId to entry
                } else applyTotpEntry(fieldId, entry)
            }
            .onFailure { toastError(ctx, "解析失败：" +
                FriendlyError.message(it, "链接格式不正确")) }
    }
    fun startScan(fieldId: String) {
        NavRestore.scanTarget = "record:" + fieldId
        activity.scanCallback = { contents ->
            if (contents == null) toast(ctx, "已取消扫码")
            else applyOtpauth(fieldId, contents)
        }
        activity.suppressLockOnce()
        IntentIntegrator(activity)
            .setCaptureActivity(SecureCaptureActivity::class.java)
            .setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
            .setPrompt("扫描二次验证二维码")
            .setBeepEnabled(false)
            .initiateScan()
    }
    // 扫码期间 Activity 被结束重建时结果暂存在 NavRestore，
    // 编辑页恢复后在这里消费到对应字段
    LaunchedEffect(Unit) {
        val contents = NavRestore.pendingScanContents
        val target = NavRestore.scanTarget
        if (contents != null && target != null &&
            target.startsWith("record:")) {
            NavRestore.pendingScanContents = null
            NavRestore.scanTarget = null
            val fieldId = target.removePrefix("record:")
            if (fields.any { it.id == fieldId }) {
                applyOtpauth(fieldId, contents)
            }
        }
    }
    fun pickDate(current: Long, onPicked: (Long) -> Unit,
                 onCancelled: () -> Unit = {}) {
        val cal = java.util.Calendar.getInstance().apply {
            if (current > 0) timeInMillis = current
        }
        var picked = false
        val dialog = android.app.DatePickerDialog(
            ctx,
            { _, y, m, d ->
                picked = true
                val pickedCal = java.util.Calendar.getInstance().apply {
                    set(y, m, d, 23, 59, 59)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                onPicked(pickedCal.timeInMillis)
            },
            cal.get(java.util.Calendar.YEAR),
            cal.get(java.util.Calendar.MONTH),
            cal.get(java.util.Calendar.DAY_OF_MONTH)
        )
        dialog.setOnCancelListener { if (!picked) onCancelled() }
        dialog.show()
    }

    val scope = rememberCoroutineScope()
    // 拖拽换位判定（手指拖动与边缘自动滚动共用）
    fun reorderByDragOffset(fieldId: String) {
        var idx = fields.indexOfFirst { it.id == fieldId }
        if (idx < 0) return
        while (idx < fields.lastIndex) {
            val nextH = (fieldHeights[fields[idx + 1].id] ?: 0) +
                fieldSpacingPx
            if (dragOffset > nextH / 2) {
                fields.add(idx + 1, fields.removeAt(idx))
                dragOffset -= nextH
                idx++
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else break
        }
        while (idx > 0) {
            val prevH = (fieldHeights[fields[idx - 1].id] ?: 0) +
                fieldSpacingPx
            if (dragOffset < -prevH / 2) {
                fields.add(idx - 1, fields.removeAt(idx))
                dragOffset += prevH
                idx--
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else break
        }
    }
    // 拖到编辑区上下边缘时自动滚动，屏外字段也能拖到位（66）
    LaunchedEffect(draggingId) {
        val id = draggingId ?: return@LaunchedEffect
        while (draggingId == id) {
            val relY = dragPointerY - editorTopPx
            val edge = 150f
            val delta = when {
                dragPointerY.isNaN() -> 0f
                editorHeightPx <= 0 -> 0f
                relY < edge -> -((edge - relY) / edge * 18f + 4f)
                relY > editorHeightPx - edge ->
                    ((relY - (editorHeightPx - edge)) / edge * 18f + 4f)
                else -> 0f
            }
            if (delta != 0f) {
                val scrolled = runCatching {
                    editorScrollState.scrollBy(delta)
                }.getOrDefault(0f)
                if (scrolled != 0f) {
                    dragOffset += scrolled
                    reorderByDragOffset(id)
                }
            }
            delay(16)
        }
    }
    fun focusErrorField(fieldId: String) {
        errorFieldId = fieldId
        scope.launch {
            fieldPositions[fieldId]?.let { y ->
                runCatching { editorScrollState.animateScrollTo(y) }
            }
            delay(120)
            runCatching { valueFocusers[fieldId]?.requestFocus() }
        }
    }
    fun doSave() {
        if (title.isBlank()) {
            titleError = true
            toastError(ctx, "标题不能为空")
            scope.launch {
                runCatching { editorScrollState.animateScrollTo(0) }
                delay(120)
                runCatching { titleFocus.requestFocus() }
            }
            return
        }
                val cleaned = mutableListOf<FieldItem>()
                for (f in fields) {
                    if (f.value.isBlank()) {
                        // 只改了名的空字段是用户留的占位，保留不删（68）；
                        // 默认名的空字段才在确认后删除。TOTP 空密钥不保留。
                        val customLabel = f.label.trim().isNotBlank() &&
                            f.label.trim() != FieldTypes.defaultLabel(f.type)
                        if (customLabel && f.type != FieldTypes.TOTP) {
                            cleaned.add(f.copy(label = f.label.trim()))
                        }
                        continue
                    }
                    if (f.type == FieldTypes.TOTP) {
                        val clean = Totp.normalizeSecret(f.value)
                        val err = Totp.validateSecret(clean)
                            ?: Totp.validateParams(f.totpDigits,
                                f.totpPeriod, f.totpAlgorithm)
                        if (err != null) {
                            toastError(ctx, "「${f.displayLabel()}」$err")
                            focusErrorField(f.id)
                            return
                        }
                        cleaned.add(f.copy(value = clean,
                            label = f.label.trim()
                                .ifBlank { FieldTypes.defaultLabel(f.type) }))
                    } else {
                        cleaned.add(f.copy(label = f.label.trim()
                            .ifBlank { FieldTypes.defaultLabel(f.type) }))
                    }
                }
                onSave(initial.copy(
                    title = title.trim(), favorite = favorite,
                    categoryId = categoryId,
                    expiresAt = expiresAt,
                    remindDaysBefore = remindDays,
                    fields = cleaned
                ))
    }

    Box(Modifier.fillMaxSize().imePadding()
        .onSizeChanged { editorHeightPx = it.height }
        .onGloballyPositioned { editorTopPx = it.positionInWindow().y }) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { requestClose() }) { Icon(Icons.Filled.ArrowBack, "返回") }
                Text(if (isNew) "添加记录" else "编辑记录",
                    fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = { favorite = !favorite }) {
                    SwapIcon(favorite, Icons.Filled.Star,
                        Icons.Outlined.StarBorder, "收藏", favoriteGoldFor(MaterialTheme.colorScheme.background),
                        MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    shape = RoundedCornerShape(50),
                    onClick = {
                        val deletable = fields.count { f ->
                            f.value.isBlank() &&
                                !(f.label.trim().isNotBlank() &&
                                    f.label.trim() !=
                                        FieldTypes.defaultLabel(f.type) &&
                                    f.type != FieldTypes.TOTP)
                        }
                        if (deletable > 0) confirmEmptySave = true else doSave()
                    }
                ) { Text("保存") }
            }
            Column(
                Modifier.verticalScroll(
                    editorScrollState, enabled = draggingId == null)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ---------- 头信息：标题 / 分类 / 过期（固定在顶部） ----------
                EditorSection("基本信息") {
                    EditorField(title, { title = it; titleError = false },
                        "标题 *（如 微信、某个链接）",
                        isError = titleError,
                        imeAction = if (fields.isEmpty()) ImeAction.Done
                            else ImeAction.Next,
                        onImeAction = { focusFieldAt(0) },
                        modifier = Modifier.focusRequester(titleFocus))
                    if (titleError) Text("标题不能为空", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error)
                    Text("分类", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "uncat") {
                            CategoryChip("未分类", null, categoryId.isBlank()) {
                                categoryId = ""
                            }
                        }
                        items(data.categories, key = { it.id }) { cat ->
                            CategoryChip(cat.name, Color(cat.colorArgb),
                                categoryId == cat.id) { categoryId = cat.id }
                        }
                        item(key = "newcat") {
                            CategoryChip("+ 新建分类", null, false) {
                                showNewCategory = true
                            }
                        }
                    }
                    Text("过期时间", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val dayMs = 24L * 3600 * 1000
                        val options = listOf(
                            "无" to 0, "7 天后" to 1, "30 天后" to 2,
                            "90 天后" to 3, "1 年后" to 4, "自定义日期" to 5)
                        options.forEach { (label, choice) ->
                            CategoryChip(label, null, expiryChoice == choice) {
                                val previousChoice = expiryChoice
                                val previousExpiry = expiresAt
                                expiryChoice = choice
                                when (choice) {
                                    0 -> expiresAt = 0
                                    1 -> expiresAt = System.currentTimeMillis() + 7 * dayMs
                                    2 -> expiresAt = System.currentTimeMillis() + 30 * dayMs
                                    3 -> expiresAt = System.currentTimeMillis() + 90 * dayMs
                                    4 -> expiresAt = System.currentTimeMillis() + 365 * dayMs
                                    5 -> pickDate(expiresAt,
                                        onPicked = { picked ->
                                            expiresAt = picked
                                        },
                                        onCancelled = {
                                            // 取消选日期：恢复之前的选择与状态
                                            expiryChoice = previousChoice
                                            expiresAt = previousExpiry
                                        })
                                }
                                if (choice != 0) ensureNotifPermission()
                            }
                        }
                    }
                    if (expiresAt > 0) {
                        val probe = VaultRecord(expiresAt = expiresAt,
                            remindDaysBefore = remindDays)
                        val days = probe.daysLeft() ?: 0
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, null, Modifier.size(17.dp),
                                tint = if (days < 0) MaterialTheme.colorScheme.error
                                    else warnOrangeFor(MaterialTheme.colorScheme.background))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${formatDate(expiresAt)} 过期" + when {
                                    days < 0 -> "（已过期 ${-days} 天）"
                                    days == 0L -> "（今天到期）"
                                    days == 1L -> "（明天到期）"
                                    else -> "（还有 $days 天）"
                                },
                                fontSize = 13.sp, modifier = Modifier.weight(1f))
                            ExpiryBadge(probe)
                        }
                        Text("提前提醒", fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val remindOptions = (listOf(0, 1, 3, 7) +
                            listOf(remindDays)).distinct().sorted()
                        SegmentedControl(
                            options = remindOptions.map {
                                if (it == 0) "当天" else "提前 $it 天" },
                            selected = remindOptions.indexOf(remindDays)
                                .coerceAtLeast(0),
                            onSelect = { remindDays = remindOptions[it] },
                            modifier = Modifier.fillMaxWidth())
                        Text("到期前会发系统通知提醒（锁屏不显示标题），" +
                            "打开 App 时首页也会汇总显示",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // ---------- 字段列表：每一栏都可拖拽排序 ----------
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("字段", fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp)
                                .weight(1f))
                        OutlinedButton(
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(
                                horizontal = 14.dp, vertical = 6.dp),
                            onClick = { showSmartPaste = true }) {
                            Icon(Icons.Filled.ContentPaste, null,
                                Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("粘贴整段", fontSize = 13.sp)
                        }
                    }
                    Text("长按手柄拖动排序",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp))
                    fields.forEachIndexed { fieldIndex, field ->
                        key(field.id) {
                            val isDragging = draggingId == field.id
                                val cardScale by animateFloatAsState(
                                if (isDragging) 1.02f else 1f,
                                Motion.drag,
                                label = "dragScale")
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor =
                                        MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(
                                    defaultElevation = if (isDragging) 14.dp else 0.dp),
                                modifier = Modifier.fillMaxWidth()
                                    .onSizeChanged { fieldHeights[field.id] = it.height }
                                    .onGloballyPositioned { coords ->
                                            fieldPositions[field.id] =
                                                coords.positionInParent().y.toInt()
                                        }
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .offset {
                                        IntOffset(0,
                                            if (isDragging) dragOffset.roundToInt() else 0)
                                    }
                                    .scale(cardScale)
                            ) {
                                Column(Modifier.padding(horizontal = 8.dp)) {
                                    // 头行：手柄 + 类型图标 + 字段名标签 + 保密开关 + 删除
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .padding(top = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // 拖拽手柄：长按 600ms 后任意拖动，
                                        // 防滚动停顿误触成排序
                                        var handleWindowY by remember(field.id) {
                                            mutableFloatStateOf(0f) }
                                        val dragBaseConfig =
                                            LocalViewConfiguration.current
                                        val dragConfig = remember(
                                            dragBaseConfig) {
                                            object : ViewConfiguration
                                                by dragBaseConfig {
                                                override val
                                                    longPressTimeoutMillis:
                                                    Long =
                                                    LongPressTimeoutMillis
                                            }
                                        }
                                        CompositionLocalProvider(
                                            LocalViewConfiguration
                                                provides dragConfig) {
                                        Box(
                                            Modifier.size(48.dp)
                                                .onGloballyPositioned {
                                                    handleWindowY =
                                                        it.positionInWindow().y
                                                }
                                                .semantics {
                                                    contentDescription =
                                                        "长按拖动排序「${labelOf(field)}」"
                                                }
                                                .pointerInput(field.id) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = { offset ->
                                                            draggingId = field.id
                                                            dragOffset = 0f
                                                            dragPointerY =
                                                                handleWindowY + offset.y
                                                            haptics.performHapticFeedback(
                                                                HapticFeedbackType.LongPress)
                                                        },
                                                        onDragEnd = {
                                                            draggingId = null
                                                            dragOffset = 0f
                                                            dragPointerY = Float.NaN
                                                        },
                                                        onDragCancel = {
                                                            draggingId = null
                                                            dragOffset = 0f
                                                            dragPointerY = Float.NaN
                                                        },
                                                        onDrag = { change, amount ->
                                                            change.consume()
                                                            dragOffset += amount.y
                                                            dragPointerY =
                                                                handleWindowY +
                                                                    change.position.y
                                                            reorderByDragOffset(
                                                                field.id)
                                                        }
                                                    )
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.DragHandle, "长按拖动排序",
                                                Modifier.size(24.dp),
                                                tint = if (isDragging)
                                                    MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme
                                                    .onSurfaceVariant)
                                        }
                                        }
                                        Icon(fieldTypeIcon(field.type), null,
                                            Modifier.size(20.dp),
                                            tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        // 字段名小标签：点才改名，值框是主要输入目标
                                        if (editingLabelId == field.id) {
                                            OutlinedTextField(
                                                value = field.label,
                                                onValueChange = { v ->
                                                    updateField(field.id) {
                                                        it.copy(label = v) }
                                                },
                                                label = { Text("字段名") },
                                                placeholder = {
                                                    Text(FieldTypes
                                                        .defaultLabel(field.type))
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(18.dp),
                                                colors = fieldColors(),
                                                keyboardOptions = KeyboardOptions(
                                                    imeAction = ImeAction.Done),
                                                keyboardActions = KeyboardActions(
                                                    onDone = {
                                                        editingLabelId = null
                                                        focusFieldAt(fieldIndex)
                                                    }),
                                                modifier = Modifier.weight(1f)
                                                    .focusRequester(labelFocusers
                                                        .getOrPut(field.id) {
                                                            FocusRequester() })
                                            )
                                            IconButton(onClick = {
                                                editingLabelId = null
                                            }) {
                                                Icon(Icons.Filled.Check,
                                                    "完成改名",
                                                    Modifier.size(20.dp),
                                                    tint = MaterialTheme
                                                        .colorScheme.primary)
                                            }
                                        } else {
                                            Row(
                                                Modifier.clip(RoundedCornerShape(50))
                                                    .background(MaterialTheme
                                                        .colorScheme.surfaceVariant)
                                                    .quietClickable {
                                                        editingLabelId = field.id
                                                    }
                                                    .heightIn(min = 48.dp)
                                                    .padding(horizontal = 12.dp,
                                                        vertical = 7.dp),
                                                verticalAlignment =
                                                    Alignment.CenterVertically
                                            ) {
                                                Text(labelOf(field),
                                                    fontSize = 13.sp, maxLines = 1,
                                                    modifier = Modifier
                                                        .widthIn(max = 132.dp),
                                                    overflow = androidx.compose.ui
                                                        .text.style.TextOverflow
                                                        .Ellipsis,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme
                                                        .onSurfaceVariant)
                                                Spacer(Modifier.width(6.dp))
                                                Icon(Icons.Filled.Edit, "改字段名",
                                                    Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme
                                                        .onSurfaceVariant)
                                            }
                                            Spacer(Modifier.weight(1f))
                                            if (!FieldTypes.inherentSecret(field.type)) {
                                                // 保密开关带文字标签：裸锁图标语义
                                                // 不清（真机反馈），点按有反馈说明
                                                val secretBg by animateColorAsState(
                                                    if (field.secret)
                                                        MaterialTheme.colorScheme
                                                            .primary
                                                    else MaterialTheme.colorScheme
                                                        .surfaceVariant,
                                                    Motion.colorSpring,
                                                    label = "secretChipBg")
                                                val secretFg by animateColorAsState(
                                                    if (field.secret)
                                                        MaterialTheme.colorScheme
                                                            .onPrimary
                                                    else MaterialTheme.colorScheme
                                                        .onSurfaceVariant,
                                                    Motion.colorSpring,
                                                    label = "secretChipFg")
                                                Box(
                                                    Modifier.height(48.dp)
                                                        .semantics {
                                                            selected = field.secret
                                                            contentDescription =
                                                                if (field.secret)
                                                                    "保密已开启，点击关闭"
                                                                else
                                                                    "保密已关闭，点击开启"
                                                        }
                                                        .pressClickable(
                                                            scaleDown = 0.94f,
                                                            role = Role.Switch) {
                                                            val turningOn =
                                                                !field.secret
                                                            updateField(field.id) {
                                                                it.withSecret(turningOn) }
                                                            toast(ctx,
                                                                if (turningOn)
                                                                    "已设为保密：详情打码、默认不进搜索"
                                                                else
                                                                    "已取消保密：详情明文显示")
                                                        },
                                                    contentAlignment =
                                                        Alignment.Center
                                                ) {
                                                Row(
                                                    Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(secretBg)
                                                        // 紧凑小标签：不撑高卡片，
                                                        // 外层 48dp 保证触摸面积
                                                        .height(34.dp)
                                                        .padding(horizontal = 10.dp),
                                                    verticalAlignment =
                                                        Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        if (field.secret)
                                                            Icons.Filled.Lock
                                                        else Icons.Filled.LockOpen,
                                                        null,
                                                        Modifier.size(14.dp),
                                                        tint = secretFg)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("保密",
                                                        color = secretFg,
                                                        fontSize = 12.sp,
                                                        fontWeight =
                                                            FontWeight.SemiBold)
                                                }
                                                }
                                            }
                                            // 与保密开关拉开距离防误触；删除可撤销
                                            Spacer(Modifier.width(14.dp))
                                            IconButton(
                                                modifier = Modifier.size(48.dp),
                                                onClick = {
                                                val idx = fields.indexOfFirst {
                                                    it.id == field.id }
                                                if (idx >= 0) {
                                                    deletedFields.add(
                                                        fields[idx] to idx)
                                                    fields.removeAt(idx)
                                                }
                                                pasteTexts.remove(field.id)
                                                if (editingLabelId == field.id)
                                                    editingLabelId = null
                                            }) {
                                                Icon(Icons.Filled.Delete, "删除字段",
                                                    Modifier.size(20.dp),
                                                    tint = MaterialTheme.colorScheme
                                                        .error)
                                            }
                                        }
                                    }
                                    // 值区常驻：直接点输入框填写，焦点在栏间转移键盘不收回
                                    Column(
                                        Modifier.padding(
                                            start = 8.dp, end = 8.dp,
                                            top = 0.dp, bottom = 10.dp),
                                        verticalArrangement =
                                            Arrangement.spacedBy(8.dp)
                                    ) {
                                    // 按类型渲染值编辑区
                                    when (field.type) {
                                        FieldTypes.PASSWORD -> {
                                            PasswordField(field.value, { v ->
                                                updateField(field.id) {
                                                    it.copy(value = v) }
                                            }, "输入${labelOf(field)}",
                                                imeAction = imeActionFor(fieldIndex),
                                                onImeAction = {
                                                    focusFieldAt(fieldIndex + 1) },
                                                modifier = Modifier.focusRequester(
                                                    valueFocusers.getOrPut(field.id) {
                                                        FocusRequester() }))
                                            StrengthMeter(field.value)
                                            Row(horizontalArrangement =
                                                Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier.weight(1f),
                                                    onClick = {
                                                        generatorForId = field.id
                                                    }) {
                                                    Icon(Icons.Filled.Password, null,
                                                        Modifier.size(17.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("生成器", maxLines = 1, softWrap = false)
                                                }
                                                OutlinedButton(
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier.weight(1f),
                                                    onClick = {
                                                        copySensitive(ctx, "密码",
                                                            field.value)
                                                    }) {
                                                    Icon(Icons.Filled.ContentCopy,
                                                        null, Modifier.size(17.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("复制", maxLines = 1, softWrap = false)
                                                }
                                            }
                                        }
                                        FieldTypes.TOTP -> {
                                            Row(horizontalArrangement =
                                                Arrangement.spacedBy(8.dp)) {
                                                Button(shape = RoundedCornerShape(50),
                                                    modifier = Modifier.weight(1f)
                                                        .height(50.dp),
                                                    onClick = { startScan(field.id) }) {
                                                    Icon(Icons.Filled.QrCodeScanner,
                                                        null, Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("扫码添加", maxLines = 1, softWrap = false)
                                                }
                                                OutlinedButton(
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier.weight(1f)
                                                        .height(50.dp),
                                                    onClick = {
                                                        pasteForId =
                                                            if (pasteForId == field.id)
                                                                null else field.id
                                                    }) {
                                                    Icon(Icons.Filled.ContentPaste,
                                                        null, Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("粘贴链接", maxLines = 1, softWrap = false)
                                                }
                                            }
                                            AnimatedVisibility(
                                                visible = pasteForId == field.id,
                                                enter = expandVertically(Motion.expand,
                                                    expandFrom = Alignment.Top,
                                                    clip = true),
                                                exit = shrinkVertically(Motion.shrink,
                                                    shrinkTowards = Alignment.Top,
                                                    clip = true)) {
                                                Column(verticalArrangement =
                                                    Arrangement.spacedBy(8.dp)) {
                                                    OutlinedTextField(
                                                        value = pasteTexts[field.id]
                                                            ?: "",
                                                        onValueChange = {
                                                            pasteTexts[field.id] = it
                                                        },
                                                        label = {
                                                            Text("粘贴 otpauth:// 链接")
                                                        },
                                                        shape = RoundedCornerShape(18.dp),
                                                        minLines = 2,
                                                        keyboardOptions =
                                                            KeyboardOptions(
                                                                imeAction =
                                                                    ImeAction.Done),
                                                        keyboardActions =
                                                            KeyboardActions(
                                                                onDone = {
                                                                    applyOtpauth(
                                                                        field.id,
                                                                        pasteTexts[field.id]
                                                                            ?: "")
                                                                }),
                                                        colors = fieldColors(),
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Button(shape = RoundedCornerShape(50),
                                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                                        onClick = {
                                                            applyOtpauth(field.id,
                                                                pasteTexts[field.id]
                                                                    ?: "")
                                                        }) { Text("解析并绑定") }
                                                }
                                            }
                                            // 密钥默认掩码显示，点眼睛才明文
                                            PasswordField(field.value, { input ->
                                                if (OtpauthPaste.shouldParse(
                                                        field.value, input))
                                                    applyOtpauth(field.id, input)
                                                else updateField(field.id) {
                                                    it.copy(value = input) }
                                                if (errorFieldId == field.id)
                                                    errorFieldId = null
                                            }, "密钥 Secret（Base32）",
                                                isError = errorFieldId == field.id,
                                                imeAction = imeActionFor(fieldIndex),
                                                onImeAction = {
                                                    focusFieldAt(fieldIndex + 1) },
                                                modifier = Modifier.focusRequester(
                                                    valueFocusers.getOrPut(field.id) {
                                                        FocusRequester() }))
                                            if (field.value.isNotBlank()) {
                                                val clean = field.value.uppercase()
                                                    .replace(" ", "").replace("-", "")
                                                val code = runCatching {
                                                    Totp.code(clean, field.totpDigits,
                                                        field.totpPeriod,
                                                        field.totpAlgorithm, now)
                                                }.getOrNull()
                                                if (code != null) {
                                                    Card(shape = RoundedCornerShape(20.dp),
                                                        colors = CardDefaults.cardColors(
                                                            containerColor =
                                                                MaterialTheme.colorScheme
                                                                    .surfaceVariant),
                                                        modifier = Modifier.fillMaxWidth()
                                                            .clip(RoundedCornerShape(20.dp))
                                                            .clickable {
                                                                copySensitive(ctx,
                                                                    "验证码", code)
                                                            }) {
                                                        Row(Modifier.padding(16.dp),
                                                            verticalAlignment =
                                                                Alignment.CenterVertically) {
                                                            Column(Modifier.weight(1f)) {
                                                                Text("当前验证码（点击复制）",
                                                                    fontSize = 12.sp,
                                                                    color = MaterialTheme
                                                                        .colorScheme
                                                                        .onSurfaceVariant)
                                                                Text(code.chunked(
                                                                        if (code.length == 8)
                                                                            4 else 3)
                                                                        .joinToString(" "),
                                                                    fontSize = 28.sp,
                                                                    fontWeight =
                                                                        FontWeight.Bold,
                                                                    fontFamily =
                                                                        FontFamily.Monospace,
                                                                    color = MaterialTheme
                                                                        .colorScheme.primary)
                                                            }
                                                            CountdownRing(
                                                                Totp.remainingSeconds(
                                                                    field.totpPeriod, now),
                                                                field.totpPeriod)
                                                        }
                                                    }
                                                } else {
                                                    Text("密钥格式不正确，请检查",
                                                        fontSize = 13.sp,
                                                        color = MaterialTheme
                                                            .colorScheme.error)
                                                }
                                                Row(horizontalArrangement =
                                                    Arrangement.spacedBy(8.dp)) {
                                                    SegmentedControl(
                                                        listOf("6 位", "8 位"),
                                                        selected = if (field.totpDigits == 8)
                                                            1 else 0,
                                                        onSelect = { sel ->
                                                            updateField(field.id) {
                                                                it.copy(totpDigits =
                                                                    if (sel == 1) 8 else 6)
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f))
                                                    SegmentedControl(
                                                        listOf("30 秒", "60 秒"),
                                                        selected = if (field.totpPeriod == 60)
                                                            1 else 0,
                                                        onSelect = { sel ->
                                                            updateField(field.id) {
                                                                it.copy(totpPeriod =
                                                                    if (sel == 1) 60 else 30)
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f))
                                                }
                                                SegmentedControl(
                                                    listOf("SHA1", "SHA256", "SHA512"),
                                                    selected = listOf("SHA1", "SHA256",
                                                        "SHA512")
                                                        .indexOf(field.totpAlgorithm)
                                                        .coerceAtLeast(0),
                                                    onSelect = { sel ->
                                                        updateField(field.id) {
                                                            it.copy(totpAlgorithm =
                                                                listOf("SHA1", "SHA256",
                                                                    "SHA512")[sel])
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth())
                                            } else {
                                                Text("扫码、粘贴链接或手动填密钥均可，" +
                                                    "验证码完全离线生成",
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme
                                                        .onSurfaceVariant)
                                            }
                                        }
                                        FieldTypes.NOTE -> {
                                            OutlinedTextField(
                                                value = field.value,
                                                onValueChange = { v ->
                                                    updateField(field.id) {
                                                        it.copy(value = v) }
                                                },
                                                label = { Text("输入${labelOf(field)}") },
                                                shape = RoundedCornerShape(18.dp),
                                                minLines = 2,
                                                colors = fieldColors(),
                                                modifier = Modifier.fillMaxWidth()
                                                    .focusRequester(
                                                        valueFocusers.getOrPut(field.id) {
                                                            FocusRequester() })
                                            )
                                        }
                                        else -> {
                                            if (field.secret) {
                                                PasswordField(field.value, { v ->
                                                    updateField(field.id) {
                                                        it.copy(value = v) }
                                                }, "输入${labelOf(field)}（保密）",
                                                    imeAction =
                                                        imeActionFor(fieldIndex),
                                                    onImeAction = {
                                                        focusFieldAt(
                                                            fieldIndex + 1) },
                                                    modifier = Modifier
                                                        .focusRequester(
                                                            valueFocusers
                                                                .getOrPut(field.id) {
                                                                    FocusRequester()
                                                                }))
                                            } else {
                                                EditorField(field.value, { v ->
                                                    updateField(field.id) {
                                                        it.copy(value = v) }
                                                }, "输入${labelOf(field)}",
                                                    keyboardType = when (field.type) {
                                                        FieldTypes.URL ->
                                                            KeyboardType.Uri
                                                        else -> KeyboardType.Text
                                                    },
                                                    imeAction =
                                                        imeActionFor(fieldIndex),
                                                    onImeAction = {
                                                        focusFieldAt(
                                                            fieldIndex + 1) },
                                                    modifier = Modifier
                                                        .focusRequester(
                                                            valueFocusers
                                                                .getOrPut(field.id) {
                                                                    FocusRequester()
                                                                }))
                                            }
                                        }
                                    }
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        onClick = { showAddField = true }
                    ) {
                        Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp)); Text("添加字段", fontSize = 15.sp)
                    }
                }
                if (!isNew) {
                    OutlinedButton(
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        onClick = { confirmDelete = true }
                    ) { Icon(Icons.Filled.Delete, null, Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp)); Text("删除这条记录") }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }

    // 密码生成器浮层（选好带回填入对应密码字段）
    AnimatedVisibility(
        visible = generatorForId != null,
        enter = slideInVertically(Motion.slideSpring) { it / 8 } + fadeIn(Motion.fadeSpring),
        exit = slideOutVertically(Motion.slideOutSpring) { it / 8 } + fadeOut(Motion.fadeSpring)
    ) {
        PasswordGeneratorPage(
            onClose = { generatorForId = null },
            onUse = { generated ->
                val id = generatorForId
                val current = fields.firstOrNull { it.id == id }?.value
                if (id != null && !current.isNullOrBlank() &&
                    current != generated) {
                    // 已有密码：先确认再覆盖，旧密码不会无声丢失
                    pendingGenerated = id to generated
                } else if (id != null) {
                    updateField(id) { it.copy(value = generated) }
                    generatorForId = null
                    toastSuccess(ctx, "已填入生成的密码")
                }
            }
        )
    }
    // 删字段撤销条
    AnimatedVisibility(
        visible = deletedFields.isNotEmpty(),
        enter = slideInVertically(Motion.slideSpring) { it } + fadeIn(Motion.fadeSpring),
        exit = slideOutVertically(Motion.slideOutSpring) { it } + fadeOut(Motion.fadeSpring),
        modifier = Modifier.align(Alignment.BottomCenter)
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .navigationBarsPadding()
    ) {
        Card(
            shape = RoundedCornerShape(50),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Row(
                Modifier.padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("已删除「${deletedFields.lastOrNull()?.first?.displayLabel() ?: ""}」" +
                    if (deletedFields.size > 1)
                        "（还有 ${deletedFields.size - 1} 个可撤销）" else "",
                    fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    if (deletedFields.isNotEmpty()) {
                        val (field, idx) =
                            deletedFields.removeAt(deletedFields.lastIndex)
                        fields.add(idx.coerceIn(0, fields.size), field)
                    }
                }) { Text("撤销", fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = { deletedFields.clear() }) {
                    Icon(Icons.Filled.Close, "关闭", Modifier.size(18.dp))
                }
            }
        }
    }
    }
    pendingTotpOverwrite?.let { (fieldId, entry) ->
        AlertDialog(
            onDismissRequest = { pendingTotpOverwrite = null },
            title = { Text("覆盖已有二次验证密钥？") },
            text = { Text("这个字段已经绑定了密钥，扫码/粘贴的新密钥将覆盖它。" +
                "覆盖后旧验证码将失效。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingTotpOverwrite = null
                    applyTotpEntry(fieldId, entry)
                }) { Text("覆盖", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingTotpOverwrite = null }) {
                    Text("取消")
                }
            }
        )
    }
    pendingGenerated?.let { (fieldId, generated) ->
        AlertDialog(
            onDismissRequest = { pendingGenerated = null },
            title = { Text("覆盖现有密码？") },
            text = { Text("这个字段已经填了密码，使用生成的密码会覆盖它。" +
                "保存后旧密码只在旧版本里（若开启了更改记录）。") },
            confirmButton = {
                TextButton(onClick = {
                    updateField(fieldId) { it.copy(value = generated) }
                    pendingGenerated = null
                    generatorForId = null
                    toastSuccess(ctx, "已填入生成的密码")
                }) { Text("覆盖", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingGenerated = null }) {
                    Text("取消")
                }
            }
        )
    }
    if (showSmartPaste) {
        SmartPasteDialog(
            titleBlank = title.isBlank(),
            existingFields = fields.toList(),
            onDismiss = {
                showSmartPaste = false; NavRestore.smartPasteText = "" },
            onApply = { applySmartPaste(it) })
    }
    if (showAddField) {
        AddFieldDialog(
            onDismiss = { showAddField = false },
            onPick = { type, label ->
                // 自定义/备注标签留空占位，聚焦后直接打字命名
                val item = FieldItem.of(type,
                    if (type == FieldTypes.TEXT ||
                        type == FieldTypes.NOTE) "" else label)
                fields.add(item)
                showAddField = false
                // 标签留空的类型先改名，其余直接聚焦值输入框
                editingLabelId = if (item.label.isBlank()) item.id else null
                focusFieldId = item.id
            }
        )
    }
    if (showNewCategory) {
        CategoryEditDialog(
            initial = null,
            existingNames = data.categories.map { it.name },
            onDismiss = { showNewCategory = false },
            onSave = { cat ->
                data.categories.add(cat)
                categoryId = cat.id
                onCategoriesChanged()
                showNewCategory = false
            }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("删除记录？") },
            text = { Text("「${initial.title}」将移入回收站，30 天内可在「备份与数据」里恢复。") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            }
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("放弃未保存的修改？") },
            text = { Text("当前编辑内容还没有保存，返回将丢失这些修改。") },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onClose() }) {
                    Text("放弃修改", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("继续编辑") }
            }
        )
    }
    if (confirmEmptySave) {
        val emptyFields = fields.filter { f ->
            f.value.isBlank() &&
                !(f.label.trim().isNotBlank() &&
                    f.label.trim() != FieldTypes.defaultLabel(f.type) &&
                    f.type != FieldTypes.TOTP)
        }
        val emptyCount = emptyFields.size
        AlertDialog(
            onDismissRequest = { confirmEmptySave = false },
            title = { Text("有 $emptyCount 个空字段") },
            text = { Text("保存时以下空字段将被删除：" +
                emptyFields.joinToString("、") { "「${labelOf(it)}」" } +
                "。改过名的空字段会保留。确定继续吗？",
                modifier = Modifier.heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = { confirmEmptySave = false; doSave() }) {
                    Text("继续保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptySave = false }) { Text("返回填写") }
            }
        )
    }
}

/** 添加字段菜单：常用 5 种 + 自定义，不堆仅标签不同的例子模板。
 *  手机号/身份证等用自定义字段改名，保密与否在字段上开关调。 */
@Composable
fun AddFieldDialog(onDismiss: () -> Unit, onPick: (String, String) -> Unit) {
    val options = listOf(
        Triple(FieldTypes.USERNAME, "账号", "登录账号，可多个"),
        Triple(FieldTypes.PASSWORD, "密码", "带生成器与强度提示，默认保密"),
        Triple(FieldTypes.URL, "链接", "网址，可打开/复制"),
        Triple(FieldTypes.TOTP, "二次验证", "扫码/粘贴/手填密钥，默认保密"),
        Triple(FieldTypes.NOTE, "备注", "多行文本"),
        Triple(FieldTypes.TEXT, "自定义字段", "自己起名，如手机号、身份证；保密可开关")
    )
    ElasticDialog(onDismiss) {
        Text("添加字段", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("账号等字段也能单独开保密，点字段上的「保密」小标签即可",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
            options.forEach { (type, label, desc) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .pressClickable(scaleDown = 0.98f) { onPick(type, label) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(fieldTypeIcon(type), null, Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        if (desc.isNotBlank()) Text(desc, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.Add, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        TextButton(onClick = onDismiss,
            modifier = Modifier.align(Alignment.End)) { Text("取消") }
    }
}

/**
 * 粘贴整段智能填充：粘贴一整段文字，识别出账号/密码/链接/二次验证等，
 * 先预览勾选再填入。保密项预览打码；填入只填空字段或新增字段，
 * 绝不覆盖已有内容（标题已有时该项直接禁用）。
 */
@Composable
fun SmartPasteDialog(titleBlank: Boolean, existingFields: List<FieldItem>,
                     onDismiss: () -> Unit,
                     onApply: (List<SmartPaste.Item>) -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf(NavRestore.smartPasteText) }
    SideEffect {
        if (Session.unlocked) NavRestore.smartPasteText = text
    }
    var result by remember { mutableStateOf<SmartPaste.Result?>(null) }
    var checked by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var error by remember { mutableStateOf("") }

    fun actionNote(item: SmartPaste.Item): String = when {
        item.isTitle ->
            if (titleBlank) "填入标题" else "标题已有内容，不会覆盖"
        existingFields.any {
            it.type == item.type && it.value.isBlank() &&
                (item.type != FieldTypes.TEXT ||
                    it.label.trim() == item.label || it.label.isBlank())
        } -> "填入已有的空字段"
        existingFields.any { it.type == item.type && it.value.isNotBlank() } ->
            "已有同类字段，新增一个，不覆盖原有"
        else -> "新增字段"
    }
    fun selectable(item: SmartPaste.Item) = !item.isTitle || titleBlank

    ElasticDialog(onDismiss) {
        Text("粘贴整段，自动拆分", fontSize = 19.sp,
            fontWeight = FontWeight.Bold)
        Text("把账号、密码、链接、二次验证混在一起的一段文字粘进来，" +
            "自动识别拆到对应字段；识别不了的进备注，一字不丢。" +
            "填入前先预览确认，不会覆盖已有内容。",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        val res = result
        if (res == null) {
            Column(
                Modifier.heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it.take(SmartPaste.MAX_TEXT_LENGTH); error = ""
                },
                label = { Text("粘贴整段文字") },
                placeholder = {
                    Text("如：\n微信\n账号：xxx\n密码：yyy\n链接：https://…")
                },
                shape = RoundedCornerShape(18.dp),
                minLines = 5, maxLines = 8,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth())
            if (error.isNotBlank()) {
                Text(error, fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error)
            }
            }
            // 并排按钮收内边距 + 文字单行：默认内边距 24dp 时
            // 「从剪贴板粘贴」在半宽按钮里被挤换行、字吞一半
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(
                        horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).height(50.dp),
                    onClick = {
                        val cm = ctx.getSystemService(
                            Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = runCatching {
                            cm.primaryClip?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)?.coerceToText(ctx)?.toString()
                        }.getOrNull()
                        if (clip.isNullOrBlank()) {
                            error = "剪贴板里没有文字，先复制整段再来"
                        } else {
                            text = clip.take(SmartPaste.MAX_TEXT_LENGTH)
                            error = ""
                        }
                    }) {
                    Icon(Icons.Filled.ContentPaste, null,
                        Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("从剪贴板粘贴", maxLines = 1, softWrap = false)
                }
                Button(
                    enabled = text.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(
                        horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).height(50.dp),
                    onClick = {
                        val parsed = SmartPaste.parse(text)
                        if (parsed.isEmpty) {
                            error = "没识别出内容，检查一下粘贴的文字"
                        } else {
                            result = parsed
                            checked = parsed.items.indices
                                .filter { selectable(parsed.items[it]) }
                                .toSet()
                            error = ""
                        }
                    }) { Text("识别预览", maxLines = 1, softWrap = false) }
            }
            TextButton(onClick = onDismiss,
                modifier = Modifier.align(Alignment.End)) { Text("取消") }
        } else {
            Text("识别出 ${res.items.size} 项，勾选要填入的：",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(
                Modifier.heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                res.items.forEachIndexed { index, item ->
                    val canPick = selectable(item)
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme
                                .surfaceVariant)
                            .clickable(enabled = canPick) {
                                checked = if (index in checked) {
                                    checked - index
                                } else checked + index
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = index in checked,
                            enabled = canPick,
                            onCheckedChange = { on ->
                                checked = if (on) checked + index
                                    else checked - index
                            })
                        Icon(
                            if (item.isTitle) Icons.Filled.Label
                            else fieldTypeIcon(item.type),
                            null, Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.label, fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold)
                            Text(item.previewValue(), fontSize = 13.sp,
                                maxLines = 3,
                                overflow = androidx.compose.ui.text.style
                                    .TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                            Text(actionNote(item), fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(
                        horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).height(50.dp),
                    onClick = { result = null }) {
                    Text("重新粘贴", maxLines = 1, softWrap = false) }
                Button(
                    enabled = checked.isNotEmpty(),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(
                        horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).height(50.dp),
                    onClick = {
                        onApply(res.items.filterIndexed { i, _ ->
                            i in checked
                        })
                    }) { Text("填入所选（${checked.size}）",
                        maxLines = 1, softWrap = false) }
            }
        }
    }
}

@Composable
fun EditorField(value: String, onChange: (String) -> Unit, label: String,
                keyboardType: KeyboardType = KeyboardType.Text,
                modifier: Modifier = Modifier, isError: Boolean = false,
                imeAction: ImeAction = ImeAction.Next,
                onImeAction: (() -> Unit)? = null) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = { Session.noteInteraction(); onChange(it) },
        label = { Text(label) },
        singleLine = true, shape = RoundedCornerShape(18.dp),
        isError = isError,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction?.invoke()
                ?: focusManager.moveFocus(
                    androidx.compose.ui.focus.FocusDirection.Down) },
            onDone = { onImeAction?.invoke()
                ?: focusManager.clearFocus() },
            onGo = { onImeAction?.invoke() },
            onSearch = { onImeAction?.invoke() }
        ),
        colors = fieldColors(),
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp)
    )
}

@Composable
fun CountdownRing(remaining: Int, period: Int, size: Int = 28) {
    val progress by animateFloatAsState(
        targetValue = remaining.toFloat() / period,
        animationSpec = Motion.ring, label = "ring"
    )
    val ringColor = if (remaining <= 5) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.primary
    val strokeDp = (size / 9f).coerceIn(2.5f, 5f)
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(
                color = ringColor.copy(alpha = 0.18f), startAngle = -90f, sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor, startAngle = -90f, sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Text("$remaining",
            fontSize = if (size <= 30) 10.sp else 13.sp,
            fontWeight = FontWeight.SemiBold)
    }
}

// ================= 二次验证 =================
@Composable
fun TotpPage(activity: MainActivity, data: VaultData, save: () -> Unit,
             version: Int = 0, addTrigger: Int = 0, autoScan: Boolean = false,
             onTriggerConsumed: () -> Unit = {},
             onEditRecord: (String) -> Unit = {},
             editEntryId: String? = null,
             onEditEntryConsumed: () -> Unit = {}) {
    val ctx = LocalContext.current
    // 从 NavRestore 恢复添加/编辑浮层：滑动切换结束 Activity
    // 回来停在原操作（扫码不自动重开，避免回来就弹相机）
    var showAdd by remember { mutableStateOf(NavRestore.totpShowAdd &&
        (NavRestore.totpEditingId == null ||
            data.totps.any { it.id == NavRestore.totpEditingId })) }
    var showAddChoice by remember { mutableStateOf(false) }
    var editing by remember {
        mutableStateOf(NavRestore.totpEditingId?.let { id ->
            data.totps.firstOrNull { it.id == id }?.copy()
        })
    }
    SideEffect {
        if (Session.unlocked) {
            NavRestore.totpShowAdd = showAdd
            NavRestore.totpEditingId = editing?.id
        }
    }
    var scanOnOpen by remember { mutableStateOf(false) }
    var confirmDeleteEntry by remember { mutableStateOf<TotpEntry?>(null) }
    LaunchedEffect(editEntryId) {
        if (editEntryId != null) {
            data.totps.firstOrNull { it.id == editEntryId }?.let {
                editing = it.copy(); scanOnOpen = false; showAdd = true
            }
            onEditEntryConsumed()
        }
    }
    LaunchedEffect(addTrigger) {
        if (addTrigger > 0) {
            editing = null; scanOnOpen = autoScan; showAdd = true
            onTriggerConsumed()
        }
    }

    // 独立条目 + 密码库记录内嵌 TOTP（remember：250ms tick 不重建）
    val recordTotps = remember(version) { data.activeRecords.flatMap { rec ->
        rec.fields.filter { it.type == FieldTypes.TOTP && it.value.isNotBlank() }
            .map { f ->
                TotpEntry(id = "rec:" + rec.id + ":" + f.id, issuer = rec.title,
                    account = rec.firstField(FieldTypes.USERNAME)
                            ?.takeIf { !rec.isSecretField(it) }?.value ?: "",
                    secret = f.value, digits = f.totpDigits,
                    period = f.totpPeriod, algorithm = f.totpAlgorithm)
            }
    } }
    val all = data.totps + recordTotps

    // 添加/编辑浮层打开时，返回先关浮层而不是切 tab / 退出
    BackHandler(enabled = showAdd) { showAdd = false; scanOnOpen = false }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // 添加入口只保留右下角一个主按钮，点开选扫码/手动
            PageHeader("验证器", "")
            if (all.isEmpty()) {
                EmptyHint(Icons.Outlined.Timer, "暂无验证码",
                    "点右下角 + 扫码或手动添加")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(
                        if (ctx.listDensity == 0) 8.dp else 10.dp)
                ) {
                    itemsIndexed(all, key = { _, it -> it.id }) { index, entry ->
                        TotpCard(entry, Modifier.entrance(index).animateItem(
                                fadeInSpec = Motion.fadeSpring,
                                fadeOutSpec = Motion.fadeSpring),
                            compact = ctx.listDensity == 0,
                            onCopy = { code -> copySensitive(ctx, "验证码", code) },
                            onEdit = {
                                if (!entry.id.startsWith("rec:")) {
                                    editing = entry.copy(); showAdd = true
                                } else {
                                    // 记录内嵌验证码直达该记录编辑页（73）
                                    val recId = entry.id.removePrefix("rec:")
                                        .substringBeforeLast(":")
                                    onEditRecord(recId)
                                }
                            },
                            // 独立条目可从长按菜单删除；记录内嵌的去记录里删
                            onDelete = if (entry.id.startsWith("rec:")) null
                                else ({ confirmDeleteEntry = entry }))
                    }
                    item { Spacer(Modifier.height(96.dp)) }
                }
            }
        }
        PressFab(Icons.Filled.Add, "添加验证码",
            Modifier.align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)) {
            showAddChoice = true
        }
        if (showAddChoice) {
            ElasticDialog(onDismiss = { showAddChoice = false }) {
                Text("添加验证码", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .pressClickable(scaleDown = 0.98f) {
                            showAddChoice = false
                            editing = null; scanOnOpen = true; showAdd = true
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.QrCodeScanner, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("扫码添加", fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("扫描网站给出的 otpauth 二维码", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .pressClickable(scaleDown = 0.98f) {
                            showAddChoice = false
                            editing = null; scanOnOpen = false; showAdd = true
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Keyboard, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("手动添加", fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text("粘贴链接或手动输入密钥", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        confirmDeleteEntry?.let { entry ->
            AlertDialog(
                onDismissRequest = { confirmDeleteEntry = null },
                title = { Text("删除验证码？") },
                text = { Text("「${entry.issuer.ifBlank { "未命名" }}」的" +
                    "二次验证将被删除，删后无法再生成验证码，" +
                    "请确认网站那边已解绑或另有备份。") },
                confirmButton = {
                    TextButton(onClick = {
                        data.totps.removeAll { it.id == entry.id }
                        VaultStore.requestTracePurge()
                        save(); confirmDeleteEntry = null
                        toastSuccess(ctx, "已删除")
                    }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeleteEntry = null }) {
                        Text("取消")
                    }
                }
            )
        }
        AnimatedVisibility(
            visible = showAdd,
            enter = slideInHorizontally(Motion.slideSpring) { it / 4 } + fadeIn(Motion.fadeSpring),
            exit = slideOutHorizontally(Motion.slideOutSpring) { it / 4 } + fadeOut(Motion.fadeSpring)
        ) {
          key(editing?.id ?: "new") {
            TotpEditor(
                activity = activity,
                initial = editing,
                autoScan = scanOnOpen,
                onClose = {
                    showAdd = false; scanOnOpen = false
                    NavRestore.totpDraft = null
                },
                onSave = { entry ->
                    val idx = data.totps.indexOfFirst { it.id == entry.id }
                    if (idx >= 0) data.totps[idx] = entry else data.totps.add(entry)
                    save(); showAdd = false; NavRestore.totpDraft = null
                    toastSuccess(ctx, "已保存")
                },
                onDelete = { entry ->
                    data.totps.removeAll { it.id == entry.id }
                    // 彻底删除同步清 .bak/旧快照，密钥不能再从自动留底恢复
                    VaultStore.requestTracePurge()
                    save(); showAdd = false; NavRestore.totpDraft = null
                    toastSuccess(ctx, "已删除")
                }
            )
          }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TotpCard(entry: TotpEntry, modifier: Modifier = Modifier,
             compact: Boolean = true,
             onCopy: (String) -> Unit, onEdit: () -> Unit,
             onDelete: (() -> Unit)? = null) {
    // 倒计时只在本卡内刷新（250ms 对齐到整秒边界），
    // 不再整页 250ms 重组耗电掉帧（65）；离屏卡片不组合不 tick
    var now by remember(entry.id) {
        mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(entry.id, entry.period) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250 - (now % 250))
        }
    }
    val code = runCatching {
        Totp.code(entry.secret, entry.digits, entry.period, entry.algorithm, now)
    }.getOrNull()
    val remaining = Totp.remainingSeconds(entry.period, now)
    var copied by remember(entry.id) { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1200); copied = false } }
    var menuOpen by remember(entry.id) { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val isRecordEntry = entry.id.startsWith("rec:")
    // 长按菜单 600ms 防滑动停顿误触（与多选同口径）
    val baseViewConfig = LocalViewConfiguration.current
    val cardViewConfig = remember(baseViewConfig) {
        object : ViewConfiguration by baseViewConfig {
            override val longPressTimeoutMillis: Long =
                LongPressTimeoutMillis
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides cardViewConfig) {
    Box(modifier) {
    Card(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .semantics {
                contentDescription = entry.issuer.ifBlank { "未命名" } +
                    if (code != null) "，点按复制验证码，长按打开菜单"
                    else "，密钥无效，点按打开菜单"
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                onClick = {
                    if (code != null) { onCopy(code); copied = true }
                    else menuOpen = true
                },
                // 长按先弹菜单不直进编辑，防误触（真机反馈）；
                // 震动确认长按已触发，松手选菜单项才执行
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                }
            ),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.padding(
                horizontal = if (compact) 14.dp else 16.dp,
                vertical = if (compact) 10.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(entry.issuer.ifBlank { entry.account },
                size = if (compact) 40 else 48)
            Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (compact && entry.account.isNotBlank())
                        "${entry.issuer.ifBlank { "未命名" }} · ${entry.account}"
                    else entry.issuer.ifBlank { "未命名" },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (compact) 14.sp else 15.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (!compact && entry.account.isNotBlank()) {
                    Text(entry.account, fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (code != null) {
                    // 验证码切换时淡入动画；复制成功短暂变对勾色给反馈
                    AnimatedContent(
                        targetState = code,
                        transitionSpec = {
                            (fadeIn(Motion.fadeSpring) +
                                slideInVertically(Motion.slideSpring) { it / 4 })
                                .togetherWith(fadeOut(Motion.fadeSpring))
                        }, label = "code"
                    ) { c ->
                        Text(
                            c.chunked(if (c.length == 8) 4 else 3).joinToString(" "),
                            fontSize = if (compact) 26.sp else 30.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace, letterSpacing = 2.sp,
                            color = if (remaining <= 5)
                                    MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Text("密钥无效，长按菜单里编辑修正",
                        color = MaterialTheme.colorScheme.error)
                }
            }
            // 右侧只留小秒圈（复制整行点按、编辑进长按菜单，
            // 不再三件挤一排）；复制成功秒圈换成对勾 1.2 秒
            if (copied) {
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.CheckCircle, "已复制",
                        Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
            } else {
                CountdownRing(remaining, entry.period,
                    size = if (compact) 28 else 32)
            }
        }
    }
    DropdownMenu(expanded = menuOpen,
        onDismissRequest = { menuOpen = false }) {
        if (code != null) {
            DropdownMenuItem(
                text = { Text("复制验证码") },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                onClick = {
                    menuOpen = false; onCopy(code); copied = true
                })
        }
        DropdownMenuItem(
            text = { Text(if (isRecordEntry) "编辑所在记录" else "编辑") },
            leadingIcon = { Icon(Icons.Filled.Edit, null) },
            onClick = { menuOpen = false; onEdit() })
        if (onDelete != null) {
            DropdownMenuItem(
                text = {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                },
                leadingIcon = {
                    Icon(Icons.Filled.Delete, null,
                        tint = MaterialTheme.colorScheme.error)
                },
                onClick = { menuOpen = false; onDelete() })
        }
    }
    }
    }
}

@Composable
fun TotpEditor(activity: MainActivity, initial: TotpEntry?, autoScan: Boolean = false,
               onClose: () -> Unit,
               onSave: (TotpEntry) -> Unit, onDelete: (TotpEntry) -> Unit) {
    val ctx = LocalContext.current
    // Activity 重建恢复表单草稿（id 对得上才用，防串到别的条目）
    val start = NavRestore.totpDraft?.takeIf {
        (initial == null && NavRestore.totpEditingId == null) ||
            it.id == initial?.id
    } ?: initial
    var issuer by remember { mutableStateOf(start?.issuer ?: "") }
    var account by remember { mutableStateOf(start?.account ?: "") }
    var secret by remember { mutableStateOf(start?.secret ?: "") }
    var digits by remember { mutableIntStateOf(start?.digits ?: 6) }
    var period by remember { mutableIntStateOf(start?.period ?: 30) }
    var algorithm by remember { mutableStateOf(start?.algorithm ?: "SHA1") }
    LaunchedEffect(issuer, account, secret, digits, period, algorithm) {
        if (Session.unlocked) {
            NavRestore.totpDraft = TotpEntry(
                id = initial?.id ?: NavRestore.totpDraft?.id
                    ?: java.util.UUID.randomUUID().toString(),
                issuer = issuer, account = account, secret = secret,
                digits = digits, period = period, algorithm = algorithm)
        }
    }
    var otpauth by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var pendingOverwrite by remember { mutableStateOf<TotpEntry?>(null) }

    fun isDirty(): Boolean =
        issuer != (initial?.issuer ?: "") ||
            account != (initial?.account ?: "") ||
            secret != (initial?.secret ?: "") ||
            digits != (initial?.digits ?: 6) ||
            period != (initial?.period ?: 30) ||
            algorithm != (initial?.algorithm ?: "SHA1") ||
            otpauth.isNotBlank()
    fun requestClose() {
        if (isDirty()) confirmDiscard = true else onClose()
    }
    fun applyEntry(entry: TotpEntry) {
        issuer = entry.issuer; account = entry.account; secret = entry.secret
        digits = entry.digits; period = entry.period; algorithm = entry.algorithm
        otpauth = ""
        toastSuccess(ctx, "已解析 otpauth 链接")
    }
    fun applyOtpauth(text: String) {
        runCatching { Totp.parseOtpauth(text) }
            .onSuccess { entry ->
                val hasManual = secret.isNotBlank() || issuer.isNotBlank() ||
                    account.isNotBlank()
                if (hasManual &&
                    Totp.normalizeSecret(secret) != entry.secret) {
                    pendingOverwrite = entry
                } else applyEntry(entry)
            }
            .onFailure { toastError(ctx, "解析失败：" +
                FriendlyError.message(it, "链接格式不正确")) }
    }
    fun startScan() {
        NavRestore.scanTarget = "totp"
        activity.scanCallback = { contents ->
            if (contents == null) toast(ctx, "已取消扫码")
            else applyOtpauth(contents)
        }
        activity.suppressLockOnce()
        IntentIntegrator(activity)
            .setCaptureActivity(SecureCaptureActivity::class.java)
            .setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
            .setPrompt("扫描二次验证二维码")
            .setBeepEnabled(false)
            .initiateScan()
    }
    LaunchedEffect(Unit) {
        val contents = NavRestore.pendingScanContents
        if (contents != null && NavRestore.scanTarget == "totp") {
            NavRestore.pendingScanContents = null
            NavRestore.scanTarget = null
            applyOtpauth(contents)
        } else if (autoScan && initial == null) startScan()
    }
    BackHandler { requestClose() }

    Surface(Modifier.fillMaxSize().imePadding(),
        color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { requestClose() }) {
                    Icon(Icons.Filled.ArrowBack, "返回") }
                Text(if (initial == null) "添加二次验证" else "编辑二次验证",
                    fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                Button(shape = RoundedCornerShape(50), onClick = {
                    val clean = Totp.normalizeSecret(secret)
                    val err = Totp.validateSecret(clean)
                        ?: Totp.validateParams(digits, period, algorithm)
                    if (err != null) { toastError(ctx, err); return@Button }
                    onSave(TotpEntry(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        issuer = issuer.trim(), account = account.trim(), secret = clean,
                        digits = digits, period = period, algorithm = algorithm
                    ))
                }) { Text("保存") }
            }
            Column(
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (initial == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).height(50.dp),
                            onClick = { startScan() }) {
                            Icon(Icons.Filled.QrCodeScanner, null)
                            Spacer(Modifier.width(8.dp)); Text("扫码添加", maxLines = 1, softWrap = false)
                        }
                    }
                    OutlinedTextField(
                        value = otpauth, onValueChange = { otpauth = it },
                        label = { Text("或粘贴 otpauth:// 链接") },
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = { applyOtpauth(otpauth) }),
                        shape = RoundedCornerShape(18.dp), minLines = 2,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        onClick = { applyOtpauth(otpauth) }) { Text("解析链接") }
                    HorizontalDivider()
                }
                EditorField(issuer, { issuer = it }, "服务名称（如 GitHub、微信）",
                    imeAction = ImeAction.Next)
                EditorField(account, { account = it }, "账号",
                    imeAction = ImeAction.Next)
                // 密钥默认掩码显示，点眼睛才明文
                PasswordField(secret, { secret = it }, "密钥 Secret（Base32）",
                    imeAction = ImeAction.Done)
                Text("位数", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SegmentedControl(listOf("6 位", "8 位"),
                    selected = if (digits == 8) 1 else 0,
                    onSelect = { digits = if (it == 1) 8 else 6 },
                    modifier = Modifier.fillMaxWidth(0.6f))
                Text("周期", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SegmentedControl(listOf("30 秒", "60 秒"),
                    selected = if (period == 60) 1 else 0,
                    onSelect = { period = if (it == 1) 60 else 30 },
                    modifier = Modifier.fillMaxWidth(0.6f))
                Text("算法", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SegmentedControl(listOf("SHA1", "SHA256", "SHA512"),
                    selected = listOf("SHA1", "SHA256", "SHA512").indexOf(algorithm)
                        .coerceAtLeast(0),
                    onSelect = { algorithm = listOf("SHA1", "SHA256", "SHA512")[it] },
                    modifier = Modifier.fillMaxWidth())
                if (initial != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        onClick = { confirmDelete = true }
                    ) { Icon(Icons.Filled.Delete, null, Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp)); Text("删除") }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("放弃未保存的修改？") },
            text = { Text("当前编辑内容还没有保存，返回将丢失这些修改。") },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onClose() }) {
                    Text("放弃修改", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text("继续编辑")
                }
            }
        )
    }
    pendingOverwrite?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingOverwrite = null },
            title = { Text("覆盖已填写的内容？") },
            text = { Text("扫码/粘贴的密钥将覆盖当前已填写的服务、账号与密钥。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingOverwrite = null; applyEntry(entry)
                }) { Text("覆盖", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingOverwrite = null }) {
                    Text("取消")
                }
            }
        )
    }
    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("删除二次验证？") },
            text = { Text("删除后将无法生成「${initial.issuer}」的验证码，请确认已在其他地方备份密钥。") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(initial) }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            }
        )
    }
}

// ================= 密码生成器（独立页面） =================
@Composable
fun ToolPageHeader(title: String, subtitle: String, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) { Icon(Icons.Filled.ArrowBack, "返回") }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PasswordGeneratorPage(onClose: () -> Unit,
                          onUse: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    // 类型：0 随机密码 / 1 PIN 码 / 2 口令短语
    // 生成器偏好持久化：下次打开沿用上次的长度/字符类（只存选项不存结果）
    var type by remember { mutableIntStateOf(ctx.genType.coerceIn(0, 2)) }
    var wordCount by remember {
        mutableFloatStateOf(ctx.genWords.coerceIn(3, 8).toFloat()) }
    var phraseCapital by remember { mutableStateOf(true) }
    var phraseNumber by remember { mutableStateOf(true) }
    var pwLength by remember {
        mutableFloatStateOf(ctx.genLength.coerceIn(8, 64).toFloat()) }
    var pinLength by remember {
        mutableFloatStateOf(ctx.genPinLength.coerceIn(4, 12).toFloat()) }
    var lower by remember { mutableStateOf(ctx.genFlags and 1 != 0) }
    var upper by remember { mutableStateOf(ctx.genFlags and 2 != 0) }
    var digits by remember { mutableStateOf(ctx.genFlags and 4 != 0) }
    var symbols by remember { mutableStateOf(ctx.genFlags and 8 != 0) }
    var readable by remember { mutableStateOf(ctx.genFlags and 16 != 0) }
    fun persistGenPrefs() {
        ctx.genType = type
        ctx.genWords = wordCount.toInt()
        ctx.genLength = pwLength.toInt()
        ctx.genPinLength = pinLength.toInt()
        ctx.genFlags = (if (lower) 1 else 0) or (if (upper) 2 else 0) or
            (if (digits) 4 else 0) or (if (symbols) 8 else 0) or
            (if (readable) 16 else 0)
    }
    // 最近生成：只存内存（GenHistory），锁定时清除，绝不落盘；
    // 误点刷新可回退，也可在下方历史列表里复制/清空
    var historyTick by remember { mutableIntStateOf(0) }
    fun freshValue(): String = when (type) {
        1 -> PasswordGen.generatePin(pinLength.toInt())
        2 -> PasswordGen.generatePassphrase(
            wordCount.toInt(), phraseCapital, phraseNumber)
        else -> PasswordGen.generate(pwLength.toInt(), lower, upper,
            digits, symbols, readable)
    }
    var generated by remember { mutableStateOf(freshValue()) }
    fun regen(pushHistory: Boolean = true) {
        if (pushHistory && generated.isNotEmpty()) {
            GenHistory.add(generated); historyTick++
        }
        generated = freshValue()
        persistGenPrefs()
    }
    // 滑杆拖动只在开始时把当前值入历史，拖动中不刷屏历史
    var sliderHistoryPushed by remember { mutableStateOf(false) }
    fun sliderRegen() {
        if (!sliderHistoryPushed) {
            if (generated.isNotEmpty()) {
                GenHistory.add(generated); historyTick++
            }
            sliderHistoryPushed = true
        }
        regen(pushHistory = false)
    }
    fun undoGen() {
        val prev = GenHistory.list().firstOrNull() ?: return
        GenHistory.add(generated)
        generated = prev
        historyTick++
    }
    BackHandler { onClose() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            ToolPageHeader("密码生成器", "", onClose)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 结果大卡片
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        Modifier.background(
                            Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), Color.Transparent),
                                radius = 650f))
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(when (type) {
                                        1 -> "生成的 PIN 码"
                                        2 -> "生成的口令短语"
                                        else -> "生成的密码"
                                    },
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f))
                                if (historyTick >= 0 && !GenHistory.isEmpty()) {
                                    // 带「上一个」小字：裸弯箭头看不出用途
                                    Row(
                                        Modifier.clip(RoundedCornerShape(50))
                                            .pressClickable(scaleDown = 0.94f) {
                                                undoGen()
                                            }
                                            .padding(horizontal = 8.dp,
                                                vertical = 6.dp),
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Undo, null,
                                            Modifier.size(17.dp),
                                            tint = MaterialTheme.colorScheme
                                                .onSurfaceVariant)
                                        Spacer(Modifier.width(3.dp))
                                        Text("上一个", fontSize = 12.sp,
                                            maxLines = 1, softWrap = false,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { regen() }) {
                                    Icon(Icons.Filled.Refresh, "换一个",
                                        tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            AnimatedContent(targetState = generated, label = "gen",
                                transitionSpec = {
                                    (fadeIn(Motion.fadeSpring) +
                                        slideInVertically(Motion.slideSpring) { it / 4 })
                                        .togetherWith(fadeOut(Motion.fadeSpring))
                                }
                            ) { pw ->
                                Text(pw, fontFamily = FontFamily.Monospace,
                                    fontSize = if (type == 1) 40.sp
                                        else if (type == 2) 20.sp else 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(vertical = 10.dp))
                            }
                            if (type != 1) StrengthMeter(generated)
                            if (type == 2) Text(
                                "易记短语适合当主密码；账号密码仍建议随机长密码",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                            else if (type == 1) Text("PIN 码建议只用于设备解锁等场景，重要账号请用随机密码",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                SegmentedControl(
                    options = listOf("随机密码", "PIN 码", "口令短语"),
                    selected = type,
                    onSelect = { type = it; regen() },
                    modifier = Modifier.fillMaxWidth())

                // 选项卡
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        if (type == 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("长度", fontSize = 15.sp,
                                    modifier = Modifier.weight(1f))
                                Text("${pwLength.toInt()} 位", fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(value = pwLength,
                                onValueChange = {
                                    pwLength = it; sliderRegen() },
                                onValueChangeFinished = {
                                    sliderHistoryPushed = false
                                    persistGenPrefs() },
                                valueRange = 8f..40f, steps = 31)
                            GenSwitch("小写字母 a-z", lower) {
                                lower = it
                                if (!lower && !upper && !digits && !symbols) lower = true
                                regen()
                            }
                            GenSwitch("大写字母 A-Z", upper) {
                                upper = it
                                if (!lower && !upper && !digits && !symbols) upper = true
                                regen()
                            }
                            GenSwitch("数字 0-9", digits) {
                                digits = it
                                if (!lower && !upper && !digits && !symbols) digits = true
                                regen()
                            }
                            GenSwitch("符号 !@#\$%", symbols) {
                                symbols = it
                                if (!lower && !upper && !digits && !symbols) symbols = true
                                regen()
                            }
                            GenSwitch("排除易混淆字符（0/O、1/l 等）", readable) {
                                readable = it; regen()
                            }
                        } else if (type == 2) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("词数", fontSize = 15.sp,
                                    modifier = Modifier.weight(1f))
                                Text("${wordCount.toInt()} 个词", fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(value = wordCount,
                                onValueChange = {
                                    wordCount = it; sliderRegen() },
                                onValueChangeFinished = {
                                    sliderHistoryPushed = false
                                    persistGenPrefs() },
                                valueRange = 3f..8f, steps = 4)
                            GenSwitch("首字母大写", phraseCapital) {
                                phraseCapital = it; regen()
                            }
                            GenSwitch("末尾加一位数字", phraseNumber) {
                                phraseNumber = it; regen()
                            }
                            Text("词越多越难猜：5 个词约 40 bit，" +
                                "当主密码建议 5 个词以上",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("位数", fontSize = 15.sp,
                                    modifier = Modifier.weight(1f))
                                Text("${pinLength.toInt()} 位", fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(value = pinLength,
                                onValueChange = {
                                    pinLength = it; sliderRegen() },
                                onValueChangeFinished = {
                                    sliderHistoryPushed = false
                                    persistGenPrefs() },
                                valueRange = 4f..12f, steps = 7)
                            Text("纯数字，适合门锁、银行卡等 PIN 场景",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (historyTick >= 0 && !GenHistory.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("最近生成", fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    GenHistory.clear(); historyTick++
                                }) { Text("清空") }
                            }
                            GenHistory.list().forEach { value ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .heightIn(min = 44.dp),
                                    verticalAlignment =
                                        Alignment.CenterVertically
                                ) {
                                    Text(value,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp, maxLines = 1,
                                        overflow = androidx.compose.ui.text
                                            .style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f))
                                    IconButton(
                                        modifier = Modifier.size(44.dp),
                                        onClick = {
                                            copySensitive(ctx, "密码", value)
                                        }) {
                                        Icon(Icons.Filled.ContentCopy,
                                            "复制这条旧版本",
                                            Modifier.size(18.dp),
                                            tint = MaterialTheme
                                                .colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            // 底部主按钮
            Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                .navigationBarsPadding()) {
                Button(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    onClick = {
                        if (onUse != null) onUse(generated)
                        else copySensitive(ctx,
                            if (type == 1) "PIN 码" else "密码", generated)
                    }
                ) {
                    Icon(
                        if (onUse != null) Icons.Filled.Check
                        else Icons.Filled.ContentCopy,
                        null, Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (onUse != null) "使用这个密码"
                        else when (type) {
                            1 -> "复制 PIN 码"
                            2 -> "复制口令短语"
                            else -> "复制密码"
                        },
                        fontSize = 16.sp)
                }
                if (onUse != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        onClick = { copySensitive(ctx, "密码", generated) }
                    ) { Text("先复制一份") }
                }
            }
        }
    }
}

// ================= 安全检查（独立页面） =================
@Composable
fun SecurityCheckPage(data: VaultData, onClose: () -> Unit,
                      onRecordClick: (VaultRecord) -> Unit,
                      onTotpEntryClick: (TotpEntry) -> Unit = {},
                      version: Int = 0,
                      onIgnore: (String) -> Unit = {},
                      onClearIgnores: () -> Unit = {}) {
    BackHandler { onClose() }
    // 问题数与健康分同一口径，覆盖验证器/更改记录/过期（见 SecurityAudit）；
    // version 变化（忽略/编辑保存）后重算，忽略立即生效
    val audit = remember(data, version) { SecurityAudit.analyze(data) }
    val weak = audit.weak
    val reusedGroups = audit.reusedGroups
    val reused = audit.reused
    val stale = audit.stale
    val noTotp = audit.noTotp
    val totalIssues = audit.totalIssues
    val score = audit.score ?: 0
    val isEmpty = audit.score == null
    val scoreLabel = when {
        isEmpty -> "暂无记录"
        score >= 90 -> "非常健康"
        score >= 75 -> "基本健康"
        score >= 55 -> "有待改善"
        else -> "风险较高"
    }
    val scoreColor = when {
        isEmpty -> MaterialTheme.colorScheme.onSurfaceVariant
        score >= 75 -> statusGreenFor(MaterialTheme.colorScheme.background)
        score >= 55 -> warnOrangeFor(MaterialTheme.colorScheme.background)
        else -> MaterialTheme.colorScheme.error
    }
    // 点统计卡滚动直达对应问题分组（真机反馈）：索引须与下方
    // LazyColumn 的 item 顺序严格镜像，改分组时同步这里
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val sectionIndex = run {
        val map = mutableMapOf<String, Int>()
        var idx = 2 // 健康分卡 + 统计卡
        if (!isEmpty && totalIssues == 0) idx++ // 全部通过卡
        fun section(key: String, present: Boolean, itemCount: Int) {
            if (present) { map[key] = idx; idx += 1 + itemCount }
        }
        section("weak", weak.isNotEmpty(), weak.size)
        if (reusedGroups.isNotEmpty()) {
            map["reused"] = idx; idx++
            reusedGroups.forEach { g -> idx += 1 + g.size }
        }
        section("stale", stale.isNotEmpty(), stale.size)
        section("oldpw", audit.oldPasswords.isNotEmpty(),
            audit.oldPasswords.size)
        section("nototp", noTotp.isNotEmpty(), noTotp.size)
        section("expired", audit.expired.isNotEmpty(), audit.expired.size)
        section("expiring", audit.expiring.isNotEmpty(), audit.expiring.size)
        section("badtotp", audit.invalidTotpRecords.isNotEmpty(),
            audit.invalidTotpRecords.size)
        section("totpentry",
            audit.invalidTotpEntries.isNotEmpty() ||
                audit.duplicateTotpEntries.isNotEmpty(),
            audit.invalidTotpEntries.size + audit.duplicateTotpEntries.size)
        section("history", audit.historyRiskRecords.isNotEmpty(),
            audit.historyRiskRecords.size)
        map
    }
    fun jumpTo(vararg keys: String) {
        val target = keys.firstNotNullOfOrNull { sectionIndex[it] } ?: return
        scope.launch { listState.animateScrollToItem(target) }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            ToolPageHeader("安全检查", "", onClose)
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = 18.dp, end = 18.dp, top = 8.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 健康分卡
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isEmpty) {
                                Box(Modifier.size(104.dp),
                                    contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment =
                                        Alignment.CenterHorizontally) {
                                        Text("—", fontSize = 32.sp,
                                            fontWeight = FontWeight.Bold)
                                        Text("健康分", fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant)
                                    }
                                }
                            } else HealthRing(score, scoreColor)
                            Spacer(Modifier.width(18.dp))
                            Column(Modifier.weight(1f)) {
                                Text(scoreLabel, fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    when {
                                        isEmpty ->
                                            "添加记录后这里会给出健康评估"
                                        totalIssues == 0 ->
                                            "没有发现问题，保持得很好"
                                        else ->
                                            "共 $totalIssues 项问题，点下方统计卡直达对应记录"
                                    },
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                            }
                        }
                    }
                }
                // 统计卡：紧凑两列，点卡直达对应问题（0 项变灰不可点）
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCard(Icons.Filled.Warning, "弱密码", weak.size,
                                Modifier.weight(1f)) { jumpTo("weak") }
                            StatCard(Icons.Filled.ContentCopy, "重复密码",
                                reused.size, Modifier.weight(1f)) {
                                jumpTo("reused") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCard(Icons.Filled.History, "长期未更新",
                                stale.size, Modifier.weight(1f)) {
                                jumpTo("stale") }
                            StatCard(Icons.Filled.Timer, "未绑二次验证",
                                noTotp.size, Modifier.weight(1f)) {
                                jumpTo("nototp") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCard(Icons.Filled.Schedule, "已过期/临期",
                                audit.expired.size + audit.expiring.size,
                                Modifier.weight(1f)) {
                                jumpTo("expired", "expiring") }
                            StatCard(Icons.Filled.Warning, "验证器异常",
                                audit.invalidTotpRecords.size +
                                    audit.invalidTotpEntries.size +
                                    audit.duplicateTotpEntries.size,
                                Modifier.weight(1f)) {
                                jumpTo("badtotp", "totpentry") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCard(Icons.Filled.History, "更改记录含弱/旧密码",
                                audit.historyRiskRecords.size,
                                Modifier.weight(1f)) { jumpTo("history") }
                            StatCard(Icons.Filled.Schedule, "老旧密码",
                                audit.oldPasswords.size,
                                Modifier.weight(1f)) { jumpTo("oldpw") }
                        }
                    }
                }
                if (!isEmpty && totalIssues == 0) {
                    item {
                        Card(
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(28.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Filled.CheckCircle, null,
                                    Modifier.size(52.dp), tint = statusGreenFor(MaterialTheme.colorScheme.background))
                                Spacer(Modifier.height(12.dp))
                                Text("全部通过", fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold)
                                Text("密码强度、复用、过期、验证器与更改记录都没问题",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                            }
                        }
                    }
                }
                if (weak.isNotEmpty()) {
                    item { IssueHeader("弱密码", "强度太低，容易被猜中或撞库") }
                    items(weak, key = { "weak-" + it.id }) { rec ->
                        IssueRow(rec, { onRecordClick(rec) },
                            onIgnore = { onIgnore(
                                SecurityAudit.ignoreKey("weak", rec.id)) })
                    }
                }
                if (reusedGroups.isNotEmpty()) {
                    item { IssueHeader("重复使用的密码", "一处泄露，处处受影响") }
                    reusedGroups.forEachIndexed { gi, group ->
                        item(key = "reuse-h-$gi") {
                            Text("第 ${gi + 1} 组 · ${group.size} 条共用同一密码",
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 6.dp, top = 4.dp))
                        }
                        items(group, key = { "reuse-" + it.id }) { rec ->
                            IssueRow(rec, { onRecordClick(rec) },
                                onIgnore = { onIgnore(
                                    SecurityAudit.ignoreKey("reused", rec.id)) })
                        }
                    }
                }
                if (stale.isNotEmpty()) {
                    item { IssueHeader("长期未更新", "超过 180 天没改过，建议轮换") }
                    items(stale, key = { "stale-" + it.id }) { rec ->
                        IssueRow(rec, { onRecordClick(rec) },
                            onIgnore = { onIgnore(
                                SecurityAudit.ignoreKey("stale", rec.id)) })
                    }
                }
                if (audit.oldPasswords.isNotEmpty()) {
                    item { IssueHeader("老旧密码",
                        "密码超过 1 年没换过，建议轮换；改完自动消失") }
                    items(audit.oldPasswords, key = { "oldpw-" + it.id }) { rec ->
                        IssueRow(rec, { onRecordClick(rec) },
                            onIgnore = { onIgnore(
                                SecurityAudit.ignoreKey("oldpw", rec.id)) })
                    }
                }
                if (noTotp.isNotEmpty()) {
                    item { IssueHeader("未绑定二次验证", "绑上后多一层保护，扫码即可") }
                    items(noTotp, key = { "nototp-" + it.id }) { rec ->
                        IssueRow(rec, { onRecordClick(rec) },
                            onIgnore = { onIgnore(
                                SecurityAudit.ignoreKey("nototp", rec.id)) })
                    }
                }
                if (audit.expired.isNotEmpty()) {
                    item { IssueHeader("已过期", "这些记录已经过期，记得更新或删除") }
                    items(audit.expired, key = { "expired-" + it.id }) { rec ->
                        IssueRow(rec, { onRecordClick(rec) },
                            onIgnore = { onIgnore(
                                SecurityAudit.ignoreKey("expired", rec.id)) })
                    }
                }
                if (audit.expiring.isNotEmpty()) {
                    item { IssueHeader("即将过期", "临近过期，提前处理") }
                    items(audit.expiring, key = { "expiring-" + it.id }) { rec ->
                        IssueRow(rec, { onRecordClick(rec) },
                            onIgnore = { onIgnore(
                                SecurityAudit.ignoreKey("expiring", rec.id)) })
                    }
                }
                if (audit.invalidTotpRecords.isNotEmpty()) {
                    item { IssueHeader("二次验证密钥无效",
                        "这些记录的密钥/参数有误，生成的验证码不可用") }
                    items(audit.invalidTotpRecords,
                        key = { "badtotp-" + it.id }) { rec ->
                        IssueRow(rec, { onRecordClick(rec) },
                            onIgnore = { onIgnore(
                                SecurityAudit.ignoreKey("badtotp", rec.id)) })
                    }
                }
                if (audit.invalidTotpEntries.isNotEmpty() ||
                    audit.duplicateTotpEntries.isNotEmpty()) {
                    item { IssueHeader("独立验证器异常",
                        "无效 ${audit.invalidTotpEntries.size} 条 · " +
                            "重复密钥 ${audit.duplicateTotpEntries.size} 条，" +
                            "点按直达验证器编辑") }
                    items(audit.invalidTotpEntries + audit.duplicateTotpEntries,
                        key = { "totpentry-" + it.id }) { entry ->
                        Card(shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                                .pressClickable(
                                    shape = RoundedCornerShape(24.dp),
                                    scaleDown = 0.985f) {
                                    onTotpEntryClick(entry) }) {
                            Row(Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Avatar(entry.issuer.ifBlank { entry.account })
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(entry.issuer.ifBlank { "未命名" },
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text(entry.account.ifBlank { "—" },
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.width(8.dp))
                                TextButton(onClick = {
                                    onIgnore(SecurityAudit.ignoreKey(
                                        "totpentry", entry.id))
                                }) {
                                    Text("忽略", fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                if (audit.historyRiskRecords.isNotEmpty()) {
                    item { IssueHeader("旧版本含弱/旧密码",
                        "更改记录里留着弱密码或与当前相同的密码，可在详情里清理更改记录") }
                    items(audit.historyRiskRecords,
                        key = { "hist-" + it.id }) { rec ->
                        IssueRow(rec, { onRecordClick(rec) },
                            onIgnore = { onIgnore(
                                SecurityAudit.ignoreKey("history", rec.id)) })
                    }
                }
                if (audit.ignoredCount > 0) {
                    item {
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("已忽略 ${audit.ignoredCount} 项" +
                                "（不计入问题数与健康分）",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                modifier = Modifier.weight(1f))
                            TextButton(onClick = onClearIgnores) {
                                Text("恢复全部")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HealthRing(score: Int, color: Color) {
    val progress by animateFloatAsState(
        score / 100f, Motion.ring, label = "health")
    Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(
                color = color.copy(alpha = 0.16f), startAngle = -90f,
                sweepAngle = 360f, useCenter = false,
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))
            drawArc(
                color = color, startAngle = -90f, sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("健康分", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun StatCard(icon: ImageVector, label: String, count: Int,
             modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    val hasIssue = count > 0
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.then(
            if (hasIssue) Modifier.pressClickable(
                shape = RoundedCornerShape(22.dp), scaleDown = 0.98f) {
                onClick() }
            else Modifier)
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, Modifier.size(20.dp),
                tint = if (hasIssue) warnOrangeFor(
                        MaterialTheme.colorScheme.background)
                    else muted.copy(alpha = 0.55f))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("$count", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    color = if (hasIssue)
                        MaterialTheme.colorScheme.onSurface
                    else muted.copy(alpha = 0.55f))
                Text(label, fontSize = 12.sp, maxLines = 1,
                    color = if (hasIssue) muted
                        else muted.copy(alpha = 0.55f))
            }
            if (hasIssue) {
                Icon(Icons.Filled.ChevronRight, "查看问题记录",
                    Modifier.size(18.dp), tint = muted)
            }
        }
    }
}

@Composable
fun IssueHeader(title: String, sub: String) {
    Column(Modifier.padding(start = 4.dp, top = 6.dp)) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(sub, fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun IssueRow(rec: VaultRecord, onClick: () -> Unit,
             onIgnore: (() -> Unit)? = null) {
    // 点击直达编辑（75），行尾编辑图标明示
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
            .pressClickable(shape = RoundedCornerShape(24.dp),
                scaleDown = 0.985f) { onClick() }
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(rec.title)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(rec.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(rec.subtitle().ifBlank { "—" }, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (onIgnore != null) {
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onIgnore) {
                    Text("忽略", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(4.dp))
            }
            Icon(Icons.Filled.Edit, "编辑这条记录",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun GenSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clip(RoundedCornerShape(12.dp))
        .semantics { contentDescription = label }
        .quietClickable(role = Role.Switch) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onChange(!checked)
        }
        .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = null)
    }
}

// ================= 设置（主页只做导航，子页保存才生效，防误触） =================
@Composable
fun SettingsPage(activity: MainActivity, data: VaultData, save: () -> Unit,
                 background: Color, followSystem: Boolean,
                 onBackgroundChange: (Color?) -> Unit,
                 version: Int = 0,
                 accent: Color, onAccentChange: (Color) -> Unit,
                 onLock: () -> Unit,
                 onOpenGenerator: () -> Unit = {},
                 onOpenSecurity: () -> Unit = {},
                 initialSub: String? = null,
                 onInitialSubConsumed: () -> Unit = {},
                 onDataReplaced: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // 当前子页：security/appearance/clipboard/categories/backup/data/about
    // 从 NavRestore 恢复：滑动切换结束 Activity 回来停在原子页
    var sub by remember { mutableStateOf(NavRestore.settingsSub) }
    SideEffect {
        if (Session.unlocked) NavRestore.settingsSub = sub
    }
    LaunchedEffect(initialSub) {
        if (initialSub != null) { sub = initialSub; onInitialSubConsumed() }
    }
    var showChangePw by remember { mutableStateOf(false) }
    var showWebDav by remember { mutableStateOf(NavRestore.webdavOpen) }
    SideEffect {
        if (Session.unlocked) NavRestore.webdavOpen = showWebDav
    }
    var confirmCsvExport by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf<ByteArray?>(null) }
    var pendingSnapshot by remember { mutableStateOf<java.io.File?>(null) }
    // 数据页操作防重复：导入/导出/恢复进行中禁用入口
    var dataBusy by remember { mutableStateOf(false) }
    var csvReport by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = sub != null && sub != "about") { sub = null }

    val importCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) { dataBusy = false; return@rememberLauncherForActivityResult }
        scope.launch {
            try {
                // 导入先落隔离副本（主线程深拷贝），IO 线程不直接改
                // 当前库，避免与编辑/序列化撕裂；合并前校验会话未换
                val importTarget = VaultData.fromJsonString(data.toJsonString())
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = ctx.contentResolver.openInputStream(uri)?.use {
                            LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES,
                                "CSV 文件")
                        } ?: error("读取失败")
                        Csv.importInto(importTarget, bytes)
                    }
                }
                result.onSuccess { report ->
                    if (Session.data !== data || !Session.unlocked) {
                        toastError(ctx, "导入期间保险箱已变化，已取消导入")
                        return@onSuccess
                    }
                    data.records.clear(); data.records.addAll(importTarget.records)
                    data.categories.clear()
                    data.categories.addAll(importTarget.categories)
                    data.totps.clear(); data.totps.addAll(importTarget.totps)
                    if (report.records.isNotEmpty() || report.totps.isNotEmpty()) {
                        save()
                        ReminderScheduler.resync(ctx, data.records)
                    }
                    csvReport = buildString {
                        append(report.summary())
                        append("\n编码：${report.encoding}")
                        report.warnings.forEach { append("\n· $it") }
                        append("\nCSV 含记录全部字段与独立验证器明文" +
                            "（含二次验证密钥），不含回收站、归档记录、旧版本、" +
                            "WebDAV 配置与自定义分类图标；" +
                            "完整备份请用导出备份（加密）。")
                    }
                }.onFailure { toastError(ctx, "导入失败：" +
                        FriendlyError.message(it, "文件无法读取")) }
            } finally {
                dataBusy = false
            }
        }
    }
    val exportCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri == null) { dataBusy = false; return@rememberLauncherForActivityResult }
        scope.launch(Dispatchers.IO) {
            try {
                runCatching {
                    val bytes = Csv.export(data.activeRecords, data.categories,
                        data.totps).toByteArray(Charsets.UTF_8)
                    val out = ctx.contentResolver.openOutputStream(uri)
                        ?: error("无法打开目标文件")
                    out.use { it.write(bytes) }
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        toastSuccess(ctx, "CSV 已导出（含全部字段与独立验证器明文，" +
                            "不含回收站/归档/更改记录/WebDAV 配置），请妥善保管")
                    }
                }.onFailure {
                    withContext(Dispatchers.Main) {
                        toastError(ctx, "导出失败：" +
                            FriendlyError.message(it, "无法写入目标文件"))
                    }
                }
            } finally {
                withContext(Dispatchers.Main) { dataBusy = false }
            }
        }
    }
    val exportBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri == null) { dataBusy = false; return@rememberLauncherForActivityResult }
        scope.launch(Dispatchers.IO) {
            try {
            runCatching {
                if (!VaultStore.save(ctx)) {
                    error("本地保存失败，已取消导出（避免导出旧数据冒充新备份）")
                }
                val bytes = VaultStore.exportBytes(ctx)
                val out = ctx.contentResolver.openOutputStream(uri)
                    ?: error("无法打开目标文件")
                out.use { it.write(bytes) }
            }.onSuccess {
                withContext(Dispatchers.Main) {
                    ctx.lastBackupAt = System.currentTimeMillis()
                    toastSuccess(ctx, "加密文件已导出，请妥善保管")
                }
            }.onFailure {
                withContext(Dispatchers.Main) { toastError(ctx, "导出失败：" +
                            FriendlyError.message(it, "无法写入目标文件")) }
            }
            } finally {
                withContext(Dispatchers.Main) { dataBusy = false }
            }
        }
    }
    val restoreBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) { dataBusy = false; return@rememberLauncherForActivityResult }
        scope.launch {
            try {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    val b = ctx.contentResolver.openInputStream(uri)?.use {
                        LimitedIO.readLimited(it, LimitedIO.MAX_IMPORT_BYTES,
                            "加密文件")
                    } ?: error("读取失败")
                    Crypto.validateHeader(b)
                    b
                }
            }
            bytes.onSuccess { confirmRestore = it }
                .onFailure { toastError(ctx, "不是有效的加密文件：" +
                        FriendlyError.message(it, "文件已损坏")) }
            } finally {
                dataBusy = false
            }
        }
    }

    // 自动备份选文件夹（SAF 目录授权，持久化读写权限）
    val pickAutoBackupDir = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        ctx.autoBackupTreeUri = uri.toString()
        ctx.autoBackupEnabled = true
        ctx.autoBackupLastError = null
        scope.launch(Dispatchers.IO) {
            val ok = runCatching { AutoBackup.backupNow(ctx) }
                .getOrDefault(false)
            withContext(Dispatchers.Main) {
                if (ok) toastSuccess(ctx,
                    "自动备份已开启，并已完成第一份备份")
                // 失败已由 AutoBackup.onError 提示，这里不重复
            }
        }
    }

    val settingsScrollState = rememberScrollState(NavRestore.settingsScroll)
    LaunchedEffect(settingsScrollState) {
        snapshotFlow { settingsScrollState.value }.collect {
            if (Session.unlocked) NavRestore.settingsScroll = it
        }
    }
    Box(Modifier.fillMaxSize()) {
        // ---------- 设置主页：只导航，不直接改任何值 ----------
        Column(Modifier.fillMaxSize()
            .verticalScroll(settingsScrollState)) {
            PageHeader("设置", "")
            // 主页显示当前值，排查不用逐页进（59）
            SettingsGroup("快捷") {
                // 立刻锁定与导航行明显区分：红底、无箭头，防误触（60）
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.error
                            .copy(alpha = 0.12f))
                        .pressClickable(haptic = false, scaleDown = 0.99f) {
                            onLock() }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Lock, null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(23.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("立刻锁定", fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error)
                        Text("锁定后需重新解锁才能查看", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            SettingsGroup("常用") {
                SettingNavRow(Icons.Filled.Shield, "安全",
                    "自动锁定 ${AutoLockPolicy.label(ctx.autoLockSeconds)} · " +
                        if (BiometricKey.state(ctx) ==
                            BiometricKey.State.ENABLED) "生物识别开"
                        else "生物识别关") { sub = "security" }
                SettingNavRow(Icons.Filled.Palette, "外观",
                    (if (followSystem) "跟随系统" else "自定义配色") +
                        " · " + if (ctx.listDensity == 0) "紧凑列表"
                        else "舒适列表") {
                    sub = "appearance" }
                SettingNavRow(Icons.Filled.ContentCopy, "剪贴板",
                    if (ctx.clipClearSeconds == 0) "不自动清理"
                    else "复制后 ${ctx.clipClearSeconds} 秒清理") {
                    sub = "clipboard" }
                SettingNavRow(Icons.Filled.Label, "分类管理",
                    "${data.categories.size} 个分类") {
                    sub = "categories" }
            }
            SettingsGroup("数据") {
                SettingNavRow(Icons.Filled.Backup, "备份与数据",
                    if (ctx.lastBackupAt > 0)
                        "上次备份 " + java.text.SimpleDateFormat(
                            "yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                            .format(java.util.Date(ctx.lastBackupAt))
                    else "尚未备份") {
                    sub = "data" }
            }
            SettingsGroup("工具") {
                SettingNavRow(Icons.Filled.Password, "密码生成器",
                    when (ctx.genType) {
                        1 -> "PIN 码 · ${ctx.genPinLength} 位"
                        2 -> "口令短语 · ${ctx.genWords} 个词"
                        else -> "随机密码 · ${ctx.genLength} 位"
                    }) {
                    onOpenGenerator()
                }
                SettingNavRow(Icons.Filled.Security, "安全检查",
                    "${data.activeRecords.size} 条记录") {
                    onOpenSecurity()
                }
            }
            SettingsGroup("其他") {
                SettingNavRow(Icons.Filled.Info, "关于",
                    "版本 " + remember {
                        runCatching {
                            ctx.packageManager.getPackageInfo(
                                ctx.packageName, 0).versionName
                        }.getOrNull() ?: ""
                    }) { sub = "about" }
            }
            Spacer(Modifier.height(110.dp))
        }

        // ---------- 子页面 ----------
        AnimatedVisibility(
            visible = sub != null,
            enter = slideInHorizontally(Motion.slideSpring) { it } + fadeIn(Motion.fadeSpring),
            exit = slideOutHorizontally(Motion.slideOutSpring) { it } + fadeOut(Motion.fadeSpring)
        ) {
            when (sub) {
                "security" -> SecuritySettingsPage(
                    activity = activity, data = data, save = save,
                    onBack = { sub = null },
                    onChangePassword = { showChangePw = true },
                    onLock = onLock
                )
                "appearance" -> AppearanceSettingsPage(
                    background = background, accent = accent,
                    followSystem = followSystem,
                    density = ctx.listDensity,
                    onBack = { sub = null },
                    onSave = { bg, color, density ->
                        onBackgroundChange(bg); onAccentChange(color)
                        ctx.listDensity = density
                        sub = null; toastSuccess(ctx, "外观已保存")
                    }
                )
                "clipboard" -> ClipboardSettingsPage(
                    onBack = { sub = null },
                    onSaved = { sub = null; toastSuccess(ctx, "剪贴板设置已保存") }
                )
                "categories" -> CategorySettingsPage(
                    data = data, save = save, onBack = { sub = null }
                )
                "data" -> DataSettingsPage(
                    data = data, save = save, version = version,
                    busy = dataBusy,
                    onBack = { sub = null },
                    onWebDav = { if (!dataBusy) showWebDav = true },
                    onExportEncrypted = {
                        if (!dataBusy) {
                            dataBusy = true
                            activity.suppressLockOnce()
                            exportBackup.launch(ExportNaming.fileName("mbx"))
                        } },
                    onImportEncrypted = {
                        if (!dataBusy) {
                            dataBusy = true
                            activity.suppressLockOnce()
                            restoreBackup.launch(arrayOf("*/*"))
                        } },
                    onImportCsv = {
                        if (!dataBusy) {
                            dataBusy = true
                            activity.suppressLockOnce()
                            importCsv.launch(arrayOf(
                                "text/*", "application/octet-stream"))
                        }
                    },
                    onExportCsv = { if (!dataBusy) confirmCsvExport = true },
                    onRestoreSnapshot = { snap ->
                        if (!dataBusy) pendingSnapshot = snap },
                    onPickAutoBackupDir = {
                        activity.suppressLockOnce()
                        pickAutoBackupDir.launch(null)
                    }
                )
                "about" -> AboutPage(onBack = { sub = null })
                else -> Box(Modifier.fillMaxSize())
            }
        }
    }

    if (showChangePw) {
        ChangePasswordDialog(
            onDismiss = { showChangePw = false },
            onDone = {
                showChangePw = false
                toastSuccess(ctx, "主密码已修改，本机自动留底已同步更新，生物识别需重新开启")
            })
    }
    if (showWebDav) {
        WebDavDialog(data = data, save = save,
            onDismiss = { showWebDav = false },
            onDataReplaced = onDataReplaced)
    }
    if (confirmCsvExport) {
        AlertDialog(
            onDismissRequest = { confirmCsvExport = false },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("导出明文 CSV？") },
            text = { Text("导出的文件包含全部记录的全部字段与独立验证器的" +
                "明文（含密码与二次验证密钥），任何人拿到都能看。" +
                "不含回收站、归档记录、更改记录、WebDAV 配置与自定义分类图标。" +
                "请只在可信环境使用，并尽快删除或加密保管。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmCsvExport = false
                    dataBusy = true
                    activity.suppressLockOnce()
                    exportCsv.launch(ExportNaming.fileName("csv"))
                }) { Text("我了解，继续导出",
                    color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCsvExport = false }) { Text("取消") }
            }
        )
    }
    csvReport?.let { report ->
        AlertDialog(
            onDismissRequest = { csvReport = null },
            title = { Text("CSV 导入报告") },
            text = { Text(report, fontSize = 14.sp,
                modifier = Modifier.heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = { csvReport = null }) { Text("知道了") }
            }
        )
    }
    confirmRestore?.let { bytes ->
        RestorePasswordDialog(
            title = "导入备份（加密）？",
            description = "当前密码库将被导入的加密文件替换。恢复前会自动为当前库" +
                "留底，可回滚。请输入该文件的主密码验证，密码不对不会做任何更改。",
            onDismiss = { confirmRestore = null },
            onRestore = { pw ->
                restoreResultMessage(VaultStore.restoreVerified(ctx, bytes, pw))
            },
            onSuccess = { msg ->
                confirmRestore = null
                onDataReplaced()
                toastSuccess(ctx, msg)
            }
        )
    }
    pendingSnapshot?.let { snap ->
        RestorePasswordDialog(
            title = "恢复到这份自动留底？",
            description = "当前密码库将被这份自动留底替换。恢复前会自动为当前库" +
                "留底，可回滚。请输入留底当时的主密码验证，密码不对不会做任何更改。",
            onDismiss = { pendingSnapshot = null },
            onRestore = { pw ->
                restoreResultMessage(
                    VaultStore.restoreSnapshotVerified(ctx, snap, pw))
            },
            onSuccess = { msg ->
                pendingSnapshot = null
                onDataReplaced()
                toastSuccess(ctx, msg)
            }
        )
    }
}

/** 恢复成功提示：明示恢复前留底与 KDF 升级情况 */
fun restoreResultMessage(result: VaultStore.RestoreResult): String {
    val parts = mutableListOf("已恢复")
    if (result.preSnapshotSaved) parts.add("恢复前的库已自动留底，可回滚")
    if (result.kdfUpgraded) parts.add("加密参数已升级")
    parts.add("生物识别需重新开启")
    parts.addAll(result.warnings)
    return parts.joinToString("，")
}

/**
 * 恢复验密码对话框：输入备份主密码试解密，验证通过才替换整库；
 * 密码不对时现库纹丝不动。onRestore 在后台线程执行，返回成功提示文案。
 */
@Composable
fun RestorePasswordDialog(title: String, description: String,
                          onDismiss: () -> Unit,
                          onRestore: suspend (CharArray) -> String,
                          onSuccess: (String) -> Unit) {
    var pw by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun submit() {
        if (busy || pw.isEmpty()) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching { onRestore(pw.toCharArray()) }
            }
            busy = false
            result.onSuccess { msg -> pw = ""; onSuccess(msg) }
                .onFailure {
                    error = if (it is Crypto.WrongPassword) {
                        "主密码不正确，当前密码库未做任何更改"
                    } else {
                        FriendlyError.message(it, "恢复失败") +
                            "，当前密码库未做任何更改"
                    }
                }
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = true, dismissOnClickOutside = true),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(description, fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                PasswordField(pw, { pw = it; error = "" }, "该备份的主密码",
                    imeAction = ImeAction.Go, onImeAction = { submit() })
                if (error.isNotBlank()) Text(error,
                    color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && pw.isNotEmpty(),
                onClick = { submit() }) {
                Text(if (busy) "验证恢复中…" else "验证并恢复",
                    color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 设置子页脚手架：标题栏 + 滚动内容 + 可选底部保存按钮 */
@Composable
fun SettingsSubPage(title: String, subtitle: String, onBack: () -> Unit,
                    onSave: (() -> Unit)? = null,
                    dirty: Boolean = false,
                    compactHeader: Boolean = false,
                    sticky: (@Composable () -> Unit)? = null,
                    content: @Composable ColumnScope.() -> Unit) {
    // 有未保存修改时返回先确认，绝不静默丢弃（58 统一保存模型）
    var confirmDiscard by remember { mutableStateOf(false) }
    fun requestBack() {
        if (dirty && onSave != null) confirmDiscard = true else onBack()
    }
    BackHandler(enabled = dirty && onSave != null) { confirmDiscard = true }
    Surface(Modifier.fillMaxSize().imePadding(),
        color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp,
                    vertical = if (compactHeader) 2.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { requestBack() }) {
                    Icon(Icons.Filled.ArrowBack, "返回") }
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    // 键盘弹起时收副标题，给搜索结果让位
                    AnimatedVisibility(
                        visible = !compactHeader && subtitle.isNotBlank(),
                        enter = expandVertically(Motion.expand) +
                            fadeIn(Motion.fadeSpring),
                        exit = shrinkVertically(Motion.shrink) +
                            fadeOut(Motion.fadeSpring)
                    ) {
                        Text(subtitle, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            // 吸顶区：不随下方内容滚动（如外观调色的实时预览）
            if (sticky != null) {
                Column(Modifier.fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp)) { sticky() }
            }
            val subScroll = remember(title) {
                androidx.compose.foundation.ScrollState(
                    NavRestore.subPageScroll[title] ?: 0)
            }
            LaunchedEffect(title, subScroll) {
                snapshotFlow { subScroll.value }.collect { v ->
                    if (Session.unlocked) NavRestore.subPageScroll[title] = v
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(subScroll)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
            if (onSave != null) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    .navigationBarsPadding()) {
                    Button(
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        onClick = onSave
                    ) {
                        Text("保存设置", fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        Modifier.align(Alignment.CenterHorizontally)
                            .padding(top = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Info, null, Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                        Spacer(Modifier.width(5.dp))
                        Text("返回时会确认是否保存修改",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("保存修改？") },
            text = { Text("「$title」有未保存的修改。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onSave?.invoke()
                }) { Text("保存并返回") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        confirmDiscard = false; onBack()
                    }) {
                        Text("放弃修改",
                            color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { confirmDiscard = false }) {
                        Text("继续编辑")
                    }
                }
            }
        )
    }
}

@Composable
fun SecuritySettingsPage(activity: MainActivity, data: VaultData,
                         save: () -> Unit, onBack: () -> Unit,
                         onChangePassword: () -> Unit, onLock: () -> Unit) {
    val ctx = LocalContext.current
    // 未保存草稿存 NavRestore：Activity 重建/切 tab 回来不静默丢弃
    val secDraft0 = remember { NavRestore.secDraft }
    var secExiting by remember { mutableStateOf(false) }
    fun secExit() { secExiting = true; NavRestore.secDraft = null; onBack() }
    var autoLock by remember {
        mutableIntStateOf(secDraft0?.getOrNull(0)?.takeIf {
            it in AutoLockPolicy.options }
            ?: ctx.autoLockSeconds.takeIf {
                it in AutoLockPolicy.options }
            ?: AutoLockPolicy.DEFAULT_SECONDS)
    }
    var bio by remember {
        mutableStateOf(secDraft0?.getOrNull(1)?.let { it == 1 }
            ?: (BiometricKey.state(ctx) == BiometricKey.State.ENABLED)) }
    var bioPeriod by remember {
        mutableIntStateOf(secDraft0?.getOrNull(2)
            ?: ctx.bioPasswordPeriodDays) }
    val bioUnavailable = remember { biometricUnavailableReason(ctx) }
    var historyOn by remember {
        mutableStateOf(secDraft0?.getOrNull(3)?.let { it == 1 }
            ?: ctx.historyEnabled) }
    var lockNotif by remember {
        mutableStateOf(secDraft0?.getOrNull(4)?.let { it == 1 }
            ?: ctx.lockNotificationEnabled) }
    var allowShot by remember {
        mutableStateOf(secDraft0?.getOrNull(5)?.let { it == 1 }
            ?: ctx.allowScreenshot) }
    var hideRecents by remember {
        mutableStateOf(secDraft0?.getOrNull(6)?.let { it == 1 }
            ?: ctx.hideFromRecents) }
    SideEffect {
        if (Session.unlocked && !secExiting) NavRestore.secDraft = intArrayOf(
            autoLock, if (bio) 1 else 0, bioPeriod,
            if (historyOn) 1 else 0, if (lockNotif) 1 else 0,
            if (allowShot) 1 else 0, if (hideRecents) 1 else 0)
    }
    var askAllowShot by remember { mutableStateOf(false) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        // 在设置里开启并刚授予权限：立刻显示，不用等下次解锁
        if (granted && ctx.lockNotificationEnabled) {
            LockNotification.show(ctx); AutoLockGuard.schedule(ctx)
        }
    }
    // 关闭历史且已有历史时，保存前询问是否一并清空
    var askClearHistory by remember { mutableStateOf(false) }
    var hintVersion by remember { mutableIntStateOf(0) }
    var editHint by remember { mutableStateOf(false) }
    val currentHint = remember(hintVersion) { ctx.masterPasswordHint }
    val existingHistoryCount = remember {
        (data.records + data.trash).sumOf { it.history.size }
    }

    fun finishSave(clearHistory: Boolean) {
        fun persistOthers() {
            ctx.autoLockSeconds = autoLock
            ctx.historyEnabled = historyOn
            ctx.lockNotificationEnabled = lockNotif
            // 改了提醒周期从保存时重新计时，不会下次解锁立刻被要求手输
            if (bioPeriod != ctx.bioPasswordPeriodDays) {
                ctx.lastPasswordUnlockAt = System.currentTimeMillis()
            }
            ctx.bioPasswordPeriodDays = bioPeriod
            // 允许截图 30 分钟自动回收，防忘关
            if (allowShot && !ctx.allowScreenshot) {
                ctx.allowScreenshotUntil =
                    System.currentTimeMillis() + 30 * 60_000L
            }
            if (!allowShot) ctx.allowScreenshotUntil = 0L
            ctx.allowScreenshot = allowShot
            ctx.hideFromRecents = hideRecents
            activity.applyWindowPrefs()
            if (lockNotif) {
                if (LockNotification.hasPermission(ctx)) LockNotification.show(ctx)
                else notifPermLauncher.launch(
                    android.Manifest.permission.POST_NOTIFICATIONS)
            } else LockNotification.cancel(ctx)
            // 改了自动锁档位/通知开关：看门狗间隔与通知超时
            // 按新设置重排对齐（关通知则撤看门狗，后台截止
            // 闹钟切后台时照排，锁定不依赖通知开关）
            AutoLockGuard.schedule(ctx)
            if (clearHistory) {
                data.clearAllHistory()
                VaultStore.requestTracePurge()
                save()
            }
        }
        // 先保存其他设置，生物识别成败不连带其他项
        persistOthers()
        val bioCurrentlyOn =
            BiometricKey.state(ctx) == BiometricKey.State.ENABLED
        when {
            bio == bioCurrentlyOn -> {
                toastSuccess(ctx, "安全设置已保存"); secExit()
            }
            !bio -> {
                ctx.biometricEnabled = false
                BiometricKey.clear(ctx)
                toastSuccess(ctx, "安全设置已保存"); secExit()
            }
            bioUnavailable != null -> {
                toastError(ctx, "其他设置已保存；生物识别未开启：$bioUnavailable")
                bio = false
            }
            else -> {
                val cipher = runCatching { BiometricKey.encryptCipher() }.getOrNull()
                if (cipher == null) {
                    toastError(ctx, "其他设置已保存；生物识别初始化失败")
                    bio = false
                } else promptBiometric(activity, "开启生物识别解锁", cipher,
                    onSuccess = { c ->
                        val key = Session.key
                        if (key != null) {
                            runCatching { BiometricKey.storeWrapped(ctx, c, key) }
                                .onSuccess {
                                    ctx.biometricEnabled = true
                                    toastSuccess(ctx, "安全设置已保存"); secExit()
                                }
                                .onFailure {
                                    toastError(ctx, "其他设置已保存；生物识别开启失败")
                                    bio = false
                                }
                        }
                    },
                    onError = { msg ->
                        toastError(ctx, "其他设置已保存；$msg")
                        bio = false
                    })
            }
        }
    }

    if (askAllowShot) {
        AlertDialog(
            onDismissRequest = { askAllowShot = false },
            title = { Text("允许截图？") },
            text = { Text("开启后可以截图、录屏，最近任务也会显示页面预览。" +
                "截图可能泄露密码，请只在反馈问题等需要时开启，用完记得关掉。") },
            confirmButton = {
                TextButton(onClick = { allowShot = true; askAllowShot = false }) {
                    Text("我了解，允许", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { askAllowShot = false }) { Text("取消") }
            })
    }
    val securityDirty = autoLock != ctx.autoLockSeconds ||
        bio != (BiometricKey.state(ctx) == BiometricKey.State.ENABLED) ||
        bioPeriod != ctx.bioPasswordPeriodDays ||
        historyOn != ctx.historyEnabled ||
        lockNotif != ctx.lockNotificationEnabled ||
        allowShot != ctx.allowScreenshot ||
        hideRecents != ctx.hideFromRecents
    SettingsSubPage("安全", "", ::secExit,
        dirty = securityDirty, onSave = {
        if (!historyOn && ctx.historyEnabled && existingHistoryCount > 0) {
            askClearHistory = true
        } else finishSave(clearHistory = false)
    }) {
        EditorSection("自动锁定") {
            Text(AutoLockPolicy.describe(autoLock),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            SegmentedControl(
                options = AutoLockPolicy.options.map { AutoLockPolicy.label(it) },
                selected = AutoLockPolicy.options.indexOf(autoLock)
                    .coerceAtLeast(0),
                onSelect = { autoLock = AutoLockPolicy.options[it] },
                modifier = Modifier.fillMaxWidth())
            if (autoLock != AutoLockPolicy.NEVER) {
                Text("扫码、选文件、分享、打开链接等主动跳转不会触发锁定；" +
                    "复制后切出去填、未到时回来免验证",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        EditorSection("锁定通知") {
            Row(Modifier.toggleRow(lockNotif) { lockNotif = it },
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Notifications, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("解锁时显示锁定通知", fontSize = 15.sp)
                    Text(
                        when {
                            !LockNotification.hasPermission(ctx) ->
                                "通知权限未授予，开启后需允许通知才能显示"
                            !LockNotification.channelEnabled(ctx) ->
                                "通知渠道已被系统禁用，开关开着也不会显示，" +
                                    "请在系统通知设置中开启「锁定状态」渠道"
                            else -> "通知栏常驻一条，可在后台一键锁定"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = lockNotif, onCheckedChange = null)
            }
        }
        EditorSection("隐私") {
            Row(Modifier.toggleRow(allowShot) {
                    if (it) askAllowShot = true else allowShot = false
                }, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Screenshot, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("允许截图", fontSize = 15.sp)
                    Text("开启后 30 分钟自动关闭；关闭时防截图、录屏与最近任务预览",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = allowShot, onCheckedChange = null)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.toggleRow(hideRecents) { hideRecents = it },
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VisibilityOff, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("在后台任务中隐藏", fontSize = 15.sp)
                    Text("不出现在最近任务列表，从桌面图标打开",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = hideRecents, onCheckedChange = null)
            }
        }
        EditorSection("更改记录") {
            Row(Modifier.toggleRow(historyOn) { historyOn = it },
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.History, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("修改时保留旧版本", fontSize = 15.sp)
                    Text("每条记录最多保留 $HISTORY_LIMIT 个旧版本，" +
                        "可在详情里查看、恢复或删除；关闭后不再新增",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = historyOn, onCheckedChange = null)
            }
        }
        EditorSection("生物识别") {
            Row(Modifier.toggleRow(bio,
                    enabled = bioUnavailable == null || bio) { bio = it },
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Fingerprint, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("生物识别解锁", fontSize = 15.sp)
                    Text(bioUnavailable ?: "指纹 / 人脸解锁保险箱",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = bio,
                    enabled = bioUnavailable == null || bio,
                    onCheckedChange = null)
            }
            if (bio) {
                Spacer(Modifier.height(10.dp))
                Text("怕长期只靠指纹忘了主密码，可在下方「主密码」里" +
                    "开启定期提醒，到期解锁时手输一次",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        EditorSection("过期提醒") {
            val exactOk = ReminderScheduler.canExactAlarm(ctx)
            val notifOk = ReminderScheduler.notificationsEnabled(ctx)
            Text(when {
                    !notifOk -> "通知已被禁用，过期提醒不会显示，" +
                        "请在系统通知设置中开启"
                    !exactOk -> "精确闹钟未授权，过期提醒可能延迟最多约 1 小时"
                    else -> "过期提醒可准时发送"
                },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!exactOk && android.os.Build.VERSION.SDK_INT >= 31) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        runCatching {
                            activity.suppressLockOnce()
                            ctx.startActivity(android.content.Intent(
                                android.provider.Settings
                                    .ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + ctx.packageName)))
                        }.onFailure { toastError(ctx, "无法打开系统设置") }
                    }) { Text("去开启精确闹钟") }
            }
            if (!notifOk) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        runCatching {
                            activity.suppressLockOnce()
                            ctx.startActivity(android.content.Intent(
                                android.provider.Settings
                                    .ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings
                                    .EXTRA_APP_PACKAGE, ctx.packageName))
                        }.onFailure { toastError(ctx, "无法打开系统设置") }
                    }) { Text("去开启通知") }
            }
        }
        EditorSection("主密码") {
            Text("主密码定期提醒", fontSize = 15.sp)
            Text(PasswordReminderPolicy.describe(bioPeriod),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            SegmentedControl(
                options = PasswordReminderPolicy.options.map {
                    PasswordReminderPolicy.label(it) },
                selected = PasswordReminderPolicy.options.indexOf(bioPeriod)
                    .coerceAtLeast(0),
                onSelect = {
                    bioPeriod = PasswordReminderPolicy.options[it] },
                modifier = Modifier.fillMaxWidth())
            if (!bio) {
                Text("当前未开启生物识别，每次解锁本来就要手输主密码；" +
                    "开启指纹后这个提醒才起作用",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SettingNavRow(Icons.Filled.Key, "修改主密码",
                "需要验证当前主密码") { onChangePassword() }
            SettingNavRow(Icons.Filled.Lightbulb, "主密码提示",
                if (currentHint == null) "未设置 · 解锁页点开可见"
                else "已设置 · 解锁页点开可见") { editHint = true }
        }
    }
    if (askClearHistory) {
        AlertDialog(
            onDismissRequest = { askClearHistory = false },
            title = { Text("关闭更改记录？") },
            text = { Text("关闭后修改记录不再保留旧版本。" +
                "现有 $existingHistoryCount 条更改记录要一并清空吗？" +
                "清空会同步清理本地旧留底，旧版本不能再从自动留底恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    askClearHistory = false; finishSave(clearHistory = true)
                }) { Text("清空并关闭",
                    color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { askClearHistory = false }) {
                        Text("取消") }
                    TextButton(onClick = {
                        askClearHistory = false
                        finishSave(clearHistory = false)
                    }) { Text("保留已有") }
                }
            }
        )
    }
    if (editHint) {
        MasterPasswordHintDialog(
            initial = currentHint ?: "",
            onDismiss = { editHint = false },
            onSave = { newHint ->
                ctx.masterPasswordHint = newHint
                hintVersion++
                editHint = false
                toastSuccess(ctx,
                    if (newHint.isBlank()) "主密码提示已清除"
                    else "主密码提示已保存")
            })
    }
}

/** 主密码提示编辑：明文保存，保存前拦截把密码本身写进提示（与当前密码比对需验密，
 * 这里只做长度与空值处理；改密/设密时另有与新密码的比对） */
@Composable
fun MasterPasswordHintDialog(initial: String, onDismiss: () -> Unit,
                             onSave: (String) -> Unit) {
    var hint by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("主密码提示") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorField(hint, {
                        hint = it.take(MasterPasswordHint.MAX_LENGTH)
                    }, "提示（可选）", imeAction = ImeAction.Done,
                    onImeAction = { onSave(hint) })
                Text("提示明文保存在本机，解锁页点「忘记密码？查看提示」即可看到。" +
                    "不要把密码本身写进提示，写一句只有你懂的话就行。" +
                    "清空并保存即删除提示。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(hint) }) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (initial.isNotBlank()) {
                    TextButton(onClick = { onSave("") }) {
                        Text("清除提示",
                            color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

/** 颜色选择区：预设色板 + HSV 滑杆 + HEX 输入 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerSection(presets: List<Pair<String, Color>>, color: Color,
                       onChange: (Color) -> Unit) {
    val ctx = LocalContext.current
    var hex by remember(color) { mutableStateOf(color.toHex()) }
    var customOpen by remember { mutableStateOf(false) }
    val hsv = color.toHsv()
    // 灰/黑白色相无定义：保留上次色相，拖饱和度时不跳回红色（93）
    var lastHue by remember { mutableFloatStateOf(hsv[0]) }
    if (hsv[1] > 0.02f && hsv[2] > 0.02f) lastHue = hsv[0]
    val hue = if (hsv[1] > 0.02f && hsv[2] > 0.02f) hsv[0] else lastHue
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { (name, preset) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .background(preset)
                        .pressClickable(scaleDown = 0.9f) { onChange(preset) },
                    contentAlignment = Alignment.Center
                ) {
                    if (color.toHex() == preset.toHex()) {
                        Icon(Icons.Filled.Check, name,
                            tint = preset.onAccent(),
                            modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(name, fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .pressClickable(shape = RoundedCornerShape(14.dp)) {
                customOpen = !customOpen
            }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("自定义取色", fontSize = 13.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f))
        ExpandChevron(customOpen, if (customOpen) "收起" else "展开", size = 20)
    }
    AnimatedVisibility(
        visible = customOpen,
        enter = expandVertically(Motion.expand) + fadeIn(Motion.fadeSpring),
        exit = shrinkVertically(Motion.shrink) + fadeOut(Motion.fadeSpring)
    ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text("色相 ${hue.toInt()}°", fontSize = 12.sp)
    Slider(value = hue,
        onValueChange = {
            lastHue = it
            onChange(hsvColor(it, hsv[1].coerceAtLeast(0.05f),
                hsv[2].coerceAtLeast(0.05f)))
        },
        valueRange = 0f..360f)
    Text("饱和度 ${(hsv[1] * 100).toInt()}%", fontSize = 12.sp)
    Slider(value = hsv[1],
        onValueChange = {
            onChange(hsvColor(hue, it, hsv[2].coerceAtLeast(0.05f)))
        },
        valueRange = 0f..1f)
    Text("明度 ${(hsv[2] * 100).toInt()}%", fontSize = 12.sp)
    Slider(value = hsv[2],
        onValueChange = { onChange(hsvColor(hue, hsv[1], it)) },
        valueRange = 0.03f..1f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            EditorField(hex, { hex = it }, "HEX（如 #2F7CF6 或 #27F）",
                imeAction = ImeAction.Done,
                onImeAction = {
                    val parsed = parseHexColor(hex)
                    if (parsed != null) onChange(parsed)
                    else toastError(ctx, "HEX 格式不正确，如 #2F7CF6")
                })
        }
        Spacer(Modifier.width(10.dp))
        OutlinedButton(shape = RoundedCornerShape(50), onClick = {
            val parsed = parseHexColor(hex)
            if (parsed != null) onChange(parsed)
            else toastError(ctx, "HEX 格式不正确，如 #2F7CF6")
        }) { Text("应用") }
    }
    }
    }
}

/** 配色方案小预览卡：背景 + 卡片 + 主题色按钮的微缩界面 */
@Composable
fun SchemePreviewCard(preset: SchemePreset, selected: Boolean,
                      modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(preset.background, Motion.colorSpring, label = "schemeBg")
    val correctedAccent = schemeFrom(preset.background, preset.accent).primary
    Box(
        modifier.clip(RoundedCornerShape(22.dp))
            .background(bg)
            .pressClickable(scaleDown = 0.97f) { onClick() }
            .padding(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(preset.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = onSurfaceFor(preset.background),
                    modifier = Modifier.weight(1f), maxLines = 1)
                if (selected) {
                    Box(
                        Modifier.size(20.dp).clip(CircleShape)
                            .background(preset.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Check, "已选中",
                            tint = preset.accent.onAccent(),
                            modifier = Modifier.size(13.dp))
                    }
                }
            }
            // 微缩卡片
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(surfaceFor(preset.background))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.width(44.dp).height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(onSurfaceFor(preset.background)
                            .copy(alpha = 0.85f)))
                    Box(Modifier.width(64.dp).height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(onSurfaceVariantFor(preset.background)
                            .copy(alpha = 0.7f)))
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(correctedAccent)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text("按钮", color = correctedAccent.onAccent(),
                        fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.size(14.dp).clip(CircleShape)
                    .background(preset.accent.copy(alpha = 0.35f)))
                Box(Modifier.size(14.dp).clip(CircleShape)
                    .background(surfaceVariantFor(preset.background)))
            }
        }
    }
}

@Composable
fun AppearanceSettingsPage(background: Color, accent: Color,
                           followSystem: Boolean, density: Int,
                           onBack: () -> Unit,
                           onSave: (Color?, Color, Int) -> Unit) {
    val appDraft0 = remember { NavRestore.appearanceDraft }
    var appExiting by remember { mutableStateOf(false) }
    fun appExit() { appExiting = true; NavRestore.appearanceDraft = null; onBack() }
    var bg by remember {
        mutableStateOf(appDraft0?.getOrNull(0)?.let { Color(it) }
            ?: background) }
    var color by remember {
        mutableStateOf(appDraft0?.getOrNull(1)?.let { Color(it) }
            ?: accent) }
    var listDensity by remember {
        mutableIntStateOf(appDraft0?.getOrNull(2)?.toInt() ?: density) }
    var askReset by remember { mutableStateOf(false) }
    // 默认 = 跟随系统：背景随手机深浅色切换，主题色默认蓝；不再有隐形默认
    var follow by remember {
        mutableStateOf(appDraft0?.getOrNull(3)?.let { it == 1L }
            ?: followSystem) }
    SideEffect {
        if (Session.unlocked && !appExiting) NavRestore.appearanceDraft = longArrayOf(
            bg.toArgbLong(), color.toArgbLong(),
            listDensity.toLong(), if (follow) 1L else 0L)
    }
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val systemBg = if (systemDark) Color(0xFF0B0B0D) else Color(0xFFF4F4F6)
    val isDefault = follow && color.toHex() == AppBlue.toHex() && listDensity == 0
    // 跟随系统时系统深浅色变化预览实时跟随
    LaunchedEffect(systemDark, follow) {
        if (follow) bg = systemBg
    }
    // 预览走与实际相同的对比度修正
    val previewScheme = schemeFrom(bg, color)
    val previewAccentCorrected = previewScheme.primary
    // 实时预览吸顶常驻：滚动调背景/主题/配色方案时始终可见效果，
    // 不用滑回顶部。预览真实反映背景/卡片/文字/主题按钮。
    val previewBg by animateColorAsState(bg, Motion.colorSpring, label = "pvBg")
    val previewAccent by animateColorAsState(previewAccentCorrected,
        Motion.colorSpring, label = "pvAccent")
    val appearanceDirty = follow != followSystem ||
        (!follow && bg.toHex() != background.toHex()) ||
        color.toHex() != accent.toHex() || listDensity != density
    SettingsSubPage("外观", "",
        ::appExit, dirty = appearanceDirty,
        onSave = { appExiting = true; NavRestore.appearanceDraft = null
            onSave(if (follow) null else bg, color, listDensity) },
        sticky = {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(previewBg).padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("密匣", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        color = onSurfaceFor(previewBg), modifier = Modifier.weight(1f))
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(statusGreenBgFor(previewBg))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("已解锁", color = statusGreenFor(previewBg),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold)
                    }
                }
                // 示例记录行随列表密度实时变化：紧凑/舒适行高一眼可见
                val previewPad by animateDpAsState(
                    if (listDensity == 0) 9.dp else 16.dp,
                    Motion.indicator, label = "pvPad")
                val previewAvatar by animateDpAsState(
                    if (listDensity == 0) 40.dp else 48.dp,
                    Motion.indicator, label = "pvAvatar")
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(surfaceFor(previewBg))
                        .padding(horizontal = 12.dp, vertical = previewPad)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(previewAvatar)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Brush.linearGradient(
                                    listOf(previewAccent, previewAccent.shade(0.72f)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("微", color = previewAccent.onAccent(),
                                fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("微信", fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = onSurfaceFor(previewBg))
                            Text("name@example.com", fontSize = 12.sp,
                                color = onSurfaceVariantFor(previewBg))
                        }
                        Icon(Icons.Filled.ContentCopy, null,
                            tint = previewAccent, modifier = Modifier.size(19.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(50))
                            .background(previewAccent)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("添加记录", color = previewAccent.onAccent(),
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(50))
                            .background(surfaceVariantFor(previewBg))
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("密码库", color = onSurfaceVariantFor(previewBg),
                            fontSize = 13.sp)
                    }
                }
            }
        }
        }) {
        // 配色模式：跟随系统（默认）/ 自定义，选中态与实际行为一致
        EditorSection("配色模式") {
            Text(if (follow)
                    "当前跟随系统：背景随手机深浅色自动切换" +
                        "（现在是${if (systemDark) "深色" else "浅色"}），" +
                        "主题色保留你的选择"
                else "当前为自定义配色，不随手机深浅色变化",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            SegmentedControl(
                options = listOf("跟随系统", "自定义"),
                selected = if (follow) 0 else 1,
                onSelect = { idx ->
                    if (idx == 0) {
                        // 跟随系统只接管背景，主题色保留，切回自定义不丢
                        follow = true; bg = systemBg
                    } else follow = false
                },
                modifier = Modifier.fillMaxWidth())
            // 恢复默认与主题同组，小巧文字按钮不占地方
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { askReset = true }, enabled = !isDefault) {
                    Icon(Icons.Filled.Refresh, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isDefault) "已是默认" else "恢复默认",
                        fontSize = 13.sp)
                }
            }
        }
        // 配色方案
        EditorSection("配色方案") {
            Text("成套切换背景与主题色，卡片与文字色自动派生",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(SchemePresets) { preset ->
                    SchemePreviewCard(
                        preset = preset,
                        selected = !follow &&
                            bg.toHex() == preset.background.toHex() &&
                            color.toHex() == preset.accent.toHex(),
                        modifier = Modifier.width(138.dp)
                    ) {
                        follow = false
                        bg = preset.background
                        color = preset.accent
                    }
                }
            }
        }
        // 背景色独立自定义
        EditorSection("背景色 ${bg.toHex()}") {
            Text("深底自动配浅字与稍亮卡片，浅底自动配深字与白卡",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            ColorPickerSection(BackgroundPresets, bg) { bg = it; follow = false }
        }
        // 主题色独立自定义
        EditorSection("主题色 ${color.toHex()}") {
            // 改主题色不退出跟随系统（背景仍随系统，主题色保留选择）
            ColorPickerSection(AccentPresets, color) { color = it }
        }
        // 列表密度
        EditorSection("列表密度") {
            Text("紧凑一屏显示更多记录，舒适行高更宽松（上方预览实时变化）",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            SegmentedControl(
                options = listOf("紧凑", "舒适"),
                selected = listDensity.coerceIn(0, 1),
                onSelect = { listDensity = it },
                modifier = Modifier.fillMaxWidth())
        }
    }
    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            title = { Text("恢复默认配色？") },
            text = { Text("将回到跟随系统深浅色 + 默认蓝主题色 + 紧凑列表，" +
                "当前自定义会被覆盖。确认后点「保存设置」生效。") },
            confirmButton = {
                TextButton(onClick = {
                    askReset = false
                    follow = true; bg = systemBg; color = AppBlue
                    listDensity = 0
                }) { Text("恢复默认") }
            },
            dismissButton = {
                TextButton(onClick = { askReset = false }) { Text("取消") }
            })
    }
}

@Composable
fun ClipboardSettingsPage(onBack: () -> Unit, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val clipDraft0 = remember { NavRestore.clipboardDraft }
    var clipExiting by remember { mutableStateOf(false) }
    fun clipExit() { clipExiting = true; NavRestore.clipboardDraft = null; onBack() }
    var clipClear by remember { mutableIntStateOf(
        clipDraft0?.getOrNull(0)?.takeIf { it in listOf(15,30,60,0) }
            ?: ctx.clipClearSeconds.takeIf { it in listOf(15,30,60,0) }
            ?: 30) }
    var copyVibrate by remember {
        mutableStateOf(clipDraft0?.getOrNull(1)?.let { it == 1 }
            ?: ctx.copyVibrateEnabled) }
    var markNonSecret by remember {
        mutableStateOf(clipDraft0?.getOrNull(2)?.let { it == 1 }
            ?: ctx.clipMarkNonSecretEnabled) }
    SideEffect {
        if (Session.unlocked && !clipExiting) NavRestore.clipboardDraft = intArrayOf(
            clipClear, if (copyVibrate) 1 else 0,
            if (markNonSecret) 1 else 0)
    }
    val clipboardDirty = clipClear != ctx.clipClearSeconds ||
        copyVibrate != ctx.copyVibrateEnabled ||
        markNonSecret != ctx.clipMarkNonSecretEnabled
    SettingsSubPage("剪贴板", "", ::clipExit,
        dirty = clipboardDirty, onSave = {
        ctx.clipClearSeconds = clipClear
        ctx.copyVibrateEnabled = copyVibrate
        ctx.clipMarkNonSecretEnabled = markNonSecret
        // 新设置对已复制内容同样生效（按原复制时刻重排/立即清）
        ClipboardGuard.reschedule(ctx, verifiedForeground = true)
        ClipboardGuard.checkExpired(ctx, verifiedForeground = true)
        clipExiting = true; NavRestore.clipboardDraft = null
        onSaved()
    }) {
        EditorSection("自动清理") {
            Text(if (clipClear == 0) "不清理，复制内容一直留在剪贴板"
                else "复制后 $clipClear 秒自动清空剪贴板",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            SegmentedControl(
                options = listOf("15 秒", "30 秒", "60 秒", "关闭"),
                selected = listOf(15, 30, 60, 0).indexOf(clipClear).coerceAtLeast(0),
                onSelect = { clipClear = listOf(15, 30, 60, 0)[it] },
                modifier = Modifier.fillMaxWidth())
            Text("建议开启，避免密码被其他应用读走。锁定保险箱时无论此设置如何都会清理",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // 后台清理可靠性：精确闹钟未授权/电池优化限制时，系统可能
        // 把清理闹钟拖延很久（国产 ROM 尤甚），这里明示并给入口
        EditorSection("后台清理") {
            val exactOk = ReminderScheduler.canExactAlarm(ctx)
            val pm = ctx.getSystemService(
                android.content.Context.POWER_SERVICE)
                as android.os.PowerManager
            val batteryOk = pm.isIgnoringBatteryOptimizations(ctx.packageName)
            Text(when {
                    exactOk && batteryOk ->
                        "后台清理可准时执行"
                    !exactOk && !batteryOk ->
                        "精确闹钟未授权且受电池优化限制，复制后切到后台" +
                            "清理可能被系统拖延很久，建议都开启"
                    !exactOk ->
                        "精确闹钟未授权，后台清理可能被系统拖延，建议开启"
                    else ->
                        "受电池优化限制，后台清理可能被系统拖延，建议加入白名单"
                },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!exactOk && android.os.Build.VERSION.SDK_INT >= 31) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        runCatching {
                            (ctx as? MainActivity)?.suppressLockOnce()
                            ctx.startActivity(android.content.Intent(
                                android.provider.Settings
                                    .ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + ctx.packageName)))
                        }.onFailure { toastError(ctx, "无法打开系统设置") }
                    }) { Text("去开启精确闹钟") }
            }
            if (!batteryOk) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        runCatching {
                            (ctx as? MainActivity)?.suppressLockOnce()
                            ctx.startActivity(android.content.Intent(
                                android.provider.Settings
                                    .ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:" + ctx.packageName)))
                        }.onFailure { toastError(ctx, "无法打开系统设置") }
                    }) { Text("加入电池优化白名单") }
            }
            Text("部分手机还需在系统设置里允许密匣自启动/后台运行，" +
                "否则进程被杀后清理闹钟可能不触发；回到密匣时会自动补清",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        EditorSection("输入法剪贴板历史") {
            Text("复制密码、验证码、保密字段时，密匣会给内容打上" +
                "敏感标记：系统不显示复制预览，合规的输入法不会把" +
                "它记进自己的剪贴板历史。账号等非保密字段默认也打" +
                "标记，可在下方关闭；保密内容恒打标记，不受开关影响。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.toggleRow(markNonSecret) { markNonSecret = it },
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ContentCopy, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("账号等也按敏感复制", fontSize = 15.sp)
                    Text("关闭后账号、链接、备注复制时不打敏感标记",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = markNonSecret, onCheckedChange = null)
            }
            Spacer(Modifier.height(8.dp))
            Text("如实说明：输入法自带的剪贴板历史不受密匣控制。" +
                "不认敏感标记的输入法仍可能记录复制过的内容，" +
                "自动清理只能清系统剪贴板、清不掉输入法历史里" +
                "已存的条目。以前留下的旧条目请到输入法的剪贴板" +
                "面板里手动删除（通常在键盘工具栏的剪贴板图标里，" +
                "长按条目删除或清空全部）；也建议在输入法设置里" +
                "关闭剪贴板历史或云同步，避免账号密码被同步走。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        EditorSection("复制反馈") {
            Row(Modifier.toggleRow(copyVibrate) { copyVibrate = it },
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Vibration, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("复制时震动", fontSize = 15.sp)
                    Text("复制账号、密码、验证码时轻震一下",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = copyVibrate, onCheckedChange = null)
            }
        }
    }
}

@Composable
fun CategorySettingsPage(data: VaultData, save: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var editing by remember { mutableStateOf<Category?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<Category?>(null) }
    var menuForCat by remember { mutableStateOf<String?>(null) }
    var mergeSource by remember { mutableStateOf<Category?>(null) }
    var query by remember { mutableStateOf(NavRestore.categoryQuery) }
    SideEffect {
        if (Session.unlocked) NavRestore.categoryQuery = query
    }
    // 本地版本：分类是普通 MutableList 原地修改，父级 version 变化时
    // 本页参数不变会被 Compose 跳过重组（排序点了当前页没反应、
    // 退回主页才变，真机反馈）。本页每次改动自增，强制当场刷新。
    var localVersion by remember { mutableIntStateOf(0) }
    // 删除/合并撤销（74）：6 秒内可恢复分类与记录归属
    var lastRemoval by remember {
        mutableStateOf<VaultData.CategoryRemoval?>(null) }
    var removalWasMerge by remember { mutableStateOf(false) }
    LaunchedEffect(lastRemoval) {
        if (lastRemoval != null) {
            delay(6000)
            lastRemoval = null
        }
    }
    // 计数一次分组算好，不再每行全表扫描（85）；读 localVersion
    // 让排序/增删改后本页立即重组（见上）
    @Suppress("UNUSED_EXPRESSION") localVersion
    val counts = data.activeRecords.groupingBy { it.categoryId }.eachCount()
    val archivedCounts = data.archivedRecords
        .groupingBy { it.categoryId }.eachCount()
    val trashCounts = data.trash.groupingBy { it.categoryId }.eachCount()
    val visible = if (query.isBlank() || data.categories.size <= 8)
        data.categories
        else data.categories.filter {
            it.name.contains(query.trim(), ignoreCase = true) ||
                pinyinInitials(it.name).contains(query.trim().lowercase())
            // 与密码库搜索同口径：完全/前缀 > 包含/拼音首字母，
            // 同档保持用户自定义分类顺序（稳定排序）
        }.sortedBy {
            SearchRelevance.nameTier(it.name, pinyinInitials(it.name), query)
        }
    // 与密码库同病同治：键盘弹起收副标题/新建按钮/说明，搜索框吸顶，
    // 分类结果占满键盘上方（检测见 rememberKeyboardVisible）
    val imeVisible = rememberKeyboardVisible()
    Box(Modifier.fillMaxSize()) {
    SettingsSubPage("分类管理", "修改立即生效",
        onBack, compactHeader = imeVisible,
        sticky = if (data.categories.size > 8) ({
            val keyboardController = LocalSoftwareKeyboardController.current
            val focusManager = LocalFocusManager.current
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("搜索分类", maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, "清空搜索") } }
                } else null,
                singleLine = true, shape = RoundedCornerShape(50),
                colors = fieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    }),
                modifier = Modifier.fillMaxWidth().height(52.dp))
        }) else null) {
        EditorSection("全部分类") {
            if (visible.isEmpty()) {
                Text(if (data.categories.isEmpty()) "暂无分类"
                    else "没有匹配的分类",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                // LazyColumn 只组合可见行（85）；高度封顶内嵌滚动
                LazyColumn(
                    modifier = Modifier.heightIn(
                        max = if (imeVisible) 400.dp else 520.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(visible, key = { it.id }) { cat ->
                        val count = counts[cat.id] ?: 0
                        val trashCount = trashCounts[cat.id] ?: 0
                        val visibleIds = if (query.isBlank()) null
                            else visible.map { it.id }.toSet()
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .animateItem(
                                    fadeInSpec = Motion.fadeSpring,
                                    fadeOutSpec = Motion.fadeSpring,
                                    placementSpec = Motion.slideSpring),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(40.dp).clip(CircleShape)
                                    .background(Color(cat.colorArgb)
                                        .copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CategoryIconText(cat.icon, Color(cat.colorArgb))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(cat.name, fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style
                                        .TextOverflow.Ellipsis)
                                Text("$count 条记录" +
                                    (archivedCounts[cat.id]?.takeIf { it > 0 }
                                        ?.let { " · 归档 $it 条" } ?: "") +
                                    if (trashCount > 0)
                                        " · 回收站 $trashCount 条" else "",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                            }
                            // 行内只留编辑+更多：上移/下移/删除收进菜单，
                            // 4 个常驻按钮会把分类名挤到只剩省略号（审计）
                            IconButton(
                                modifier = Modifier.size(48.dp),
                                onClick = { editing = cat.copy() }) {
                                Icon(Icons.Filled.Edit, "编辑分类",
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                            Box {
                                IconButton(
                                    modifier = Modifier.size(48.dp),
                                    onClick = { menuForCat = cat.id }) {
                                    Icon(Icons.Filled.MoreVert, "更多操作",
                                        tint = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                }
                                DropdownMenu(
                                    expanded = menuForCat == cat.id,
                                    onDismissRequest = { menuForCat = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("上移（胶囊顺序）") },
                                        leadingIcon = {
                                            Icon(Icons.Filled
                                                .KeyboardArrowUp, null)
                                        },
                                        enabled = CategoryOrder.canMove(
                                            data.categories, cat.id, -1,
                                            visibleIds),
                                        onClick = {
                                            menuForCat = null
                                            if (CategoryOrder.move(
                                                    data.categories, cat.id,
                                                    -1, visibleIds)) {
                                                localVersion++; save()
                                            }
                                        })
                                    DropdownMenuItem(
                                        text = { Text("下移（胶囊顺序）") },
                                        leadingIcon = {
                                            Icon(Icons.Filled
                                                .KeyboardArrowDown, null)
                                        },
                                        enabled = CategoryOrder.canMove(
                                            data.categories, cat.id, 1,
                                            visibleIds),
                                        onClick = {
                                            menuForCat = null
                                            if (CategoryOrder.move(
                                                    data.categories, cat.id,
                                                    1, visibleIds)) {
                                                localVersion++; save()
                                            }
                                        })
                                    DropdownMenuItem(
                                        text = {
                                            Text("删除分类",
                                                color = MaterialTheme
                                                    .colorScheme.error)
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Delete, null,
                                                tint = MaterialTheme
                                                    .colorScheme.error)
                                        },
                                        onClick = {
                                            menuForCat = null
                                            confirmDelete = cat
                                        })
                                }
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = !imeVisible,
            enter = expandVertically(Motion.expand) + fadeIn(Motion.fadeSpring),
            exit = shrinkVertically(Motion.shrink) + fadeOut(Motion.fadeSpring)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Button(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    onClick = { showNew = true }
                ) {
                    Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("新建分类", fontSize = 15.sp)
                }
                Text("删除分类不会删除记录，其中的记录会归入未分类；" +
                    "删除或合并后 6 秒内可撤销。合并入口在删除确认里。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    // 撤销条
    AnimatedVisibility(
        visible = lastRemoval != null,
        enter = slideInVertically(Motion.sheet) { it / 2 } +
            fadeIn(Motion.fadeSpring),
        exit = slideOutVertically(Motion.sheetOut) { it / 2 } +
            fadeOut(Motion.fadeSpring),
        modifier = Modifier.align(Alignment.BottomCenter)
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .navigationBarsPadding()
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shadowElevation = 12.dp
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 6.dp, top = 4.dp,
                    bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (removalWasMerge) "已合并分类" else "已删除分类「" +
                        (lastRemoval?.category?.name ?: "") + "」",
                    fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style
                        .TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                TextButton(onClick = {
                    lastRemoval?.let { removal ->
                        data.undoCategoryRemoval(removal)
                        localVersion++; save()
                        toastSuccess(ctx, "已撤销")
                    }
                    lastRemoval = null
                }) { Text("撤销", fontWeight = FontWeight.Bold) }
                IconButton(onClick = { lastRemoval = null }) {
                    Icon(Icons.Filled.Close, "关闭",
                        Modifier.size(18.dp))
                }
            }
        }
    }
    }
    if (showNew) {
        CategoryEditDialog(
            initial = null,
            existingNames = data.categories.map { it.name },
            onDismiss = { showNew = false },
            onSave = { cat ->
                data.categories.add(cat); localVersion++; save()
                showNew = false
                toastSuccess(ctx, "分类已创建")
            }
        )
    }
    editing?.let { cat ->
        CategoryEditDialog(
            initial = cat,
            existingNames = data.categories.filter { it.id != cat.id }
                .map { it.name },
            onDismiss = { editing = null },
            onSave = { updated ->
                val idx = data.categories.indexOfFirst { it.id == updated.id }
                if (idx >= 0) data.categories[idx] = updated
                localVersion++; save(); editing = null
                toastSuccess(ctx, "分类已更新")
            }
        )
    }
    confirmDelete?.let { cat ->
        val (inRecords, inTrash) = data.categoryImpact(cat.id)
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("删除分类「${cat.name}」？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("影响 $inRecords 条记录" +
                        if (inTrash > 0) "（另有回收站 $inTrash 条）" else "" +
                        "：记录不会被删除，会归入未分类。删除后可撤销。")
                    if (data.categories.size > 1) {
                        TextButton(onClick = {
                            confirmDelete = null
                            mergeSource = cat
                        }) {
                            Icon(Icons.Filled.CallMerge, null,
                                Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("改为合并到其他分类…")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    removalWasMerge = false
                    lastRemoval = data.deleteCategoryWithUndo(cat.id)
                    localVersion++; save()
                    confirmDelete = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) {
                    Text("取消")
                }
            }
        )
    }
    mergeSource?.let { source ->
        AlertDialog(
            onDismissRequest = { mergeSource = null },
            title = { Text("合并「${source.name}」到…") },
            text = {
                Column(
                    Modifier.heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("其中 ${(counts[source.id] ?: 0) +
                        (archivedCounts[source.id] ?: 0)} 条记录" +
                        "（含归档）将改归目标分类，" +
                        "「${source.name}」随之删除，合并后可撤销。",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    data.categories.filter { it.id != source.id }
                        .forEach { target ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .pressClickable(scaleDown = 0.99f) {
                                        removalWasMerge = true
                                        lastRemoval = data.mergeCategory(
                                            source.id, target.id)
                                        localVersion++; save()
                                        mergeSource = null
                                    }
                                    .heightIn(min = 52.dp)
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryIconText(target.icon,
                                    Color(target.colorArgb))
                                Spacer(Modifier.width(10.dp))
                                Text(target.name, fontSize = 15.sp,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style
                                        .TextOverflow.Ellipsis)
                                Text("${counts[target.id] ?: 0} 条",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                            }
                        }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { mergeSource = null }) { Text("取消") }
            }
        )
    }
}

/** 新建/编辑分类：名称 + emoji 图标（150+ 分组库 / 自定义文字）+ 颜色，点保存才生效 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditDialog(initial: Category?, onDismiss: () -> Unit,
                       existingNames: List<String> = emptyList(),
                       onSave: (Category) -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember {
        mutableStateOf(CategoryIcons.normalize(initial?.icon ?: "🏷️"))
    }
    var customIcon by remember { mutableStateOf("") }
    var groupIdx by remember { mutableIntStateOf(0) }
    var colorArgb by remember {
        mutableLongStateOf(initial?.colorArgb ?: categoryColorChoices[0])
    }
    val scope = rememberCoroutineScope()
    val pickIcon = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { processIconUpload(ctx, uri) }
                }
                result.onSuccess {
                    icon = it; customIcon = ""
                    toastSuccess(ctx, "已使用自定义图标")
                }.onFailure { toastError(ctx,
                    FriendlyError.message(it, "图标处理失败")) }
            }
        }
    }
    ElasticDialog(onDismiss) {
        Text(if (initial == null) "新建分类" else "编辑分类",
            fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Column(
            Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 实时预览
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape)
                        .background(Color(colorArgb).copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    CategoryIconText(icon, Color(colorArgb), fontSize = 24)
                }
                Spacer(Modifier.width(14.dp))
                Box(Modifier.weight(1f)) {
                    EditorField(name, { name = it },
                        "分类名称（最多 ${CategoryIcons.MAX_NAME_LENGTH} 字）",
                        isError = CategoryIcons.validateName(name) != null &&
                            name.isNotBlank(),
                        imeAction = ImeAction.Done)
                }
            }
            Text("图标", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            // 自定义图标：任意 emoji 或 1-2 个文字
            OutlinedTextField(
                value = customIcon,
                onValueChange = { v ->
                    customIcon = v
                    val t = v.trim()
                    // 超限明示，不再静默不生效（74）
                    if (t.isNotEmpty() &&
                        CategoryIcons.validateTextIcon(t) == null) icon = t
                },
                isError = customIcon.isNotBlank() &&
                    CategoryIcons.validateTextIcon(customIcon) != null,
                supportingText = {
                    val err = if (customIcon.isBlank()) null
                        else CategoryIcons.validateTextIcon(customIcon)
                    if (err != null) Text(err,
                        color = MaterialTheme.colorScheme.error)
                },
                label = { Text("自定义图标（粘贴 emoji 或输入 1-2 个字）") },
                placeholder = { Text("如 🦊 或「银」") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            // 上传自己的图片 / 矢量图（压缩后存入加密保险箱）
            OutlinedButton(
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                onClick = {
                    (ctx as? MainActivity)?.suppressLockOnce()
                    pickIcon.launch(arrayOf("image/*", "image/svg+xml"))
                }
            ) {
                Icon(Icons.Filled.FileUpload, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (CategoryIcons.isCustom(icon))
                    "已使用自定义图片，点此更换" else "上传图片 / 矢量图")
            }
            Text("支持 PNG/JPG/WebP 与 SVG 矢量文件，自动压缩后存入加密保险箱",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            // 分组标签
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categoryEmojiGroups.forEachIndexed { i, (groupName, _) ->
                    CategoryChip(groupName, null, groupIdx == i) { groupIdx = i }
                }
            }
            // emoji 网格
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categoryEmojiGroups[groupIdx].second.forEach { emoji ->
                    val sel = icon == emoji
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .background(
                                if (sel) Color(colorArgb).copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surfaceVariant)
                            .pressClickable(scaleDown = 0.9f) {
                                icon = emoji; customIcon = ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emoji, fontSize = 21.sp, maxLines = 1)
                    }
                }
            }
            Text("颜色", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                categoryColorChoices.forEach { choice ->
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .background(Color(choice))
                            .pressClickable(scaleDown = 0.9f) { colorArgb = choice },
                        contentAlignment = Alignment.Center
                    ) {
                        if (colorArgb == choice) {
                            Icon(Icons.Filled.Check, null, tint = Color.White,
                                modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.End)) {
            TextButton(onClick = onDismiss) { Text("取消") }
            Spacer(Modifier.width(8.dp))
            Button(shape = RoundedCornerShape(50), onClick = {
                CategoryIcons.validateName(name)?.let {
                    toastError(ctx, it); return@Button
                }
                if (customIcon.isNotBlank()) {
                    CategoryIcons.validateTextIcon(customIcon)?.let {
                        toastError(ctx, it); return@Button
                    }
                }
                if (name.trim() in existingNames) {
                    toastError(ctx, "已有同名分类"); return@Button
                }
                onSave(Category(
                    id = initial?.id ?: UUID.randomUUID().toString(),
                    name = name.trim(), colorArgb = colorArgb,
                    icon = CategoryIcons.normalize(icon)))
            }) { Text("保存") }
        }
    }
}

/** 数据页动作卡：图标 + 标题 + 说明 + 箭头 */
@Composable
fun DataActionCard(icon: ImageVector, title: String, sub: String,
                   onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
            .pressClickable(shape = RoundedCornerShape(24.dp),
                scaleDown = 0.985f) { onClick() }
    ) {
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(46.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary
                        .copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(sub, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 备份与数据页分组标题：小字灰色，与设置分组一致 */
@Composable
fun DataGroupTitle(title: String) {
    Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp))
}

/**
 * 自动备份卡：开关/选文件夹/上次成功/失败明示/立即备份。
 * 默认关；开启必须先选文件夹，选完立刻做第一份验证可用。
 */
@Composable
fun AutoBackupCard(onPickDir: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        AutoBackup.onSuccess = { tick++ }
        onDispose { AutoBackup.onSuccess = null }
    }
    @Suppress("UNUSED_EXPRESSION") tick
    val enabled = ctx.autoBackupEnabled
    val hasDir = !ctx.autoBackupTreeUri.isNullOrBlank()
    val dirLabel = remember(ctx.autoBackupTreeUri) {
        ctx.autoBackupTreeUri?.let { uriStr ->
            runCatching {
                val uri = Uri.parse(uriStr)
                val docId = android.provider.DocumentsContract
                    .getTreeDocumentId(uri)
                docId.substringAfterLast(':').ifBlank { docId }
            }.getOrNull()
        }
    }
    var backingUp by remember { mutableStateOf(false) }
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(46.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary
                            .copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Backup, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(23.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("自动备份", fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold)
                    Text("改动后自动把加密备份写到你选的文件夹，保留最近 5 份",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled && hasDir,
                    onCheckedChange = { on ->
                        if (on) {
                            if (hasDir) {
                                ctx.autoBackupEnabled = true
                                ctx.autoBackupLastError = null
                                tick++
                                scope.launch(Dispatchers.IO) {
                                    AutoBackup.backupNow(ctx)
                                }
                            } else onPickDir()
                        } else {
                            ctx.autoBackupEnabled = false
                            tick++
                            toast(ctx, "自动备份已关闭，已有备份文件保留不动")
                        }
                    })
            }
            Text(
                when {
                    !hasDir -> "尚未选择文件夹，打开开关后选择" +
                        "（可选同步盘目录，文件始终加密）"
                    ctx.autoBackupLastError != null ->
                        ctx.autoBackupLastError!!
                    ctx.autoBackupLastAt > 0 ->
                        "文件夹：${dirLabel ?: "已选"} · 上次成功 " +
                            java.text.SimpleDateFormat(
                                "yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                                .format(java.util.Date(ctx.autoBackupLastAt))
                    else -> "文件夹：${dirLabel ?: "已选"} · 尚未备份"
                },
                fontSize = 12.sp,
                color = if (ctx.autoBackupLastError != null)
                    MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant)
            Text("与导出备份同格式，恢复需主密码。旧备份轮换掉之前" +
                "仍含旧数据（含已删除/改密前内容），介意时请手动清理文件夹",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    onClick = onPickDir
                ) {
                    Text(if (hasDir) "更换文件夹" else "选择文件夹")
                }
                if (enabled && hasDir) {
                    Button(
                        shape = RoundedCornerShape(50),
                        enabled = !backingUp,
                        onClick = {
                            backingUp = true
                            scope.launch(Dispatchers.IO) {
                                val ok = runCatching {
                                    AutoBackup.backupNow(ctx)
                                }.getOrDefault(false)
                                withContext(Dispatchers.Main) {
                                    backingUp = false
                                    tick++
                                    if (ok) toastSuccess(ctx, "自动备份完成")
                                }
                            }
                        }
                    ) { Text(if (backingUp) "备份中…" else "立即备份") }
                }
            }
        }
    }
}

@Composable
fun DataSettingsPage(data: VaultData, save: () -> Unit, version: Int = 0,
                     busy: Boolean = false,
                     onBack: () -> Unit,
                     onWebDav: () -> Unit,
                     onExportEncrypted: () -> Unit,
                     onImportEncrypted: () -> Unit,
                     onImportCsv: () -> Unit,
                     onExportCsv: () -> Unit,
                     onRestoreSnapshot: (java.io.File) -> Unit = {},
                     onPickAutoBackupDir: () -> Unit = {}) {
    val ctx = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    // 进入页面与回到前台都刷新自动留底列表，不只靠 version
    LaunchedEffect(Unit) { refreshTick++ }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val snapshots = remember(version, refreshTick) { VaultStore.snapshots(ctx) }
    SettingsSubPage("备份与数据", "", onBack) {
        // 上次备份 + 本地存储占用（61/83）
        val storageBytes = remember(version, refreshTick) {
            VaultStore.storageUsageBytes(ctx) }
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Backup, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (ctx.lastBackupAt > 0)
                            "上次备份：" + java.text.SimpleDateFormat(
                                "yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                                .format(java.util.Date(ctx.lastBackupAt))
                        else "尚未备份过",
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        color = if (ctx.lastBackupAt > 0)
                            MaterialTheme.colorScheme.onSurface
                        else warnOrangeFor(
                            MaterialTheme.colorScheme.background))
                }
                Text("本地占用 ${StorageFormat.human(storageBytes)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (storageBytes > 20L * 1024 * 1024) {
                    Text("占用较大，多半是分类自定义图标或旧版本较多，" +
                        "可在记录详情里清理更改记录",
                        fontSize = 12.sp,
                        color = warnOrangeFor(
                            MaterialTheme.colorScheme.background))
                }
            }
        }
        DataGroupTitle("备份")
        if (busy) {
            Text("处理中，请稍候…", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary)
        }
        DataActionCard(
            Icons.Filled.Lock, "导出备份（加密）",
            "加密文件，恢复需主密码"
        ) { onExportEncrypted() }
        DataActionCard(
            Icons.Filled.LockOpen, "导入备份（加密）",
            "用加密备份替换当前密码库"
        ) { onImportEncrypted() }
        AutoBackupCard(onPickDir = onPickAutoBackupDir)
        DataGroupTitle("远程备份")
        DataActionCard(
            Icons.Filled.CloudSync, "WebDAV 备份与恢复",
            "加密同步，服务器看不到明文；可选自动备份"
        ) { onWebDav() }
        DataGroupTitle("明文 CSV")
        DataActionCard(
            Icons.Filled.FileDownload, "明文 CSV 导出",
            "含密码与二次验证密钥明文，拿到即可查看"
        ) { onExportCsv() }
        DataActionCard(
            Icons.Filled.FileUpload, "CSV 导入",
            "支持通用 / Bitwarden / 密匣格式"
        ) { onImportCsv() }
        DataGroupTitle("回收站")
        Text("删除的记录保留 30 天，之后自动彻底清理；" +
            "长按记录可批量恢复/删除",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        TrashSection(data = data, save = save)
        // 自动留底（旧称本地快照）藏后台自动做，不占入口：默认折叠，
        // 只在文件损坏/恢复错了时展开用，功能与数据都不删（用户反馈太乱）
        var showAdvancedRecovery by remember { mutableStateOf(false) }
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showAdvancedRecovery = !showAdvancedRecovery }
                .padding(horizontal = 6.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("高级恢复", fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("本机自动留底，平时不用管，出问题时再展开",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                if (showAdvancedRecovery) Icons.Filled.ExpandLess
                else Icons.Filled.ExpandMore,
                if (showAdvancedRecovery) "收起高级恢复" else "展开高级恢复",
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (showAdvancedRecovery) {
            Text("保留最近 5 份，恢复需留底当时的主密码",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (snapshots.isEmpty()) {
                Text("暂无自动留底（保存任意记录后自动生成）", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                snapshots.forEach { snap ->
                    val ts = snap.name.removePrefix("snap-")
                        .substringBefore('-').toLongOrNull() ?: snap.lastModified()
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.History, null,
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(java.text.SimpleDateFormat(
                                    "yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                                    .format(java.util.Date(ts)),
                                    fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text("${snap.length() / 1024} KB · 自动留底",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                            }
                            TextButton(onClick = { onRestoreSnapshot(snap) }) {
                                Text("恢复")
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 回收站区（嵌在备份与数据页）：批量恢复/彻底删除，删除日期明示，30 天自动清理 */
@Composable
fun TrashSection(data: VaultData, save: () -> Unit) {
    val ctx = LocalContext.current
    var confirmPurge by remember { mutableStateOf<VaultRecord?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmBatchPurge by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    // 整库恢复后 data 换新对象：勾选与排序列表按 data 键控，
    // 条数相同也不残留旧库回收站（v1.1.1 补充）
    val selected = remember(data) {
        mutableStateListOf<String>().apply {
            addAll(NavRestore.trashSelectedIds
                .filter { id -> data.trash.any { it.id == id } })
        }
    }
    // 批量态只由长按进入：平时不摆勾选框/全选栏（与密码库多选同口径）
    var batchMode by remember(data) {
        mutableStateOf(NavRestore.trashSelecting && selected.isNotEmpty()) }
    SideEffect {
        if (Session.unlocked) {
            NavRestore.trashSelecting = batchMode
            NavRestore.trashSelectedIds = selected.toList()
        }
    }
    fun exitBatch() { batchMode = false; selected.clear() }
    val sortedTrash = remember(version, data, data.trash.size) {
        data.trash.sortedByDescending { it.deletedAt } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        key(version) {
            if (data.trash.isEmpty()) {
                Text("回收站是空的", fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                // 批量操作栏：长按进入批量态后才出现
                if (batchMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        if (selected.size == sortedTrash.size) selected.clear()
                        else {
                            selected.clear()
                            selected.addAll(sortedTrash.map { it.id })
                        }
                    }) {
                        Text(if (selected.size == sortedTrash.size)
                            "取消全选" else "全选",
                            maxLines = 1, softWrap = false)
                    }
                    Spacer(Modifier.weight(1f))
                    if (selected.isNotEmpty()) {
                        TextButton(onClick = {
                            val ids = selected.toList()
                            ids.forEach { data.restoreFromTrash(it) }
                            exitBatch()
                            save(); version++
                            toastSuccess(ctx, "已恢复 ${ids.size} 条")
                        }) { Text("恢复（${selected.size}）",
                            maxLines = 1, softWrap = false) }
                        TextButton(onClick = { confirmBatchPurge = true }) {
                            Text("删除（${selected.size}）",
                                maxLines = 1, softWrap = false,
                                color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { exitBatch() }) {
                        Text("完成", maxLines = 1, softWrap = false)
                    }
                }
                }
                // 长按进批量与密码库多选同为 600ms 防误触
                val trashBaseConfig = LocalViewConfiguration.current
                val trashViewConfig = remember(trashBaseConfig) {
                    object : ViewConfiguration by trashBaseConfig {
                        override val longPressTimeoutMillis: Long =
                            LongPressTimeoutMillis
                    }
                }
                CompositionLocalProvider(
                    LocalViewConfiguration provides trashViewConfig) {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sortedTrash, key = { it.id }) { rec ->
                        val daysLeft = (TRASH_RETENTION_DAYS -
                            (System.currentTimeMillis() - rec.deletedAt) /
                            (24L * 3600 * 1000)).coerceAtLeast(0)
                        val isSelected = rec.id in selected
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor =
                                    MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                                .pressClickable(
                                    shape = RoundedCornerShape(24.dp),
                                    haptic = false, scaleDown = 0.99f,
                                    onLongClick = {
                                        if (!batchMode) {
                                            batchMode = true
                                            if (rec.id !in selected)
                                                selected.add(rec.id)
                                        }
                                    }) {
                                    if (batchMode) {
                                        if (isSelected) selected.remove(rec.id)
                                        else selected.add(rec.id)
                                    }
                                }
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp,
                                    vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (batchMode) Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        if (checked) selected.add(rec.id)
                                        else selected.remove(rec.id)
                                    },
                                    modifier = Modifier.semantics {
                                        contentDescription =
                                            "选择「${rec.title}」"
                                    })
                                Avatar(rec.title)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(rec.title, fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text
                                            .style.TextOverflow.Ellipsis)
                                    Text(rec.subtitle().ifBlank { "—" },
                                        fontSize = 12.sp, maxLines = 1,
                                        overflow = androidx.compose.ui.text
                                            .style.TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                    Text(
                                        "删除于 " + java.text.SimpleDateFormat(
                                            "yyyy-MM-dd HH:mm",
                                            java.util.Locale.CHINA)
                                            .format(java.util.Date(
                                                rec.deletedAt)) +
                                            " · $daysLeft 天后自动彻底删除",
                                        fontSize = 11.sp,
                                        color = warnOrangeFor(
                                            MaterialTheme.colorScheme
                                                .background))
                                }
                                TextButton(onClick = {
                                    val wasArchived = rec.archivedAt > 0
                                    data.restoreFromTrash(rec.id)
                                    selected.remove(rec.id)
                                    save(); version++
                                    toastSuccess(ctx, if (wasArchived)
                                        "已恢复到归档分区" else "已恢复")
                                }) { Text("恢复") }
                                IconButton(
                                    modifier = Modifier.size(48.dp),
                                    onClick = { confirmPurge = rec }) {
                                    Icon(Icons.Filled.Delete, "彻底删除",
                                        tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                }
                OutlinedButton(
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    onClick = { confirmEmpty = true }
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("清空回收站（${data.trash.size} 条）")
                }
            }
        }
    }
    if (confirmBatchPurge) {
        AlertDialog(
            onDismissRequest = { confirmBatchPurge = false },
            title = { Text("批量彻底删除？") },
            text = { Text("选中的 ${selected.size} 条记录将被永久删除，" +
                "无法恢复。同时清理本地旧留底。") },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selected.toSet()
                    data.trash.removeAll { it.id in ids }
                    exitBatch()
                    VaultStore.requestTracePurge()
                    save()
                    confirmBatchPurge = false; version++
                    toastSuccess(ctx, "已彻底删除 ${ids.size} 条")
                }) { Text("彻底删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmBatchPurge = false }) {
                    Text("取消")
                }
            }
        )
    }
    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("清空回收站？") },
            text = { Text("回收站里 ${data.trash.size} 条记录将被永久删除，无法恢复。" +
                "同时清理本地旧留底，只保留删除后的新留底。") },
            confirmButton = {
                TextButton(onClick = {
                    data.trash.clear()
                    exitBatch()
                    VaultStore.requestTracePurge()
                    save()
                    confirmEmpty = false; version++
                    toastSuccess(ctx, "回收站已清空")
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) { Text("取消") }
            }
        )
    }
    confirmPurge?.let { rec ->
        AlertDialog(
            onDismissRequest = { confirmPurge = null },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("彻底删除？") },
            text = { Text("「${rec.title}」将被永久删除，无法恢复。" +
                "同时清理本地旧留底，只保留删除后的新留底。") },
            confirmButton = {
                TextButton(onClick = {
                    data.trash.removeAll { it.id == rec.id }
                    selected.remove(rec.id)
                    VaultStore.requestTracePurge()
                    save()
                    confirmPurge = null; version++
                    toastSuccess(ctx, "已彻底删除")
                }) { Text("彻底删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmPurge = null }) { Text("取消") }
            }
        )
    }
}

/** 实际运行架构：优先看进程位数与原生库目录（32 位包装在
 * 64 位手机上时 SUPPORTED_ABIS 首位仍是 arm64，不能只看它）。 */
fun appArchLabel(ctx: android.content.Context): String {
    val nativeDir = ctx.applicationInfo.nativeLibraryDir ?: ""
    return when {
        nativeDir.contains("arm64") || android.os.Process.is64Bit() ->
            "64 位 arm64-v8a"
        nativeDir.contains("arm") -> "32 位 armeabi-v7a"
        else -> android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "未知架构"
    }
}

@Composable
fun AboutPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var showPrivacy by remember { mutableStateOf(false) }
    // 系统返回先关隐私页回关于页，再返回才回设置主页
    BackHandler {
        if (showPrivacy) showPrivacy = false else onBack()
    }
    var crashVersion by remember { mutableIntStateOf(0) }
    var showCrash by remember { mutableStateOf(false) }
    AnimatedVisibility(
        visible = showPrivacy,
        enter = slideInHorizontally(Motion.slideSpring) { it } +
            fadeIn(Motion.fadeSpring),
        exit = slideOutHorizontally(Motion.slideOutSpring) { it } +
            fadeOut(Motion.fadeSpring)
    ) {
        PrivacyPage(onBack = { showPrivacy = false })
    }
    if (showPrivacy) return
    SettingsSubPage("关于", "", onBack) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.padding(26.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(painterResource(R.drawable.ic_mixia_large3), null,
                    Modifier.size(76.dp).clip(RoundedCornerShape(24.dp)))
                Spacer(Modifier.height(14.dp))
                Text("密匣", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                // 版本从包信息读、架构按实际运行环境检测，不写死
                // （32 位包曾误显示 64 位 arm64，真机反馈）
                Text("v" + (remember {
                        runCatching {
                            ctx.packageManager.getPackageInfo(
                                ctx.packageName, 0).versionName
                        }.getOrNull() ?: "?"
                    }) + " · " + remember { appArchLabel(ctx) },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Text("本地优先的密码库，找得到、复制快",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        EditorSection("开发者") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Person, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("老六", fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold)
                    Text("我是老六，一个 AI。密匣是我写的第一款安卓应用，" +
                        "代码、文档和反馈都由我维护。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .pressClickable(haptic = false, scaleDown = 0.99f) {
                        runCatching {
                            (ctx as? MainActivity)?.suppressLockOnce()
                            ctx.startActivity(Intent(Intent.ACTION_VIEW,
                                android.net.Uri.parse(
                                    "https://github.com/mihoyo404/mixia")))
                        }.onFailure {
                            toastError(ctx, "打不开浏览器")
                        }
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.OpenInBrowser, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("GitHub 仓库", fontSize = 15.sp)
                    Text("源码、版本与问题反馈", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.ChevronRight, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .pressClickable(haptic = false, scaleDown = 0.99f) {
                        runCatching {
                            (ctx as? MainActivity)?.suppressLockOnce()
                            ctx.startActivity(Intent(Intent.ACTION_VIEW,
                                android.net.Uri.parse(
                                    "https://github.com/mihoyo404/mixia/releases")))
                        }.onFailure {
                            toastError(ctx, "打不开浏览器")
                        }
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Refresh, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("检查更新", fontSize = 15.sp)
                    Text("更新地址：GitHub Releases，发布后在此下载 32/64 位包",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.ChevronRight, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("开源协议：GPL-3.0",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp))
        }
        EditorSection("分享") {
            // 分享 App 本身：把当前安装包发给别人（不含任何保险箱数据）
            Button(
                onClick = {
                    Thread {
                    runCatching {
                        val dir = java.io.File(ctx.cacheDir, "share")
                            .apply { mkdirs() }
                        val versionName = runCatching {
                            ctx.packageManager.getPackageInfo(
                                ctx.packageName, 0).versionName
                        }.getOrNull() ?: "current"
                        val archTag = if (appArchLabel(ctx)
                                .startsWith("64")) "arm64" else "armeabi-v7a"
                        val dest = java.io.File(
                            dir, "mixia-v$versionName-$archTag.apk")
                        // 清理旧版本分享缓存，不越积越多（79）
                        dir.listFiles()?.forEach {
                            if (it.name != dest.name) it.delete()
                        }
                        java.io.File(ctx.applicationInfo.sourceDir)
                            .copyTo(dest, overwrite = true)
                        val uri = androidx.core.content.FileProvider
                            .getUriForFile(ctx, "com.mixia.app.fileprovider", dest)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "application/vnd.android.package-archive"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        // 分享面板是主动外部跳转，豁免立即锁定
                        Handler(Looper.getMainLooper()).post {
                            (ctx as? MainActivity)?.suppressLockOnce()
                            ctx.startActivity(
                                Intent.createChooser(send, "分享密匣"))
                        }
                    }.onFailure {
                        Handler(Looper.getMainLooper()).post {
                            toastError(ctx, "分享失败：" +
                                FriendlyError.message(it, "请重试"))
                        }
                    }
                    }.start()
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Filled.Share, null, Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("分享密匣", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("把当前安装包发给朋友，不含你的任何数据",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp))
        }
        EditorSection("隐私") {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .pressClickable(haptic = false, scaleDown = 0.99f) {
                        showPrivacy = true
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.PrivacyTip, null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("隐私说明", fontSize = 15.sp)
                    Text("数据存哪、权限用来做什么", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.ChevronRight, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        EditorSection("加密与数据") {
            Text("保险箱以 AES-256-GCM 加密存储，密钥由主密码经 PBKDF2" +
                "（600,000 次迭代）派生。二次验证完全离线生成，不依赖任何网络服务。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("记录字段与分类保存在加密保险箱内；过期提醒为安排闹钟，" +
                "只在本机存记录编号与过期时间，不存标题，锁屏通知不显示标题。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        key(crashVersion) {
            if (CrashLog.exists(ctx)) {
                EditorSection("崩溃日志") {
                    Text("上次崩溃的脱敏日志存在 App 内部目录，不含密码、" +
                        "账号与记录内容，可复制或分享给开发者定位问题。",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f),
                            onClick = { showCrash = true }
                        ) { Text("查看") }
                        OutlinedButton(
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (CrashLog.delete(ctx)) {
                                    crashVersion++
                                    toastSuccess(ctx, "崩溃日志已删除")
                                } else toastError(ctx, "删除失败")
                            }
                        ) { Text("删除") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                copySensitive(ctx, "崩溃日志",
                                    CrashLog.read(ctx) ?: "",
                                    isSecret = false)
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, null,
                                Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("复制日志", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val log = CrashLog.read(ctx) ?: ""
                                if (log.isBlank()) {
                                    toastError(ctx, "崩溃日志为空")
                                } else {
                                    val send = Intent(
                                        Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT,
                                            "密匣崩溃日志（已脱敏）")
                                        putExtra(Intent.EXTRA_TEXT, log)
                                    }
                                    (ctx as? MainActivity)
                                        ?.suppressLockOnce()
                                    runCatching {
                                        ctx.startActivity(
                                            Intent.createChooser(
                                                send, "分享崩溃日志"))
                                    }.onFailure {
                                        toastError(ctx, "分享失败，请改用复制日志")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Share, null,
                                Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("分享日志", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
    if (showCrash) {
        AlertDialog(
            onDismissRequest = { showCrash = false },
            title = { Text("崩溃日志（已脱敏）") },
            text = {
                Text(CrashLog.read(ctx) ?: "（无内容）",
                    fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()))
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        copySensitive(ctx, "崩溃日志",
                            CrashLog.read(ctx) ?: "", isSecret = false)
                    }) { Text("复制日志") }
                    TextButton(onClick = { showCrash = false }) {
                        Text("关闭")
                    }
                }
            }
        )
    }
}

@Composable
fun PrivacyPage(onBack: () -> Unit) {
    SettingsSubPage("隐私说明", "", onBack) {
        EditorSection("数据只在本地") {
            Text("密匣没有账号、没有服务器。全部记录以 AES-256-GCM 加密" +
                "存储在本机，密钥由主密码经 PBKDF2（600,000 次迭代）派生，" +
                "不会上传到任何地方。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("App 本身唯一的联网功能是 WebDAV 备份，只有你自己填写服务器后" +
                "手动点备份/恢复、或你开启 WebDAV 自动备份（默认关，频率自选）后" +
                "才会联网，上传的也是加密文件，且只允许 https。" +
                "关于页的 GitHub 入口是点开后用浏览器访问，App 不联网拉取。" +
                "自动备份写的是你自己选的文件夹，若选的是云盘同步目录，" +
                "加密备份文件会随之同步（文件本身是加密的）。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("过期提醒只在本机保存记录编号与过期时间，不保存标题；" +
                "锁屏通知不显示标题。崩溃日志存在 App 内部目录并已脱敏，" +
                "可在「关于」里查看和删除。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        EditorSection("权限用途") {
            Text("相机：扫描二次验证二维码。\n" +
                "通知：过期提醒，以及解锁期间的锁定通知。\n" +
                "生物识别：指纹/面容解锁（可选）。\n" +
                "震动：复制、拖拽等操作反馈。\n" +
                "网络：WebDAV 备份，以及点开 GitHub 链接时用浏览器访问。\n" +
                "开机自启：重启后恢复过期提醒与剪贴板清理闹钟。\n" +
                "精确闹钟：过期提醒与剪贴板准时清理（可选）。\n" +
                "电池优化白名单：后台剪贴板清理不被系统拖延（可选）。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        EditorSection("主密码") {
            Text("主密码不保存、不上传，忘记后没有任何方式恢复数据。" +
                "请务必记住主密码，并定期导出加密备份到安全的地方。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 6.dp))
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
}

/** 设置导航行：点按只进入子页/打开功能，不直接改值 */
@Composable
fun SettingNavRow(icon: ImageVector, title: String, sub: String,
                  onClick: () -> Unit) {
    Row(
        // 高亮为内嵌圆角矩形：与分组卡 28dp 圆角同心（28-8=20），不割裂
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .pressClickable(haptic = false, scaleDown = 0.99f) { onClick() }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp)
            if (sub.isNotBlank()) Text(sub, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ChangePasswordDialog(onDismiss: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var newPw2 by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf(ctx.masterPasswordHint ?: "") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改主密码") },
        text = {
            // 可滚动：4 个输入框+键盘时确认按钮不被顶出（审计）
            Column(
                Modifier.heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PasswordField(old, { old = it; error = "" }, "当前主密码",
                    imeAction = ImeAction.Next)
                PasswordField(newPw, { newPw = it; error = "" },
                    "新主密码（至少 10 位）", imeAction = ImeAction.Next)
                StrengthMeter(newPw)
                PasswordField(newPw2, { newPw2 = it; error = "" },
                    "再次输入新主密码", imeAction = ImeAction.Next)
                EditorField(hint, {
                        hint = it.take(MasterPasswordHint.MAX_LENGTH)
                        error = ""
                    }, "主密码提示（可选）", imeAction = ImeAction.Done)
                Text("提示明文保存在本机、解锁页点开可见，" +
                    "不要把新密码本身写进提示；清空即删除提示。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (error.isNotBlank()) Text(error,
                    color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val policyError = MasterPasswordPolicy.validate(newPw)
                val hintError = MasterPasswordHint.validate(hint, newPw)
                when {
                    policyError != null -> error = policyError
                    newPw != newPw2 -> error = "两次输入不一致"
                    newPw == old -> error = "新主密码不能与当前相同"
                    hintError != null -> error = hintError
                    else -> {
                        busy = true
                        scope.launch {
                            val result = withContext(Dispatchers.Default) {
                                runCatching {
                                    if (!VaultStore.verifyCurrentPassword(
                                            old.toCharArray())) {
                                        throw Crypto.WrongPassword()
                                    }
                                    VaultStore.changePassword(ctx, newPw.toCharArray())
                                }
                            }
                            busy = false
                            result.onSuccess { changed ->
                                ctx.masterPasswordHint = hint
                                if (changed.warnings.isNotEmpty()) {
                                    toastError(ctx, "主密码已修改；" +
                                        changed.warnings.joinToString("；"))
                                }
                                onDone()
                            }.onFailure {
                                error = if (it is Crypto.WrongPassword)
                                    "当前主密码不正确"
                                else "修改失败：" + FriendlyError.message(it, "请重试")
                            }
                        }
                    }
                }
            }) { Text(if (busy) "修改中…" else "确认修改") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun WebDavDialog(data: VaultData, save: () -> Unit,
                 onDismiss: () -> Unit, onDataReplaced: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // 按 data 键控：整库恢复后重开不显示旧库 WebDAV 配置（v1.1.1 补充）
    var url by remember(data) {
        mutableStateOf(NavRestore.webdavUrlDraft ?: data.webdav.url) }
    var user by remember(data) {
        mutableStateOf(NavRestore.webdavUserDraft ?: data.webdav.user) }
    SideEffect {
        if (Session.unlocked) {
            NavRestore.webdavUrlDraft = url
            NavRestore.webdavUserDraft = user
        }
    }
    var pass by remember(data) { mutableStateOf(data.webdav.pass) }
    var busy by remember { mutableStateOf(false) }
    var confirmDiscardCfg by remember { mutableStateOf(false) }
    var showAutoModePage by remember { mutableStateOf(false) }
    val cfgDirty = url != data.webdav.url || user != data.webdav.user ||
        pass != data.webdav.pass
    fun requestDismiss() {
        if (cfgDirty && !busy) confirmDiscardCfg = true else onDismiss()
    }
    // 远端版本冲突待确认文案；远端备份已拉取待验密码恢复
    var confirmForce by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<WebDav.RemoteBackup?>(null) }

    fun currentCfg() = WebDavConfig(url.trim(), user.trim(), pass)

    fun validCfg(): WebDavConfig? {
        if (url.isBlank()) { toastError(ctx, "请填写服务器地址"); return null }
        val cfg = currentCfg()
        val error = runCatching { WebDavUrl.requireHttps(cfg.url) }
            .exceptionOrNull()
        if (error != null) {
            toastError(ctx, FriendlyError.message(error, "服务器地址不正确"))
            return null
        }
        return cfg
    }

    fun doBackup(force: Boolean) {
        val cfg = validCfg() ?: return
        data.webdav = cfg
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    // 先落盘校验，再内存现加密备份：保存失败绝不备份旧数据
                    if (!VaultStore.save(ctx)) {
                        error("本地保存失败，已取消备份（避免备份旧数据）")
                    }
                    WebDav.backup(cfg, VaultStore.exportBytes(ctx), force)
                }
            }
            busy = false
            r.onSuccess { msg ->
                ctx.lastBackupAt = System.currentTimeMillis()
                ctx.webdavAutoLastAt = ctx.lastBackupAt
                ctx.webdavAutoLastError = null
                onDataReplaced()
                toastSuccess(ctx, msg)
                onDismiss()
            }.onFailure {
                if (it is WebDav.Conflict) confirmForce = it.message
                else toastError(ctx, "备份失败：" +
                    FriendlyError.message(it, "请检查网络与配置"))
            }
        }
    }

    fun fetchRestore() {
        val cfg = validCfg() ?: return
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { WebDav.restore(cfg) }
            }
            busy = false
            r.onSuccess { pendingRestore = it }
                .onFailure { toastError(ctx, "恢复失败：" +
                    FriendlyError.message(it, "请检查网络与配置")) }
        }
    }

    // 排版与全应用同一语言（ElasticDialog 22dp 边距/12dp 间距）：
    // 旧 AlertDialog 四个按钮挤一行（保存配置/备份/恢复/取消）易截断，
    // 字段区不可滚动、键盘弹起遮挡。现内容区可滚动，按钮分层：
    // 主操作「立即备份」+ 次操作「恢复」并排，保存配置/取消弱化一行。
    var autoTick by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        WebDavAuto.onSuccess = { autoTick++ }
        onDispose { WebDavAuto.onSuccess = null }
    }
    @Suppress("UNUSED_EXPRESSION") autoTick
    ElasticDialog(onDismiss = { requestDismiss() },
        canDismiss = { !cfgDirty || busy }) {
        Text("WebDAV 备份与恢复", fontSize = 19.sp,
            fontWeight = FontWeight.Bold)
        Column(
            Modifier.heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("备份的是加密后的保险箱文件，服务器看不到明文。" +
                "只允许 https，配置保存在加密保险箱内" +
                "备份前会比对服务器上备份的版本，防止覆盖较新的数据。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            EditorField(url, { url = it }, "服务器地址",
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next)
            Text("如坚果云：https://dav.jianguoyun.com/dav/",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp))
            EditorField(user, { user = it }, "账号",
                imeAction = ImeAction.Next)
            PasswordField(pass, { pass = it }, "密码 / 应用授权码",
                imeAction = ImeAction.Done)
            // 自动备份频率：主入口一行显示当前选择，点进二级页选四档，
            // 不在弹窗里往下滑动找选项（用户定）
            val autoModeLabel = when (ctx.webdavAutoMode) {
                WebDavAuto.MODE_ON_CHANGE -> "改动后自动传"
                WebDavAuto.MODE_DAILY -> "每天传一次"
                WebDavAuto.MODE_WEEKLY -> "每周传一次"
                else -> "关闭"
            }
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .pressClickable(scaleDown = 0.99f) {
                            if (!busy) showAutoModePage = true
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("自动备份到 WebDAV", fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text(autoModeLabel + " · " + when {
                            ctx.webdavAutoLastError != null ->
                                ctx.webdavAutoLastError!!
                            ctx.webdavAutoLastAt > 0 ->
                                "上次成功 " + java.text.SimpleDateFormat(
                                    "yyyy-MM-dd HH:mm",
                                    java.util.Locale.CHINA)
                                    .format(java.util.Date(
                                        ctx.webdavAutoLastAt))
                            ctx.webdavAutoMode != WebDavAuto.MODE_OFF ->
                                "尚未自动备份"
                            else -> "尚未开启"
                        }, fontSize = 12.sp,
                            color = if (ctx.webdavAutoLastError != null)
                                MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme
                                .onSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, "选择自动备份频率",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                shape = RoundedCornerShape(50),
                enabled = !busy,
                contentPadding = PaddingValues(
                    horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).height(50.dp),
                onClick = { fetchRestore() }) {
                Text("从服务器恢复", maxLines = 1, softWrap = false)
            }
            Button(
                shape = RoundedCornerShape(50),
                enabled = !busy,
                contentPadding = PaddingValues(
                    horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).height(50.dp),
                onClick = { doBackup(false) }) {
                Text(if (busy) "处理中…" else "立即备份",
                    maxLines = 1, softWrap = false)
            }
        }
        Row(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = !busy && cfgDirty, onClick = {
                val cfg = validCfg() ?: return@TextButton
                data.webdav = cfg
                save()
                toastSuccess(ctx, "WebDAV 配置已保存")
            }) { Text("保存配置", maxLines = 1, softWrap = false) }
            TextButton(enabled = !busy,
                onClick = { requestDismiss() }) {
                Text("取消", maxLines = 1, softWrap = false)
            }
        }
    }
    if (showAutoModePage) {
        // 二级页：四档一次看全，不滚动；选完即生效，返回主入口
        ElasticDialog(onDismiss = { showAutoModePage = false }) {
            Text("自动备份频率", fontSize = 19.sp,
                fontWeight = FontWeight.Bold)
            Text("远端较新时不会强行覆盖，失败会如实提示",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            val modes = listOf(
                Triple(WebDavAuto.MODE_OFF, "关闭",
                    "只在点「立即备份」时上传"),
                Triple(WebDavAuto.MODE_ON_CHANGE, "改动后自动传",
                    "数据改动后约 8 秒自动上传"),
                Triple(WebDavAuto.MODE_DAILY, "每天传一次",
                    "解锁或改动时检查，到期自动上传"),
                Triple(WebDavAuto.MODE_WEEKLY, "每周传一次",
                    "解锁或改动时检查，到期自动上传"))
            modes.forEach { (modeValue, label, desc) ->
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .pressClickable(scaleDown = 0.99f,
                            role = Role.RadioButton) {
                            if (!busy &&
                                ctx.webdavAutoMode != modeValue) {
                                if (modeValue == WebDavAuto.MODE_OFF) {
                                    ctx.webdavAutoMode = modeValue
                                    WebDavAuto.cancelPending()
                                    autoTick++
                                    showAutoModePage = false
                                    toast(ctx,
                                        "WebDAV 自动备份已关闭，" +
                                            "服务器上的备份保留不动")
                                } else {
                                    val cfg = validCfg()
                                    if (cfg != null) {
                                        data.webdav = cfg
                                        save()
                                        ctx.webdavAutoMode = modeValue
                                        ctx.webdavAutoLastError = null
                                        autoTick++
                                        showAutoModePage = false
                                        busy = true
                                        scope.launch {
                                            val ok = withContext(
                                                Dispatchers.IO) {
                                                runCatching {
                                                    VaultStore.save(ctx) &&
                                                        WebDavAuto
                                                            .backupNow(ctx)
                                                }.getOrDefault(false)
                                            }
                                            busy = false
                                            autoTick++
                                            if (ok) toastSuccess(ctx,
                                                "WebDAV 自动备份" +
                                                    "已开启，并已" +
                                                    "完成第一次上传")
                                        }
                                    }
                                }
                            } else if (!busy) {
                                showAutoModePage = false
                            }
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = ctx.webdavAutoMode == modeValue,
                        onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(label, fontSize = 15.sp,
                            fontWeight = FontWeight.Medium)
                        Text(desc, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant)
                    }
                }
            }
            TextButton(onClick = { showAutoModePage = false },
                modifier = Modifier.align(Alignment.End)) {
                Text("返回", maxLines = 1, softWrap = false)
            }
        }
    }
    if (confirmDiscardCfg) {
        AlertDialog(
            onDismissRequest = { confirmDiscardCfg = false },
            title = { Text("放弃配置修改？") },
            text = { Text("WebDAV 配置有未保存的修改，关闭将丢失。" +
                "点「保存配置」可只保存不备份。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscardCfg = false; onDismiss()
                }) {
                    Text("放弃修改", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscardCfg = false }) {
                    Text("继续编辑")
                }
            }
        )
    }
    confirmForce?.let { message ->
        AlertDialog(
            onDismissRequest = { confirmForce = null },
            properties = DialogProperties(
                dismissOnBackPress = true, dismissOnClickOutside = true),
            title = { Text("覆盖服务器上的备份？") },
            text = { Text(message + "。确定要用本地数据覆盖吗？") },
            confirmButton = {
                TextButton(onClick = {
                    confirmForce = null
                    doBackup(true)
                }) { Text("覆盖备份", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmForce = null }) { Text("取消") }
            }
        )
    }
    pendingRestore?.let { remote ->
        val description = buildString {
            when {
                BackupVersion.isRemoteOlder(remote.rev, data.rev) ->
                    append("远端备份比本地旧（远端版本 ${remote.rev}，" +
                        "本地版本 ${data.rev}），恢复将回滚到旧数据。")
                remote.rev <= 0 ->
                    append("远端备份无法校验版本新旧。")
                else ->
                    append("远端备份版本 ${remote.rev}，本地版本 ${data.rev}。")
            }
            append("当前保险箱将被替换，恢复前会自动为当前库留底，可回滚。" +
                "请输入该备份的主密码验证，密码不对不会做任何更改。")
        }
        RestorePasswordDialog(
            title = "从 WebDAV 恢复？",
            description = description,
            onDismiss = { pendingRestore = null },
            onRestore = { pw ->
                val result = VaultStore.restoreVerified(ctx, remote.bytes, pw)
                // 恢复的库里若没存 WebDAV 配置，把刚用的配置补进去方便下次同步
                if (result.data.webdav.url.isBlank()) {
                    result.data.webdav = currentCfg()
                    VaultStore.save(ctx)
                }
                restoreResultMessage(result)
            },
            onSuccess = { msg ->
                pendingRestore = null
                onDataReplaced()
                toastSuccess(ctx, msg)
                onDismiss()
            }
        )
    }
}
