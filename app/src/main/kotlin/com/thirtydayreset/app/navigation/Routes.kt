package com.thirtydayreset.app.navigation

/**
 * Top-level destinations. Each feature owns one graph in its own package and registers it in
 * [ResetNavHost], so features don't edit each other's files. Screen IDs refer to docs/design/screens.md.
 */
object Routes {
    /** ON-01..ON-09 and PERM-01..PERM-03. */
    const val ONBOARDING = "onboarding"

    /** HM-01..HM-03, Letters, Settings and the sheets reached from Today. */
    const val HOME = "home"
}
