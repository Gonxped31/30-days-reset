package com.thirtydayreset.app.reminders

/** The screens a notification tap may open. MainActivity is exported, so nothing else is accepted. */
enum class NotificationTarget {
    DAY30,
    FRIENDS,
    ;

    companion object {
        const val EXTRA = "notification_target"

        fun parse(
            value: String?,
            friendsEnabled: Boolean,
        ): NotificationTarget? = entries.find { it.name == value && (it != FRIENDS || friendsEnabled) }
    }
}
