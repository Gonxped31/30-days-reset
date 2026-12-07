# Design: source of truth for UI

Approved design for v1. `:core:designsystem` implements it. Screens in `:app` follow it.

| File | Contents |
|---|---|
| [`design-system.md`](design-system.md) | Direction ("Lamplight paper"), voice and tone, color (M3 roles + extended colors, verified contrast), typography, spacing, shape, elevation, iconography, motion, accessibility checklist, components, app icon, splash, widgets, notifications, Play Store assets |
| [`screens.md`](screens.md) | Every screen, state and string by screen ID (ON-, PERM-, PW-, HM-, BL-, EM-, FR-, LT-, ST-…), flow map, open questions (§16) |
| [`mockups.html`](mockups.html) | Visual reference: each screen ID in a night and a day frame (open in a browser) |
| [`icons/`](icons) | Adaptive launcher icon layers, monochrome, notification icon, splash icon, Play Store icon (512) |
| [`widgets/`](widgets) | Home-screen widget mockups (small, medium, lock), day and night |
| [`store/`](store) | Play Store feature graphic (1024×500) |
| [`tools/contrast.py`](tools/contrast.py) | Recomputes WCAG contrast for the color tokens. Run after any token change |

Implemented in code:
- Theme, colors, type, shapes, spacing, motion: `core/designsystem/src/main/kotlin/com/thirtydayreset/core/designsystem/` (`ResetTheme`).
- Fonts (Young Serif, Manrope; OFL): `core/designsystem/src/main/res/font/`.
- Launcher + notification icons: `app/src/main/res/drawable/`, `mipmap-anydpi-v26/`.

Where the design and `docs/product-spec.md` disagree, the spec's "Open questions" table lists the conflict. Don't pick a side in code until the owner decides.
