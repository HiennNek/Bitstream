package dev.hien.bitstream.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import dev.hien.bitstream.core.data.db.ScanFolderDao
import dev.hien.bitstream.core.data.db.ScanFolderEntity
import dev.hien.bitstream.core.data.library.ScanWorker
import dev.hien.bitstream.core.designsystem.ColorSpecVersion
import dev.hien.bitstream.core.designsystem.DynamicKeyColor
import dev.hien.bitstream.core.designsystem.PaletteStyle
import dev.hien.bitstream.core.designsystem.ThemeMode
import dev.hien.bitstream.core.playback.engine.PlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class ScanFolderItem(
    val treeUri: String,
    val displayName: String,
    val lastScan: Long = 0L,
)

data class SettingsUiState(
    val folders: List<ScanFolderItem> = emptyList(),
    val softwareVolume: Boolean = false,
    val gapless: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    val colorSpec: ColorSpecVersion = ColorSpecVersion.SPEC_2025,
    val keyColor: Int = DynamicKeyColor,
)

private data class Appearance(
    val theme: ThemeMode,
    val dynamicColor: Boolean,
    val paletteStyle: PaletteStyle,
    val colorSpec: ColorSpecVersion,
    val keyColor: Int,
)

private data class LibrarySettings(
    val folders: List<ScanFolderItem>,
    val softwareVolume: Boolean,
    val gapless: Boolean,
)

interface SettingsStore {
    val folders: StateFlow<List<ScanFolderItem>>
    val softwareVolumeFlow: StateFlow<Boolean>
    val gaplessFlow: StateFlow<Boolean>
    val themeFlow: StateFlow<ThemeMode>
    val dynamicColorFlow: StateFlow<Boolean>
    val paletteStyleFlow: StateFlow<PaletteStyle>
    val colorSpecFlow: StateFlow<ColorSpecVersion>
    val keyColorFlow: StateFlow<Int>

    suspend fun addFolder(uri: String, displayName: String = defaultDisplayName(uri))

    suspend fun removeFolder(uri: String)

    fun rescan()

    fun setSoftwareVolume(on: Boolean)

    fun setGapless(on: Boolean)

    fun setTheme(theme: ThemeMode)

    fun setDynamicColor(enabled: Boolean)

    fun setPaletteStyle(style: PaletteStyle)

    fun setColorSpec(spec: ColorSpecVersion)

    /** [DynamicKeyColor] restores the artwork/wallpaper seed. */
    fun setKeyColor(argb: Int)
}

class AndroidSettingsStore(
    private val context: Context,
    private val scanFolderDao: ScanFolderDao,
    private val playbackController: PlaybackController,
    private val scope: CoroutineScope,
) : SettingsStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _folders = MutableStateFlow<List<ScanFolderItem>>(emptyList())
    override val folders: StateFlow<List<ScanFolderItem>> = _folders.asStateFlow()

    private val _softwareVolumeFlow = MutableStateFlow(
        prefs.getBoolean(KEY_SOFTWARE_VOLUME, false),
    )
    override val softwareVolumeFlow: StateFlow<Boolean> = _softwareVolumeFlow.asStateFlow()

    private val _gaplessFlow = MutableStateFlow(
        prefs.getBoolean(KEY_GAPLESS, true),
    )
    override val gaplessFlow: StateFlow<Boolean> = _gaplessFlow.asStateFlow()

    private val _themeFlow = MutableStateFlow(
        runCatching {
            ThemeMode.valueOf(
                prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name,
            )
        }.getOrDefault(ThemeMode.SYSTEM),
    )
    override val themeFlow: StateFlow<ThemeMode> = _themeFlow.asStateFlow()

    private val _dynamicColorFlow = MutableStateFlow(
        prefs.getBoolean(KEY_DYNAMIC_COLOR, true),
    )
    override val dynamicColorFlow: StateFlow<Boolean> = _dynamicColorFlow.asStateFlow()

    private val _paletteStyleFlow = MutableStateFlow(
        runCatching {
            PaletteStyle.valueOf(
                prefs.getString(KEY_PALETTE_STYLE, PaletteStyle.TonalSpot.name)
                    ?: PaletteStyle.TonalSpot.name,
            )
        }.getOrDefault(PaletteStyle.TonalSpot),
    )
    override val paletteStyleFlow: StateFlow<PaletteStyle> = _paletteStyleFlow.asStateFlow()

    private val _colorSpecFlow = MutableStateFlow(
        runCatching {
            ColorSpecVersion.valueOf(
                prefs.getString(KEY_COLOR_SPEC, ColorSpecVersion.SPEC_2025.name)
                    ?: ColorSpecVersion.SPEC_2025.name,
            )
        }.getOrDefault(ColorSpecVersion.SPEC_2025),
    )
    override val colorSpecFlow: StateFlow<ColorSpecVersion> = _colorSpecFlow.asStateFlow()

    private val _keyColorFlow = MutableStateFlow(prefs.getInt(KEY_KEY_COLOR, DynamicKeyColor))
    override val keyColorFlow: StateFlow<Int> = _keyColorFlow.asStateFlow()

    init {
        if (_softwareVolumeFlow.value) {
            playbackController.setSoftwareVolume(true)
        }
        playbackController.setGapless(_gaplessFlow.value)
        scope.launch {
            scanFolderDao.observeFolders().collect { entities ->
                _folders.value = entities.map { entity ->
                    ScanFolderItem(
                        treeUri = entity.treeUri,
                        displayName = entity.displayName,
                        lastScan = entity.lastScan,
                    )
                }
            }
        }
    }

    override suspend fun addFolder(uri: String, displayName: String) {
        scanFolderDao.upsert(
            ScanFolderEntity(
                treeUri = uri,
                displayName = displayName,
                lastScan = 0L,
            ),
        )
        ScanWorker.enqueue(context, uri)
    }

    override suspend fun removeFolder(uri: String) {
        scanFolderDao.delete(uri)
        ScanWorker.enqueue(context)
    }

    override fun rescan() {
        ScanWorker.enqueue(context)
    }

    override fun setSoftwareVolume(on: Boolean) {
        prefs.edit().putBoolean(KEY_SOFTWARE_VOLUME, on).apply()
        _softwareVolumeFlow.value = on
        playbackController.setSoftwareVolume(on)
    }

    override fun setGapless(on: Boolean) {
        prefs.edit().putBoolean(KEY_GAPLESS, on).apply()
        _gaplessFlow.value = on
        playbackController.setGapless(on)
    }

    override fun setTheme(theme: ThemeMode) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
        _themeFlow.value = theme
    }

    override fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _dynamicColorFlow.value = enabled
    }

    override fun setPaletteStyle(style: PaletteStyle) {
        prefs.edit().putString(KEY_PALETTE_STYLE, style.name).apply()
        _paletteStyleFlow.value = style
    }

    override fun setColorSpec(spec: ColorSpecVersion) {
        prefs.edit().putString(KEY_COLOR_SPEC, spec.name).apply()
        _colorSpecFlow.value = spec
    }

    override fun setKeyColor(argb: Int) {
        prefs.edit().putInt(KEY_KEY_COLOR, argb).apply()
        _keyColorFlow.value = argb
    }

    private companion object {
        const val PREFS_NAME = "bitstream_settings"
        const val KEY_SOFTWARE_VOLUME = "software_volume"
        const val KEY_GAPLESS = "gapless"
        const val KEY_THEME = "theme"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_PALETTE_STYLE = "palette_style"
        const val KEY_COLOR_SPEC = "color_spec"
        const val KEY_KEY_COLOR = "key_color"
    }
}

