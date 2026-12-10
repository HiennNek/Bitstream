package dev.hien.bitstream.core.designsystem

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeCmf
import com.materialkolor.scheme.SchemeContent
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeFidelity
import com.materialkolor.scheme.SchemeFruitSalad
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeRainbow
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant

/**
 * Port of KernelSU's `ColorMode` for the Material-only UI. KernelSU keeps a
 * parallel set of "Monet" modes for its MIUIX theme; this app has a single
 * material theme, so the four choices Android users actually pick are enough.
 * AMOLED is the dark scheme with every surface forced to black.
 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED,
    ;

    val isDark: Boolean get() = this == DARK || this == AMOLED

    val isAmoled: Boolean get() = this == AMOLED
}

/** Resolves [ThemeMode.SYSTEM] against the platform setting; the others are absolute. */
fun ThemeMode.resolvedIsDark(systemIsDark: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemIsDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.AMOLED -> true
}

/** KernelSU's palette styles, minus the MIUIX-only path. */
enum class PaletteStyle {
    TonalSpot,
    Neutral,
    Vibrant,
    Expressive,
    Rainbow,
    FruitSalad,
    Monochrome,
    Fidelity,
    Content,
    Cmf,
}

/**
 * Color-spec versions offered by material-color-utilities. SPEC_2025 is the
 * default (KernelSU's default too); 2021 is the legacy tonal mapping and 2026
 * is only reachable through the CMF style.
 */
enum class ColorSpecVersion {
    SPEC_2021,
    SPEC_2025,
    SPEC_2026,
}

val PaletteStyle.supportsSpec2025: Boolean
    get() = this == PaletteStyle.TonalSpot ||
        this == PaletteStyle.Neutral ||
        this == PaletteStyle.Vibrant ||
        this == PaletteStyle.Expressive

/**
 * Port of KernelSU's `effectiveFor`: the user's spec choice is clamped to what
 * the style can express. CMF always renders through SPEC_2026; SPEC_2026 is
 * only valid for CMF, so any other style falls back to 2021; SPEC_2025 only
 * applies to the styles that define 2025 tonal roles.
 */
fun ColorSpecVersion.effectiveFor(style: PaletteStyle): ColorSpecVersion = when {
    style == PaletteStyle.Cmf -> ColorSpecVersion.SPEC_2026
    this == ColorSpecVersion.SPEC_2026 -> ColorSpecVersion.SPEC_2021
    this == ColorSpecVersion.SPEC_2025 && !style.supportsSpec2025 -> ColorSpecVersion.SPEC_2021
    else -> this
}

private fun ColorSpecVersion.toMaterialKolor(): ColorSpec.SpecVersion = when (this) {
    ColorSpecVersion.SPEC_2021 -> ColorSpec.SpecVersion.SPEC_2021
    ColorSpecVersion.SPEC_2025 -> ColorSpec.SpecVersion.SPEC_2025
    ColorSpecVersion.SPEC_2026 -> ColorSpec.SpecVersion.SPEC_2026
}

/** KernelSU's key-color swatches, in the same order. */
val keyColorOptions: List<Int> = listOf(
    Color(0xFFF44336).toArgb(),
    Color(0xFFE91E63).toArgb(),
    Color(0xFF9C27B0).toArgb(),
    Color(0xFF673AB7).toArgb(),
    Color(0xFF3F51B5).toArgb(),
    Color(0xFF2196F3).toArgb(),
    Color(0xFF00BCD4).toArgb(),
    Color(0xFF009688).toArgb(),
    Color(0xFF4FAF50).toArgb(),
    Color(0xFFFFEB3B).toArgb(),
    Color(0xFFFFC107).toArgb(),
    Color(0xFFFF9800).toArgb(),
    Color(0xFF795548).toArgb(),
    Color(0xFF607D8F).toArgb(),
    Color(0xFFFF9CA8).toArgb(),
)

/** `0` in the key-color preference means "follow the artwork / wallpaper". */
const val DynamicKeyColor = 0

/** Brand teal, used when neither artwork nor wallpaper can supply a seed. */
val DefaultKeyColor: Color = Color(0xFF009688)

/**
 * KernelSU's `amoledBackground`, adapted to this app's role usage. KernelSU
 * blackens every container too because its cards paint with `surfaceBright`;
 * here cards paint with `surfaceContainerHigh`, so those two elevated roles
 * keep their dark-scheme tone. Background and surface go pure black — the part
 * AMOLED owners actually want — while sections stay legible on top.
 */
fun ColorScheme.amoledBackground(amoled: Boolean): ColorScheme =
    if (!amoled) {
        this
    } else {
        copy(
            background = Color.Black,
            onBackground = Color.White,
            surface = Color.Black,
            onSurface = Color.White,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color.Black,
            surfaceContainer = Color.Black,
        )
    }

/**
 * The seed when no artwork is playing: Android's wallpaper primary on API 31+,
 * exactly like KernelSU's dynamic mode. Null below API 31 or when wallpaper
 * extraction fails.
 */
