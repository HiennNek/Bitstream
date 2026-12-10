package dev.hien.bitstream.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test
    fun `system follows the platform setting`() {
        assertTrue(ThemeMode.SYSTEM.resolvedIsDark(systemIsDark = true))
        assertFalse(ThemeMode.SYSTEM.resolvedIsDark(systemIsDark = false))
    }

    @Test
    fun `light and dark override the platform setting`() {
        assertFalse(ThemeMode.LIGHT.resolvedIsDark(systemIsDark = true))
        assertTrue(ThemeMode.DARK.resolvedIsDark(systemIsDark = false))
    }

    @Test
    fun `amoled is a dark mode`() {
        assertTrue(ThemeMode.AMOLED.resolvedIsDark(systemIsDark = false))
        assertTrue(ThemeMode.AMOLED.isDark)
        assertTrue(ThemeMode.AMOLED.isAmoled)
        assertFalse(ThemeMode.DARK.isAmoled)
        assertFalse(ThemeMode.SYSTEM.isDark)
    }
}

class ColorSpecVersionTest {
    @Test
    fun `spec 2025 only applies to the styles that define it`() {
        for (style in PaletteStyle.entries) {
            val effective = ColorSpecVersion.SPEC_2025.effectiveFor(style)
            if (style.supportsSpec2025) {
                assertEquals(style.name, ColorSpecVersion.SPEC_2025, effective)
            } else if (style == PaletteStyle.Cmf) {
                assertEquals(ColorSpecVersion.SPEC_2026, effective)
            } else {
                assertEquals(style.name, ColorSpecVersion.SPEC_2021, effective)
            }
        }
    }

    @Test
    fun `cmf always renders through spec 2026`() {
        for (spec in ColorSpecVersion.entries) {
            assertEquals(
                ColorSpecVersion.SPEC_2026,
                spec.effectiveFor(PaletteStyle.Cmf),
            )
        }
    }

    @Test
    fun `spec 2026 outside cmf falls back to 2021`() {
        assertEquals(
            ColorSpecVersion.SPEC_2021,
            ColorSpecVersion.SPEC_2026.effectiveFor(PaletteStyle.TonalSpot),
        )
    }

    @Test
    fun `spec 2021 and 2025 pass through untouched`() {
        assertEquals(
            ColorSpecVersion.SPEC_2021,
            ColorSpecVersion.SPEC_2021.effectiveFor(PaletteStyle.TonalSpot),
        )
        assertEquals(
            ColorSpecVersion.SPEC_2025,
            ColorSpecVersion.SPEC_2025.effectiveFor(PaletteStyle.Vibrant),
        )
    }
}

class MaterialColorSchemeTest {
    private val seed = Color(0xFF009688)

    private fun scheme(
        isDark: Boolean = false,
        isAmoled: Boolean = false,
        style: PaletteStyle = PaletteStyle.TonalSpot,
        spec: ColorSpecVersion = ColorSpecVersion.SPEC_2025,
    ) = materialColorScheme(seed, isDark, isAmoled, style, spec)

    @Test
    fun `tonal spot produces a tinted scheme from the seed`() {
        val light = scheme()
        assertTrue(light.primary != light.surface)
        assertTrue(light.surface.luminance() > 0.7f)
        assertTrue(light.onSurface.luminance() < 0.2f)
    }

    @Test
    fun `dark scheme inverts surface and content tones`() {
        val dark = scheme(isDark = true)
        assertTrue(dark.surface.luminance() < 0.1f)
        assertTrue(dark.onSurface.luminance() > 0.7f)
    }

    @Test
    fun `spec 2025 and spec 2021 map tonal spot differently`() {
        assertNotEquals(
            scheme(spec = ColorSpecVersion.SPEC_2025).surfaceContainerHigh,
            scheme(spec = ColorSpecVersion.SPEC_2021).surfaceContainerHigh,
        )
    }

    @Test
    fun `amoled blackens the window surfaces`() {
        val amoled = scheme(isDark = true, isAmoled = true)
        val surfaces = listOf(
            amoled.background,
            amoled.surface,
            amoled.surfaceDim,
            amoled.surfaceContainerLowest,
            amoled.surfaceContainerLow,
            amoled.surfaceContainer,
        )
        assertTrue(surfaces.all { it == Color.Black })
        assertEquals(Color.White, amoled.onSurface)
    }

    @Test
    fun `amoled keeps elevated containers legible on black`() {
        val amoled = scheme(isDark = true, isAmoled = true)
        val dark = scheme(isDark = true)
        // Cards/chips paint with these roles, so they must not vanish into the
        // black background.
        assertEquals(dark.surfaceContainerHigh, amoled.surfaceContainerHigh)
        assertEquals(dark.surfaceContainerHighest, amoled.surfaceContainerHighest)
        assertTrue(amoled.surfaceContainerHigh != Color.Black)
    }

    @Test
    fun `amoled flag is a no-op for light schemes`() {
        // ColorScheme is not a data class, so compare the roles that would move.
        val light = scheme()
        val lightAmoled = scheme(isAmoled = true)
        assertEquals(light.surface, lightAmoled.surface)
        assertEquals(light.surfaceContainer, lightAmoled.surfaceContainer)
        assertEquals(light.onSurface, lightAmoled.onSurface)
    }

    @Test
    fun `amoledBackground leaves a scheme untouched when off`() {
        val base = lightColorScheme()
        assertEquals(base, base.amoledBackground(false))
        val blacked = darkColorScheme().amoledBackground(true)
        assertEquals(Color.Black, blacked.surfaceContainer)
        assertEquals(Color.Black, blacked.background)
        assertEquals(darkColorScheme().surfaceContainerHigh, blacked.surfaceContainerHigh)
    }

    @Test
    fun `every palette style resolves to a complete scheme`() {
        for (style in PaletteStyle.entries) {
            val resolved = scheme(style = style)
            assertTrue(style.name, resolved.primary != Color.Unspecified)
            assertTrue(style.name, resolved.surfaceContainer != Color.Unspecified)
        }
    }

    @Test
    fun `preview reads the same roles as the full scheme`() {
        val preview = palettePreview(seed, isDark = false, PaletteStyle.TonalSpot, ColorSpecVersion.SPEC_2025)
        val full = scheme()
        assertEquals(full.surfaceContainer, preview.surfaceContainer)
        assertEquals(full.primary, preview.primary)
        assertEquals(full.onPrimary, preview.onPrimary)
        assertEquals(full.primaryContainer, preview.primaryContainer)
        assertEquals(full.tertiaryContainer, preview.tertiaryContainer)
    }

    @Test
    fun `key color options are opaque and distinct`() {
        assertEquals(15, keyColorOptions.size)
        assertEquals(keyColorOptions.size, keyColorOptions.toSet().size)
        assertTrue(keyColorOptions.all { (it ushr 24) and 0xFF == 0xFF })
        assertEquals(0, DynamicKeyColor)
    }
}

/** Relative luminance of an sRGB color, 0..1. */
private fun Color.luminance(): Float {
    fun channel(component: Float): Float =
        if (component <= 0.04045f) component / 12.92f else
            Math.pow(((component + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    return 0.2126f * channel(red) + 0.7152f * channel(green) + 0.0722f * channel(blue)
}