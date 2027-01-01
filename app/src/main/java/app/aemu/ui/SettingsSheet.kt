/* Modified for AEmulator Plus, 2026-12-05: emulated Bluetooth toggle.
 * Modified for AEmulator Sunset, 2026-10-03: VM export, motion and host resolution.
 * Modified for AEmulator Super Plus, 2026-10-11: fake SIM card section, Wi-Fi signal and neighbours.
 * Modified for AEmulator Plus, 2026-10-28: Android 14+ watchdog toggle.
 * Modified for AEmulator Plus, 2026-11-02: Wi-Fi is offered for Android 8 - 17 (engine of the running VM, not the stored one).
 * GPL-3.0; upstream attribution retained in NOTICE.md. */
package app.aemu.ui

import app.aemu.core.userMessage
import app.aemu.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.aemu.core.CdmaMode
import app.aemu.core.CpuInfo
import app.aemu.core.AvbState
import app.aemu.core.Engine
import app.aemu.core.GuestImage
import app.aemu.core.SelinuxMode
import app.aemu.core.GyroLock
import app.aemu.core.MemoryMode
import app.aemu.core.NavButton
import app.aemu.core.NetworkType
import app.aemu.core.PerfItem
import app.aemu.core.PerfMode
import app.aemu.core.RamChoice
import app.aemu.core.RamType
import app.aemu.core.VulkanBridge
import app.aemu.core.SdBrand
import app.aemu.core.SdCardSpoof
import app.aemu.core.SdKind
import app.aemu.core.SdSource
import app.aemu.core.StorageSpoof
import app.aemu.core.StorageType
import app.aemu.core.SocProfiles
import app.aemu.core.SocSpec
import app.aemu.core.SocIsa
import app.aemu.core.X86Cpu
import kotlin.math.roundToInt
import app.aemu.core.VmPaths
import app.aemu.core.VmSettings
import app.aemu.core.VmThemes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.aemu.core.WifiNetworkDef
import app.aemu.core.WifiBand
import app.aemu.core.WifiSecurity
import app.aemu.core.WifiStandard
import app.aemu.core.WifiEmu
import app.aemu.core.VmStorageLease
import app.aemu.core.VmDataReset
import app.aemu.core.ImageStore
import app.aemu.core.RefreshRate
import app.aemu.core.ResolutionPreset
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// "The skin's resolution" first, then the fixed sizes and Host (see ResolutionPreset)
private val RESOLUTIONS = listOf(ResolutionPreset.SKIN) + ResolutionPreset.entries

// Modified for AEmulator Plus (2026-11-04): automatic, the presets, host / max, then "custom" (a box for an MB amount).
// RAM_CUSTOM only marks the last slider position; it is never stored.
private const val RAM_CUSTOM = -2
private val RAM_STEPS = listOf(RamChoice.AUTO) + RamChoice.PRESETS_MB + RamChoice.HOST + RAM_CUSTOM

// Added for AEmulator Plus (2026-11-20): the refresh rate slider is the same shape: the presets, host, then "custom" (a box for a Hz amount).
private const val HZ_CUSTOM = -2
private val HZ_STEPS = RefreshRate.PRESETS_HZ + RefreshRate.HOST + HZ_CUSTOM

private fun ramText(mb: Int): String =
    if (mb < 1024) "$mb MB"
    else if (mb % 1024 == 0) "${mb / 1024} GB"
    else String.format(java.util.Locale.ROOT, "%.1f GB", mb / 1024.0) + " (" + mb + " MB)"

private enum class SettingsCategory(val titleRes: Int) {
    ALL(R.string.vs_sec_all),
    SCREEN(R.string.vs_screen),
    EMULATION(R.string.vs_sec_emulation),
    MEMORY(R.string.vs_sec_memory),
    OS_BEHAVIOR(R.string.vs_sec_os_behavior),
    HARDWARE(R.string.vs_sec_hardware),
    OS_IMAGE(R.string.vs_sec_os_image),
    INPUT(R.string.vs_sec_input),
    DEBUG(R.string.vs_sec_debug),
}

@Composable
private fun CategoryCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

private data class SettingEntry(
    val key: String,
    val content: @Composable () -> Unit,
)

@Composable
private fun VmSettingsSearchBar(
    query: String,
    enabled: Boolean,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        enabled = enabled,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.vs_search_hint)) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            IconButton(
                enabled = enabled,
                onClick = { if (query.isNotEmpty()) onQueryChange("") else onClose() },
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(if (query.isNotEmpty()) R.string.vs_search_clear else R.string.vs_search_close),
                )
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
    )
}

