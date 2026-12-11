package com.thirtydayreset.app.feature.onboarding.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where ON-03 gets its apps from. A fake stands in for it in tests. */
internal interface LaunchableAppSource {
    /** The apps that have a launcher icon, minus this app and the launcher. Reads off the main thread. */
    suspend fun load(): AppCatalog

    /** The app's icon, or null if it can't be read. Reads off the main thread. */
    suspend fun icon(packageName: String): ImageBitmap?
}

/**
 * Reads the launchable apps from [PackageManager]. The manifest's `<queries>` entry for the launcher
 * intent is what makes these apps visible; the app never asks for QUERY_ALL_PACKAGES. Nothing here
 * is logged.
 */
internal class PackageManagerAppSource(
    context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : LaunchableAppSource {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager
    private val icons = LruCache<String, ImageBitmap>(ICON_CACHE_SIZE)

    override suspend fun load(): AppCatalog =
        withContext(dispatcher) {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.queryIntentActivities(launcherIntent, 0)
                }
            val launchable =
                resolved.map { info ->
                    LaunchableApp(
                        packageName = info.activityInfo.packageName,
                        label = info.loadLabel(packageManager).toString(),
                    )
                }
            AppCatalog.build(launchable, ownPackage = appContext.packageName, homePackage = homePackage())
        }

    override suspend fun icon(packageName: String): ImageBitmap? {
        icons.get(packageName)?.let { return it }
        return withContext(dispatcher) {
            runCatching { packageManager.getApplicationIcon(packageName).toBitmap(ICON_SIZE_PX, ICON_SIZE_PX).asImageBitmap() }
                .getOrNull()
                ?.also { icons.put(packageName, it) }
        }
    }

    private fun homePackage(): String? {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    }

    private companion object {
        const val ICON_SIZE_PX = 120
        const val ICON_CACHE_SIZE = 80
    }
}
