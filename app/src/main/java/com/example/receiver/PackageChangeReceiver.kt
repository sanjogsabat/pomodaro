package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.example.util.InstalledAppsManager
import com.example.util.UninstalledAppCleaner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Listens for app install/uninstall broadcasts so uninstalled apps are immediately removed
 * from Blocks and App Limits and will not re-apply if reinstalled later.
 */
class PackageChangeReceiver(
    private val onPackageUninstalled: ((String) -> Unit)? = null
) : BroadcastReceiver() {

    constructor() : this(null)

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val packageName = intent.data?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: return

        when (action) {
            Intent.ACTION_PACKAGE_ADDED -> {
                InstalledAppsManager.invalidateCache()
            }
            Intent.ACTION_PACKAGE_REMOVED -> {
                // Ignore app updates (which send EXTRA_REPLACING = true before PACKAGE_ADDED).
                val isReplacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                if (isReplacing) return
                processUninstall(context, packageName)
            }
            Intent.ACTION_PACKAGE_FULLY_REMOVED -> {
                processUninstall(context, packageName)
            }
        }
    }

    private fun processUninstall(context: Context, packageName: String) {
        if (packageName == context.packageName) return
        InstalledAppsManager.invalidateCache()
        onPackageUninstalled?.invoke(packageName)

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                UninstalledAppCleaner.handlePackageUninstalled(
                    context = appContext,
                    packageName = packageName,
                    persistSync = true
                )
            } finally {
                pendingResult?.finish()
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /**
         * Returns the [IntentFilter] required for context-registering [PackageChangeReceiver].
         */
        fun createIntentFilter(): IntentFilter {
            return IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addDataScheme("package")
            }
        }

        /**
         * Pure check determining whether a broadcast [intent] represents a permanent app uninstall
         * (and not an in-place app update).
         */
        fun isUninstallIntent(intent: Intent?): Boolean {
            if (intent == null) return false
            return when (intent.action) {
                Intent.ACTION_PACKAGE_FULLY_REMOVED -> true
                Intent.ACTION_PACKAGE_REMOVED -> !intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                else -> false
            }
        }
    }
}
