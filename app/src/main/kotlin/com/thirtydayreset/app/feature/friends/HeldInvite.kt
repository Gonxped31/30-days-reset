package com.thirtydayreset.app.feature.friends

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An invite waiting for setup to finish: FR-05 for a [link], FR-04 to type the code without one. */
data class HeldJoin(
    val link: InviteLink?,
)

/** The one stored string behind [HeldInvite]. */
internal interface InviteSlot {
    var text: String?
}

/** A private preferences file. It may hold the inviter's name, so "Delete my data" removes it. */
internal class SharedPrefsInviteSlot(
    context: Context,
) : InviteSlot {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override var text: String?
        get() = prefs.getString(KEY, null)
        set(value) = prefs.edit { putString(KEY, value) }

    companion object {
        const val FILE = "held_invite"
        private const val KEY = "invite"
    }
}

/**
 * Keeps an invite through onboarding, rotation and process death until it is opened. A link is
 * stored as it arrived and parsed again on every read, so a stored value is trusted no more than a
 * new link. Nothing is held while Friends is off.
 */
internal class HeldInvite(
    private val slot: InviteSlot,
    private val host: String,
    private val enabled: Boolean,
) {
    private val state = MutableStateFlow(read())
    val pending: StateFlow<HeldJoin?> = state.asStateFlow()

    fun openLink(link: String) {
        if (parseInviteLink(link, host) != null) write(link)
    }

    /** "I have an invite code". A link already held says more, so it stays. */
    fun askForCode() {
        if (state.value?.link == null) write(CODE_REQUEST)
    }

    /** "Begin" takes back [askForCode], but not a link. */
    fun dropCodeRequest() {
        if (state.value?.link == null) write(null)
    }

    fun used() = write(null)

    private fun write(text: String?) {
        if (!enabled) return
        slot.text = text
        state.value = read()
    }

    private fun read(): HeldJoin? {
        val text = slot.text?.takeIf { enabled } ?: return null
        if (text == CODE_REQUEST) return HeldJoin(link = null)
        return parseInviteLink(text, host)?.let(::HeldJoin)
    }

    private companion object {
        const val CODE_REQUEST = "code"
    }
}
