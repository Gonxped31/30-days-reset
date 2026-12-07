package com.thirtydayreset.blocking.impl

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.thirtydayreset.blocking.api.BlockingEngine
import com.thirtydayreset.blocking.api.EngineKind
import com.thirtydayreset.blocking.api.Requirement

/** Same FQCN and signature in :blocking:usagestats. Do not rename one without the other. */
object BlockingEngineFactory {
    fun create(context: Context): BlockingEngine = AccessibilityBlockingEngine(context.applicationContext)
}

private class AccessibilityBlockingEngine(
    private val context: Context,
) : BlockingEngine {
    override val kind = EngineKind.ACCESSIBILITY
    override val requirements = listOf(Requirement.ACCESSIBILITY_SERVICE)

    override fun isMet(requirement: Requirement): Boolean =
        when (requirement) {
            Requirement.ACCESSIBILITY_SERVICE -> isServiceEnabled()
            else -> true
        }

    override fun settingsIntent(requirement: Requirement): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    override fun start() = Unit // The system binds the service once the user enables it.

    override fun stop() = Unit

    private fun isServiceEnabled(): Boolean {
        val expected = ComponentName(context, ForegroundAppAccessibilityService::class.java).flattenToString()
        val enabled =
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }
}
