package dev.hien.bitstream.ui.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import dev.hien.bitstream.core.designsystem.BitstreamTheme
import dev.hien.bitstream.core.designsystem.ColorSpecVersion
import dev.hien.bitstream.core.designsystem.DynamicKeyColor
import dev.hien.bitstream.core.designsystem.PaletteStyle
import dev.hien.bitstream.core.designsystem.ThemeMode
import dev.hien.bitstream.core.playback.usb.DacState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the Settings appearance page so the theme controls (theme mode,
 * palette style, color spec, key-color swatches) are reviewable as an image and
 * cannot silently fail to compose.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsSnapshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun snapshot(name: String, mode: ThemeMode, state: SettingsUiState = defaultState()) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            BitstreamTheme(
                themeMode = mode,
                paletteStyle = state.paletteStyle,
                colorSpec = state.colorSpec,
                keyColor = state.keyColor,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SettingsPreview(state)
                }
            }
        }
        compose.onRoot().captureRoboImage("src/test/snapshots/$name.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h2400dp-xhdpi")
    fun settingsAppearanceLight() = snapshot(
        name = "settings_appearance_light",
        mode = ThemeMode.LIGHT,
        state = defaultState().copy(theme = ThemeMode.LIGHT),
    )

    @Test
    @Config(qualifiers = "w412dp-h2400dp-xhdpi")
    fun settingsAppearanceAmoled() = snapshot(
        name = "settings_appearance_amoled",
        mode = ThemeMode.AMOLED,
        state = defaultState().copy(theme = ThemeMode.AMOLED),
    )

    @Test
    @Config(qualifiers = "w412dp-h2400dp-xhdpi")
    fun settingsAppearanceFixedKeyColor() = snapshot(
        name = "settings_appearance_fixed_key_color",
        mode = ThemeMode.DARK,
        state = defaultState().copy(
            theme = ThemeMode.DARK,
            paletteStyle = PaletteStyle.Expressive,
            colorSpec = ColorSpecVersion.SPEC_2021,
            keyColor = 0xFF9C27B0.toInt(),
        ),
    )
}

private fun defaultState() = SettingsUiState(
    folders = listOf(ScanFolderItem("content://tree/music", "Music", 0L)),
    softwareVolume = false,
    gapless = true,
    theme = ThemeMode.SYSTEM,
    dynamicColor = true,
    paletteStyle = PaletteStyle.TonalSpot,
    colorSpec = ColorSpecVersion.SPEC_2025,
    keyColor = DynamicKeyColor,
)

@Composable
private fun SettingsPreview(state: SettingsUiState) {
    SettingsScreen(
        state = state,
        dacState = DacState.NoDevice,
        onAddFolder = {},
        onRemoveFolder = {},
        onRescan = {},
        onSoftwareVolumeChange = {},
        onGaplessChange = {},
        onThemeChange = {},
        onDynamicColorChange = {},
        onPaletteStyleChange = {},
        onColorSpecChange = {},
        onKeyColorChange = {},
        onUsbDiagnostics = {},
    )
}