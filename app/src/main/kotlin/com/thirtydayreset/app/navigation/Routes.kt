package com.thirtydayreset.app.navigation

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

    // Home and everything reached from it.
    const val HOME = "home" // HM-01 (+ HM-02, HM-03 sheets)
    const val LETTERS = "letters" // LT-01
    const val SETTINGS = "settings" // ST-01
    const val SETTINGS_UNLOCK_DURATION = "settings/unlock-duration" // ST-02
    const val SETTINGS_BLOCKED_APPS = "settings/blocked-apps" // ST-03
    const val SETTINGS_STICKER = "settings/sticker" // ST-04
    const val SETTINGS_REMINDERS = "settings/reminders" // ST-05
    const val SETTINGS_ACCOUNT = "settings/account" // ST-07
    const val SETTINGS_DELETE = "settings/delete" // ST-08
    const val SETTINGS_PRIVACY = "settings/privacy" // ST-09
    const val SETTINGS_APPEARANCE = "settings/appearance" // ST-10
    const val SETTINGS_END_RESET = "settings/end-reset" // ST-11
}
