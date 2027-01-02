package com.example.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.example.data.AppLimitEntity
import com.example.data.DisciplineEventEntity
import com.example.model.Block
import com.example.model.Goal
import com.example.repository.BlockRepository
import com.example.repository.PomodoroRepository
import com.example.ui.screens.AppBlockerActivity
import com.example.util.getExactUsageMap
import com.example.util.hasUsageStatsPermission
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Thread-safe shared restriction evaluator used by both AppBlockerAccessibilityService
 * and EnforcerForegroundService so Block, Limit, Bypass, and Task-App rules stay 100%
 * consistent with zero main-thread database stalls.
 */
object BlockerRestrictionEvaluator {

    const val DEFAULT_BLOCK_QUOTE = "\"Finish what you started!\""
    private const val USAGE_STALE_THRESHOLD_MS = 2_000L
    private const val LAUNCHER_CACHE_TTL_MS = 60_000L
    private const val IME_CACHE_TTL_MS = 15_000L

    data class RestrictionMatch(
        val packageName: String,
        val appName: String,
        val quoteText: String,
        val subtitleText: String,
        val eventType: String,
        val sourceName: String
    )

    private val evaluatorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val limitsRef = AtomicReference<List<AppLimitEntity>>(emptyList())
    private val limitsInitialized = AtomicBoolean(false)
    private val limitsObserverStarted = AtomicBoolean(false)
    private val refreshingLimits = AtomicBoolean(false)

    private val usageSnapshotRef = AtomicReference<Map<String, Long>>(emptyMap())
    private val usageSnapshotTimestampMs = AtomicLong(0L)
    private val refreshingUsage = AtomicBoolean(false)

    private val cachedLauncherPackage = AtomicReference<String?>(null)
    private val launcherCacheTimestampMs = AtomicLong(0L)

    private val cachedImePackages = AtomicReference<Set<String>>(emptySet())
    private val imeCacheTimestampMs = AtomicLong(0L)

    fun updateLimits(limits: List<AppLimitEntity>) {
        limitsRef.set(limits)
        limitsInitialized.set(true)
    }

    fun updateUsageSnapshot(snapshot: Map<String, Long>, timestampMs: Long = System.currentTimeMillis()) {
        usageSnapshotRef.set(snapshot)
        usageSnapshotTimestampMs.set(timestampMs)
    }

