package com.achinthas.screencut

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.time.LocalTime

@SuppressLint("AccessibilityPolicy")
class AppBlockerAccessibilityService : AccessibilityService() {

    companion object {
        private const val DAY_MS = 24L * 60 * 60 * 1000
        private const val IDLE_RESET_MS = 30L * 60 * 1000
        private const val TOLERANCE_MS = 100L
        private const val PREFS_NAME = "variable_session_state"
    }

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var activeTimerJob: Job? = null
    private var activeBlockedPkg: String? = null
    private lateinit var overlayManager: BlockOverlayManager

    //foreground tracking
    private val stateLock = Any()
    @Volatile private var currentForegroundPkg: String? = null
    private var fgStartElapsed = 0L

    private val database: ApplicationDatabase by lazy {
        ApplicationDatabase.getDatabase(applicationContext)
    }
    private val appLimitDao by lazy { database.appLimitDao() }

    private val prefs by lazy { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    private val launcherPackages: Set<String> by lazy {
        val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_HOME) }
        packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()
    }

    // Screen off -> stop counting. Unlocked -> resume counting.
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    synchronized(stateLock) { commitRunningUsage(currentForegroundPkg) }
                    activeTimerJob?.cancel()
                }
                Intent.ACTION_USER_PRESENT -> {
                    val pkg = currentForegroundPkg ?: return
                    synchronized(stateLock) { enterForeground(pkg) }
                    startSessionWatcher(pkg)
                }
            }
        }
    }

    // lifecycle

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayManager = BlockOverlayManager(this)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onInterrupt() {
        synchronized(stateLock) { commitRunningUsage(currentForegroundPkg) }
        activeTimerJob?.cancel()
    }

    override fun onDestroy() {
        synchronized(stateLock) { commitRunningUsage(currentForegroundPkg) }
        runCatching { unregisterReceiver(screenReceiver) }
        if (::overlayManager.isInitialized) overlayManager.dismiss()
        activeTimerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    // events

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val eventPkg = event.packageName?.toString() ?: return
        if (isIgnoredPackage(eventPkg)) return

        val activeWindowPkg = rootInActiveWindow?.packageName?.toString() ?: eventPkg
        if (isIgnoredPackage(activeWindowPkg)) return

        // Block overlay is on screen only react when the user leaves the blocked app.
        if (::overlayManager.isInitialized && overlayManager.isShowing) {
            if (activeWindowPkg != activeBlockedPkg) {
                overlayManager.dismiss()
                activeBlockedPkg = null
                switchForeground(activeWindowPkg)
            }
            return
        }

        if (activeWindowPkg != currentForegroundPkg) {
            switchForeground(activeWindowPkg)
        }
    }

    private fun isIgnoredPackage(pkg: String): Boolean =
        pkg == packageName ||
                pkg == "com.android.systemui" ||
                pkg == "android" ||
                isInputMethodPackage(pkg)

    //
    private fun switchForeground(newPkg: String) {
        synchronized(stateLock) {
            commitRunningUsage(currentForegroundPkg)
            currentForegroundPkg = newPkg
            enterForeground(newPkg)
        }
        startSessionWatcher(newPkg)
    }


    private fun enterForeground(pkg: String) {
        val leftAt = prefs.getLong("left:$pkg", 0L)
        if (leftAt != 0L && System.currentTimeMillis() - leftAt > IDLE_RESET_MS) {
            prefs.edit().remove("used:$pkg").remove("left:$pkg").apply()   // idle reset
        }
        fgStartElapsed = SystemClock.elapsedRealtime()
    }

    private fun commitRunningUsage(pkg: String?) {
        if (pkg == null || fgStartElapsed == 0L) return
        val delta = SystemClock.elapsedRealtime() - fgStartElapsed
        fgStartElapsed = 0L
        prefs.edit()
            .putLong("used:$pkg", prefs.getLong("used:$pkg", 0L) + delta)
            .putLong("left:$pkg", System.currentTimeMillis())
            .apply()
    }


    private fun checkpoint(pkg: String) {
        synchronized(stateLock) {
            if (pkg != currentForegroundPkg || fgStartElapsed == 0L) return
            val now = SystemClock.elapsedRealtime()
            val delta = now - fgStartElapsed
            fgStartElapsed = now
            prefs.edit().putLong("used:$pkg", prefs.getLong("used:$pkg", 0L) + delta).apply()
        }
    }

    private fun totalUsedMs(pkg: String): Long = synchronized(stateLock) {
        val saved = prefs.getLong("used:$pkg", 0L)
        val running = if (pkg == currentForegroundPkg && fgStartElapsed != 0L)
            SystemClock.elapsedRealtime() - fgStartElapsed else 0L
        saved + running
    }

    private fun startSessionWatcher(pkgName: String) {
        activeTimerJob?.cancel()
        activeTimerJob = serviceScope.launch {
            // collectLatest cancels the running delay and restarts when rules change
            appLimitDao.observeEnabledLimitsForPackage(pkgName).collectLatest { rules ->
                val waitMs = millisUntilBlock(pkgName, rules) ?: return@collectLatest

                if (waitMs > 0L) {
                    delay(waitMs)
                    if (currentForegroundPkg != pkgName) return@collectLatest
                    checkpoint(pkgName)                 // include the time we just waited
                    millisUntilBlock(pkgName, rules)    // re-evaluate -> cooldown starts exactly now
                }
                if (currentForegroundPkg == pkgName) triggerBlock(pkgName, rules)
            }
        }

    }


    private suspend fun millisUntilBlock(pkg: String, rules: List<AppLimitEntity>): Long? {
        if (rules.isEmpty()) return null
        if (rules.any { it.limitType == LimitType.BLOCK_PERMANENT }) return 0L

        val nowMs = LocalTime.now().toNanoOfDay() / 1_000_000L
        val today = LocalDate.now().dayOfWeek
        val candidates = mutableListOf<Long>()

        // Schedules (only on selected days)
        rules.filter { it.limitType == LimitType.BLOCK_SCHEDULE }.forEach { rule ->
            val start = rule.startTime ?: return@forEach
            val end = rule.endTime ?: return@forEach

            if (isInsideSchedule(nowMs, start, end, rule.dayOfWeek)) return 0L
            nextStartDelayMs(nowMs, start, rule.dayOfWeek)?.let { candidates += it }
        }

        // Daily usage quota (only on selected days)
        rules.firstOrNull {
            it.limitType == LimitType.USAGE_LIMIT && isDayInMask(it.dayOfWeek, today)
        }?.dailyQuotaMs?.let { quota ->
            val used = UsageTracker.getTodayUsageMillis(this, pkg)
            val remaining = quota - used
            if (remaining <= 0L) return 0L
            candidates += remaining
        }

        // Variable session + cooldown (only on selected days)
        rules.firstOrNull {
            it.limitType == LimitType.VARIABLE_SESSION && isDayInMask(it.dayOfWeek, today)
        }?.let { rule ->
            val remaining = variableSessionRemainingMs(pkg, rule)
            if (remaining != null) {
                if (remaining <= 0L) return 0L
                candidates += remaining
            }
        }

        return candidates.minOrNull()
    }


    private fun variableSessionRemainingMs(pkg: String, rule: AppLimitEntity): Long? {
        val maxWindow = rule.maxUsageWindowMs ?: return null
        val cooldown = rule.cooldownDurationMs ?: 0L
        val wallNow = System.currentTimeMillis()

        // Still cooling down
        val coolEnd = prefs.getLong("cool:$pkg", 0L)
        if (wallNow < coolEnd) return 0L

        // Cooldown finished -> fresh start
        if (coolEnd != 0L) {
            prefs.edit().remove("cool:$pkg").remove("used:$pkg").remove("left:$pkg").apply()
        }

        val remaining = maxWindow - totalUsedMs(pkg)
        if (remaining <= TOLERANCE_MS) {
            // Limit reached: cooldown starts NOW, counter resets for the next round
            prefs.edit()
                .putLong("cool:$pkg", wallNow + cooldown)
                .remove("used:$pkg")
                .apply()
            synchronized(stateLock) {
                if (pkg == currentForegroundPkg && fgStartElapsed != 0L) {
                    fgStartElapsed = SystemClock.elapsedRealtime()   // drop the chunk already counted
                }
            }
            return 0L
        }
        return remaining
    }

    //  blocking


    private suspend fun triggerBlock(blockedPkg: String, rules: List<AppLimitEntity>) {
        synchronized(stateLock) {
            if (currentForegroundPkg == blockedPkg) commitRunningUsage(blockedPkg)
        }
        val info = buildBlockInfo(blockedPkg, rules)   // build before switching threads
        withContext(Dispatchers.Main) {
            if (::overlayManager.isInitialized && !overlayManager.isShowing) {
                activeBlockedPkg = blockedPkg
                overlayManager.show(blockedPkg, info)
            }
        }
    }

    //  helpers

    private fun isInputMethodPackage(pkg: String): Boolean {
        return pkg.contains("inputmethod", ignoreCase = true) ||
                pkg.contains("keyboard", ignoreCase = true) ||
                pkg == "com.google.android.inputmethod.latin"
    }

    //
    private fun isInsideSchedule(nowMs: Long, start: Long, end: Long, mask: Int): Boolean {
        val today = LocalDate.now().dayOfWeek
        val endEff = if (end >= ALL_DAY_END_MS) DAY_MS else end   // "all day" really means all day

        return if (start <= endEff) {
            // Same-day window, e.g. 09:00 -> 17:00
            nowMs in start until endEff && isDayInMask(mask, today)
        } else {
            // Overnight window, e.g. 22:00 -> 06:00
            // the evening part belongs to today, the morning part belongs to YESTERDAY's schedule
            (nowMs >= start && isDayInMask(mask, today)) ||
                    (nowMs < endEff && isDayInMask(mask, today.minus(1)))
        }
    }

    // Milliseconds until the next schedule start that falls on a selected day
    private fun nextStartDelayMs(nowMs: Long, start: Long, mask: Int): Long? {
        val today = LocalDate.now().dayOfWeek
        for (offset in 0..7) {
            if (!isDayInMask(mask, today.plus(offset.toLong()))) continue
            val delayMs = offset * DAY_MS + start - nowMs
            if (delayMs > 0) return delayMs
        }
        return null
    }


    private fun formatDuration(ms: Long): String {
        val totalMin = ms / 60_000
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    private fun formatTime(ms: Long): String {
        val t = LocalTime.ofNanoOfDay((ms.coerceIn(0, DAY_MS - 1)) * 1_000_000L)
        return "%02d:%02d".format(t.hour, t.minute)
    }

    private fun buildBlockInfo(pkg: String, rules: List<AppLimitEntity>): BlockInfo {
        val nowMs = LocalTime.now().toNanoOfDay() / 1_000_000L
        val today = LocalDate.now().dayOfWeek

        // 1. Permanent block
        if (rules.any { it.limitType == LimitType.BLOCK_PERMANENT }) {
            return BlockInfo(
                title = "App Blocked",
                message = "{app} is blocked.",
                limitText = "Blocked permanently"
            )
        }

        // 2. Schedule
        rules.filter { it.limitType == LimitType.BLOCK_SCHEDULE }.forEach { rule ->
            val start = rule.startTime ?: return@forEach
            val end = rule.endTime ?: return@forEach
            if (isInsideSchedule(nowMs, start, end, rule.dayOfWeek)) {
                return BlockInfo(
                    title = "Blocked Right Now",
                    message = "{app} is blocked during this scheduled time.",
                    limitText = "Blocked ${formatTime(start)} – ${formatTime(end)}"
                )
            }
        }

        // 3. Daily quota
        rules.firstOrNull {
            it.limitType == LimitType.USAGE_LIMIT && isDayInMask(it.dayOfWeek, today)
        }?.dailyQuotaMs?.let { quota ->
            if (UsageTracker.getTodayUsageMillis(this, pkg) >= quota) {
                return BlockInfo(
                    title = "Time Limit Reached",
                    message = "You've reached today's limit for {app}.",
                    limitText = "Daily limit: ${formatDuration(quota)}"
                )
            }
        }

        // 4. Variable session + cooldown
        rules.firstOrNull {
            it.limitType == LimitType.VARIABLE_SESSION && isDayInMask(it.dayOfWeek, today)
        }?.let { rule ->
            val coolEnd = prefs.getLong("cool:$pkg", 0L)
            val leftMs = coolEnd - System.currentTimeMillis()
            val window = rule.maxUsageWindowMs ?: 0L
            return BlockInfo(
                title = "Take a Break",
                message = "You've used {app} for ${formatDuration(window)}.",
                limitText = if (leftMs > 0) "Available again in ${formatDuration(leftMs + 59_999)}"
                else "Cooldown active"
            )
        }

        return BlockInfo("Time Limit Reached", "{app} is blocked.", null)
    }
}
