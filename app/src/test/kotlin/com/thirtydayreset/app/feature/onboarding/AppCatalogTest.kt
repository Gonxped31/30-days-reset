package com.thirtydayreset.app.feature.onboarding

import com.thirtydayreset.app.feature.onboarding.apps.AppCatalog
import com.thirtydayreset.app.feature.onboarding.apps.LaunchableApp
import com.thirtydayreset.blocking.api.BlockDecider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppCatalogTest {
    private fun app(
        pkg: String,
        label: String = pkg,
    ) = LaunchableApp(pkg, label)

    @Test
    fun `never lists this app, the launcher or the always allowed apps`() {
        val catalog =
            AppCatalog.build(
                launchable =
                    listOf(app("com.thirtydayreset.app.debug", "30-Day Reset"), app("home.launcher", "Home"), app("games.fun", "Fun")) +
                        BlockDecider.alwaysAllowed.map { app(it, "System $it") },
                ownPackage = "com.thirtydayreset.app.debug",
                homePackage = "home.launcher",
            )
        assertEquals(listOf("games.fun"), catalog.everything.map { it.packageName })
    }

    @Test
    fun `suggests installed common apps first in a fixed order and lists the rest alphabetically`() {
        val catalog =
            AppCatalog.build(
                launchable =
                    listOf(
                        app("com.snapchat.android", "Snapchat"),
                        app("zeta.app", "zeta"),
                        app("com.zhiliaoapp.musically", "TikTok"),
                        app("alpha.app", "Alpha"),
                        app("beta.app", "beta"),
                    ),
                ownPackage = "own",
                homePackage = null,
            )
        assertEquals(listOf("TikTok", "Snapchat"), catalog.suggested.map { it.label })
        assertEquals(listOf("Alpha", "beta", "zeta"), catalog.all.map { it.label })
    }

    @Test
    fun `no suggested section when none of the known apps is installed`() {
        val catalog = AppCatalog.build(listOf(app("a.b", "Notes")), ownPackage = "own", homePackage = null)
        assertTrue(catalog.suggested.isEmpty())
        assertEquals(1, catalog.all.size)
    }

    @Test
    fun `drops duplicates and apps without a label`() {
        val catalog =
            AppCatalog.build(
                listOf(app("a.b", "Notes"), app("a.b", "Notes"), app("c.d", " ")),
                ownPackage = "own",
                homePackage = null,
            )
        assertEquals(listOf("a.b"), catalog.everything.map { it.packageName })
    }

    @Test
    fun `search matches the label in any case and sorts alphabetically`() {
        val catalog =
            AppCatalog.build(
                listOf(
                    app("a.cam", "Camera"),
                    app("a.calc", "Calculator"),
                    app("a.maps", "Maps"),
                    app("com.instagram.android", "Instagram"),
                ),
                ownPackage = "own",
                homePackage = null,
            )
        assertEquals(listOf("Calculator", "Camera"), catalog.search(" CA").map { it.label })
        assertEquals(listOf("Instagram"), catalog.search("insta").map { it.label })
        assertTrue(catalog.search("zzz").isEmpty())
    }
}
