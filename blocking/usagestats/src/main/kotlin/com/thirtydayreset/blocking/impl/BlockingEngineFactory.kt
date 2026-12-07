package com.thirtydayreset.blocking.impl

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.thirtydayreset.blocking.api.BlockingEngine
import com.thirtydayreset.blocking.api.EngineKind
import com.thirtydayreset.blocking.api.Requirement

/** Same FQCN and signature in :blocking:accessibility. Do not rename one without the other. */
object BlockingEngineFactory {
    fun create(context: Context): BlockingEngine = UsageStatsBlockingEngine(context.applicationContext)
}

private class UsageStatsBlockingEngine(
    private val context: Context,
) : BlockingEngine {
    override val kind = EngineKind.USAGE_STATS
    override val requirements = listOf(Requirement.USAGE_ACCESS, Requirement.DISPLAY_OVER_APPS)

    override fun isMet(requirement: Requirement): Boolean =
        when (requirement) {
            Requirement.USAGE_ACCESS -> hasUsageAccess()
            Requirement.DISPLAY_OVER_APPS -> Settings.canDrawOverlays(context)
            else -> true
        }

    override fun settingsIntent(requirement: Requirement): Intent =
        when (requirement) {
            Requirement.DISPLAY_OVER_APPS ->
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            else -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    override fun start() {
        ContextCompat.startForegroundService(context, Intent(context, UsageStatsBlockingService::class.java))
    }

    override fun stop() {
        context.stopService(Intent(context, UsageStatsBlockingService::class.java))
    }

    private fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val op = AppOpsManager.OPSTR_GET_USAGE_STATS
        val mode =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(op, Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(op, Process.myUid(), context.packageName)
            }
        return mode == AppOpsManager.MODE_ALLOWED
    }
}
