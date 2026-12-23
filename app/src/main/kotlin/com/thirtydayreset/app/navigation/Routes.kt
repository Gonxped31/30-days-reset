package com.thirtydayreset.app.navigation

import android.net.Uri

/**
 * Every destination in MainActivity's NavHost. Each feature registers its own routes from its own
 * package (see [ResetNavHost]), so features don't edit each other's files. Screen IDs refer to
 * docs/design/screens.md. Add a route here only when the lead assigns it.
 */
object Routes {
    // Onboarding, in flow order (see OnboardingFlow).
    const val ON_WELCOME = "onboarding/welcome" // ON-01
    const val ON_HOW = "onboarding/how" // ON-02
    const val ON_APPS = "onboarding/apps" // ON-03
    const val PAIR = "onboarding/pair" // ON-05
    const val PAIR_WHERE = "onboarding/pair/where" // ON-05b
    const val PAIR_QR = "onboarding/pair/qr" // ON-06
    const val ON_LETTER = "onboarding/letter" // ON-07
    const val ON_LINE = "onboarding/line" // ON-08
    const val ON_SEAL = "onboarding/seal" // ON-09
    const val PERM_DISCLOSURE = "permissions/disclosure" // PERM-01 (+ PERM-01b sheet)
    const val PERM_SETTINGS = "permissions/settings" // PERM-02
    const val PERM_NOTIFICATIONS = "permissions/notifications" // PERM-03

    const val PAYWALL = "paywall" // PW-01, after PERM-03 in onboarding, from Home's banner and from Settings

    // Home and everything reached from it.
    const val HOME = "home" // HM-01 (+ HM-02, HM-03 sheets)
    const val LETTERS = "letters" // LT-01
    const val ARG_LETTER_ID = "letterId"
    const val LETTER = "letters/{$ARG_LETTER_ID}" // one readable letter in full
    const val SETTINGS = "settings" // ST-01

    const val SETTINGS_UNLOCK_DURATION = "settings/unlock-duration" // ST-02
    const val SETTINGS_BLOCKED_APPS = "settings/blocked-apps" // ST-03
    const val SETTINGS_STICKER = "settings/sticker" // ST-04
    const val SETTINGS_REMINDERS = "settings/reminders" // ST-05
    const val SETTINGS_SUBSCRIPTION = "settings/subscription" // ST-06
    const val SETTINGS_ACCOUNT = "settings/account" // ST-07
    const val SETTINGS_DELETE = "settings/delete" // ST-08
    const val SETTINGS_PRIVACY = "settings/privacy" // ST-09
    const val SETTINGS_APPEARANCE = "settings/appearance" // ST-10
    const val SETTINGS_END_RESET = "settings/end-reset" // ST-11

    // Day 30: arrival and letter (D30-01, D30-02), then the recap (D30-03).
    const val DAY30 = "day30"
    const val DAY30_RECAP = "day30/recap"

    const val DAY30_NEXT = "day30/next" // D30-04

    // A further reset's letter: ON-07 to ON-09 outside onboarding.
    const val NEW_LETTER = "reset/letter"
    const val NEW_LINE = "reset/line"
    const val NEW_SEAL = "reset/seal"

    // Friends: the tab (FR-01, FR-06) and the screens it opens.
    const val FRIENDS = "friends"
    const val FRIENDS_CREATE = "friends/create" // FR-02
    const val ARG_GROUP_ID = "groupId"
    const val FRIENDS_INVITE = "friends/invite/{$ARG_GROUP_ID}" // FR-03
    const val ARG_CODE = "code"
    const val ARG_INVITER = "from"
    const val FRIENDS_JOIN = "friends/join?$ARG_CODE={$ARG_CODE}&$ARG_INVITER={$ARG_INVITER}" // FR-04, FR-05

    fun letter(id: Long) = "letters/$id"

    fun friendsInvite(groupId: String) = "friends/invite/$groupId"

    fun friendsJoin(
        code: String? = null,
        inviter: String? = null,
    ): String =
        when {
            code == null -> "friends/join"
            inviter == null -> "friends/join?$ARG_CODE=${Uri.encode(code)}"
            else -> "friends/join?$ARG_CODE=${Uri.encode(code)}&$ARG_INVITER=${Uri.encode(inviter)}"
        }
}