class SettingsViewModel(
    private val store: SettingsStore,
) : ViewModel() {
    private val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private val _state = MutableStateFlow(
        SettingsUiState(
            folders = store.folders.value,
            softwareVolume = store.softwareVolumeFlow.value,
            gapless = store.gaplessFlow.value,
            theme = store.themeFlow.value,
            dynamicColor = store.dynamicColorFlow.value,
            paletteStyle = store.paletteStyleFlow.value,
            colorSpec = store.colorSpecFlow.value,
            keyColor = store.keyColorFlow.value,
        ),
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        vmScope.launch {
            val appearance = combine(
                store.themeFlow,
                store.dynamicColorFlow,
                store.paletteStyleFlow,
                store.colorSpecFlow,
                store.keyColorFlow,
            ) { theme, dynamicColor, paletteStyle, colorSpec, keyColor ->
                Appearance(theme, dynamicColor, paletteStyle, colorSpec, keyColor)
            }
            val library = combine(
                store.folders,
                store.softwareVolumeFlow,
                store.gaplessFlow,
            ) { folders, softwareVolume, gapless ->
                LibrarySettings(folders, softwareVolume, gapless)
            }
            combine(appearance, library) { look, lib ->
                SettingsUiState(
                    folders = lib.folders,
                    softwareVolume = lib.softwareVolume,
                    gapless = lib.gapless,
                    theme = look.theme,
                    dynamicColor = look.dynamicColor,
                    paletteStyle = look.paletteStyle,
                    colorSpec = look.colorSpec,
                    keyColor = look.keyColor,
                )
            }.collect { next ->
                _state.value = next
            }
        }
    }

    fun addFolder(uri: String, displayName: String = defaultDisplayName(uri)) {
        vmScope.launch {
            store.addFolder(uri, displayName)
        }
    }

    fun removeFolder(uri: String) {
        vmScope.launch {
            store.removeFolder(uri)
        }
    }

    fun rescan() {
        store.rescan()
    }

    fun setSoftwareVolume(on: Boolean) {
        store.setSoftwareVolume(on)
    }

    fun setGapless(on: Boolean) {
        store.setGapless(on)
    }

    fun setTheme(theme: ThemeMode) {
        store.setTheme(theme)
    }

    fun setDynamicColor(enabled: Boolean) {
        store.setDynamicColor(enabled)
    }

    fun setPaletteStyle(style: PaletteStyle) {
        store.setPaletteStyle(style)
    }

    fun setColorSpec(spec: ColorSpecVersion) {
        store.setColorSpec(spec)
    }

    fun setKeyColor(argb: Int) {
        store.setKeyColor(argb)
    }

    override fun onCleared() {
        vmScope.cancel()
        super.onCleared()
    }
}

private fun defaultDisplayName(uri: String): String =
    runCatching { Uri.parse(uri).lastPathSegment }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: uri.substringAfterLast('/').ifBlank { "Music" }