@Composable
fun rememberWallpaperPrimary(isDark: Boolean): Color? {
    val context = LocalContext.current
    return remember(context, isDark) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@remember null
        runCatching {
            (if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
        }.getOrNull()
    }
}

/**
 * One seed HCT through the selected [PaletteStyle] constructor at contrast 0,
 * with the effective color spec — the exact construction KernelSU uses.
 */
private fun buildScheme(
    seedColor: Color,
    isDark: Boolean,
    paletteStyle: PaletteStyle,
    colorSpec: ColorSpecVersion,
): DynamicScheme {
    val spec = colorSpec.effectiveFor(paletteStyle).toMaterialKolor()
    val seed = listOf(Hct.fromInt(seedColor.toArgb()))
    return when (paletteStyle) {
        PaletteStyle.Neutral -> SchemeNeutral(seed, isDark, 0.0, spec)
        PaletteStyle.TonalSpot -> SchemeTonalSpot(seed, isDark, 0.0, spec)
        PaletteStyle.Vibrant -> SchemeVibrant(seed, isDark, 0.0, spec)
        PaletteStyle.Expressive -> SchemeExpressive(seed, isDark, 0.0, spec)
        PaletteStyle.Rainbow -> SchemeRainbow(seed, isDark, 0.0, spec)
        PaletteStyle.FruitSalad -> SchemeFruitSalad(seed, isDark, 0.0, spec)
        PaletteStyle.Monochrome -> SchemeMonochrome(seed, isDark, 0.0, spec)
        PaletteStyle.Fidelity -> SchemeFidelity(seed, isDark, 0.0, spec)
        PaletteStyle.Content -> SchemeContent(seed, isDark, 0.0, spec)
        PaletteStyle.Cmf -> SchemeCmf(seed, isDark, 0.0, spec)
    }
}

/**
 * Builds the Material scheme exactly the way KernelSU does, then applies its
 * AMOLED surface override on top.
 */
@Composable
fun rememberMaterialColorScheme(
    seedColor: Color,
    isDark: Boolean,
    isAmoled: Boolean,
    paletteStyle: PaletteStyle,
    colorSpec: ColorSpecVersion,
): ColorScheme = remember(seedColor, isDark, isAmoled, paletteStyle, colorSpec) {
    materialColorScheme(seedColor, isDark, isAmoled, paletteStyle, colorSpec)
}

/** Pure form of [rememberMaterialColorScheme], so the mapping can be unit-tested. */
fun materialColorScheme(
    seedColor: Color,
    isDark: Boolean,
    isAmoled: Boolean,
    paletteStyle: PaletteStyle,
    colorSpec: ColorSpecVersion,
): ColorScheme {
    val scheme = buildScheme(seedColor, isDark, paletteStyle, colorSpec)
    return ColorScheme(
        primary = Color(scheme.primary),
        onPrimary = Color(scheme.onPrimary),
        primaryContainer = Color(scheme.primaryContainer),
        onPrimaryContainer = Color(scheme.onPrimaryContainer),
        inversePrimary = Color(scheme.inversePrimary),
        secondary = Color(scheme.secondary),
        onSecondary = Color(scheme.onSecondary),
        secondaryContainer = Color(scheme.secondaryContainer),
        onSecondaryContainer = Color(scheme.onSecondaryContainer),
        tertiary = Color(scheme.tertiary),
        onTertiary = Color(scheme.onTertiary),
        tertiaryContainer = Color(scheme.tertiaryContainer),
        onTertiaryContainer = Color(scheme.onTertiaryContainer),
        background = Color(scheme.background),
        onBackground = Color(scheme.onBackground),
        surface = Color(scheme.surface),
        onSurface = Color(scheme.onSurface),
        surfaceVariant = Color(scheme.surfaceVariant),
        onSurfaceVariant = Color(scheme.onSurfaceVariant),
        surfaceTint = Color(scheme.surfaceTint),
        inverseSurface = Color(scheme.inverseSurface),
        inverseOnSurface = Color(scheme.inverseOnSurface),
        error = Color(scheme.error),
        onError = Color(scheme.onError),
        errorContainer = Color(scheme.errorContainer),
        onErrorContainer = Color(scheme.onErrorContainer),
        outline = Color(scheme.outline),
        outlineVariant = Color(scheme.outlineVariant),
        scrim = Color(scheme.scrim),
        surfaceBright = Color(scheme.surfaceBright),
        surfaceDim = Color(scheme.surfaceDim),
        surfaceContainer = Color(scheme.surfaceContainer),
        surfaceContainerHigh = Color(scheme.surfaceContainerHigh),
        surfaceContainerHighest = Color(scheme.surfaceContainerHighest),
        surfaceContainerLow = Color(scheme.surfaceContainerLow),
        surfaceContainerLowest = Color(scheme.surfaceContainerLowest),
        primaryFixed = Color(scheme.primaryFixed),
        primaryFixedDim = Color(scheme.primaryFixedDim),
        onPrimaryFixed = Color(scheme.onPrimaryFixed),
        onPrimaryFixedVariant = Color(scheme.onPrimaryFixedVariant),
        secondaryFixed = Color(scheme.secondaryFixed),
        secondaryFixedDim = Color(scheme.secondaryFixedDim),
        onSecondaryFixed = Color(scheme.onSecondaryFixed),
        onSecondaryFixedVariant = Color(scheme.onSecondaryFixedVariant),
        tertiaryFixed = Color(scheme.tertiaryFixed),
        tertiaryFixedDim = Color(scheme.tertiaryFixedDim),
        onTertiaryFixed = Color(scheme.onTertiaryFixed),
        onTertiaryFixedVariant = Color(scheme.onTertiaryFixedVariant),
    ).amoledBackground(isAmoled && isDark)
}

