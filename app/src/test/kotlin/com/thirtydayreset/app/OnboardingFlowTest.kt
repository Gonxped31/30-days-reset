package com.thirtydayreset.app

import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.Routes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OnboardingFlowTest {
    @Test
    fun `steps follow the design order`() {
        var route = OnboardingFlow.start
        val seen = mutableListOf(route)
        while (route != Routes.PERM_NOTIFICATIONS) {
            route = OnboardingFlow.next(route)
            seen += route
        }
        assertEquals(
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
            ),
            seen,
        )
    }

    @Test
    fun `the paywall follows the notification step and onboarding ends at home`() {
        assertEquals(Routes.PAYWALL, OnboardingFlow.next(Routes.PERM_NOTIFICATIONS))
        assertEquals(Routes.HOME, OnboardingFlow.next(Routes.PAYWALL))
    }

    @Test
    fun `sub-screens continue from their parent step`() {
        assertEquals(Routes.ON_LETTER, OnboardingFlow.next(Routes.PAIR_QR))
        assertEquals(Routes.ON_LETTER, OnboardingFlow.next(Routes.PAIR_WHERE))
        assertEquals(Routes.PERM_NOTIFICATIONS, OnboardingFlow.next(Routes.PERM_SETTINGS))
    }

    @Test
    fun `there is no step after home`() {
        assertFailsWith<IllegalArgumentException> { OnboardingFlow.next(Routes.HOME) }
    }
}
