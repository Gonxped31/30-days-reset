package com.thirtydayreset.app.reminders

import android.content.SharedPreferences
import com.thirtydayreset.app.feature.friends.KindWordInbox
import com.thirtydayreset.app.feature.friends.ReceivedKindWord
import com.thirtydayreset.core.remote.InMemoryGroupRepository
import com.thirtydayreset.core.remote.MemberState
import com.thirtydayreset.core.remote.MemberStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReminderSwitchesTest {
    private val prefs = MapPreferences()
    private val settings = SharedPrefsReminderSettings(prefs)

    @Test
    fun `both switches are on for someone who never saw them`() =
        runTest {
            prefs
                .edit()
                .putString("time", "21:15")
                .putBoolean("enabled", false)
                .apply()
            val existing = SharedPrefsReminderSettings(prefs)
            assertTrue(existing.headsUp.first())
            assertTrue(existing.encouragement.first())
            assertEquals(LocalTime.of(21, 15), existing.time.first())
            assertFalse(existing.enabled.first())
        }

    @Test
    fun `switches are saved without touching the daily reminder`() =
        runTest {
            settings.set(LocalTime.of(7, 45), enabled = false)
            settings.setHeadsUp(false)
            settings.setEncouragement(false)
            val reread = SharedPrefsReminderSettings(prefs)
            assertFalse(reread.headsUp.first())
            assertFalse(reread.encouragement.first())
            assertEquals(LocalTime.of(7, 45), reread.time.first())
            assertFalse(reread.enabled.first())
        }

    @Test
    fun `a booked heads-up says nothing once switched off`() =
        runTest {
            val now = 1_000_000L
            assertTrue(headsUpDue(settings, now + 60_000, now))
            settings.setHeadsUp(false)
            assertFalse(headsUpDue(settings, now + 60_000, now))
        }

    @Test
    fun `kind words wait while encouragement is off and arrive once it is on`() =
        runTest {
            val groups = InMemoryGroupRepository()
            val id = groups.createGroup("Night Owls", status("Sam"))
            groups.addFriend(id, "u2", status("Ada"))
            groups.seedCheerForMe(id, "u2", 2)
            val inbox = KindWordInbox(groups)

            settings.setEncouragement(false)
            assertTrue(KindWordNotifier.collectIfWanted(settings, inbox).isEmpty())
            settings.setEncouragement(true)
            assertEquals(listOf(ReceivedKindWord("Ada", 2)), KindWordNotifier.collectIfWanted(settings, inbox))
        }
}

private fun status(name: String) = MemberStatus(name, "2027-01-02", 1, 0, null, MemberState.ACTIVE)

private class MapPreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any?>()

    override fun getString(
        key: String,
        defValue: String?,
    ) = values[key] as String? ?: defValue

    override fun getBoolean(
        key: String,
        defValue: Boolean,
    ) = values[key] as Boolean? ?: defValue

    override fun edit(): SharedPreferences.Editor =
        object : SharedPreferences.Editor {
            override fun putString(
                key: String,
                value: String?,
            ) = apply { values[key] = value }

            override fun putBoolean(
                key: String,
                value: Boolean,
            ) = apply { values[key] = value }

            override fun apply() = Unit

            override fun commit() = true

            override fun putStringSet(
                key: String,
                value: MutableSet<String>?,
            ) = TODO()

            override fun putInt(
                key: String,
                value: Int,
            ) = TODO()

            override fun putLong(
                key: String,
                value: Long,
            ) = TODO()

            override fun putFloat(
                key: String,
                value: Float,
            ) = TODO()

            override fun remove(key: String) = TODO()

            override fun clear() = TODO()
        }

    override fun getAll() = values

    override fun contains(key: String) = key in values

    override fun getStringSet(
        key: String,
        defValues: MutableSet<String>?,
    ) = TODO()

    override fun getInt(
        key: String,
        defValue: Int,
    ) = TODO()

    override fun getLong(
        key: String,
        defValue: Long,
    ) = TODO()

    override fun getFloat(
        key: String,
        defValue: Float,
    ) = TODO()

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = TODO()

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = TODO()
}
