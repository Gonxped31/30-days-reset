package com.thirtydayreset.app.feature.paywall

import com.thirtydayreset.app.navigation.Routes
import kotlin.test.Test
import kotlin.test.assertEquals

class PaywallExitTest {
    @Test
    fun `from Settings it goes back to Settings, although Home is underneath`() {
        assertEquals(PaywallExit.SETTINGS, paywallExit(Routes.SETTINGS, homeInBackStack = true))
    }

    @Test
    fun `from Home's banner it goes back to Home`() {
        assertEquals(PaywallExit.HOME, paywallExit(Routes.HOME, homeInBackStack = true))
    }

    @Test
    fun `during onboarding it moves to the next step`() {
        assertEquals(PaywallExit.ONBOARDING, paywallExit(Routes.PERM_DISCLOSURE, homeInBackStack = false))
        assertEquals(PaywallExit.ONBOARDING, paywallExit(null, homeInBackStack = false))
    }
}
