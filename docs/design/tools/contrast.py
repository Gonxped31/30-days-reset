def lin(c):
    c = c / 255
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4

def L(h):
    h = h.lstrip('#')
    r, g, b = (int(h[i:i+2], 16) for i in (0, 2, 4))
    return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)

def cr(a, b):
    la, lb = L(a), L(b)
    hi, lo = max(la, lb), min(la, lb)
    return (hi + 0.05) / (lo + 0.05)

dark = dict(
    background="#16302B", surface="#16302B", onSurface="#F3E9D6", onSurfaceVariant="#C9C2B0",
    surfaceContainerLowest="#0F241F", surfaceContainerLow="#19342F", surfaceContainer="#1C3832",
    surfaceContainerHigh="#203E38", surfaceContainerHighest="#25443D", surfaceDim="#122824",
    surfaceBright="#2C4C45",
    primary="#F29274", onPrimary="#16302B", primaryContainer="#7A3523", onPrimaryContainer="#FFDBCF",
    secondary="#A9CBBF", onSecondary="#10302A", secondaryContainer="#2F4F48", onSecondaryContainer="#CDE9DF",
    tertiary="#E5B94E", onTertiary="#16302B", tertiaryContainer="#5A4400", onTertiaryContainer="#FFE08F",
    error="#FFB4AB", onError="#690005", errorContainer="#93000A", onErrorContainer="#FFDAD6",
    outline="#93A39B", outlineVariant="#3B5852",
    inverseSurface="#F3E9D6", inverseOnSurface="#16302B", inversePrimary="#9C3F27",
)
light = dict(
    background="#F8F1E4", surface="#F8F1E4", onSurface="#16302B", onSurfaceVariant="#46564F",
    surfaceContainerLowest="#FFFBF5", surfaceContainerLow="#F5EDDE", surfaceContainer="#F3E9D6",
    surfaceContainerHigh="#EDE2CC", surfaceContainerHighest="#E7DAC1", surfaceDim="#E2D5BC",
    surfaceBright="#FFFBF5",
    primary="#9C3F27", onPrimary="#FFF8F2", primaryContainer="#E9785A", onPrimaryContainer="#16302B",
    secondary="#45645C", onSecondary="#FFFFFF", secondaryContainer="#CFE6DC", onSecondaryContainer="#0F2E27",
    tertiary="#765600", onTertiary="#FFFFFF", tertiaryContainer="#E5B94E", onTertiaryContainer="#16302B",
    error="#B3261E", onError="#FFFFFF", errorContainer="#F9DEDC", onErrorContainer="#410E0B",
    outline="#6E7C75", outlineVariant="#D3C6AE",
    inverseSurface="#16302B", inverseOnSurface="#F3E9D6", inversePrimary="#E9785A",
)

surfaces = ["surface", "surfaceContainerLowest", "surfaceContainerLow", "surfaceContainer",
            "surfaceContainerHigh", "surfaceContainerHighest"]

def report(name, t):
    print(f"\n## {name}")
    rows = []
    for s in surfaces:
        for fg in ["onSurface", "onSurfaceVariant", "primary", "tertiary", "secondary", "error", "outline"]:
            rows.append((fg, s, cr(t[fg], t[s])))
    for fg, bg in [("onPrimary", "primary"), ("onPrimaryContainer", "primaryContainer"),
                   ("onSecondary", "secondary"), ("onSecondaryContainer", "secondaryContainer"),
                   ("onTertiary", "tertiary"), ("onTertiaryContainer", "tertiaryContainer"),
                   ("onError", "error"), ("onErrorContainer", "errorContainer"),
                   ("inverseOnSurface", "inverseSurface"), ("inversePrimary", "inverseSurface"),
                   ("primary", "secondaryContainer"), ("onSurface", "surfaceBright"),
                   ("outlineVariant", "surface")]:
        rows.append((fg, bg, cr(t[fg], t[bg])))
    for fg, bg, r in rows:
        flag = "OK " if r >= 4.5 else ("3:1" if r >= 3 else "FAIL")
        print(f"{flag} {fg:22s} on {bg:24s} {t[fg]} / {t[bg]}  {r:5.2f}")

report("dark", dark)
report("light", light)

# brand pairs
print("\n## brand")
for a, b in [("#F3E9D6", "#16302B"), ("#E9785A", "#16302B"), ("#E5B94E", "#16302B"), ("#16302B", "#E9785A"),
             ("#E9785A", "#F3E9D6"), ("#16302B", "#E5B94E"), ("#16302B", "#F3E9D6")]:
    print(a, b, round(cr(a, b), 2))
