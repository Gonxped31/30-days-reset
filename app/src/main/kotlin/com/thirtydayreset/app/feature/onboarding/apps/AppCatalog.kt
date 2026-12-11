package com.thirtydayreset.app.feature.onboarding.apps

import com.thirtydayreset.blocking.api.BlockDecider

/** An app with a launcher icon. */
internal data class LaunchableApp(
    val packageName: String,
    val label: String,
)

/** The apps ON-03 lists: common distractions first, everything else alphabetically. */
internal data class AppCatalog(
    val suggested: List<LaunchableApp>,
    val all: List<LaunchableApp>,
) {
    val everything: List<LaunchableApp> get() = suggested + all

    /** Apps whose label contains [query], alphabetical. A blank query matches nothing special: use the sections. */
    fun search(query: String): List<LaunchableApp> {
        val needle = query.trim()
        return everything
            .filter { it.label.contains(needle, ignoreCase = true) }
            .sortedWith(byLabel)
    }

    companion object {
        /** Common social and video apps, in the order they are suggested. */
        val SUGGESTED_PACKAGES: List<String> =
            listOf(
                "com.zhiliaoapp.musically", // TikTok
                "com.instagram.android",
                "com.google.android.youtube",
                "com.reddit.frontpage",
                "com.twitter.android", // X
                "com.facebook.katana",
                "com.snapchat.android",
            )

        private val byLabel: Comparator<LaunchableApp> =
            compareBy<LaunchableApp, String>(String.CASE_INSENSITIVE_ORDER) { it.label }.thenBy { it.packageName }

        /**
         * Builds the catalog from the launchable apps. Never listed: this app, the home launcher, and
         * everything in [BlockDecider.alwaysAllowed] (Settings, Play Store, phone, emergency).
         */
        fun build(
            launchable: List<LaunchableApp>,
            ownPackage: String,
            homePackage: String?,
        ): AppCatalog {
            val excluded = BlockDecider.alwaysAllowed + ownPackage + listOfNotNull(homePackage)
            val usable =
                launchable
                    .filter { it.packageName !in excluded && it.label.isNotBlank() }
                    .distinctBy { it.packageName }
            val byPackage = usable.associateBy { it.packageName }
            val suggested = SUGGESTED_PACKAGES.mapNotNull { byPackage[it] }
            val suggestedPackages = suggested.mapTo(HashSet()) { it.packageName }
            return AppCatalog(
                suggested = suggested,
                all = usable.filter { it.packageName !in suggestedPackages }.sortedWith(byLabel),
            )
        }
    }
}
