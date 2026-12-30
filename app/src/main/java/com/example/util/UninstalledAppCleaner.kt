package com.example.util

import android.content.Context
import com.example.repository.BlockRepository
import com.example.repository.PomodoroRepository

/**
 * Coordinates automatic removal of uninstalled apps from both Blocks and App Limits.
 */
object UninstalledAppCleaner {

    /**
     * Immediately removes a single uninstalled [packageName] from all Blocks' restrictedApps
     * lists and deletes any saved App Limit for it.
     */
    suspend fun handlePackageUninstalled(
        context: Context,
        packageName: String,
        persistSync: Boolean = false
    ) {
        if (packageName.isBlank() || packageName == context.packageName) return
        InstalledAppsManager.invalidateCache()
        val appContext = context.applicationContext
        val blockRepository = BlockRepository.getInstance(appContext)
        val pomodoroRepository = PomodoroRepository.getInstance(appContext)

        handlePackageUninstalled(
            packageName = packageName,
            blockRepository = blockRepository,
            pomodoroRepository = pomodoroRepository,
            persistSync = persistSync
        )
    }

    /**
     * Repository-injectable overload used directly in unit/Robolectric tests.
     */
    suspend fun handlePackageUninstalled(
        packageName: String,
        blockRepository: BlockRepository,
        pomodoroRepository: PomodoroRepository,
        persistSync: Boolean = false
    ) {
        if (packageName.isBlank()) return
        blockRepository.removePackageFromBlocks(packageName, persistSync = persistSync)
        pomodoroRepository.deleteAppLimitByPackage(packageName)
    }

    /**
     * Reconciles all saved Blocks and App Limits against currently installed apps and removes
     * any package that is no longer installed. Safe to run on app launch, foregrounding, and
     * service start to catch uninstalls that happened while the process was stopped.
     *
     * @return Number of uninstalled distinct package names removed across Blocks and Limits.
     */
    suspend fun pruneUninstalledApps(
        context: Context,
        isInstalled: (String) -> Boolean = { InstalledAppsManager.isAppInstalled(context, it) },
        persistSync: Boolean = false
    ): Int {
        val appContext = context.applicationContext
        val blockRepository = BlockRepository.getInstance(appContext)
        val pomodoroRepository = PomodoroRepository.getInstance(appContext)
        val removedCount = pruneUninstalledApps(
            blockRepository = blockRepository,
            pomodoroRepository = pomodoroRepository,
            isInstalled = isInstalled,
            persistSync = persistSync
        )
        if (removedCount > 0) {
            InstalledAppsManager.invalidateCache()
        }
        return removedCount
    }

    /**
     * Repository-injectable overload used directly in unit/Robolectric tests.
     */
    suspend fun pruneUninstalledApps(
        blockRepository: BlockRepository,
        pomodoroRepository: PomodoroRepository,
        isInstalled: (String) -> Boolean,
        persistSync: Boolean = false
    ): Int {
        val blockPackages = blockRepository.blocks.value
            .flatMap { it.restrictedApps }
            .toSet()
        val limitPackages = pomodoroRepository.getAllAppLimitsSnapshot()
            .map { it.packageName }
            .toSet()

        val allReferencedPackages = blockPackages + limitPackages
        if (allReferencedPackages.isEmpty()) return 0

        val uninstalledPackages = allReferencedPackages
            .filter { pkg -> pkg.isNotBlank() && !isInstalled(pkg) }
            .toSet()

        if (uninstalledPackages.isEmpty()) return 0

        val uninstalledFromBlocks = uninstalledPackages.intersect(blockPackages)
        if (uninstalledFromBlocks.isNotEmpty()) {
            blockRepository.removePackagesFromBlocks(
                uninstalledFromBlocks,
                persistSync = persistSync
            )
        }

        val uninstalledFromLimits = uninstalledPackages.intersect(limitPackages)
        if (uninstalledFromLimits.isNotEmpty()) {
            pomodoroRepository.deleteAppLimitsByPackages(uninstalledFromLimits)
        }

        return uninstalledPackages.size
    }
}
