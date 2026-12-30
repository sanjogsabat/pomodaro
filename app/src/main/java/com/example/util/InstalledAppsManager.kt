package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Model representing an installed phone application with an extracted launcher icon.
 */
data class InstalledApp(
    val name: String,
    val packageName: String,
    val iconBitmap: ImageBitmap? = null
)

/**
 * Utility to asynchronously query and cache real installed apps and miniature icons.
 */
object InstalledAppsManager {

    @Volatile
    private var cachedApps: List<InstalledApp>? = null

    /**
     * Clears the cached list of installed apps so subsequent queries reflect installs/uninstalls.
     */
    fun invalidateCache() {
        cachedApps = null
    }

    /**
     * Checks whether [packageName] is currently installed for the current user.
     * Only treats [PackageManager.NameNotFoundException] as uninstalled so transient
     * system errors never cause blocks or limits to be deleted by mistake.
     */
    fun isAppInstalled(context: Context, packageName: String): Boolean {
        return try {
            context.packageManager.getApplicationInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            true
        }
    }

    /**
     * Converts an Android [Drawable] into a Jetpack Compose [ImageBitmap].
     */
    fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap.asImageBitmap()
        }
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }

    /**
     * Queries all installed launcher applications on the device, sorted alphabetically.
     */
    fun getInstalledApps(context: Context): List<InstalledApp> {
        cachedApps?.let { return it }

        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos: List<ResolveInfo> = try {
            pm.queryIntentActivities(intent, 0)
                .filter { it.activityInfo.packageName != "android" && it.activityInfo.packageName != "com.android.systemui" }
        } catch (_: Exception) {
            emptyList()
        }

        val ownPackage = context.packageName
        val apps = resolveInfos.mapNotNull { resolveInfo ->
            val pkg = resolveInfo.activityInfo.packageName
            val label = try {
                resolveInfo.loadLabel(pm).toString()
            } catch (_: Exception) {
                pkg.substringAfterLast('.')
            }
            val iconBitmap = try {
                resolveInfo.loadIcon(pm)?.let { drawableToImageBitmap(it) }
            } catch (_: Exception) {
                null
            }
            InstalledApp(name = label, packageName = pkg, iconBitmap = iconBitmap)
        }
        .filter { it.packageName != ownPackage && it.packageName != "android" && it.packageName != "com.android.systemui" }
        .distinctBy { it.packageName }
        .sortedBy { it.name.lowercase() }

        val fallbackCatalog = listOf(
            InstalledApp("Chrome", "com.android.chrome"),
            InstalledApp("Instagram", "com.instagram.android"),
            InstalledApp("Netflix", "com.netflix.mediaclient"),
            InstalledApp("Reddit", "com.reddit.frontpage"),
            InstalledApp("Snapchat", "com.snapchat.android"),
            InstalledApp("TikTok", "com.zhiliaoapp.musically"),
            InstalledApp("Twitter / X", "com.twitter.android"),
            InstalledApp("WhatsApp", "com.whatsapp"),
            InstalledApp("YouTube", "com.google.android.youtube")
        )

        val finalList = if (apps.isNotEmpty()) apps else fallbackCatalog
        cachedApps = finalList
        return finalList
    }

    /**
     * Looks up an application's launcher icon, caching or loading from PackageManager.
     */
    fun getAppIcon(context: Context, packageName: String): ImageBitmap? {
        val match = cachedApps?.firstOrNull { it.packageName == packageName }
        if (match?.iconBitmap != null) return match.iconBitmap

        return try {
            val pm = context.packageManager
            val drawable = pm.getApplicationIcon(packageName)
            drawableToImageBitmap(drawable)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns the human-readable display label for an application package name.
     */
    fun getAppName(context: Context, packageName: String): String {
        val match = cachedApps?.firstOrNull { it.packageName == packageName }
        if (match != null) return match.name

        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
    }
}
