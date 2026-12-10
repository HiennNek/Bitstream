package dev.hien.bitstream.ui.settings

import dev.hien.bitstream.core.designsystem.ColorSpecVersion
import dev.hien.bitstream.core.designsystem.DynamicKeyColor
import dev.hien.bitstream.core.designsystem.PaletteStyle
import dev.hien.bitstream.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelTest {
    @Test
    fun `software volume defaults off and persists`() = runTest {
        val store = FakeSettingsStore()
        val vm = SettingsViewModel(store)
        assertFalse(vm.state.first().softwareVolume)
        vm.setSoftwareVolume(true)
        assertTrue(store.softwareVolume)
        assertTrue(vm.state.first().softwareVolume)
    }

    @Test
    fun `addFolder removeFolder and rescan update folders and trigger scan`() = runTest {
        val store = FakeSettingsStore()
        val vm = SettingsViewModel(store)
        vm.addFolder("content://tree/music", "Music")
        assertEquals(listOf("content://tree/music"), vm.state.first().folders.map { it.treeUri })
        vm.rescan()
        assertEquals(1, store.rescanCount)
        vm.removeFolder("content://tree/music")
        assertTrue(vm.state.first().folders.isEmpty())
    }

    @Test
    fun `setTheme and setDynamicColor update preferences`() = runTest {
        val store = FakeSettingsStore()
        val vm = SettingsViewModel(store)
        vm.setTheme(ThemeMode.DARK)
        vm.setDynamicColor(false)
        assertEquals(ThemeMode.DARK, vm.state.first().theme)
        assertFalse(vm.state.first().dynamicColor)
    }

    @Test
    fun `appearance defaults to TonalSpot SPEC 2025 with a dynamic seed`() = runTest {
        val state = SettingsViewModel(FakeSettingsStore()).state.first()
        assertEquals(PaletteStyle.TonalSpot, state.paletteStyle)
        assertEquals(ColorSpecVersion.SPEC_2025, state.colorSpec)
        assertEquals(DynamicKeyColor, state.keyColor)
    }

    @Test
    fun `palette style color spec and key color update the state`() = runTest {
        val store = FakeSettingsStore()
        val vm = SettingsViewModel(store)
        vm.setPaletteStyle(PaletteStyle.Vibrant)
        vm.setColorSpec(ColorSpecVersion.SPEC_2021)
        vm.setKeyColor(0xFF009688.toInt())
        val state = vm.state.first()
        assertEquals(PaletteStyle.Vibrant, state.paletteStyle)
        assertEquals(ColorSpecVersion.SPEC_2021, state.colorSpec)
        assertEquals(0xFF009688.toInt(), state.keyColor)
    }

    @Test
    fun `buildDiagnosticsSummary reports live ring fill and native error code`() {
        val summary = buildDiagnosticsSummary(
            dacState = dev.hien.bitstream.core.playback.usb.DacState.NoDevice,
            playbackState = dev.hien.bitstream.core.model.PlaybackState(),
            ringFillPercent = 42,
            lastNativeError = -6,
        )
        assertEquals("42%", summary.ringFill)
        assertTrue(summary.libusbErrors.contains("-6"))
    }
}

private class FakeSettingsStore : SettingsStore {
    var softwareVolume: Boolean = false
        private set
    var rescanCount: Int = 0
        private set

    private val _folders = MutableStateFlow<List<ScanFolderItem>>(emptyList())
    override val folders: StateFlow<List<ScanFolderItem>> = _folders.asStateFlow()

    private val _softwareVolumeFlow = MutableStateFlow(false)
    override val softwareVolumeFlow: StateFlow<Boolean> = _softwareVolumeFlow.asStateFlow()

    private val _gaplessFlow = MutableStateFlow(true)
    override val gaplessFlow: StateFlow<Boolean> = _gaplessFlow.asStateFlow()

    private val _themeFlow = MutableStateFlow(ThemeMode.SYSTEM)
    override val themeFlow: StateFlow<ThemeMode> = _themeFlow.asStateFlow()

    private val _dynamicColorFlow = MutableStateFlow(true)
    override val dynamicColorFlow: StateFlow<Boolean> = _dynamicColorFlow.asStateFlow()

    private val _paletteStyleFlow = MutableStateFlow(PaletteStyle.TonalSpot)
    override val paletteStyleFlow: StateFlow<PaletteStyle> = _paletteStyleFlow.asStateFlow()

    private val _colorSpecFlow = MutableStateFlow(ColorSpecVersion.SPEC_2025)
    override val colorSpecFlow: StateFlow<ColorSpecVersion> = _colorSpecFlow.asStateFlow()

    private val _keyColorFlow = MutableStateFlow(DynamicKeyColor)
    override val keyColorFlow: StateFlow<Int> = _keyColorFlow.asStateFlow()

    override suspend fun addFolder(uri: String, displayName: String) {
        _folders.value = _folders.value + ScanFolderItem(uri, displayName, 0L)
    }

    override suspend fun removeFolder(uri: String) {
        _folders.value = _folders.value.filterNot { it.treeUri == uri }
    }

    override fun rescan() {
        rescanCount += 1
    }

    override fun setSoftwareVolume(on: Boolean) {
        softwareVolume = on
        _softwareVolumeFlow.value = on
    }

    override fun setGapless(on: Boolean) {
        _gaplessFlow.value = on
    }

    override fun setTheme(theme: ThemeMode) {
        _themeFlow.value = theme
    }

    override fun setDynamicColor(enabled: Boolean) {
        _dynamicColorFlow.value = enabled
    }

    override fun setPaletteStyle(style: PaletteStyle) {
        _paletteStyleFlow.value = style
    }

    override fun setColorSpec(spec: ColorSpecVersion) {
        _colorSpecFlow.value = spec
    }

    override fun setKeyColor(argb: Int) {
        _keyColorFlow.value = argb
    }
}