    fun startObservingLimitsIfNeeded(context: Context) {
        if (!limitsObserverStarted.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        evaluatorScope.launch {
            try {
                PomodoroRepository.getInstance(appContext).allAppLimits.collectLatest { limits ->
                    updateLimits(limits)
                }
            } catch (_: Exception) {
                limitsObserverStarted.set(false)
            }
        }
    }

    fun evaluateVisiblePackages(
        context: Context,
        visiblePackages: Collection<String>,
        now: Long = System.currentTimeMillis()
    ): RestrictionMatch? {
        if (visiblePackages.isEmpty()) return null
        val appContext = context.applicationContext

        startObservingLimitsIfNeeded(appContext)
        refreshLimitsLazilyIfNeeded(appContext)
        refreshUsageLazilyIfNeeded(appContext, now)

        val blockRepository = BlockRepository.getInstance(appContext)
        val launcherPkg = getDefaultLauncherPackage(appContext, now)
        val imePkgs = getActiveImePackages(appContext, now)

        val candidates = LinkedHashSet<String>(visiblePackages.size)
        for (rawPkg in visiblePackages) {
            val pkg = rawPkg.trim()
            if (isIgnoredPackage(appContext.packageName, pkg, launcherPkg, imePkgs)) continue
            if (blockRepository.hasActiveTemporaryBypass(pkg, now)) continue
            candidates.add(pkg)
        }
        if (candidates.isEmpty()) return null

        // 1. Prioritize Active Daily App Limits across all visible packages
        val limits = limitsRef.get()
        if (limits.isNotEmpty()) {
            val usageMap = usageSnapshotRef.get()
            for (pkg in candidates) {
                val matchingLimit = limits.firstOrNull { it.packageName == pkg && it.isActive }
                if (matchingLimit != null) {
                    val todayUsage = usageMap[pkg] ?: 0L
                    if (todayUsage >= matchingLimit.limitDurationMillis) {
                        return RestrictionMatch(
                            packageName = pkg,
                            appName = matchingLimit.appName,
                            quoteText = AppBlockerActivity.DEFAULT_LIMIT_QUOTE,
                            subtitleText = "${matchingLimit.appName} • Daily limit reached",
                            eventType = DisciplineEventEntity.TYPE_LIMIT_ATTEMPT,
                            sourceName = matchingLimit.appName
                        )
                    }
                }
            }
        }

        // 2. Skip Task Apps (Goal.AppTime) on any active block, then evaluate active incomplete un-bypassed blocks
        val blocks = blockRepository.blocks.value
        if (blocks.isEmpty()) return null

        val taskPackages = HashSet<String>()
        for (block in blocks) {
            if (!block.isActive) continue
            for (goal in block.goals) {
                if (goal is Goal.AppTime && goal.appTimePackageName.isNotBlank()) {
                    taskPackages.add(goal.appTimePackageName)
                }
            }
        }

        for (pkg in candidates) {
            if (pkg in taskPackages) continue
            val matchingBlock = blocks.firstOrNull { block ->
                block.isActive &&
                    block.restrictedApps.contains(pkg) &&
                    !isBlockComplete(block) &&
                    now > blockRepository.getBypassTimestamp(block.id)
            }
            if (matchingBlock != null) {
                return RestrictionMatch(
                    packageName = pkg,
                    appName = matchingBlock.name,
                    quoteText = DEFAULT_BLOCK_QUOTE,
                    subtitleText = matchingBlock.name,
                    eventType = DisciplineEventEntity.TYPE_BLOCK_ATTEMPT,
                    sourceName = matchingBlock.name
                )
            }
        }

        return null
    }

    internal fun isSystemOrLauncherPackage(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return true
        val now = System.currentTimeMillis()
        val launcherPkg = getDefaultLauncherPackage(context.applicationContext, now)
        return packageName == "android" ||
            packageName == "com.android.systemui" ||
            packageName == launcherPkg
    }

    private fun isIgnoredPackage(
        ownPackageName: String,
        pkg: String,
        launcherPackage: String?,
        imePackages: Set<String>
    ): Boolean {
        return pkg.isBlank() ||
            pkg == ownPackageName ||
            pkg == "android" ||
            pkg == "com.android.systemui" ||
            (launcherPackage != null && pkg == launcherPackage) ||
            pkg in imePackages
    }

    private fun isBlockComplete(block: Block): Boolean {
        if (block.goals.isEmpty()) return false
        return block.goals.all { goal ->
            when (goal) {
                is Goal.Steps -> goal.currentSteps >= goal.targetSteps
                is Goal.Focus -> goal.currentMinutes >= goal.targetMinutes
                is Goal.AppTime -> goal.currentMinutes >= goal.targetMinutes
            }
        }
    }

    private fun refreshLimitsLazilyIfNeeded(appContext: Context) {
        if (limitsInitialized.get()) return
        if (!refreshingLimits.compareAndSet(false, true)) return
        evaluatorScope.launch {
            try {
                val snapshot = PomodoroRepository.getInstance(appContext).getAllAppLimitsSnapshot()
                updateLimits(snapshot)
            } catch (_: Exception) {
            } finally {
                refreshingLimits.set(false)
            }
        }
    }

    private fun refreshUsageLazilyIfNeeded(appContext: Context, now: Long) {
        val lastTimestamp = usageSnapshotTimestampMs.get()
        if (now - lastTimestamp <= USAGE_STALE_THRESHOLD_MS) return
        if (!hasUsageStatsPermission(appContext)) return
        if (!refreshingUsage.compareAndSet(false, true)) return
        evaluatorScope.launch {
            try {
                val startOfDay = Calendar.getInstance().apply {
                    timeInMillis = now
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val snapshot = getExactUsageMap(appContext, startOfDay, now)
                updateUsageSnapshot(snapshot, now)
            } catch (_: Exception) {
            } finally {
                refreshingUsage.set(false)
            }
        }
    }

    private fun getDefaultLauncherPackage(appContext: Context, now: Long): String? {
        val last = launcherCacheTimestampMs.get()
        if (now - last <= LAUNCHER_CACHE_TTL_MS && last > 0L) {
            return cachedLauncherPackage.get()
        }
        val resolved = try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            appContext.packageManager
                .resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo
                ?.packageName
        } catch (_: Exception) {
            cachedLauncherPackage.get()
        }
        cachedLauncherPackage.set(resolved)
        launcherCacheTimestampMs.set(now)
        return resolved
    }

    private fun getActiveImePackages(appContext: Context, now: Long): Set<String> {
        val last = imeCacheTimestampMs.get()
        if (now - last <= IME_CACHE_TTL_MS && last > 0L) {
            return cachedImePackages.get()
        }
        val imePackages = HashSet<String>()
        try {
            val imm = appContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.forEach { info ->
                if (!info.packageName.isNullOrBlank()) {
                    imePackages.add(info.packageName)
                }
            }
            val defaultIme = Settings.Secure.getString(
                appContext.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            )
            if (!defaultIme.isNullOrBlank()) {
                val pkg = defaultIme.substringBefore('/')
                if (pkg.isNotBlank()) imePackages.add(pkg)
            }
        } catch (_: Exception) {}
        cachedImePackages.set(imePackages)
        imeCacheTimestampMs.set(now)
        return imePackages
    }
}