@Composable
private fun SearchEmptyState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.vs_search_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SettingsSheet(img: GuestImage, onDismiss: () -> Unit, onSave: (VmSettings, String) -> Unit) {
    if (app.aemu.core.WindowsPhone.isMachine(img)) {
        app.aemu.wp8.Wp8Settings(img.id, onDismiss)
        return
    }
    var s by remember { mutableStateOf(img.settings) }
    var name by remember { mutableStateOf(img.name) }
    var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }
    var searching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isExpanded by remember { mutableStateOf(false) }
    var widthFraction by remember { mutableFloatStateOf(0.92f) }
    var heightFraction by remember { mutableFloatStateOf(0.88f) }
    var gridColumns by remember { mutableIntStateOf(0) }
    val ctx = LocalContext.current
    val guestRoot = remember(img.id) { app.aemu.core.VmPaths(ctx, img.id).root }
    val firmwareDensity = remember(img.id) { ResolutionPreset.buildPropDensity(guestRoot) }
    val guestKernelDate = remember(img.id) { VmSettings.guestBuildDate(guestRoot) }
    val isSamsung = remember(img.id) { app.aemu.core.CscImport.isSamsung(guestRoot) }
    val tango = remember(img.id) { SocProfiles.isTangoTree(guestRoot, img.model, img.name) }
    val hostScreen = remember(ctx) {
        val point = android.graphics.Point()
        val wm = ctx.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
        wm.defaultDisplay.getRealSize(point)
        val (hostWidth, hostHeight) = app.aemu.core.DisplayGeometry.natural(point.x, point.y, wm.defaultDisplay.rotation)
        Triple(hostWidth, hostHeight, ctx.resources.displayMetrics.densityDpi)
    }
    fun followingHost(value: VmSettings): VmSettings {
        val (hw, hh) = app.aemu.core.DisplayGeometry.hostGuestSize(hostScreen.first, hostScreen.second)
        return value.copy(width = hw, height = hh, density = hostScreen.third)
    }
    val fixed2x = s.legacyEngine && img.api < 14
    LaunchedEffect(img.id, s.hostResolution, fixed2x) { if (!fixed2x && s.hostResolution) s = followingHost(s) }
    LaunchedEffect(img.id, s.skinResolution, s.skinId, fixed2x) {
        if (!fixed2x && s.skinResolution && !s.hostResolution) s = VmThemes.withSkinResolution(ctx, s, firmwareDensity)
    }
    val currentImg = img.copy(settings = s)
    val effectiveEngine = currentImg.effective().engine
    val wifiOffered = WifiEmu.offered(currentImg)
    val fwLteOnCdma = remember(img.id) { CdmaMode.supported(img.api) && CdmaMode.firmwareLteOnCdma(app.aemu.core.VmPaths(ctx, img.id)) }
    val cdmaOn = CdmaMode.supported(img.api) && (s.cdma ?: fwLteOnCdma)
    val scope = rememberCoroutineScope()
    val storagePermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    var resetConfirm by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var resetMessage by remember { mutableStateOf<String?>(null) }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val searchTerms = remember(searchQuery) { VmSettingsSearch.terms(searchQuery) }
    val searchActive = searchTerms.isNotEmpty()
    val nonAllCategories = remember { SettingsCategory.entries.filter { it != SettingsCategory.ALL } }

    LaunchedEffect(selectedCategory, searchQuery) {
        scrollState.scrollTo(0)
    }

    val wifiOk = !(s.wifi && wifiOffered) || (WifiEmu.cleanSsid(s.wifiSsid, img.api).isNotEmpty() && WifiEmu.mainValid(s) && WifiEmu.extrasValid(s, img.api))

    @Composable
    fun collectCategoryEntries(category: SettingsCategory): List<SettingEntry> {
        val categoryTitle = stringResource(category.titleRes)
        val entries = mutableListOf<SettingEntry>()

        fun add(key: String, vararg texts: String?, content: @Composable () -> Unit) {
            if (searchTerms.isEmpty() || VmSettingsSearch.matches(searchTerms, categoryTitle, *texts)) {
                entries += SettingEntry(key, content)
            }
        }

        @Composable
        fun addToggle(
            key: String,
            titleRes: Int,
            subRes: Int,
            checked: Boolean,
            extraKeywords: String? = null,
            onCheckedChange: (Boolean) -> Unit,
        ) {
            val title = stringResource(titleRes)
            val sub = stringResource(subRes)
            add(key, title, sub, extraKeywords) {
                Toggle(title, sub, checked, onCheckedChange)
            }
        }

        when (category) {
            SettingsCategory.ALL -> {}
            SettingsCategory.SCREEN -> {
                val nameLabel = stringResource(R.string.name)
                add("name", nameLabel, name, "vm name rename") {
                    OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text(nameLabel) }, modifier = Modifier.fillMaxWidth())
                }
                val wornSkin = VmThemes.forVm(ctx, s)
                val skinName = VmThemes.displayName(ctx, wornSkin)
                add("skin", stringResource(R.string.vs_skin), skinName, "theme bezel skin") {
                    var skinPicker by remember { mutableStateOf(false) }
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.vs_skin)) },
                        supportingContent = {
                            Column {
                                Text(if (s.skinId == null || wornSkin.id != s.skinId) stringResource(R.string.vs_skin_default, skinName) else skinName)
                                VmThemes.guestSize(wornSkin)?.let { (w, h) -> Text(stringResource(R.string.vs_skin_size, w, h), style = MaterialTheme.typography.bodySmall) }
                            }
                        },
                        leadingContent = { Icon(Icons.Rounded.Palette, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { skinPicker = true },
                    )
                    if (skinPicker) ThemeSheet(onDismiss = { skinPicker = false }, vmChoice = VmSkinChoice(s.skinId) { picked ->
                        val next = s.copy(skinId = picked)
                        val sized = picked != null && VmThemes.guestSize(VmThemes.forVm(ctx, next)) != null && !(next.legacyEngine && img.api < 14)
                        s = if (sized) VmThemes.withSkinResolution(ctx, next.copy(skinResolution = true), firmwareDensity) else next
                    })
                }
                add("splash", stringResource(R.string.splash_title), stringResource(R.string.splash_firmware), "boot logo splash") {
                    VmSplashSetting(img.id, s.splash, img.settings.splash) { s = s.copy(splash = it) }
                }
                add("screenshot", stringResource(R.string.shot_title), stringResource(R.string.shot_app_sub), "screenshot capture pictures") {
                    VmScreenshotSetting(s.screenshotDir, app.aemu.core.Sdcard.cardFolderName(img)) { s = s.copy(screenshotDir = it) }
                }
                if (fixed2x) {
                    val fixedText = stringResource(R.string.vs_fixed_2x)
                    add("resolution", fixedText, stringResource(R.string.vs_width), stringResource(R.string.vs_height), stringResource(R.string.vs_dpi), "resolution density") {
                        Spacer(Modifier.height(8.dp))
                        Text(fixedText, style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    val hostLabel = stringResource(R.string.vs_resolution_host)
                    val customLabel = stringResource(R.string.vs_resolution_custom)
                    val widthLabel = stringResource(R.string.vs_width)
                    val heightLabel = stringResource(R.string.vs_height)
                    val dpiLabel = stringResource(R.string.vs_dpi)
                    val screenHint = stringResource(R.string.vs_screen_hint)
                    val hostResSub = stringResource(R.string.vs_host_resolution_sub)
                    add("resolution", hostLabel, customLabel, widthLabel, heightLabel, dpiLabel, screenHint, hostResSub, "resolution density size screen") {
                        Spacer(Modifier.height(8.dp))
                        var presetMenu by remember { mutableStateOf(false) }
                        val current = RESOLUTIONS.firstOrNull { it.selected(s) }
                        val skinSize = VmThemes.guestSize(VmThemes.forVm(ctx, s))
                        val skinLabel = if (skinSize != null) stringResource(R.string.vs_resolution_skin_size, skinSize.first, skinSize.second)
                            else stringResource(R.string.vs_resolution_skin_none)
                        fun presetName(r: ResolutionPreset) = if (r.isHost) hostLabel else if (r.isSkin) skinLabel else r.label
                        Box(Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { presetMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(current?.let(::presetName) ?: customLabel, modifier = Modifier.weight(1f), maxLines = 1)
                                Text("▾")
                            }
                            DropdownMenu(expanded = presetMenu, onDismissRequest = { presetMenu = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                                RESOLUTIONS.forEach { r ->
                                    DropdownMenuItem(
                                        text = { Text(presetName(r), fontWeight = if (r == current) FontWeight.Bold else null) },
                                        onClick = {
                                            s = when {
                                                r.isHost -> followingHost(r.apply(s))
                                                r.isSkin -> VmThemes.withSkinResolution(ctx, r.apply(s), firmwareDensity)
                                                else -> r.apply(s, firmwareDensity)
                                            }
                                            presetMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            NumField(widthLabel, s.width, Modifier.weight(1f)) { s = s.copy(width = it.coerceAtLeast(2) and 0x7ffffffe, hostResolution = false, skinResolution = false) }
                            NumField(heightLabel, s.height, Modifier.weight(1f)) { s = s.copy(height = it.coerceAtLeast(2) and 0x7ffffffe, hostResolution = false, skinResolution = false) }
                            NumField(dpiLabel, s.density, Modifier.weight(1f)) { s = s.copy(density = it.coerceIn(96, 640), hostResolution = false, skinResolution = false) }
                        }
                        Text(screenHint, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        if (s.hostResolution) Text(hostResSub,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                    add("refresh_rate", stringResource(R.string.vs_refresh), stringResource(R.string.vs_refresh_sub), "hz fps refresh rate") {
                        RefreshRatePicker(s, img.api) { s = it }
                    }
                    add("vsync", stringResource(R.string.vs_vsync), stringResource(R.string.vs_vsync_sub), stringResource(R.string.vs_vsync_fixed), "fps frame pacing") {
                        VsyncToggle(s, img.api) { s = it }
                    }
                }
                addToggle("scale_1x", R.string.vs_scale_1x, R.string.vs_scale_1x_sub, s.scale1x) { s = s.copy(scale1x = it) }
                add("perf_overlay", stringResource(R.string.perf_title), stringResource(R.string.perf_sub), "fps cpu ram temperature overlay hud") {
                    PerfOverlaySetting(PerfMode.parse(s.perfOverlay), PerfItem.parse(s.perfItems), followsDefault = true) { mode, items ->
                        s = s.copy(perfOverlay = mode?.id ?: "default", perfItems = PerfItem.encode(items))
                    }
                }
                // bottom of the section: the custom boot animation zip (2026-12-19)
                add("boot_anim", stringResource(R.string.bootanim_title), stringResource(R.string.bootanim_firmware), "bootanimation zip") {
                    VmBootAnimSetting(img.id, s.bootAnim, img.settings.bootAnim) { s = s.copy(bootAnim = it) }
                }
            }

            SettingsCategory.EMULATION -> {
                val gpuExtra = if (!s.gpu && img.api >= VulkanBridge.MIN_API) "gl opengl swiftshader graphics vulkan" else "gl opengl swiftshader graphics"
                addToggle("gpu", R.string.vs_gpu, R.string.vs_gpu_sub, s.gpu, gpuExtra) { s = s.copy(gpu = it) }
                if (s.gpu && img.api >= VulkanBridge.MIN_API) {
                    val vulkanExtra = if (!s.vulkan) "gpu turnip driver" else "gpu"
                    addToggle("vulkan", R.string.vs_vulkan, R.string.vs_vulkan_sub, s.vulkan, vulkanExtra) { s = s.copy(vulkan = it) }
                }
                if (s.gpu && s.vulkan && img.api >= VulkanBridge.MIN_API) {
                    val vkdTitle = stringResource(R.string.vkd_title)
                    val vkdSub = stringResource(R.string.vkd_sub)
                    add("vulkan_driver", vkdTitle, vkdSub, "vulkan turnip adreno driver") {
                        var driverEditor by remember { mutableStateOf(false) }
                        ListItem(
                            headlineContent = { Text(vkdTitle) },
                            supportingContent = { Text(vkdSub) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth().clickable { driverEditor = true },
                        )
                        if (driverEditor) VulkanDriverWindow(app.aemu.core.VmPaths(ctx, img.id).dir, img.api) { driverEditor = false }
                    }
                }
                addToggle("jit", R.string.vs_jit, R.string.vs_jit_sub, s.jit) { s = s.copy(jit = it) }
                if (img.api >= 21 || img.runtime == "dalvik") {
                    addToggle("fulldex", R.string.vs_fulldex, R.string.vs_fulldex_sub, s.fullDexopt, "dexopt odex art") { s = s.copy(fullDexopt = it) }
                }
                if (img.api < 14) {
                    addToggle("legacy_engine", R.string.vs_legacy, R.string.vs_legacy_sub, s.legacyEngine) { s = s.copy(legacyEngine = it) }
                }
                // (a 32-bit phone has no translator to switch: the native engine runs the firmware itself)
                if (app.aemu.core.HostAbi.is64 && img.api >= 21 && img.abi.startsWith("armeabi")) {
                    val title = "Translate on the native engine"
                    val sub = "32-bit firmware of Android 5.0+: run it on the arm64 engine, with its programs translated by qemu-arm (with the A32 JIT when that option is on). Off: Android 5.0 - 7.1 go back to the universal engine; 8.0+ cannot start there (binder protocol 8). Experimental for 5.0 - 7.1. Takes effect on the next start."
                    add("translate32", title, sub) {
                        Toggle(title, sub, s.translate32) { s = s.copy(translate32 = it) }
                    }
                }
                // only the native engine runs libqemu_arm.so; KaiOS has a translator of its own
                val nativeEngine = img.abi == "arm64-v8a" || (img.abi.startsWith("armeabi") && s.translate32 && (img.api >= 21 || img.engine == app.aemu.core.Engine.N64))
                if (app.aemu.core.HostAbi.is64 && img.arch == app.aemu.core.GuestArch.ARM && nativeEngine && !img.skin.startsWith(app.aemu.core.KaiOs.SKIN)) {
                    addToggle("a32_jit", R.string.vs_a32jit, R.string.vs_a32jit_sub, s.a32Jit, "arm32 qemu jit") { s = s.copy(a32Jit = it) }
                }
                // an x86 / x86-64 firmware on the native engine is translated by qemu-i386 / qemu-x86_64: the experimental JIT replaces them
                if (app.aemu.core.HostAbi.is64 && img.arch != app.aemu.core.GuestArch.ARM && img.arch.runsOnNative(img.api)) {
                    addToggle("x86_jit", R.string.vs_x86jit, R.string.vs_x86jit_sub, s.x86Jit, "x86 x86_64 qemu jit") { s = s.copy(x86Jit = it) }
                }
                // the universal / 2.x engine: its translator has a JIT build as well (64-bit phones only)
                if (app.aemu.core.HostAbi.is64 && !nativeEngine) {
                    addToggle("engine_jit", R.string.vs_enginejit, R.string.vs_enginejit_sub, s.engineJit) { s = s.copy(engineJit = it) }
                }
                if (img.api >= 14) {
                    addToggle("hwui", R.string.vs_hwui, R.string.vs_hwui_sub, s.hwui) { s = s.copy(hwui = it) }
                }
                addToggle("thermal", R.string.vs_thermal, R.string.vs_thermal_sub, s.thermalPassthrough, "temperature") { s = s.copy(thermalPassthrough = it) }
            }

            SettingsCategory.MEMORY -> {
                add("ram", stringResource(R.string.vs_ram), stringResource(R.string.vs_ram_auto), stringResource(R.string.vs_ram_host), stringResource(R.string.vs_ram_custom), "memory mb gb") {
                    var ramCustom by remember { mutableStateOf(s.ramMb > 0 && s.ramMb !in RamChoice.PRESETS_MB) }
                    var ramBox by remember { mutableStateOf(if (s.ramMb > 0 && s.ramMb !in RamChoice.PRESETS_MB) s.ramMb.toString() else "") }
                    val hostMb = remember { RamChoice.hostMb() }
                    val ramIdx = if (ramCustom) RAM_STEPS.lastIndex else RAM_STEPS.indexOf(s.ramMb).coerceAtLeast(0)
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.vs_ram)) },
                        supportingContent = {
                            Column {
                                Text(when {
                                    ramCustom -> stringResource(R.string.vs_ram_custom)
                                    s.ramMb == RamChoice.AUTO -> stringResource(R.string.vs_ram_auto)
                                    s.ramMb == RamChoice.HOST -> stringResource(R.string.vs_ram_host) + " (" + ramText(hostMb) + ")"
                                    else -> ramText(s.ramMb)
                                })
                                Slider(value = ramIdx.toFloat(), onValueChange = {
                                    val step = RAM_STEPS[it.roundToInt().coerceIn(0, RAM_STEPS.lastIndex)]
                                    if (step == RAM_CUSTOM) {
                                        if (!ramCustom) {
                                            val seed = when { s.ramMb > 0 -> s.ramMb; s.ramMb == RamChoice.HOST -> hostMb; else -> 2048 }
                                            ramCustom = true; ramBox = seed.toString(); s = s.copy(ramMb = seed)
                                        }
                                    } else { ramCustom = false; s = s.copy(ramMb = step) }
                                }, valueRange = 0f..RAM_STEPS.lastIndex.toFloat(), steps = RAM_STEPS.size - 2)
                                if (ramCustom) OutlinedTextField(
                                    value = ramBox,
                                    onValueChange = { v ->
                                        val digits = v.filter { c -> c.isDigit() }.take(6)
                                        ramBox = digits
                                        digits.toIntOrNull()?.takeIf { n -> n >= RamChoice.CUSTOM_MIN_MB }?.let { n -> s = s.copy(ramMb = n) }
                                    },
                                    label = { Text(stringResource(R.string.vs_ram_custom_hint)) },
                                    suffix = { Text("MB") },
                                    singleLine = true,
                                    isError = (ramBox.toIntOrNull() ?: 0) < RamChoice.CUSTOM_MIN_MB,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
                add("ram_type", stringResource(R.string.vs_ram_type), stringResource(R.string.vs_ram_type_sub), "lpddr2 lpddr3 lpddr4 lpddr5") {
                    RamTypePicker(s) { s = it }
                }
                add(
                    "memory_mode",
                    stringResource(R.string.vs_memory_mode),
                    stringResource(R.string.vs_memory_light),
                    stringResource(R.string.vs_memory_medium),
                    stringResource(R.string.vs_memory_aggressive),
                    stringResource(R.string.vs_memory_light_sub),
                    stringResource(R.string.vs_memory_medium_sub),
                    stringResource(R.string.vs_memory_aggressive_sub),
                    "lmk background apps",
                ) {
                    MemoryModePicker(MemoryMode.parse(s.memoryMode)) { s = s.copy(memoryMode = it.id) }
                }
                addToggle("low_ram", R.string.vs_lowram, R.string.vs_lowram_sub, s.lowRam) { s = s.copy(lowRam = it) }
            }

            SettingsCategory.OS_BEHAVIOR -> {
                if (img.api >= 21 || app.aemu.core.LPreviewArt.releaseMatches(img.release, img.api)) {
                    addToggle("no_dex2oat", R.string.vs_no_dex2oat, R.string.vs_no_dex2oat_sub, s.disableDex2oat, "art compile") { s = s.copy(disableDex2oat = it) }
                }
                if (img.api >= 21) {
                    add(
                        "selinux",
                        stringResource(R.string.vs_selinux),
                        stringResource(R.string.vs_selinux_permissive),
                        stringResource(R.string.vs_selinux_enforcing),
                        stringResource(R.string.vs_selinux_disabled),
                        stringResource(R.string.vs_selinux_permissive_sub),
                        stringResource(R.string.vs_selinux_enforcing_sub),
                        stringResource(R.string.vs_selinux_disabled_sub),
                    ) {
                        SelinuxModePicker(SelinuxMode.parse(s.selinuxMode)) { s = s.copy(selinuxMode = it.id) }
                    }
                }
                val avbSupported = img.api >= AvbState.MIN_API
                val avbTitle = stringResource(R.string.vs_avb_state)
                val avbDesc = if (avbSupported) stringResource(R.string.vs_avb_state_sub)
                    else stringResource(R.string.vs_avb_state_unsupported, img.api)
                add("avb", avbTitle, avbDesc, "verified boot green yellow orange red bootloader") {
                    SettingsChoiceRow(
                        title = avbTitle,
                        description = avbDesc,
                        value = if (avbSupported) AvbState.fromId(s.avbState) else AvbState.STOCK,
                        options = AvbState.entries,
                        label = { avbStateLabel(it) },
                        enabled = avbSupported,
                    ) { s = s.copy(avbState = it.id) }
                }
                addToggle("net_proxy", R.string.vs_proxy, R.string.vs_proxy_sub, s.netProxy, "https ssl certificate") { s = s.copy(netProxy = it) }
                addToggle("net_debug", R.string.vs_netdebug, R.string.vs_netdebug_sub, s.netDebug, "network inspect traffic") { s = s.copy(netDebug = it) }
                if (effectiveEngine == app.aemu.core.Engine.N64) {
                    addToggle("vpn", R.string.vs_vpn, R.string.vs_vpn_sub, s.vpn, "tunnel") { s = s.copy(vpn = it) }
                    val socksTitle = stringResource(R.string.vs_socks)
                    val socksSub = stringResource(R.string.vs_socks_sub)
                    add(
                        "socks",
                        socksTitle,
                        socksSub,
                        stringResource(R.string.vs_socks_host),
                        stringResource(R.string.vs_socks_port),
                        stringResource(R.string.vs_socks_user),
                        stringResource(R.string.vs_socks_pass),
                        s.socksHost,
                        "socks5 http proxy",
                    ) {
                        Toggle(socksTitle, socksSub, s.socks) { s = s.copy(socks = it) }
                        if (s.socks) SocksFields(s) { s = it }
                    }
                }
                addToggle("vibration", R.string.vs_vibration, R.string.vs_vibration_sub, s.vibration, "haptic") { s = s.copy(vibration = it) }
                addToggle("host_battery", R.string.vs_host_battery, R.string.vs_host_battery_sub, s.hostBattery) { s = s.copy(hostBattery = it) }
                if (img.api in 9..25 && !img.sensorsOff(s)) {
                    val motionExtra = if (!s.motionSensors) "accelerometer gyroscope gyro" else "accelerometer"
                    addToggle("motion_sensors", R.string.vs_motion, R.string.vs_motion_sub, s.motionSensors, motionExtra) { s = s.copy(motionSensors = it) }
                }
                if (img.api in 9..25 && !img.sensorsOff(s) && s.motionSensors) {
                    add("gyro_lock", stringResource(R.string.vs_gyro_lock), stringResource(R.string.vs_gyro_lock_sub), "gyroscope rotation") {
                        GyroLockPicker(s.gyroLock) { s = s.copy(gyroLock = it) }
                    }
                }
                if (app.aemu.core.CameraSupport.supported(effectiveEngine, img.api, img.skin)) {
                    addToggle("vr_headset", R.string.vs_vr_headset, R.string.vs_vr_headset_sub, s.vrHeadset) { s = s.copy(vrHeadset = it) }
                    if (app.aemu.core.SamsungDex.isSupported(img)) {
                        addToggle("samsung_dex", R.string.vs_samsung_dex, R.string.vs_samsung_dex_sub, s.dexEmulation) { s = s.copy(dexEmulation = it) }
                    }
                    if (app.aemu.core.DesktopMode.isSupported(img, guestRoot)) {
                        addToggle("desktop_mode", R.string.vs_desktop_mode, R.string.vs_desktop_mode_sub, s.desktopModeEmulation) { s = s.copy(desktopModeEmulation = it) }
                    }
                    val cameraTitle = stringResource(R.string.vs_camera)
                    val cameraSub = stringResource(R.string.vs_camera_sub)
                    add(
                        "camera",
                        cameraTitle,
                        cameraSub,
                        stringResource(R.string.vs_camera_custom),
                        stringResource(R.string.vs_camera_custom_sub),
                        "lens rear front megapixel",
                    ) {
                        Toggle(cameraTitle, cameraSub, s.camera) { s = s.copy(camera = it) }
                        if (s.camera) CameraSpecPicker(app.aemu.core.CameraSpec.parse(s.cameraSpec)) { s = s.copy(cameraSpec = it.encode()) }
                    }
                }
                if (img.api in 14..25) {
                    addToggle("microphone", R.string.vs_microphone, R.string.vs_microphone_sub, s.microphone, "mic audio record") { s = s.copy(microphone = it) }
                }
                if (img.api >= 23) {
                    addToggle("fingerprint", R.string.vs_fingerprint, R.string.vs_fingerprint_sub, s.fingerprint, "biometric") { s = s.copy(fingerprint = it) }
                }
                if (img.api in 16..25) {
                    addToggle("bluetooth", R.string.vs_bluetooth, R.string.vs_bluetooth_sub, s.bluetooth) { s = s.copy(bluetooth = it) }
                    addToggle("bt_emu", R.string.vs_bt_emu, R.string.vs_bt_emu_sub, s.bluetoothEmulated, "bluetooth") { s = s.copy(bluetoothEmulated = it) }
                }
                if (app.aemu.core.NfcEmu.offered(currentImg)) {
                    addToggle("nfc", R.string.vs_nfc, R.string.vs_nfc_sub, s.nfc, "tag contactless") { s = s.copy(nfc = it) }
                }
                if (app.aemu.core.GpsEmu.offered(currentImg)) {
                    addToggle("gps", R.string.vs_gps, R.string.vs_gps_sub, s.gps, "location map coordinates") { s = s.copy(gps = it) }
                }
                if (app.aemu.core.CodecEmu.offered(currentImg)) {
                    addToggle("hwcodec", R.string.vs_hwcodec, R.string.vs_hwcodec_sub, s.hwCodec, "video audio h264 omx decoder encoder") { s = s.copy(hwCodec = it) }
                }
                if (img.api >= 16) {
                    addToggle("skip_setup", R.string.vs_skip_setup, R.string.vs_skip_setup_sub, s.skipSetupWizard) { s = s.copy(skipSetupWizard = it) }
                }
                if (img.api in 9..25) {
                    addToggle("disable_google", R.string.vs_disable_google, R.string.vs_disable_google_sub, s.disableGoogleApps, "gapps gms") { s = s.copy(disableGoogleApps = it) }
                    addToggle("no_sensors", R.string.vs_no_sensors, R.string.vs_no_sensors_sub, img.sensorsOff(s)) { s = s.copy(disableSensors = it) }
                }
                if (wifiOffered) {
                    val wifiTitle = stringResource(R.string.vs_wifi)
                    val wifiSub = stringResource(R.string.vs_wifi_sub)
                    add(
                        "wifi",
                        wifiTitle,
                        wifiSub,
                        stringResource(R.string.vs_wifi_ssid),
                        stringResource(R.string.vs_wifi_security),
                        stringResource(R.string.vs_wifi_password),
                        stringResource(R.string.vs_wifi_signal),
                        stringResource(R.string.vs_wifi_band),
                        stringResource(R.string.vs_wifi_standard),
                        stringResource(R.string.vs_wifi_speed),
                        stringResource(R.string.vs_wifi_auto),
                        s.wifiSsid,
                        s.wifiExtra.joinToString(" ") { it.ssid },
                        "wifi wi-fi wlan",
                    ) {
                        Toggle(wifiTitle, wifiSub, s.wifi) { s = s.copy(wifi = it) }
                        if (s.wifi) WifiFields(s, img.api) { s = it }
                    }
                }
                val folderTitle = stringResource(R.string.vs_folder_share)
                val folderSub = stringResource(R.string.vs_folder_share_sub)
                add("folder_share", folderTitle, folderSub, "sdcard shared folder") {
                    Toggle(folderTitle, folderSub, s.folderShare) { on ->
                        if (on && !FileAccess.granted(ctx)) {
                            if (FileAccess.viaSettings) FileAccess.openSettings(ctx)
                            else storagePermLauncher.launch(FileAccess.runtimePermissions())
                        }
                        s = s.copy(folderShare = on)
                    }
                }
                if (img.api >= 34) {
                    addToggle("art_boot_image", R.string.vs_art_boot_image, R.string.vs_art_boot_image_sub, s.useArtBootImage) { s = s.copy(useArtBootImage = it) }
                    addToggle("no_watchdog", R.string.vs_no_watchdog, R.string.vs_no_watchdog_sub, s.disableWatchdog) { s = s.copy(disableWatchdog = it) }
                }
                if (img.api in 29..33) {
                    addToggle("skip_perm_wait", R.string.vs_skip_perm_wait, R.string.vs_skip_perm_wait_sub, s.skipPermissionWait) { s = s.copy(skipPermissionWait = it) }
                }
            }

            SettingsCategory.HARDWARE -> {
                val socId = SocProfiles.effectiveId(s.soc, tango, SocProfiles.isaOf(img.arch))
                add(
                    "soc",
                    stringResource(R.string.vs_soc),
                    stringResource(R.string.vs_soc_sub),
                    SocProfiles.label(socId, s.socCustom),
                    "cpu gpu chipset processor snapdragon exynos mediatek intel",
                ) {
                    SocPicker(img, s) { s = it }
                }
                add("hardware", stringResource(R.string.vs_hardware), stringResource(R.string.vs_hardware_sub), s.hardware) {
                    HardwarePicker(s.hardware) { s = s.copy(hardware = it) }
                }
                val basebandLabel = stringResource(R.string.vs_baseband)
                val basebandSub = stringResource(R.string.vs_baseband_sub)
                add("baseband", basebandLabel, basebandSub, s.baseband, "modem gsm.version.baseband") {
                    OutlinedTextField(value = s.baseband, onValueChange = { v -> s = s.copy(baseband = VmSettings.cleanBaseband(v)) },
                        label = { Text(basebandLabel) }, placeholder = { Text(VmSettings.defaultBaseband(img.api)) },
                        supportingText = { Text(basebandSub) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
                val kernelLabel = stringResource(R.string.vs_kernel)
                val kernelSub = stringResource(R.string.vs_kernel_sub)
                val kernelBuildTitle = stringResource(R.string.vs_kernel_build)
                val kernelBuildSub = stringResource(R.string.vs_kernel_build_sub)
                add(
                    "kernel",
                    kernelLabel,
                    kernelSub,
                    kernelBuildTitle,
                    kernelBuildSub,
                    stringResource(R.string.vs_kernel_branch),
                    stringResource(R.string.vs_kernel_commit),
                    stringResource(R.string.vs_kernel_user),
                    stringResource(R.string.vs_kernel_host),
                    stringResource(R.string.vs_kernel_number),
                    stringResource(R.string.vs_kernel_flags),
                    stringResource(R.string.vs_kernel_compiler),
                    stringResource(R.string.vs_kernel_date),
                    "uname proc version",
                ) {
                    OutlinedTextField(value = s.kernel, onValueChange = { v -> s = s.copy(kernel = VmSettings.cleanKernelField(v)) },
                        label = { Text(kernelLabel) }, placeholder = { Text(VmSettings.defaultKernel(img.api, guestRoot)) },
                        supportingText = { Text(kernelSub) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                    Text(kernelBuildTitle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    Text(kernelBuildSub, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        OutlinedTextField(value = s.kernelBranch, onValueChange = { v -> s = s.copy(kernelBranch = VmSettings.cleanToken(v, VmSettings.TOKEN_MAX)) },
                            label = { Text(stringResource(R.string.vs_kernel_branch), maxLines = 1) }, placeholder = { Text("master") }, singleLine = true,
                            modifier = Modifier.weight(1f))
                        OutlinedTextField(value = s.kernelCommit, onValueChange = { v -> s = s.copy(kernelCommit = VmSettings.cleanToken(v, 40)) },
                            label = { Text(stringResource(R.string.vs_kernel_commit), maxLines = 1) }, placeholder = { Text("1a2b3c4d") }, singleLine = true,
                            modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        OutlinedTextField(value = s.kernelUser, onValueChange = { v -> s = s.copy(kernelUser = VmSettings.cleanToken(v, VmSettings.TOKEN_MAX)) },
                            label = { Text(stringResource(R.string.vs_kernel_user), maxLines = 1) }, placeholder = { Text("kleaf") }, singleLine = true,
                            modifier = Modifier.weight(1f))
                        OutlinedTextField(value = s.kernelHost, onValueChange = { v -> s = s.copy(kernelHost = VmSettings.cleanToken(v, 64)) },
                            label = { Text(stringResource(R.string.vs_kernel_host), maxLines = 1) }, placeholder = { Text(".build-host") }, singleLine = true,
                            modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        OutlinedTextField(value = s.kernelBuild, onValueChange = { v -> s = s.copy(kernelBuild = v.filter { it in '0'..'9' }.take(6)) },
                            label = { Text(stringResource(R.string.vs_kernel_number), maxLines = 1) }, placeholder = { Text("1") }, singleLine = true,
                            modifier = Modifier.weight(1f))
                        OutlinedTextField(value = s.kernelFlags, onValueChange = { v -> s = s.copy(kernelFlags = VmSettings.cleanText(v, 40)) },
                            label = { Text(stringResource(R.string.vs_kernel_flags), maxLines = 1) }, placeholder = { Text("SMP PREEMPT") }, singleLine = true,
                            modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        OutlinedTextField(value = s.kernelCompiler, onValueChange = { v -> s = s.copy(kernelCompiler = VmSettings.cleanCompiler(v)) },
                            label = { Text(stringResource(R.string.vs_kernel_compiler), maxLines = 1) }, placeholder = { Text("gcc version 4.6") }, singleLine = true,
                            modifier = Modifier.weight(1f))
                        OutlinedTextField(value = s.kernelDate, onValueChange = { v -> s = s.copy(kernelDate = VmSettings.cleanText(v, 40)) },
                            label = { Text(stringResource(R.string.vs_kernel_date), maxLines = 1) }, placeholder = { Text(guestKernelDate) }, singleLine = true,
                            modifier = Modifier.weight(1f))
                    }
                    Text(stringResource(R.string.vs_kernel_preview) + " " + VmSettings.procVersion(s, img.api, guestKernelDate, guestRoot).trim(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
                add(
                    "storage",
                    stringResource(R.string.vs_storage),
                    stringResource(R.string.vs_storage_sub),
                    stringResource(R.string.vs_storage_type),
                    stringResource(R.string.vs_storage_type_sub),
                    "disk emmc ufs",
                ) {
                    StoragePicker(s) { s = it }
                }
                add(
                    "sd_card",
                    stringResource(R.string.vs_sd),
                    stringResource(R.string.vs_sd_sub),
                    stringResource(R.string.vs_sd_size),
                    stringResource(R.string.vs_sd_brand),
                    stringResource(R.string.vs_sd_kind),
                    stringResource(R.string.vs_sd_kind_sub),
                    "sdcard microsd memory card",
                ) {
                    SdCardPicker(s) { s = it }
                }
                add(
                    "battery_spoof",
                    stringResource(R.string.vs_battery_spoof),
                    stringResource(R.string.vs_battery_spoof_sub),
                    stringResource(R.string.vs_battery_tech),
                    stringResource(R.string.vs_battery_capacity),
                    stringResource(R.string.vs_battery_voltage),
                    stringResource(R.string.vs_battery_temp),
                    stringResource(R.string.vs_battery_cycles),
                    "mah mv temperature cycles",
                ) {
                    BatterySpoofSettings(s) { s = it }
                }
                add("screen_size_spoof", stringResource(R.string.vs_screen_size), stringResource(R.string.vs_screen_size_sub), "diagonal ppi display inches") {
                    ScreenSizeSpoofSetting(s) { s = it }
                }
                add("hdr_spoof", stringResource(R.string.vs_hdr), stringResource(R.string.vs_hdr_sub), stringResource(R.string.vs_hdr_old), "hdr10 dolby vision hlg display") {
                    HdrSpoofSetting(s, img.api) { s = it }
                }
                if (app.aemu.core.TrebleSpoof.supported(img.api)) {
                    addToggle("spoof_treble", R.string.vs_spoof_treble, R.string.vs_spoof_treble_sub, s.spoofTreble) { s = s.copy(spoofTreble = it) }
                    addToggle("spoof_sar", R.string.vs_spoof_sar, R.string.vs_spoof_sar_sub, s.spoofSar) { s = s.copy(spoofSar = it) }
                }
                val radioExtra = if (!s.radio) "telephony imei modem sim cdma network carrier" else "telephony modem"
                addToggle("radio", R.string.vs_radio, R.string.vs_radio_sub, s.radio, radioExtra) { s = s.copy(radio = it) }
                if (s.radio) {
                    add("imei", "IMEI", stringResource(R.string.vs_radio_title), stringResource(R.string.vs_device_id), s.imei) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = s.imei, onValueChange = { v -> s = s.copy(imei = v.filter(Char::isDigit).take(15)) },
                                label = { Text("IMEI") }, placeholder = { Text(VmSettings.DEFAULT_IMEI) }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            TextButton(onClick = { s = s.copy(imei = VmSettings.randomImei()) }) { Text(stringResource(R.string.vs_random)) }
                        }
                    }
                    if (CdmaMode.supported(img.api)) {
                        add("cdma", stringResource(R.string.vs_cdma), stringResource(R.string.vs_cdma_sub)) {
                            CdmaToggle(s, fwLteOnCdma) { s = it }
                        }
                    }
                    add("network_type", stringResource(R.string.vs_network), stringResource(R.string.vs_network_sub), "2g 3g 4g 5g lte nr gsm cdma") {
                        NetworkTypePicker(s.networkType, img.api, cdmaOn, cdmaOn && fwLteOnCdma, NetworkType.modernHalAvailable(ctx, img)) { s = s.copy(networkType = it) }
                    }
                    add(
                        "sim",
                        stringResource(R.string.vs_sim_present),
                        stringResource(R.string.vs_sim_present_sub),
                        stringResource(R.string.vs_sim_autoroute_intervm),
                        stringResource(R.string.vs_sim_autoroute_intervm_sub),
                        stringResource(R.string.vs_dual_sim),
                        stringResource(R.string.vs_dual_sim_sub),
                        stringResource(R.string.vs_sim_preset),
                        stringResource(R.string.vs_sim_name),
                        stringResource(R.string.vs_sim_number),
                        "carrier operator mcc mnc phone number",
                    ) {
                        SimSection(img, s) { s = it }
                    }
                }
                val serialLabel = stringResource(R.string.vs_serial)
                val serialSub = stringResource(R.string.vs_serial_sub)
                add("serial", serialLabel, serialSub, s.serial, "ro.serialno") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        OutlinedTextField(value = s.serial, onValueChange = { v -> s = s.copy(serial = VmSettings.cleanSerial(v)) },
                            label = { Text(serialLabel) }, placeholder = { Text(VmSettings.DEFAULT_SERIAL) },
                            supportingText = { Text(serialSub) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), modifier = Modifier.weight(1f))
                        TextButton(onClick = { s = s.copy(serial = VmSettings.randomSerial()) }) { Text(stringResource(R.string.vs_random)) }
                    }
                }
                val bootPropsLabel = stringResource(R.string.vs_boot_props)
                val bootPropsSub = stringResource(R.string.vs_boot_props_sub)
                add("boot_props", bootPropsLabel, bootPropsSub, s.bootProps, "build.prop ro.boot properties") {
                    OutlinedTextField(value = s.bootProps, onValueChange = { v -> s = s.copy(bootProps = v.take(4096)) },
                        label = { Text(bootPropsLabel) }, placeholder = { Text("ro.boot.hwc=GL") },
                        supportingText = { Text(bootPropsSub) }, minLines = 2, maxLines = 8,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }

            SettingsCategory.OS_IMAGE -> {
                add("ota", stringResource(R.string.vs_pkg_install), stringResource(R.string.vs_pkg_sub), stringResource(R.string.vs_ota_button), "ota zip rom gapps update flash") {
                    OtaSection(img, resetting) { resetting = it }
                }
                add("partition_import", stringResource(R.string.vm_import_partition_headline), stringResource(R.string.vm_import_partition_sub), "boot recovery vendor oem product system_ext odm") {
                    PartitionImportSection(img, resetting) { resetting = it }
                }
                add("vm_export", stringResource(R.string.vm_export), stringResource(R.string.vm_export_sub), "backup aessvm") {
                    VmExportSection(img, s, resetting) { resetting = it }
                }
                val packTitle = stringResource(R.string.pack_compress)
                val packSub = stringResource(R.string.pack_compress_sub)
                add("system_pack", packTitle, packSub, "squashfs erofs size") {
                    var packDialog by remember { mutableStateOf(false) }
                    SettingAction(
                        title = packTitle,
                        description = packSub,
                        button = stringResource(R.string.pack_open),
                        enabled = !resetting,
                        message = null,
                    ) { packDialog = true }
                    if (packDialog) SystemPackDialog(img) { packDialog = false }
                }
                add("vm_files", stringResource(R.string.vmf_browse), stringResource(R.string.vmf_browse_sub), "file manager explorer") {
                    VmFilesSection(img, resetting)
                }
                add("vm_import", stringResource(R.string.vm_import_settings), stringResource(R.string.vm_import_settings_sub), "aessvm") {
                    VmImportSection(img, resetting, { resetting = it }) { s = it }
                }
                add("vm_host_import", stringResource(R.string.vmf_import_host), stringResource(R.string.vmf_import_destination), "/data/local/tmp copy push") {
                    VmHostFileImportSection(img, resetting)
                }
                if (isSamsung) {
                    add("csc_import", stringResource(R.string.vm_import_csc), stringResource(R.string.vm_import_csc_replace), "samsung csc carrier") {
                        CscImportSection(img, resetting) { resetting = it }
                    }
                }
                add(
                    "root",
                    stringResource(R.string.vm_root_method),
                    stringResource(R.string.vm_root_magisk),
                    stringResource(R.string.vm_root_supersu),
                    stringResource(R.string.vm_root_chainsdd),
                    stringResource(R.string.vm_root_none_sub),
                    "su root",
                ) {
                    RootSection(currentImg, img.settings.rootMethod, resetting, { resetting = it }) { s = s.copy(rootMethod = it) }
                }
                val resetTitle = stringResource(R.string.vm_reset_data)
                val resetSub = stringResource(R.string.vm_reset_sub)
                add("reset_data", resetTitle, resetSub, "factory reset wipe erase format") {
                    SettingAction(
                        title = resetTitle,
                        description = resetSub,
                        button = stringResource(R.string.setting_btn_reset),
                        enabled = !resetting,
                        message = resetMessage,
                        destructive = true,
                    ) { resetConfirm = true }
                }
            }

            SettingsCategory.INPUT -> {
                addToggle("nav_bar", R.string.vs_nav, R.string.vs_nav_sub, s.showNavBar, "navigation bar back home recents menu") { s = s.copy(showNavBar = it) }
                addToggle("guest_nav", R.string.vs_guest_nav, R.string.vs_guest_nav_sub, s.guestNavBar) { s = s.copy(guestNavBar = it) }
                addToggle("hide_menu", R.string.vs_hide_menu, R.string.vs_hide_menu_sub, s.hideMenuButton) { s = s.copy(hideMenuButton = it) }
                if (s.showNavBar) {
                    val navButtonLabels = (NavButton.entries - NavButton.LOCK).map { stringResource(it.labelRes()) }.joinToString(" ")
                    add("nav_buttons", stringResource(R.string.nav_buttons), stringResource(R.string.nav_order), stringResource(R.string.nav_reset), navButtonLabels) {
                        NavBarButtonsSetting(s) { s = it }
                    }
                }
                add(
                    "trackball",
                    stringResource(R.string.nav_trackball),
                    stringResource(R.string.nav_trackball_sub),
                    stringResource(R.string.nav_dpad_mode),
                    stringResource(R.string.nav_dpad_sub),
                    "sensitivity",
                ) {
                    TrackballSetting(s) { s = it }
                }
                val preRelease = app.aemu.core.LegacyFirmware.isPreRelease(img.release)
                val xperiaPlay = app.aemu.core.VirtualInputPolicy.isXperiaPlayModel(img.model)
                if (!preRelease) {
                    addToggle("vi_mouse", R.string.vi_mouse, R.string.vi_mouse_sub, s.mouse) { s = s.copy(mouse = it) }
                    addToggle("vi_keyboard", R.string.vi_keyboard, R.string.vi_keyboard_sub, s.keyboard) { s = s.copy(keyboard = it) }
                    addToggle("vi_keypad", R.string.vi_keypad, R.string.vi_keypad_sub, s.keypad) { s = s.copy(keypad = it) }
                    addToggle("vi_spen", R.string.vi_spen, R.string.vi_spen_sub, s.spen, "stylus spen") { s = s.copy(spen = it) }
                    addToggle("vi_gamepad", R.string.vi_gamepad, R.string.vi_gamepad_sub, s.gamepad, "controller") { s = s.copy(gamepad = it) }
                    if (xperiaPlay) {
                        addToggle("vi_xperia_play", R.string.vi_xperia_play, R.string.vi_xperia_play_sub, s.xperiaPlay) { s = s.copy(xperiaPlay = it) }
                    }
                }
                addToggle("keep_screen_on", R.string.vs_awake, R.string.vs_awake_sub, s.keepScreenOn, "sleep wake") { s = s.copy(keepScreenOn = it) }
                addToggle("led", R.string.as_led, R.string.as_led_sub, s.showLed) { s = s.copy(showLed = it) }
                addToggle("single_touch", R.string.vs_single, R.string.vs_single_sub, s.mtMode == 4, "multitouch") { s = s.copy(mtMode = if (it) 4 else 0) }
            }

            SettingsCategory.DEBUG -> {
                if (s.gpu) {
                    addToggle("gl_trace", R.string.vs_gl_trace, R.string.vs_gl_trace_sub, s.glTrace, "opengl log") { s = s.copy(glTrace = it) }
                }
                if (img.api >= 26) {
                    addToggle("sf_tombstone", R.string.vs_sf_tombstone, R.string.vs_sf_tombstone_sub, s.sfTombstone, "crash dump") { s = s.copy(sfTombstone = it) }
                }
                val qemuLabel = stringResource(R.string.vs_qemu_args)
                val qemuSub = stringResource(R.string.vs_qemu_args_sub)
                add("qemu_args", qemuLabel, qemuSub, s.qemuArgs, "flags env") {
                    OutlinedTextField(value = s.qemuArgs, onValueChange = { s = s.copy(qemuArgs = it) },
                        label = { Text(qemuLabel) }, supportingText = { Text(qemuSub) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                }
                val straceLabel = stringResource(R.string.vs_strace)
                val straceSub = stringResource(R.string.vs_strace_sub)
                add("strace", straceLabel, straceSub, s.straceServices, "syscall") {
                    OutlinedTextField(value = s.straceServices, onValueChange = { s = s.copy(straceServices = it) },
                        label = { Text(straceLabel) }, placeholder = { Text("mediaserver,zygote") },
                        supportingText = { Text(straceSub) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                }
            }
        }
        return entries
    }

    @Composable
    fun RenderCategoryEntries(category: SettingsCategory, entries: List<SettingEntry>, showSectionTitle: Boolean) {
        Column {
            if (!showSectionTitle) {
                entries.forEach { entry -> key(entry.key) { entry.content() } }
                return@Column
            }
            if (!searchActive && category == SettingsCategory.SCREEN && entries.firstOrNull()?.key == "name") {
                Spacer(Modifier.height(8.dp))
                key(entries[0].key) { entries[0].content() }
                Spacer(Modifier.height(16.dp))
                SectionTitle(stringResource(R.string.vs_screen))
                Spacer(Modifier.height(8.dp))
                entries.drop(1).forEach { entry -> key(entry.key) { entry.content() } }
                Spacer(Modifier.height(16.dp))
            } else {
                SectionTitle(stringResource(category.titleRes))
                entries.forEach { entry -> key(entry.key) { entry.content() } }
                Spacer(Modifier.height(if (category == SettingsCategory.DEBUG) 16.dp else 8.dp))
            }
        }
    }

    val categoriesToCollect = if (searchActive || selectedCategory == SettingsCategory.ALL) {
        nonAllCategories
    } else {
        listOf(selectedCategory)
    }
    val displayedCategories = categoriesToCollect
        .map { it to collectCategoryEntries(it) }
        .filter { !searchActive || it.second.isNotEmpty() }

    val toggleSearch = {
        if (searching) {
            searching = false
            searchQuery = ""
        } else {
            searching = true
        }
    }

    if (isExpanded) {
        Dialog(
            onDismissRequest = { if (!resetting) onDismiss() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .fillMaxHeight(heightFraction)
            ) {
                Column(Modifier.fillMaxHeight()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall)
                            Text(img.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = gridColumns == 0,
                                onClick = { gridColumns = 0 },
                                label = { Text(stringResource(R.string.vs_col_auto), style = MaterialTheme.typography.labelSmall) }
                            )
                            listOf(1, 2, 3).forEach { cols ->
                                FilterChip(
                                    selected = gridColumns == cols,
                                    onClick = { gridColumns = cols },
                                    label = { Text(stringResource(R.string.vs_col_n, cols), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(enabled = !resetting, onClick = toggleSearch) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = stringResource(if (searching) R.string.vs_search_close else R.string.vs_search),
                                tint = if (searching) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                            )
                        }
                        IconButton(onClick = { isExpanded = false }) {
                            Icon(Icons.Rounded.CloseFullscreen, contentDescription = stringResource(R.string.vs_contract))
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(enabled = !resetting && wifiOk, onClick = { onSave(s, name) }) { Text(stringResource(R.string.save)) }
                    }
                    if (searching) {
                        VmSettingsSearchBar(
                            query = searchQuery,
                            enabled = !resetting,
                            onQueryChange = { searchQuery = it },
                            onClose = { searching = false; searchQuery = "" },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        )
                    }
                    if (!searchActive) {
                        SecondaryScrollableTabRow(
                            selectedTabIndex = SettingsCategory.entries.indexOf(selectedCategory),
                            edgePadding = 16.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SettingsCategory.entries.forEach { category ->
                                Tab(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category },
                                    text = { Text(stringResource(category.titleRes), maxLines = 1) }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (searchActive && displayedCategories.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            SearchEmptyState()
                        }
                    } else {
                        val columns = if (gridColumns > 0) GridCells.Fixed(gridColumns) else GridCells.Adaptive(minSize = 340.dp)
                        LazyVerticalGrid(
                            columns = columns,
                            modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(displayedCategories.size, key = { displayedCategories[it].first.name }) { index ->
                                val (category, entries) = displayedCategories[index]
                                CategoryCard(stringResource(category.titleRes)) {
                                    RenderCategoryEntries(category, entries, showSectionTitle = !searchActive)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    widthFraction = (widthFraction + dragAmount.x / 1000f).coerceIn(0.45f, 0.98f)
                                    heightFraction = (heightFraction + dragAmount.y / 1000f).coerceIn(0.45f, 0.98f)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DragHandle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.vs_resize) + " (${(widthFraction * 100).roundToInt()}% × ${(heightFraction * 100).roundToInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(0.65f, 0.80f, 0.92f, 0.98f).forEach { scale ->
                                FilterChip(
                                    selected = kotlin.math.abs(widthFraction - scale) < 0.03f,
                                    onClick = { widthFraction = scale; heightFraction = scale },
                                    label = { Text("${(scale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        ModalBottomSheet(onDismissRequest = { if (!resetting) onDismiss() }, sheetState = state) {
            Column(Modifier.navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall)
                        Text(img.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(enabled = !resetting, onClick = toggleSearch) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = stringResource(if (searching) R.string.vs_search_close else R.string.vs_search),
                            tint = if (searching) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                        )
                    }
                    IconButton(onClick = { isExpanded = true }) {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = stringResource(R.string.vs_expand))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = !resetting && wifiOk, onClick = { onSave(s, name) }) { Text(stringResource(R.string.save)) }
                }
                if (searching) {
                    VmSettingsSearchBar(
                        query = searchQuery,
                        enabled = !resetting,
                        onQueryChange = { searchQuery = it },
                        onClose = { searching = false; searchQuery = "" },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
                if (!searchActive) {
                    SecondaryScrollableTabRow(
                        selectedTabIndex = SettingsCategory.entries.indexOf(selectedCategory),
                        edgePadding = 16.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SettingsCategory.entries.forEach { category ->
                            Tab(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                text = { Text(stringResource(category.titleRes), maxLines = 1) }
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.weight(1f, fill = false).verticalScroll(scrollState).padding(horizontal = 20.dp)) {
                    if (searchActive && displayedCategories.isEmpty()) {
                        SearchEmptyState()
                    } else {
                        displayedCategories.forEach { (category, entries) ->
                            key(category.name) {
                                RenderCategoryEntries(category, entries, showSectionTitle = true)
                            }
                        }
                    }
                }
            }
        }
    }
    if (resetConfirm) AlertDialog(
        onDismissRequest = { resetConfirm = false },
        title = { Text(stringResource(R.string.vm_reset_data)) },
        text = { Text(stringResource(R.string.vm_reset_warning)) },
        dismissButton = { TextButton(onClick = { resetConfirm = false }) { Text(stringResource(R.string.cancel)) } },
        confirmButton = { TextButton(onClick = {
            resetConfirm = false
            resetting = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        VmStorageLease(ctx.filesDir).use { lease ->
                            lease.acquire()
                            app.aemu.core.GuestStorageWriters.requireIdle(ctx)
                            VmDataReset.reset(ImageStore.imagesDir(ctx), img.id) { file ->
                                val stat = android.system.Os.lstat(file.path)
                                String.format(java.util.Locale.ROOT, "%016x %016x", stat.st_dev, stat.st_ino)
                            }
                        }
                    }
                }
                resetting = false
                val appCtx = ctx.applicationContext
                resetMessage = if (result.isSuccess) appCtx.getString(R.string.vm_reset_done)
                    else appCtx.getString(R.string.vm_reset_failed)
            }
        }) { Text(stringResource(R.string.vm_reset_data)) } },
    )
}

/** Heading of one block of the VM settings (Emulation, Memory, OS behavior, ...). */
@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@Composable
internal fun Toggle(title: String, sub: String, on: Boolean, set: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(sub) },
        trailingContent = { Switch(checked = on, onCheckedChange = set) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SecurityPicker(sec: WifiSecurity, set: (WifiSecurity) -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun label(v: WifiSecurity) = when (v) {
        WifiSecurity.NONE -> R.string.vs_wifi_sec_none
        WifiSecurity.WPA2 -> R.string.vs_wifi_sec_wpa2
        WifiSecurity.WPA_WPA2 -> R.string.vs_wifi_sec_wpa
        WifiSecurity.WPA3 -> R.string.vs_wifi_sec_wpa3
    }
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_wifi_security)) },
        trailingContent = {
            Box {
                TextButton(onClick = { open = true }) { Text(stringResource(label(sec))) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    for (v in WifiSecurity.entries) DropdownMenuItem(text = { Text(stringResource(label(v))) }, onClick = { open = false; set(v) })
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun <T> ChoicePicker(title: Int, value: T, options: List<T>, label: (T) -> Int, set: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        trailingContent = {
            Box {
                TextButton(onClick = { open = true }) { Text(stringResource(label(value))) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    for (v in options) DropdownMenuItem(text = { Text(stringResource(label(v))) }, onClick = { open = false; set(v) })
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun bandLabel(b: WifiBand) = when (b) {
    WifiBand.GHZ24 -> R.string.vs_wifi_band_24
    WifiBand.GHZ5 -> R.string.vs_wifi_band_5
    WifiBand.DUAL -> R.string.vs_wifi_band_dual
    WifiBand.GHZ6 -> R.string.vs_wifi_band_6
}

private fun standardLabel(v: WifiStandard) = when (v) {
    WifiStandard.AUTO -> R.string.vs_wifi_std_auto
    WifiStandard.N -> R.string.vs_wifi_std_n
    WifiStandard.AC -> R.string.vs_wifi_std_ac
    WifiStandard.AX -> R.string.vs_wifi_std_ax
    WifiStandard.BE -> R.string.vs_wifi_std_be
}

@Composable
private fun BandPicker(band: WifiBand, api: Int, set: (WifiBand) -> Unit) =
    ChoicePicker(R.string.vs_wifi_band, band, WifiBand.entries.filter { it != WifiBand.GHZ6 || api >= WifiEmu.BAND6_API }, ::bandLabel, set)

@Composable
private fun StandardPicker(v: WifiStandard, api: Int, set: (WifiStandard) -> Unit) =
    ChoicePicker(R.string.vs_wifi_standard, v, WifiStandard.entries.filter { it != WifiStandard.BE || api >= WifiEmu.WIFI7_API }, ::standardLabel, set)

private fun signalBars(n: Int) = "▂▄▆█".take(n) + "·".repeat(WifiEmu.MAX_BARS - n)

@Composable
private fun SignalPicker(bars: Int, set: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_wifi_signal)) },
        supportingContent = { Text(stringResource(R.string.vs_wifi_signal_sub)) },
        trailingContent = {
            Box {
                TextButton(onClick = { open = true }) { Text(signalBars(bars)) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    for (n in WifiEmu.MAX_BARS downTo 1) DropdownMenuItem(text = { Text(signalBars(n)) }, onClick = { open = false; set(n) })
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SpeedField(text: String, set: (String) -> Unit) {
    val kbps = WifiEmu.speedKbps(text)
    val (number, unit) = WifiEmu.speedParts(text)
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        OutlinedTextField(value = number,
            onValueChange = { v -> set(WifiEmu.speedJoin(v.filter { it.isDigit() || it == '.' || it == ',' }.take(12), unit)) },
            label = { Text(stringResource(R.string.vs_wifi_speed)) }, singleLine = true,
            placeholder = { Text(stringResource(R.string.vs_wifi_speed_hint)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = kbps == null,
            supportingText = { Text(when {
                kbps == null -> stringResource(R.string.vs_wifi_speed_error)
                kbps == 0 -> stringResource(R.string.vs_wifi_speed_none)
                else -> stringResource(R.string.vs_wifi_speed_set, WifiEmu.speedText(kbps))
            }) },
            modifier = Modifier.weight(1f))
        Box(Modifier.padding(start = 8.dp, top = 8.dp)) {
            OutlinedButton(onClick = { open = true }) { Text(unit) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                for (u in WifiEmu.SPEED_UNITS) DropdownMenuItem(text = { Text(u) }, onClick = { open = false; set(WifiEmu.speedJoin(number, u)) })
            }
        }
    }
}

@Composable
private fun NetworkHeader(title: String, onRemove: (() -> Unit)?) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp))
        if (onRemove != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.vs_wifi_extra_remove)) }
    }
}

/** The emulated Wi-Fi networks: a count with + / -, then one block per network (name, security, password, signal). */
@Composable
private fun WifiFields(s: VmSettings, api: Int, set: (VmSettings) -> Unit) {
    var show by remember { mutableStateOf(false) }
    val maxSsidBytes = WifiEmu.ssidMaxBytes(api)
    val ssidHint = if (maxSsidBytes == WifiEmu.SSID_MAX_BYTES) stringResource(R.string.vs_wifi_ssid_sub)
        else stringResource(R.string.vs_wifi_emulated_ssid_sub)


    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_wifi_count)) },
        supportingContent = { Text(stringResource(R.string.vs_wifi_count_sub)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(enabled = s.wifiExtra.isNotEmpty(), onClick = { set(s.copy(wifiExtra = s.wifiExtra.dropLast(1))) }) { Text("−") }
                Text((s.wifiExtra.size + 1).toString(), modifier = Modifier.padding(horizontal = 12.dp))
                OutlinedButton(enabled = s.wifiExtra.size < WifiEmu.MAX_EXTRA, onClick = { set(s.copy(wifiExtra = s.wifiExtra + WifiNetworkDef())) }) { Text("+") }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
    NetworkHeader(stringResource(R.string.vs_wifi_network_n, 1), null)
    OutlinedTextField(value = s.wifiSsid, onValueChange = { set(s.copy(wifiSsid = WifiEmu.cleanSsid(it, api))) },
        label = { Text(stringResource(R.string.vs_wifi_ssid)) }, singleLine = true,
        isError = s.wifiSsid.isEmpty(),
        supportingText = { Text(if (s.wifiSsid.isEmpty()) stringResource(R.string.vs_wifi_ssid_error) else ssidHint) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    SecurityPicker(s.wifiSecurity) { set(s.copy(wifiSecurity = it)) }
    if (s.wifiSecurity != WifiSecurity.NONE) OutlinedTextField(value = s.wifiPassword, onValueChange = { set(s.copy(wifiPassword = WifiEmu.cleanPassword(it))) },
        label = { Text(stringResource(R.string.vs_wifi_password)) }, singleLine = true,
        isError = !WifiEmu.mainValid(s),
        supportingText = { Text(stringResource(if (WifiEmu.mainValid(s)) R.string.vs_wifi_secure_sub else R.string.vs_wifi_password_need)) },
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = { TextButton(onClick = { show = !show }) { Text(stringResource(if (show) R.string.vs_wifi_hide else R.string.vs_wifi_show)) } },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    SignalPicker(s.wifiSignal) { set(s.copy(wifiSignal = it)) }
    BandPicker(s.wifiBand, api) { set(s.copy(wifiBand = it)) }
    if (api >= WifiEmu.STANDARD_API) StandardPicker(s.wifiStandard, api) { set(s.copy(wifiStandard = it)) }
    SpeedField(s.wifiSpeed) { set(s.copy(wifiSpeed = it)) }
    s.wifiExtra.forEachIndexed { i, n ->
        fun upd(v: WifiNetworkDef) = set(s.copy(wifiExtra = s.wifiExtra.toMutableList().also { it[i] = v }))
        val dup = WifiEmu.cleanSsid(n.ssid, api).let { it.isNotEmpty() && (it == WifiEmu.cleanSsid(s.wifiSsid, api) || s.wifiExtra.take(i).any { p -> WifiEmu.cleanSsid(p.ssid, api) == it }) }
        NetworkHeader(stringResource(R.string.vs_wifi_network_n, i + 2)) { set(s.copy(wifiExtra = s.wifiExtra.filterIndexed { j, _ -> j != i })) }
        OutlinedTextField(value = n.ssid, onValueChange = { upd(n.copy(ssid = WifiEmu.cleanSsid(it, api))) },
            label = { Text(stringResource(R.string.vs_wifi_ssid)) }, singleLine = true,
            isError = n.ssid.isEmpty() || dup,
            supportingText = { Text(when {
                n.ssid.isEmpty() -> stringResource(R.string.vs_wifi_ssid_error)
                dup -> stringResource(R.string.vs_wifi_extra_dup)
                else -> ssidHint
            }) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        SecurityPicker(n.security) { upd(n.copy(security = it)) }
        if (n.security != WifiSecurity.NONE) OutlinedTextField(value = n.password, onValueChange = { upd(n.copy(password = WifiEmu.cleanPassword(it))) },
            label = { Text(stringResource(R.string.vs_wifi_password)) }, singleLine = true,
            isError = !WifiEmu.credentialValid(n.security, n.password),
            supportingText = { Text(stringResource(if (WifiEmu.credentialValid(n.security, n.password)) R.string.vs_wifi_secure_sub else R.string.vs_wifi_password_need)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        SignalPicker(n.signal) { upd(n.copy(signal = it)) }
        BandPicker(n.band, api) { upd(n.copy(band = it)) }
        if (api >= WifiEmu.STANDARD_API) StandardPicker(n.standard, api) { upd(n.copy(standard = it)) }
        SpeedField(n.speed) { upd(n.copy(speed = it)) }
    }
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Toggle(stringResource(R.string.vs_wifi_auto), stringResource(R.string.vs_wifi_auto_sub), s.wifiAutoConnect) { set(s.copy(wifiAutoConnect = it)) }
}

/**
 * Added for AEmulator Plus (2026-11-20). The refresh rate the guest's screen reports and draws at: a slider over the presets, the
 * phone's own maximum and a custom amount. Above what the phone's display can show the guest still reports the chosen rate and
 * renders at the phone's maximum (see [RefreshRate]); a short warning says so. Without the GPU bridge (SwiftShader) it is fixed at 60.
 */
@Composable
private fun RefreshRatePicker(s: VmSettings, api: Int, set: (VmSettings) -> Unit) {
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    val hostHz = remember { RefreshRate.hostHz(appCtx) }
    val stored = if (s.fbHz == RefreshRate.HOST || s.fbHz in RefreshRate.CUSTOM_MIN_HZ..RefreshRate.CUSTOM_MAX_HZ) s.fbHz else RefreshRate.DEFAULT_HZ
    // the custom box stays open while it is edited, even when the typed amount equals one of the presets
    var custom by remember { mutableStateOf(stored != RefreshRate.HOST && stored !in RefreshRate.PRESETS_HZ) }
    var box by remember { mutableStateOf(if (custom) stored.toString() else "") }
    val idx = if (custom) HZ_STEPS.lastIndex else HZ_STEPS.indexOf(stored).coerceAtLeast(0)
    val framebuffer = api <= RefreshRate.FRAMEBUFFER_MAX_API
    val usable = s.gpu || framebuffer
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_refresh)) },
        supportingContent = {
            Column {
                Text(when {
                    !usable -> "60 Hz"
                    custom -> stringResource(R.string.vs_refresh_custom)
                    stored == RefreshRate.HOST -> stringResource(R.string.vs_refresh_host) + " (" + (if (s.gpu) hostHz else RefreshRate.DEFAULT_HZ) + " Hz)"
                    else -> "$stored Hz"
                })
                Slider(
                    value = if (usable) idx.toFloat() else HZ_STEPS.indexOf(RefreshRate.DEFAULT_HZ).toFloat(),
                    onValueChange = {
                        val step = HZ_STEPS[it.roundToInt().coerceIn(0, HZ_STEPS.lastIndex)]
                        if (step == HZ_CUSTOM) {
                            if (!custom) {
                                // start from what is selected now
                                val seed = if (stored == RefreshRate.HOST) hostHz else stored
                                custom = true; box = seed.toString(); set(s.copy(fbHz = seed))
                            }
                        } else { custom = false; set(s.copy(fbHz = step)) }
                    },
                    enabled = usable,
                    valueRange = 0f..HZ_STEPS.lastIndex.toFloat(), steps = HZ_STEPS.size - 2)
                if (usable && custom) OutlinedTextField(
                    value = box,
                    onValueChange = { v ->
                        val digits = v.filter { c -> c.isDigit() }.take(4)
                        box = digits
                        // an amount outside the range is shown as an error and the last valid one is kept
                        digits.toIntOrNull()?.takeIf { n -> n in RefreshRate.CUSTOM_MIN_HZ..RefreshRate.CUSTOM_MAX_HZ }?.let { n -> set(s.copy(fbHz = n)) }
                    },
                    label = { Text(stringResource(R.string.vs_refresh_custom_hint)) },
                    suffix = { Text("Hz") },
                    singleLine = true,
                    isError = (box.toIntOrNull() ?: 0) !in RefreshRate.CUSTOM_MIN_HZ..RefreshRate.CUSTOM_MAX_HZ,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                val warn = when {
                    !usable -> stringResource(R.string.vs_refresh_needs_gpu)
                    RefreshRate.resolve(s.fbHz, hostHz, true).capped ->
                        if (framebuffer) stringResource(R.string.vs_refresh_cap_fb, hostHz) else stringResource(R.string.vs_refresh_cap, hostHz, s.fbHz)
                    else -> null
                }
                Text(warn ?: stringResource(R.string.vs_refresh_sub), style = MaterialTheme.typography.bodySmall,
                    color = if (warn != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/** Added for AEmulator Plus (2026-12-25). On 4.1+ it is shown on and locked: the guest's own frame scheduler needs the vsync. */
@Composable
private fun VsyncToggle(s: VmSettings, api: Int, set: (VmSettings) -> Unit) {
    val optional = api <= RefreshRate.PACED_MAX_API
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_vsync)) },
        supportingContent = { Text(stringResource(if (optional) R.string.vs_vsync_sub else R.string.vs_vsync_fixed)) },
        trailingContent = { Switch(checked = !optional || s.vsync, onCheckedChange = { set(s.copy(vsync = it)) }, enabled = optional) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/** Light / medium / aggressive list for how eagerly the host stops cached guest processes. */
/**
 * Added for AEmulator Plus (2026-11-19). Storage the guest reports: a size slider (off = the phone's own disk, then the presets)
 * and the flash type. Free space is always the phone's real free space, see [StorageSpoof].
 */
@Composable
private fun StoragePicker(s: VmSettings, set: (VmSettings) -> Unit) {
    val steps = listOf(0) + StorageSpoof.PRESETS_GB
    val idx = steps.indexOf(s.storageGb).coerceAtLeast(0)
    val type = StorageType.parse(s.storageType)
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_storage)) },
        supportingContent = {
            Column {
                Text(if (s.storageGb == 0) stringResource(R.string.vs_storage_auto) else StorageSpoof.text(s.storageGb))
                Slider(value = idx.toFloat(), onValueChange = { set(s.copy(storageGb = steps[it.roundToInt().coerceIn(0, steps.lastIndex)])) },
                    valueRange = 0f..steps.lastIndex.toFloat(), steps = steps.size - 2)
                Text(stringResource(R.string.vs_storage_sub), style = MaterialTheme.typography.bodySmall)
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
    SettingsChoiceRow(
        title = stringResource(R.string.vs_storage_type),
        description = stringResource(R.string.vs_storage_type_sub),
        value = type,
        options = listOf(null) + StorageType.entries,
        label = { it?.label ?: stringResource(R.string.vs_storage_type_auto) },
    ) { set(s.copy(storageType = it?.id.orEmpty())) }
}

/**
 * Added for AEmulator Plus (2026-12-07). The SD card the guest sees: off, or a card of the chosen size (slider 512 MB ... 512 GB, then
 * a custom size) backed by a folder on the phone. Brand and card type are what the card reports. See [SdCardSpoof].
 */
@Composable
private fun SdCardPicker(s: VmSettings, set: (VmSettings) -> Unit) {
    val source = SdSource.parse(s.sdSource)
    val sources = listOf<SdSource?>(null, SdSource.DIRECTORY) + if (SdCardSpoof.IMAGE_CONTENT) listOf(SdSource.IMAGE) else emptyList()
    SettingsChoiceRow(
        title = stringResource(R.string.vs_sd),
        description = stringResource(R.string.vs_sd_sub),
        value = source,
        options = sources,
        label = { when (it) { null -> stringResource(R.string.vs_sd_off); SdSource.DIRECTORY -> stringResource(R.string.vs_sd_dir); SdSource.IMAGE -> stringResource(R.string.vs_sd_img) } },
    ) { set(s.copy(sdSource = it?.id.orEmpty())) }
    if (source == null) return

    if (source == SdSource.DIRECTORY) {
        OutlinedTextField(value = s.sdDir, onValueChange = { v -> set(s.copy(sdDir = v.take(400))) },
            label = { Text(stringResource(R.string.vs_sd_dir_label), maxLines = 1) },
            placeholder = { Text("/storage/emulated/0/" + SdCardSpoof.DEFAULT_DIR_NAME) }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }

    var custom by remember { mutableStateOf(SdCardSpoof.isCustom(s.sdSizeMb)) }
    var gbText by remember { mutableStateOf(SdCardSpoof.text(s.sdSizeMb).removeSuffix(" GB").removeSuffix(" MB")) }
    val last = SdCardSpoof.STEPS_MB.size            // the position after the last stop is "custom"
    val idx = if (custom) last else SdCardSpoof.stepIndex(s.sdSizeMb)
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_sd_size)) },
        supportingContent = {
            Column {
                Text(if (custom) stringResource(R.string.vs_sd_custom) + ": " + SdCardSpoof.text(s.sdSizeMb) else SdCardSpoof.text(s.sdSizeMb))
                Slider(value = idx.toFloat(), valueRange = 0f..last.toFloat(), steps = last - 1,
                    onValueChange = {
                        val i = it.roundToInt().coerceIn(0, last)
                        custom = i == last
                        if (i < last) set(s.copy(sdSizeMb = SdCardSpoof.STEPS_MB[i]))
                    })
                if (custom) {
                    val parsed = SdCardSpoof.parseGb(gbText)
                    OutlinedTextField(value = gbText, singleLine = true, isError = parsed == null,
                        onValueChange = { v ->
                            gbText = v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(9)
                            SdCardSpoof.parseGb(gbText)?.let { mb -> set(s.copy(sdSizeMb = mb)) }
                        },
                        label = { Text(stringResource(R.string.vs_sd_custom_hint), maxLines = 1) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth())
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
    SettingsChoiceRow(
        title = stringResource(R.string.vs_sd_brand),
        description = stringResource(R.string.vs_sd_brand_sub),
        value = SdBrand.parse(s.sdBrand) ?: SdBrand.DEFAULT,
        options = SdBrand.entries.toList(),
        label = { it.label },
    ) { set(s.copy(sdBrand = it.id)) }
    SettingsChoiceRow(
        title = stringResource(R.string.vs_sd_kind),
        description = stringResource(R.string.vs_sd_kind_sub),
        value = SdKind.parse(s.sdKind) ?: SdKind.AUTO,
        options = SdKind.entries.toList(),
        label = { if (it == SdKind.AUTO) stringResource(R.string.vs_sd_kind_auto) else it.label },
    ) { set(s.copy(sdKind = it.id)) }
}

@Composable
internal fun <T> SettingsChoiceRow(
    title: String,
    description: String,
    value: T,
    options: List<T>,
    label: @Composable (T) -> String,
    enabled: Boolean = true,
    select: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }

    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        trailingContent = {
            Box {
                TextButton(onClick = { open = true }, enabled = enabled) { Text(label(value)) }
                DropdownMenu(expanded = open && enabled, onDismissRequest = { open = false }) {
                    options.forEach { option ->
                        DropdownMenuItem(text = { Text(label(option)) }, onClick = {
                            open = false
                            select(option)
                        })
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Added for AEmulator Plus (2026-11-21). The memory type the guest reports (LPDDR2 ... LPDDR5X); the amount stays in "Guest RAM". */
@Composable
private fun RamTypePicker(s: VmSettings, set: (VmSettings) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val type = RamType.parse(s.ramType)
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_ram_type)) },
        supportingContent = { Text(stringResource(R.string.vs_ram_type_sub)) },
        trailingContent = {
            Box {
                TextButton(onClick = { menu = true }) { Text(type?.label ?: stringResource(R.string.vs_ram_type_auto)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.vs_ram_type_auto)) }, onClick = { menu = false; set(s.copy(ramType = "")) })
                    RamType.entries.forEach { e ->
                        DropdownMenuItem(text = { Text(e.label) }, onClick = { menu = false; set(s.copy(ramType = e.id)) })
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/** Permissive / enforcing / disabled: what SELinux the guest's kernel has. */
@Composable
private fun SelinuxModePicker(mode: SelinuxMode, set: (SelinuxMode) -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun label(m: SelinuxMode) = when (m) {
        SelinuxMode.PERMISSIVE -> R.string.vs_selinux_permissive
        SelinuxMode.ENFORCING -> R.string.vs_selinux_enforcing
        SelinuxMode.DISABLED -> R.string.vs_selinux_disabled
    }
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_selinux)) },
        supportingContent = {
            Text(stringResource(when (mode) {
                SelinuxMode.PERMISSIVE -> R.string.vs_selinux_permissive_sub
                SelinuxMode.ENFORCING -> R.string.vs_selinux_enforcing_sub
                SelinuxMode.DISABLED -> R.string.vs_selinux_disabled_sub
            }))
        },
        trailingContent = {
            Box {
                TextButton(onClick = { open = true }) { Text(stringResource(label(mode))) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    SelinuxMode.entries.forEach { m ->
                        DropdownMenuItem(text = { Text(stringResource(label(m))) }, onClick = { open = false; set(m) })
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun MemoryModePicker(mode: MemoryMode, set: (MemoryMode) -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun label(m: MemoryMode) = when (m) {
        MemoryMode.LIGHT -> R.string.vs_memory_light
        MemoryMode.MEDIUM -> R.string.vs_memory_medium
        MemoryMode.AGGRESSIVE -> R.string.vs_memory_aggressive
    }
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_memory_mode)) },
        supportingContent = {
            Text(stringResource(when (mode) {
                MemoryMode.LIGHT -> R.string.vs_memory_light_sub
                MemoryMode.MEDIUM -> R.string.vs_memory_medium_sub
                MemoryMode.AGGRESSIVE -> R.string.vs_memory_aggressive_sub
            }))
        },
        trailingContent = {
            Box {
                TextButton(onClick = { open = true }) { Text(stringResource(label(mode))) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    MemoryMode.entries.forEach { m ->
                        DropdownMenuItem(text = { Text(stringResource(label(m))) }, onClick = { open = false; set(m) })
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Disabled / 0° / 180° / no-gyroscope list for the host motion sensors. */
@Composable
private fun GyroLockPicker(mode: Int, set: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val labels = listOf(R.string.vs_gyro_disabled, R.string.vs_gyro_0, R.string.vs_gyro_180, R.string.vs_gyro_none)
        .map { stringResource(it) }
    val current = GyroLock.sanitize(mode)
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_gyro_lock)) },
        supportingContent = { Text(stringResource(R.string.vs_gyro_lock_sub)) },
        trailingContent = {
            Box {
                TextButton(onClick = { open = true }) { Text(labels[current]) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    labels.forEachIndexed { i, label ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { open = false; set(i) })
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Radio technology the fake modem reports (2G ... LTE); only the values the firmware's API level knows are offered. */
@Composable
private fun NetworkTypePicker(tech: Int, api: Int, cdma: Boolean, lteOnCdma: Boolean, modernHal: Boolean, set: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_network)) },
        supportingContent = { Text(stringResource(R.string.vs_network_sub)) },
        trailingContent = {
            Box {
                TextButton(onClick = { open = true }) { Text(NetworkType.label(NetworkType.sanitize(tech, api, cdma, lteOnCdma, modernHal))) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    NetworkType.available(api, cdma, lteOnCdma, modernHal).forEach { e ->
                        DropdownMenuItem(text = { Text(e.label) }, onClick = { open = false; set(e.tech) })
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Added for AEmulator Plus (2026-11-19). The chip the guest reports. A three-item menu: Preset (opens a window with every chip
 * of the image's instruction set, see [SocPresetTable]), Custom (every value editable) and Default (blank: Yellowstone on a Project Tango
 * image, the chip a MediaTek firmware is built for, else the phone's own chip; a chip picked here always wins). See [SocProfiles].
 */
@Composable
private fun SocPicker(img: GuestImage, s: VmSettings, set: (VmSettings) -> Unit) {
    val ctx = LocalContext.current
    val tango = remember(img.id) { SocProfiles.isTangoTree(app.aemu.core.VmPaths(ctx, img.id).root, img.model, img.name) }
    val isa = remember(img.arch) { SocProfiles.isaOf(img.arch) }
    var open by remember { mutableStateOf(false) }
    var window by remember { mutableStateOf(false) }
    val id = SocProfiles.effectiveId(s.soc, tango, isa)
    val isHost = id == SocProfiles.HOST
    // blank, or the "host" an older version stored for the entry that is now called Default
    val socBlank = s.soc.isEmpty() || s.soc == SocProfiles.HOST
    val isCustom = id == SocProfiles.CUSTOM
    val tangoDefault = stringResource(R.string.vs_soc_default, SocProfiles.YELLOWSTONE_SPEC.label)
    val modeLabel = stringResource(when { isHost -> R.string.vs_soc_host; isCustom -> R.string.vs_soc_custom; else -> R.string.vs_soc_preset })
    val chosen: SocSpec? = if (id == SocProfiles.YELLOWSTONE) SocProfiles.YELLOWSTONE_SPEC else SocProfiles.preset(id)
    // what "custom" starts from: the chip that is reported now, else the first chip of this instruction set
    fun seed(): SocSpec = (s.socCustom?.takeIf { it.isa == isa } ?: chosen?.takeIf { it.isa == isa } ?: SocProfiles.presetsFor(isa).let { l -> l.firstOrNull { it.id == "sm8150" } ?: l.first() })
        .copy(id = SocProfiles.CUSTOM, label = "Custom")
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_soc)) },
        supportingContent = { Text(stringResource(R.string.vs_soc_sub)) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
    Box(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(modeLabel, modifier = Modifier.weight(1f), maxLines = 1)
            Text("▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.vs_soc_preset), fontWeight = if (!isHost && !isCustom) FontWeight.Bold else null) },
                onClick = { open = false; window = true })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.vs_soc_custom), fontWeight = if (isCustom) FontWeight.Bold else null) },
                onClick = { open = false; set(s.copy(soc = SocProfiles.CUSTOM, socCustom = seed())) })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.vs_soc_host), fontWeight = if (socBlank) FontWeight.Bold else null) },
                onClick = { open = false; set(s.copy(soc = SocProfiles.DEFAULT)) })
        }
    }
    if (!isHost && !isCustom) {
        // the chip now in force, in one line, and the way to the window again
        val shown = when {
            socBlank && tango -> tangoDefault
            else -> SocProfiles.label(id, s.socCustom)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(shown, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            chosen?.let { Text(socSummary(it), style = MaterialTheme.typography.bodySmall) }
            TextButton(onClick = { window = true }) { Text(stringResource(R.string.vs_soc_change)) }
        }
    }
    if (!s.gpu && (isCustom || (!isHost && chosen?.gpuRenderer?.isNotBlank() == true)))
        Text(stringResource(R.string.vs_soc_gpu_off), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    if (window) SocPresetWindow(
        presets = SocProfiles.presetsFor(isa),
        selected = if (!isHost && !isCustom && !socBlank) id else null,
        tangoDefault = if (tango) tangoDefault else null,
        tangoDefaultOn = tango && socBlank,
        onPick = { p -> window = false; set(s.copy(soc = p.id)) },
        onDefault = { window = false; set(s.copy(soc = SocProfiles.DEFAULT)) },
        onDismiss = { window = false },
    )
    if (isCustom) {
        val spec = s.socCustom?.takeIf { it.isa == isa } ?: seed()
        fun put(v: SocSpec) = set(s.copy(soc = SocProfiles.CUSTOM, socCustom = v))
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SocField("Name", spec.label, 48) { put(spec.copy(label = it)) }
            SocField("ro.soc.manufacturer", spec.manufacturer, 32) { put(spec.copy(manufacturer = it)) }
            SocField("ro.soc.model", spec.model, 32) { put(spec.copy(model = it)) }
            if (isa == SocIsa.X86) {
                val x = spec.x86 ?: X86Cpu(model = 0, modelName = "Intel(R) Atom(TM) CPU")
                fun putX(v: X86Cpu) = put(spec.copy(x86 = v))
                SocField("/proc/cpuinfo model name", x.modelName, 80) { putX(x.copy(modelName = it)) }
                SocField("vendor_id", x.vendorId, 16) { putX(x.copy(vendorId = it)) }
                SocNumber("cpu family", x.family) { putX(x.copy(family = it)) }
                SocNumber("model", x.model) { putX(x.copy(model = it)) }
                SocNumber("stepping", x.stepping) { putX(x.copy(stepping = it)) }
                SocNumber("cache size (KB)", x.cacheKb) { putX(x.copy(cacheKb = it)) }
                SocNumber("cores", x.physicalCores) { c ->
                    val per = (spec.cores / x.physicalCores.coerceAtLeast(1)).coerceAtLeast(1)
                    put(spec.copy(x86 = x.copy(physicalCores = c), clusters = listOf(spec.clusters.first().copy(count = (c * per).coerceIn(1, SocProfiles.MAX_CORES)))))
                }
                SocNumber("threads per core", (spec.cores / x.physicalCores.coerceAtLeast(1)).coerceAtLeast(1)) { t ->
                    put(spec.copy(clusters = listOf(spec.clusters.first().copy(count = (x.physicalCores * t.coerceIn(1, 2)).coerceIn(1, SocProfiles.MAX_CORES)))))
                }
                SocNumber("max MHz", spec.clusters.first().maxMhz) { m -> put(spec.copy(clusters = listOf(spec.clusters.first().copy(maxMhz = m.coerceIn(100, 6000))))) }
                SocField("flags", x.flags, 800) { putX(x.copy(flags = it)) }
            } else {
                SocField("ro.board.platform", spec.platform, 32, token = true) { put(spec.copy(platform = it)) }
                SocField("/proc/cpuinfo Hardware", spec.hardware, 64) { put(spec.copy(hardware = it)) }
                SocField("soc0 family", spec.family, 32) { put(spec.copy(family = it)) }
                SocField("soc0 machine", spec.machine, 32) { put(spec.copy(machine = it)) }
                SocField("soc0 soc_id", spec.socId, 16) { put(spec.copy(socId = it)) }
                SocField("soc0 revision", spec.revision, 16) { put(spec.copy(revision = it)) }
                SocField("soc0 serial_number", spec.serialNumber, 24) { put(spec.copy(serialNumber = it)) }
                Toggle(stringResource(R.string.vs_soc_armv8), stringResource(R.string.vs_soc_armv8_sub), spec.arch >= 8) { put(spec.copy(arch = if (it) 8 else 7)) }
                // the layout is typed as text: it is only stored when every line parses
                var layout by remember { mutableStateOf(SocProfiles.encodeClusters(spec.clusters)) }
                val parsed = SocProfiles.parseClusters(layout)
                OutlinedTextField(
                    value = layout,
                    onValueChange = { v -> layout = v; SocProfiles.parseClusters(v)?.let { c -> put(spec.copy(clusters = c)) } },
                    label = { Text(stringResource(R.string.vs_soc_cores)) },
                    supportingText = { Text(stringResource(if (parsed == null) R.string.vs_soc_cores_bad else R.string.vs_soc_cores_sub)) },
                    isError = parsed == null, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth(),
                )
                SocField("Features", spec.features, 400, hint = stringResource(R.string.vs_soc_features_hint)) { put(spec.copy(features = it)) }
                SocField("BogoMIPS", spec.bogoMips, 12) { put(spec.copy(bogoMips = it)) }
            }
            SocField("GPU vendor (GL_VENDOR)", spec.gpuVendor, 64, hint = stringResource(R.string.vs_soc_gpu_hint)) { put(spec.copy(gpuVendor = it)) }
            SocField("GPU renderer (GL_RENDERER)", spec.gpuRenderer, 96, hint = stringResource(R.string.vs_soc_gpu_hint)) { put(spec.copy(gpuRenderer = it)) }
        }
    }
}

/** One line of what a preset reports: cores and top clock, GPU, process node. */
private fun socSummary(p: SocSpec): String {
    val cpu = if (p.isa == SocIsa.X86 && p.x86 != null) {
        val threads = p.cores
        (if (threads > p.x86.physicalCores) "${p.x86.physicalCores} cores / $threads threads" else "${p.cores} cores") + " · ${p.clusters.maxOf { it.maxMhz }} MHz"
    } else "${p.cores} cores · ${p.clusters.maxOf { it.maxMhz }} MHz"
    return listOf(cpu, p.gpuRenderer.removePrefix("Mesa DRI ").removeSuffix("/PCIe/SSE2"), p.note).filter { it.isNotBlank() }.joinToString(" · ")
}

/**
 * The preset window: a large dialog with a search box over the list of chips (name, cores, clock, GPU, process node).
 * Tapping a chip chooses it and closes the window.
 */
@Composable
private fun SocPresetWindow(
    presets: List<SocSpec>, selected: String?, tangoDefault: String?, tangoDefaultOn: Boolean,
    onPick: (SocSpec) -> Unit, onDefault: () -> Unit, onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(query, presets) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) presets else presets.filter { p -> q.split(' ').all { w -> (p.label + " " + p.model + " " + p.gpuRenderer + " " + p.platform).lowercase().contains(w) } }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.88f),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.vs_soc_preset_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.vs_soc_close)) }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(40) }, singleLine = true,
                    label = { Text(stringResource(R.string.vs_soc_search)) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f)) {
                    if (tangoDefault != null && query.isBlank()) item(key = "tango-default") {
                        SocPresetRow(tangoDefault, stringResource(R.string.vs_soc_default_sub), tangoDefaultOn, onDefault)
                    }
                    items(shown.size, key = { shown[it].id }) { i ->
                        val p = shown[i]
                        SocPresetRow(p.label, socSummary(p), p.id == selected) { onPick(p) }
                    }
                    if (shown.isEmpty()) item(key = "none") {
                        Text(stringResource(R.string.vs_soc_none), modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SocPresetRow(title: String, sub: String, on: Boolean, click: () -> Unit) {
    ListItem(
        headlineContent = { Text(title, fontWeight = if (on) FontWeight.Bold else null) },
        supportingContent = { Text(sub) },
        trailingContent = if (on) ({ Text("✓") }) else null,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().clickable(onClick = click),
    )
}

/** A whole number of the custom x86 chip; letters are ignored. */
@Composable
private fun SocNumber(label: String, value: Int, set: (Int) -> Unit) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { v -> v.filter { it.isDigit() }.take(7).toIntOrNull()?.let(set) },
        label = { Text(label, maxLines = 1) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** One text of the custom chip: printable ASCII, or (a property name) letters, digits and _ - . only. */
@Composable
private fun SocField(label: String, value: String, max: Int, token: Boolean = false, hint: String? = null, set: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> set(if (token) SocSpec.token(v, max) else v.filter { it in ' '..'~' }.take(max)) },
        label = { Text(label, maxLines = 1) },
        supportingText = if (hint != null) ({ Text(hint) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** ro.hardware given to the guest: free text plus a menu of common values; blank = the firmware's own. */
@Composable
private fun HardwarePicker(value: String, set: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        OutlinedTextField(value = value, onValueChange = { set(VmSettings.cleanHardware(it)) },
            label = { Text(stringResource(R.string.vs_hardware)) }, placeholder = { Text(stringResource(R.string.vs_hardware_default)) },
            supportingText = { Text(stringResource(R.string.vs_hardware_sub)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), modifier = Modifier.weight(1f))
        Box {
            TextButton(onClick = { open = true }) { Text(stringResource(R.string.vs_hardware_pick)) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.vs_hardware_default)) }, onClick = { open = false; set("") })
                VmSettings.HARDWARE_PRESETS.forEach { hw ->
                    DropdownMenuItem(text = { Text(hw) }, onClick = { open = false; set(hw) })
                }
            }
        }
    }
}

@Composable
private fun NumField(label: String, value: Int, modifier: Modifier, set: (Int) -> Unit) {
    // The setter rounds/clamps (width and height are forced even, dpi is clamped), so the value that comes back
    // can differ from what was typed: 5 -> 4, 9 -> 8, or a lone "1" -> 2. While the field has focus the typed text
    // must stay as typed; it is only replaced by the stored value once focus leaves (or the value changes elsewhere,
    // e.g. a preset is picked).
    var text by remember { mutableStateOf(value.toString()) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value, focused) { if (!focused) text = value.toString() }
    OutlinedTextField(value = text, onValueChange = { v -> text = v.filter(Char::isDigit).take(4); text.toIntOrNull()?.let(set) },
        label = { Text(label) }, singleLine = true,
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}

/** "Install update package/ZIP": OTAs, whole ROMs over this system, and add-ons such as GApps. */
@Composable
private fun OtaSection(img: GuestImage, busy: Boolean, setBusy: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<app.aemu.core.PackageInstaller.Pending?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    var baseUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var wipe by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { pending?.close() } }
    val pickBase = rememberSingleFilePicker { uri -> if (uri != null) baseUri = uri }
    val pick = rememberSingleFilePicker { uri ->
        picking = false
        if (uri == null) return@rememberSingleFilePicker
        setBusy(true)
        val appCtx = ctx.applicationContext
        message = appCtx.getString(R.string.vs_pkg_checking)
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { app.aemu.core.PackageInstaller.prepare(appCtx, img.id, uri) } }
            setBusy(false)
            result.onSuccess { pending?.close(); pending = it; baseUri = null; wipe = false; message = null }
                .onFailure { message = appCtx.getString(R.string.vs_pkg_failed, it.userMessage(appCtx)) }
        }
    }
    ListItem(
        headlineContent = { Text(stringResource(R.string.vs_pkg_install)) },
        supportingContent = { Text(message ?: stringResource(R.string.vs_pkg_sub)) },
        trailingContent = {
            TextButton(enabled = !busy && !picking, onClick = { picking = true; pick.launch(arrayOf("*/*")) }) {
                Text(stringResource(R.string.vs_ota_button))
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )

    fun runOta(p: app.aemu.core.DeltaOta.Prepared) {
        pending = null
        setBusy(true)
        val appCtx = ctx.applicationContext
        message = appCtx.getString(R.string.vs_ota_working, "")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    p.use { app.aemu.core.DeltaOta.install(appCtx, img.id, it) { stage ->
                        message = appCtx.getString(R.string.vs_ota_working, stage.text(appCtx))
                    } }
                }
            }
            setBusy(false)
            message = result.fold(
                { appCtx.getString(R.string.vs_ota_done, it.toBuild, it.patched, it.added, it.removed) +
                    it.notes.joinToString("") { n -> "\n" + n.text(appCtx) } },
                { appCtx.getString(R.string.vs_pkg_failed, it.userMessage(appCtx)) },
            )
        }
    }

    fun runAddon(a: app.aemu.core.PackageInstaller.Pending.Addon) {
        pending = null
        setBusy(true)
        val appCtx = ctx.applicationContext
        message = appCtx.getString(R.string.vs_ota_working, "")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    a.use { app.aemu.core.PackageInstaller.install(appCtx, img.id, it) { step ->
                        message = appCtx.getString(R.string.vs_ota_working, step)
                    } }
                }
            }
            setBusy(false)
            message = result.fold(
                { appCtx.getString(R.string.vs_pkg_done, it) },
                { appCtx.getString(R.string.vs_pkg_failed, it.userMessage(appCtx)) },
            )
        }
    }

    val cancel: () -> Unit = { pending?.close(); pending = null }
    when (val item = pending) {
        null -> {}
        is app.aemu.core.PackageInstaller.Pending.Update -> {
            val p = item.prepared
            AlertDialog(
                onDismissRequest = cancel,
                title = { Text(stringResource(R.string.vs_ota_confirm_title)) },
                text = {
                    val base = stringResource(R.string.vs_ota_confirm, p.fromBuild, p.toBuild)
                    androidx.compose.foundation.layout.Column {
                        Text(if (p.partial) base + "\n\n" + stringResource(R.string.vs_ota_partial) else base)
                        if (p.needsBase.isNotEmpty()) {
                            Text("\n" + stringResource(R.string.vs_ota_needs_base, p.needsBase.joinToString()))
                            TextButton(onClick = { pickBase.launch(arrayOf("*/*")) }) {
                                Text(baseUri?.let { stringResource(R.string.vs_ota_base_chosen) } ?: stringResource(R.string.vs_ota_pick_base))
                            }
                        }
                    }
                },
                dismissButton = { TextButton(onClick = cancel) { Text(stringResource(R.string.cancel)) } },
                confirmButton = { TextButton(enabled = p.needsBase.isEmpty() || baseUri != null, onClick = { p.base = baseUri; runOta(p) }) {
                    Text(stringResource(R.string.vs_ota_confirm_ok))
                } },
            )
        }
        is app.aemu.core.PackageInstaller.Pending.Rom -> AlertDialog(
            onDismissRequest = cancel,
            title = { Text(stringResource(R.string.vs_pkg_rom_title)) },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(stringResource(R.string.vs_pkg_rom_confirm, item.name))
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = wipe, onCheckedChange = { wipe = it })
                        Text(stringResource(R.string.vs_pkg_wipe))
                    }
                }
            },
            dismissButton = { TextButton(onClick = cancel) { Text(stringResource(R.string.cancel)) } },
            confirmButton = { TextButton(onClick = { item.prepared.wipeData = wipe; runOta(item.prepared) }) {
                Text(stringResource(R.string.vs_ota_confirm_ok))
            } },
        )
        is app.aemu.core.PackageInstaller.Pending.Addon -> AlertDialog(
            onDismissRequest = cancel,
            title = { Text(stringResource(R.string.vs_pkg_addon_title)) },
            text = {
                val what = item.plan.packages.joinToString().ifEmpty { item.name }
                Text(stringResource(R.string.vs_pkg_addon_confirm, what))
            },
            dismissButton = { TextButton(onClick = cancel) { Text(stringResource(R.string.cancel)) } },
            confirmButton = { TextButton(onClick = { runAddon(item) }) { Text(stringResource(R.string.vs_ota_confirm_ok)) } },
        )
    }
}

/** Type, host, port and optional login of the VM's proxy (setting "Proxy"). */
@Composable
private fun SocksFields(s: VmSettings, set: (VmSettings) -> Unit) {
    var show by remember { mutableStateOf(false) }
    var portText by remember { mutableStateOf(s.socksPort.toString()) }
    val type = app.aemu.socks.ProxyType.of(s.proxyType)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        app.aemu.socks.ProxyType.entries.forEach { t ->
            FilterChip(selected = type == t, label = { Text(t.label) }, onClick = {
                // the port follows the type as long as it is still the old type's usual one
                val port = if (s.socksPort == type.defaultPort) t.defaultPort else s.socksPort
                portText = port.toString()
                set(s.copy(proxyType = t.id, socksPort = port))
            })
        }
    }
    val hostMissing = s.socksHost.isBlank()
    val portOk = portText.toIntOrNull()?.let { it in 1..65535 } == true
    OutlinedTextField(value = s.socksHost, onValueChange = { set(s.copy(socksHost = VmSettings.cleanSocksHost(it))) },
        label = { Text(stringResource(R.string.vs_socks_host)) }, placeholder = { Text("127.0.0.1") }, singleLine = true,
        isError = hostMissing,
        supportingText = if (hostMissing) ({ Text(stringResource(R.string.vs_socks_need_host)) }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    OutlinedTextField(value = portText, onValueChange = { v ->
            val t = v.filter(Char::isDigit).take(5)
            portText = t
            t.toIntOrNull()?.takeIf { it in 1..65535 }?.let { set(s.copy(socksPort = it)) }
        },
        label = { Text(stringResource(R.string.vs_socks_port)) }, singleLine = true, isError = !portOk,
        supportingText = if (!portOk) ({ Text(stringResource(R.string.vs_socks_need_port)) }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    OutlinedTextField(value = s.socksUser, onValueChange = { set(s.copy(socksUser = it.take(255))) },
        label = { Text(stringResource(R.string.vs_socks_user)) }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    if (s.socksUser.isNotEmpty()) OutlinedTextField(value = s.socksPass, onValueChange = { set(s.copy(socksPass = it.take(255))) },
        label = { Text(stringResource(R.string.vs_socks_pass)) }, singleLine = true,
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = { TextButton(onClick = { show = !show }) { Text(stringResource(if (show) R.string.vs_wifi_hide else R.string.vs_wifi_show)) } },
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
}
