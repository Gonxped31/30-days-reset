package com.thirtydayreset.app.navigation

/**
 * The order of the onboarding steps. Screens ask for the next route instead of hard-coding it, so
 * the order lives in one place. The paywall step arrives in a later milestone, between the
 * notification step and Home.
 */
object OnboardingFlow {
    private val steps =
        listOf(
            Routes.ON_WELCOME,
            Routes.ON_HOW,
            Routes.ON_APPS,
            Routes.PAIR,
            Routes.ON_LETTER,
            Routes.ON_LINE,
            Routes.ON_SEAL,
            Routes.PERM_DISCLOSURE,
            Routes.PERM_NOTIFICATIONS,
            Routes.HOME,
        )

    val start: String get() = steps.first()

    /** The route after [current]. Sub-screens (where, QR, settings hand-off) use their parent step. */
    fun next(current: String): String {
        val parent =
            when (current) {
                Routes.PAIR_WHERE, Routes.PAIR_QR -> Routes.PAIR
                Routes.PERM_SETTINGS -> Routes.PERM_DISCLOSURE
                else -> current
            }
        val index = steps.indexOf(parent)
        require(index >= 0 && index < steps.lastIndex) { "No next onboarding step after $current" }
        return steps[index + 1]
    }
}