/**
 * KernelSU's `ColorScheme.animateAsState`: every active role is spring-driven,
 * so switching albums retargets mid-flight instead of snapping through a fixed
 * tween. Covers the full role set so no container or outline jumps on frame 1.
 */
@Composable
fun ColorScheme.animateAsState(): ColorScheme {
    val spec = spring<Color>()
    @Composable
    fun animate(color: Color): Color =
        animateColorAsState(targetValue = color, animationSpec = spec, label = "theme_color").value

    return copy(
        primary = animate(primary),
        onPrimary = animate(onPrimary),
        primaryContainer = animate(primaryContainer),
        onPrimaryContainer = animate(onPrimaryContainer),
        inversePrimary = animate(inversePrimary),
        secondary = animate(secondary),
        onSecondary = animate(onSecondary),
        secondaryContainer = animate(secondaryContainer),
        onSecondaryContainer = animate(onSecondaryContainer),
        tertiary = animate(tertiary),
        onTertiary = animate(onTertiary),
        tertiaryContainer = animate(tertiaryContainer),
        onTertiaryContainer = animate(onTertiaryContainer),
        background = animate(background),
        onBackground = animate(onBackground),
        surface = animate(surface),
        onSurface = animate(onSurface),
        surfaceVariant = animate(surfaceVariant),
        onSurfaceVariant = animate(onSurfaceVariant),
        surfaceTint = animate(surfaceTint),
        inverseSurface = animate(inverseSurface),
        inverseOnSurface = animate(inverseOnSurface),
        error = animate(error),
        onError = animate(onError),
        errorContainer = animate(errorContainer),
        onErrorContainer = animate(onErrorContainer),
        outline = animate(outline),
        outlineVariant = animate(outlineVariant),
        scrim = animate(scrim),
        surfaceBright = animate(surfaceBright),
        surfaceDim = animate(surfaceDim),
        surfaceContainer = animate(surfaceContainer),
        surfaceContainerHigh = animate(surfaceContainerHigh),
        surfaceContainerHighest = animate(surfaceContainerHighest),
        surfaceContainerLow = animate(surfaceContainerLow),
        surfaceContainerLowest = animate(surfaceContainerLowest),
        primaryFixed = animate(primaryFixed),
        primaryFixedDim = animate(primaryFixedDim),
        onPrimaryFixed = animate(onPrimaryFixed),
        onPrimaryFixedVariant = animate(onPrimaryFixedVariant),
        secondaryFixed = animate(secondaryFixed),
        secondaryFixedDim = animate(secondaryFixedDim),
        onSecondaryFixed = animate(onSecondaryFixed),
        onSecondaryFixedVariant = animate(onSecondaryFixedVariant),
        tertiaryFixed = animate(tertiaryFixed),
        tertiaryFixedDim = animate(tertiaryFixedDim),
        onTertiaryFixed = animate(onTertiaryFixed),
        onTertiaryFixedVariant = animate(onTertiaryFixedVariant),
    )
}
/**
 * The four roles the key-color swatch paints with. Generating a full
 * [ColorScheme] per swatch would compute fifty roles for a 72 dp tile, so the
 * preview reads only what it draws.
 */
data class PalettePreview(
    val surfaceContainer: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val tertiaryContainer: Color,
)

@Composable
fun rememberPalettePreview(
    seedColor: Color,
    isDark: Boolean,
    paletteStyle: PaletteStyle,
    colorSpec: ColorSpecVersion,
): PalettePreview = remember(seedColor, isDark, paletteStyle, colorSpec) {
    palettePreview(seedColor, isDark, paletteStyle, colorSpec)
}

/** Pure form of [rememberPalettePreview]. */
fun palettePreview(
    seedColor: Color,
    isDark: Boolean,
    paletteStyle: PaletteStyle,
    colorSpec: ColorSpecVersion,
): PalettePreview {
    val scheme = buildScheme(seedColor, isDark, paletteStyle, colorSpec)
    return PalettePreview(
        surfaceContainer = Color(scheme.surfaceContainer),
        primary = Color(scheme.primary),
        onPrimary = Color(scheme.onPrimary),
        primaryContainer = Color(scheme.primaryContainer),
        tertiaryContainer = Color(scheme.tertiaryContainer),
    )
}
