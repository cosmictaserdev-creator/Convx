/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.studio

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.layout.statusBarsPadding
import com.convx.music.constants.ReduceDynamicBlurKey
import com.convx.music.utils.rememberPreference
import com.convx.music.ui.utils.Motion
import com.convx.player.engine.action.ActionSink
import com.convx.player.engine.look.PlayerLook
import androidx.compose.foundation.background
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.convx.music.constants.PresetCategory
import com.convx.music.ui.player.BottomSheetPlayer
import com.convx.music.ui.player.LocalPlayerPreview
import com.convx.music.ui.player.PlayerBackgroundChoice
import com.convx.music.ui.player.PlayerLookSpec
import com.convx.music.ui.player.PlayerPreviewOverrides
import com.convx.music.ui.player.look.iconChoices
import com.convx.music.ui.player.look.HardwareFinishes
import com.convx.music.ui.screens.settings.diy.DiyEditorScreen
import com.convx.music.utils.preset.PresetStore
import com.convx.player.engine.look.ElementTypes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.convx.music.ui.player.look.color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.navigation.NavController
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.LocalPlayerTones
import com.convx.music.ui.player.look.LookStore
import com.convx.music.ui.player.look.PlayerCanvas
import com.convx.music.ui.player.look.PlayerPresetStore
import com.convx.music.ui.player.look.rememberActiveLook
import com.convx.music.ui.player.look.rememberPlayerTones
import com.convx.music.utils.dataStore
import com.convx.player.engine.grid.Orientation
import com.convx.player.engine.look.LegacyDesign
import com.convx.player.engine.look.PlayerPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Browse player designs or open an editable preview of a look.
 */
@Composable
fun PlayerStudioScreen(navController: NavController, startWithStickers: Boolean = false) =
    PlayerStudioContent(navController, startWithStickers = startWithStickers)

@Composable
internal fun PlayerStudioContent(
    navController: NavController,
    playerPicker: StudioPickerPosition? = null,
    playerProgress: (() -> Float)? = null,
    playerClosing: Boolean = false,
    currentPlayerPresetId: String? = null,
    onClosePlayer: () -> Unit = {},
    onApplyLiveLook: (PlayerLook?) -> Unit = {},
    onReady: () -> Unit = {},
    startWithStickers: Boolean = false,
) {
    val connection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val active = rememberActiveLook()
    val state = remember { StudioEditState(active) }
    var editing by remember { mutableStateOf(false) }
    var stickersOpen by remember { mutableStateOf(false) }
    var backgroundOnlyPreset by remember { mutableStateOf<PlayerPreset?>(null) }
    var backgroundDraft by remember { mutableStateOf<PlayerBackgroundChoice?>(null) }
    var inspecting by remember { mutableStateOf<String?>(null) }
    var focusedElement by remember { mutableStateOf<String?>(null) }
    var focusPoint by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    var applying by remember { mutableStateOf(false) }
    val (reduceSetting) = rememberPreference(ReduceDynamicBlurKey, false)
    val reduced = reduceSetting || !android.animation.ValueAnimator.areAnimatorsEnabled()
    val zoom by animateFloatAsState(
        if (inspecting != null) 1f else 0f,
        animationSpec = Motion.gate(reduced, Motion.select()),
        finishedListener = { if (it == 0f && inspecting == null) focusedElement = null },
        label = "Studio element focus",
    )
    val position = playerPicker ?: remember { StudioPickerPosition() }
    val entry = remember { Animatable(0f) }
    val transition = playerProgress ?: { entry.value }

    fun close() {
        if (playerPicker != null) onClosePlayer() else navController.navigateUp()
    }

    fun setEditing(value: Boolean) {
        inspecting = null
        editing = value
        if (!value) backgroundDraft = null
    }
    val wideDevice = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    var landscape by remember(wideDevice) { mutableStateOf(wideDevice) }
    var gallery by remember { mutableStateOf(false) }
    var replacing by remember { mutableStateOf<String?>(null) }
    var dock by remember { mutableStateOf<StudioDock?>(null) }
    val pendingLook = com.convx.music.ui.player.look.LookSharing.pending
    val orientation = if (landscape) Orientation.Landscape else Orientation.Portrait
    var presets by remember { mutableStateOf(emptyList<PlayerPreset>()) }
    var current by remember { mutableStateOf<String?>(null) }
    val accent = AppTheme.colorScheme.primary

    val livePresetId by rememberUpdatedState(currentPlayerPresetId)
    LaunchedEffect(Unit) {
        val preferences = context.dataStore.data.first()
        val available = withContext(Dispatchers.IO) { PlayerPresetStore.all(context) }
        val activeId = livePresetId ?: PlayerPresetStore.currentId(preferences)
        val selected = available.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        position.liveIndex = selected
        position.page = selected.toFloat()
        current = available.getOrNull(selected)?.id
        presets = available
        if (startWithStickers) stickersOpen = true
        if (playerPicker != null) {
            repeat(2) { withFrameNanos { } }
            onReady()
        } else {
            entry.animateTo(1f, Motion.gate(reduced, StudioCardSpring))
        }
    }
    val elementContext = remember(connection) {
        ElementContext(connection, ActionSink { _, _ -> }, interactive = false)
    }
    val tones = rememberPlayerTones(connection)
    val metadata by connection.mediaMetadata.collectAsStateWithLifecycle()
    val playing by connection.isPlaying.collectAsStateWithLifecycle()
    val (background) = com.convx.music.utils.rememberEnumPreference(
        com.convx.music.constants.PlayerBackgroundStyleKey,
        com.convx.music.constants.PlayerBackgroundStyle.GRADIENT,
    )
    val (staticColor) = rememberPreference(com.convx.music.constants.PlayerStaticColorKey, 0xFF1A1A1A.toInt())
    val (gradientStops) = rememberPreference(com.convx.music.constants.PlayerGradientStopsKey, "")
    val (gradientAngle) = rememberPreference(com.convx.music.constants.PlayerGradientAngleKey, 90f)
    val savedBackground = PlayerBackgroundChoice(background, staticColor, gradientStops, gradientAngle)
    val liveBackground = backgroundDraft ?: savedBackground
    val spec = PlayerLookSpec(
        com.convx.music.ui.player.PlayerDesign.CARD, liveBackground.style,
        com.convx.music.constants.SliderStyle.DEFAULT, com.convx.music.constants.PlayerLook.SQUARED,
        Color(liveBackground.color), com.convx.music.ui.theme.decodeGradientStops(liveBackground.stops),
        liveBackground.angle, thumbnailShadow = false, showUpNext = false,
    )
    val customLayout = state.look.id.startsWith("user-") && state.look.basedOn == null
    var editorSize by remember { mutableStateOf(IntSize.Zero) }
    val previewLayer = rememberGraphicsLayer()
    var capturePreview by remember { mutableStateOf(false) }
    val selectedPreset = presets.getOrNull(position.page.toIntRounded().coerceIn(0, presets.lastIndex.coerceAtLeast(0)))

    fun applyPreset(preset: PlayerPreset) {
        if (applying || playerClosing) return
        applying = true
        scope.launch {
            try {
                if (playerPicker != null) {
                    val changed = preset.id != current
                    position.liveIndex = presets.indexOf(preset)
                    position.page = position.liveIndex.toFloat()
                    if (changed) {
                        position.handoff = 1f
                        onApplyLiveLook((preset as? PlayerPreset.Composed)?.look)
                        PlayerPresetStore.apply(context, preset)
                        repeat(3) { withFrameNanos { } }
                    }
                    onClosePlayer()
                } else {
                    PlayerPresetStore.apply(context, preset)
                    current = preset.id
                    if (preset is PlayerPreset.Composed) state.open(preset.look)
                    Toast.makeText(context, R.string.player_studio_applied, Toast.LENGTH_SHORT).show()
                }
            } finally {
                applying = false
            }
        }
    }

    fun dismissPanel() {
        if (backgroundOnlyPreset != null) {
            backgroundOnlyPreset = null
            backgroundDraft = null
        }
        inspecting = null
        dock = null
        gallery = false
        replacing = null
    }

    val panel: StudioPanel? = when {
        backgroundOnlyPreset != null -> StudioPanel.StockBackground(backgroundOnlyPreset!!)
        inspecting != null -> StudioPanel.Element(inspecting!!)
        dock != null -> StudioPanel.Dock(dock!!, state.selected)
        gallery -> StudioPanel.Gallery(replacing)
        else -> null
    }
    BackHandler(enabled = !stickersOpen && (panel != null || playerPicker != null || editing)) {
        if (playerClosing) return@BackHandler
        when {
            panel != null -> dismissPanel()
            editing -> setEditing(false)
            else -> close()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = !editing && backgroundOnlyPreset == null && pendingLook == null,
            enter = fadeIn(Motion.gate(reduced, Motion.appear())),
            exit = fadeOut(Motion.gate(reduced, Motion.appear())),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().then(if (playerPicker == null) Modifier.background(Color.Black) else Modifier)) {
                val wide = maxWidth > maxHeight
                val footerY = maxHeight * if (wide) 0.755f else 0.825f
                StudioPresetPicker(
                    presets = presets,
                    position = position,
                    transition = transition,
                    liveSheet = playerPicker != null,
                    reducedMotion = reduced,
                    enabled = !editing && !applying && !playerClosing && !stickersOpen,
                    onPick = ::applyPreset,
                    preview = { preset ->
                        val locked = PlayerPresetStore.lockedDesign(preset)
                        if (locked != null) {
                            StudioStockPreview(navController, preset, locked, savedBackground)
                        } else if (preset is PlayerPreset.Composed) {
                            StudioPreview(
                                preset.look, metadata?.thumbnailUrl, savedBackground.style, elementContext, tones,
                                applySystemInsets = playerPicker != null, spec = spec.withBackground(savedBackground),
                            )
                        }
                    },
                )
                StudioSelectorHeader(
                    name = selectedPreset?.let { presetName(it) }.orEmpty(),
                    reducedMotion = reduced,
                    onClose = ::close,
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                        .graphicsLayer {
                            val t = transition().coerceIn(0f, 1f)
                            alpha = t
                            if (!reduced) translationY = -42.dp.toPx() * (1f - t)
                        },
                )
                selectedPreset?.let { preset ->
                    Column(
                        Modifier.align(Alignment.TopCenter).offset(y = footerY)
                            .widthIn(max = 440.dp).fillMaxWidth().padding(horizontal = 30.dp, vertical = 16.dp)
                            .graphicsLayer {
                                val t = transition().coerceIn(0f, 1f)
                                alpha = t
                                if (!reduced) translationY = 64.dp.toPx() * (1f - t)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(15.dp),
                    ) {
                        Canvas(Modifier.size((presets.size * 11).dp, 5.dp)) {
                            val step = 11.dp.toPx()
                            val left = (size.width - (presets.lastIndex * step)) / 2
                            for (i in presets.indices) {
                                val near = (1f - abs(position.page - i)).coerceIn(0f, 1f)
                                drawCircle(Color.White.copy(alpha = 0.32f + 0.68f * near), 2.5.dp.toPx(),
                                    Offset(left + i * step, size.height / 2f))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioSelectorButton(stringResource(R.string.edit), !applying && !playerClosing,
                                modifier = Modifier.weight(1f), onClick = {
                                    backgroundDraft = savedBackground
                                    if (PlayerPresetStore.lockedDesign(preset) != null) {
                                        backgroundOnlyPreset = preset
                                    } else if (preset is PlayerPreset.Composed) {
                                        state.open(preset.look)
                                        gallery = false
                                        dock = null
                                        setEditing(true)
                                    }
                                })
                            StudioSelectorButton(stringResource(R.string.studio_use_design), !applying && !playerClosing,
                                modifier = Modifier.weight(1f), onClick = { applyPreset(preset) })
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = backgroundOnlyPreset,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                fadeIn(Motion.gate(reduced, Motion.appear())) togetherWith
                    fadeOut(Motion.gate(reduced, Motion.appearExit()))
            },
            label = "Studio background preview",
        ) { stockPreview ->
            val stockDesign = stockPreview?.let(PlayerPresetStore::lockedDesign)
            if (stockPreview != null && stockDesign != null) {
                StudioStockPreview(navController, stockPreview, stockDesign, liveBackground)
            }
        }

        AnimatedVisibility(
            visible = editing || pendingLook != null,
            enter = fadeIn(Motion.gate(reduced, Motion.appear())),
            exit = fadeOut(Motion.gate(reduced, Motion.appear())),
        ) {
            Box(Modifier.fillMaxSize()) {
            StudioEditorBackdrop(state.look, liveBackground, spec, metadata?.thumbnailUrl, Modifier.fillMaxSize(), { zoom }, reduced)
            Column(Modifier.fillMaxSize().onSizeChanged { editorSize = it }.safeDrawingPadding()) {
                TopBar(
                    canUndo = editing && state.canUndo,
                    canRedo = editing && state.canRedo,
                    canSave = (state.edited || liveBackground != savedBackground) && !applying,
                    onBack = { if (editing) setEditing(false) else close() },
                    onUndo = state::undo,
                    onRedo = state::redo,
                    onSave = {
                        if (applying) return@TopBar
                        applying = true
                        scope.launch {
                            try {
                                val toSave = state.forSaving(System.currentTimeMillis())
                                val saved = withContext(Dispatchers.IO) { LookStore.save(context, toSave) }
                                if (saved) {
                                    capturePreview = true
                                    repeat(2) { withFrameNanos { } }
                                    val thumbnail = runCatching { previewLayer.toImageBitmap().asAndroidBitmap() }.getOrNull()
                                    capturePreview = false
                                    PlayerPresetStore.apply(context, PlayerPreset.Composed(toSave), liveBackground)
                                    withContext(Dispatchers.IO) {
                                        PresetStore.capture(context, toSave.name, setOf(PresetCategory.PLAYER, PresetCategory.PLAYER_ICONS), thumbnail, lookOverride = toSave)
                                    }
                                    state.open(toSave)
                                    current = toSave.id
                                    presets = withContext(Dispatchers.IO) { PlayerPresetStore.all(context) }
                                    val index = presets.indexOfFirst { it.id == toSave.id }.coerceAtLeast(0)
                                    position.liveIndex = index
                                    position.page = index.toFloat()
                                    onApplyLiveLook(toSave)
                                    setEditing(false)
                                }
                                Toast.makeText(
                                    context,
                                    if (saved) R.string.player_studio_saved else R.string.player_studio_save_failed,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } catch (failure: java.io.IOException) {
                                Toast.makeText(context, R.string.player_studio_save_failed, Toast.LENGTH_SHORT).show()
                            } finally {
                                capturePreview = false
                                applying = false
                            }
                        }
                    },
                )
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                        .zIndex(if (focusedElement != null) 1f else 0f),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .aspectRatio(if (landscape) 1f / PHONE_ASPECT else PHONE_ASPECT)
                            .graphicsLayer {
                                if (pendingLook == null) {
                                    val cover = maxOf(
                                        editorSize.width / size.width.coerceAtLeast(1f),
                                        editorSize.height / size.height.coerceAtLeast(1f),
                                        1f,
                                    )
                                    val amount = zoom.coerceIn(0f, 1f)
                                    scaleX = 1f + (cover - 1f) * amount
                                    scaleY = scaleX
                                }
                                shape = RoundedCornerShape(30.dp)
                                clip = focusedElement == null
                            }
                            .background(Color(0xFF111111)),
                    ) {
                        Box(
                            Modifier.fillMaxSize().then(
                                if (capturePreview) Modifier.drawWithContent {
                                    previewLayer.record { this@drawWithContent.drawContent() }
                                    drawLayer(previewLayer)
                                } else Modifier,
                            ).graphicsLayer {
                                val amount = zoom
                                scaleX = 1f + 0.29f * amount
                                scaleY = scaleX
                                val subjectX = 0.5f + (focusPoint.x - 0.5f) * scaleX
                                val subjectY = 0.5f + (focusPoint.y - 0.5f) * scaleY
                                translationX = (focusPoint.x + (0.50f - focusPoint.x) * amount - subjectX) * size.width
                                translationY = (focusPoint.y + (0.31f - focusPoint.y) * amount - subjectY) * size.height
                            },
                        ) {
                            if (state.look.nodes.none { it.type == com.convx.player.engine.look.ElementTypes.BACKGROUND }) {
                                com.convx.music.ui.player.PlayerBackdropPreview(
                                    liveBackground.style, metadata?.thumbnailUrl, playing, spec = spec,
                                    modifier = Modifier.fillMaxSize().studioFocusBlur({ zoom }, reduced),
                                )
                            }
                            CompositionLocalProvider(LocalPlayerTones provides tones) {
                                PlayerCanvas(
                                    look = state.look,
                                    context = elementContext,
                                    applySystemInsets = false,
                                    editPlacement = { state.editPlacement },
                                    animateLayout = false,
                                    focusedElement = focusedElement,
                                    focusAmount = { zoom },
                                    overlay = { laidOut, frame ->
                                        if (editing && inspecting == null) {
                                            StudioEditOverlay(state, laidOut, frame, accent, reduced, layoutEditable = customLayout) { id, point ->
                                                val element = state.node(id)
                                                if (customLayout || element?.iconChoices()?.isNotEmpty() == true ||
                                                    element?.let { HardwareFinishes.options(it).isNotEmpty() } == true
                                                ) {
                                                    focusPoint = point
                                                    focusedElement = id
                                                    inspecting = id
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                            val stickers = com.convx.music.ui.player.customize.rememberDiyLayout()
                            val stickerOrientation = if (landscape) com.convx.music.ui.player.customize.DiyOrientation.LANDSCAPE
                                else com.convx.music.ui.player.customize.DiyOrientation.PORTRAIT
                            com.convx.music.ui.player.customize.DiyDesignCanvas(stickerOrientation, Modifier.fillMaxSize()) {
                                com.convx.music.ui.player.customize.DiyStickerLayer(layout = stickers, orientation = stickerOrientation)
                            }
                        }
                    }
                }
                val selected = state.selected
                val panel = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                when {
                    pendingLook != null -> StudioImportPanel(
                        name = pendingLook.name,
                        onAdd = {
                            scope.launch {
                                val added = withContext(Dispatchers.IO) { com.convx.music.ui.player.look.LookSharing.accept(context, pendingLook) }
                                com.convx.music.ui.player.look.LookSharing.pending = null
                                presets = withContext(Dispatchers.IO) { PlayerPresetStore.all(context) }
                                if (added != null) {
                                    state.open(added)
                                    position.page = presets.indexOfFirst { it.id == added.id }.coerceAtLeast(0).toFloat()
                                }
                                Toast.makeText(context, if (added != null) R.string.studio_import_added else R.string.studio_import_invalid, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onCancel = { com.convx.music.ui.player.look.LookSharing.pending = null },
                        modifier = panel,
                    )
                    editing -> {
                        Text(
                            text = stringResource(R.string.player_studio_edit_hint),
                            color = Color.White.copy(alpha = 0.6f),
                            style = AppTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(androidx.compose.foundation.rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (customLayout) {
                                Pill(stringResource(R.string.studio_add), enabled = true, onClick = { replacing = null; gallery = true })
                            }
                            if (customLayout && selected != null && state.cells(selected, orientation) != null) {
                                Pill(stringResource(R.string.studio_align), enabled = true, onClick = { dock = StudioDock.Alignment })
                            }
                            if (state.look.nodes.none { it.type == ElementTypes.BACKGROUND }) {
                                Pill(stringResource(R.string.studio_background), enabled = true, onClick = { dock = StudioDock.Background })
                            }
                            if (customLayout) Pill(stringResource(R.string.studio_tab_motion), enabled = true, onClick = { dock = StudioDock.Motion })
                            Pill(stringResource(R.string.studio_stickers), enabled = true, onClick = { stickersOpen = true })
                            Pill(
                                stringResource(if (landscape) R.string.studio_portrait else R.string.studio_landscape),
                                enabled = true,
                                onClick = { landscape = !landscape; state.selected = null },
                            )
                            Pill(stringResource(R.string.studio_share), enabled = true, onClick = { com.convx.music.ui.player.look.LookSharing.share(context, state.look) })
                        }
                    }
                }
            }
            }
        }

        val panelColor = studioPanelColor(
            if (backgroundOnlyPreset != null) null else state.look,
            liveBackground,
            tones.surface,
        )
        StudioEditSheet(panel, panelColor, reduced, ::dismissPanel, Modifier.zIndex(2f)) { shown ->
            val sheetModifier = Modifier.fillMaxSize()
            when (shown) {
                is StudioPanel.StockBackground -> StudioBackgroundEditor(
                    liveBackground, spec, metadata?.thumbnailUrl, { backgroundDraft = it },
                    onDone = {
                        if (!applying) {
                            applying = true
                            scope.launch {
                                try {
                                    val preset = shown.preset
                                    PlayerPresetStore.apply(context, preset, liveBackground)
                                    current = preset.id
                                    position.liveIndex = presets.indexOf(preset)
                                    position.page = position.liveIndex.toFloat()
                                    if (playerPicker != null) {
                                        position.handoff = 1f
                                        onApplyLiveLook((preset as? PlayerPreset.Composed)?.look)
                                        repeat(3) { withFrameNanos { } }
                                        onClosePlayer()
                                    }
                                    dismissPanel()
                                } finally {
                                    applying = false
                                }
                            }
                        }
                    },
                    modifier = sheetModifier,
                )
                is StudioPanel.Element -> {
                    val node = state.node(shown.id)
                    if (node != null && HardwareFinishes.options(node).isNotEmpty()) {
                        StudioHardwareFinishes(state, shown.id, ::dismissPanel, sheetModifier)
                    } else if (node?.iconChoices()?.isNotEmpty() == true) {
                        StudioIconEditor(state, shown.id, ::dismissPanel, sheetModifier)
                    } else {
                        StudioInspector(
                            state = state,
                            nodeId = shown.id,
                            orientation = orientation,
                            onChangeAction = { inspecting = null; replacing = shown.id; gallery = true },
                            onDone = ::dismissPanel,
                            modifier = sheetModifier,
                        )
                    }
                }
                is StudioPanel.Dock -> when (shown.value) {
                    StudioDock.Background -> StudioBackgroundEditor(
                        liveBackground, spec, metadata?.thumbnailUrl, { backgroundDraft = it }, ::dismissPanel, sheetModifier,
                    )
                    StudioDock.Motion -> StudioMotionPanel(state, ::dismissPanel, sheetModifier)
                    StudioDock.Alignment -> shown.selected?.let {
                        StudioAlignmentPanel(state, it, orientation, ::dismissPanel, sheetModifier)
                    }
                }
                is StudioPanel.Gallery -> StudioGallery(state, shown.replacing, ::dismissPanel, sheetModifier)
            }
        }
        AnimatedVisibility(
            visible = stickersOpen,
            enter = if (wideDevice) slideInHorizontally(Motion.gate(reduced, Motion.appear())) { it }
                else slideInVertically(Motion.gate(reduced, Motion.appear())) { it },
            exit = if (wideDevice) slideOutHorizontally(Motion.gate(reduced, Motion.appearExit())) { it }
                else slideOutVertically(Motion.gate(reduced, Motion.appearExit())) { it },
            modifier = Modifier.fillMaxSize().zIndex(3f),
        ) {
            BackHandler(enabled = stickersOpen) { stickersOpen = false }
            DiyEditorScreen(
                navController,
                onClose = { stickersOpen = false },
                playerPreview = {
                    val preset = selectedPreset
                    val locked = preset?.let(PlayerPresetStore::lockedDesign)
                    if (locked != null && preset != null) {
                        StudioStockPreview(navController, preset, locked, liveBackground, showStickers = false)
                    } else {
                        val previewLook = if (editing) state.look else (preset as? PlayerPreset.Composed)?.look ?: active
                        StudioPreview(previewLook, metadata?.thumbnailUrl, liveBackground.style, elementContext, tones,
                            applySystemInsets = true, spec = spec)
                    }
                },
            )
        }
    }
}

private sealed interface StudioPanel {
    data class StockBackground(val preset: PlayerPreset) : StudioPanel
    data class Element(val id: String) : StudioPanel
    data class Dock(val value: StudioDock, val selected: String?) : StudioPanel
    data class Gallery(val replacing: String?) : StudioPanel
}

private fun studioPanelColor(look: PlayerLook?, background: PlayerBackgroundChoice, fallback: Color): Color {
    val authored = look?.nodes?.firstOrNull { it.type == ElementTypes.BACKGROUND }?.color("color", fallback)
    val base = authored ?: when (background.style) {
        com.convx.music.constants.PlayerBackgroundStyle.STATIC -> Color(background.color)
        com.convx.music.constants.PlayerBackgroundStyle.CUSTOM_GRADIENT ->
            com.convx.music.ui.theme.decodeGradientStops(background.stops).last()
        else -> fallback
    }
    return lerp(Color(0xFF1C1C22), base, 0.42f)
}

@Composable
private fun StudioEditorBackdrop(
    look: PlayerLook,
    background: PlayerBackgroundChoice,
    spec: PlayerLookSpec,
    artworkUrl: String?,
    modifier: Modifier,
    amount: () -> Float,
    reduced: Boolean,
) {
    val artworkBackground = look.nodes.firstOrNull { it.type == ElementTypes.BACKGROUND }
    val backdrop = modifier.studioFocusBlur(amount, reduced)
    if (artworkBackground != null) {
        Box(backdrop.background(artworkBackground.color("color", Color.Black)))
    } else {
        com.convx.music.ui.player.PlayerBackdropPreview(
            background.style, artworkUrl, false, spec, backdrop, heroArtwork = false,
        )
    }
}

private fun Modifier.studioFocusBlur(amount: () -> Float, reduced: Boolean): Modifier =
    if (reduced || android.os.Build.VERSION.SDK_INT < 31) this else graphicsLayer {
        val radius = 16.dp.toPx() * amount().coerceIn(0f, 1f)
        renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
    }

@Composable
private fun StudioStockPreview(
    navController: NavController,
    preset: PlayerPreset,
    design: LegacyDesign,
    background: PlayerBackgroundChoice,
    showStickers: Boolean = true,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().clearAndSetSemantics { }.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        },
    ) {
        val state = com.convx.music.ui.component.rememberBottomSheetState(
            dismissedBound = 0.dp,
            expandedBound = maxHeight,
            collapsedBound = 0.dp,
            initialAnchor = com.convx.music.ui.component.expandedAnchor,
            animateOnMount = false,
        )
        val (pureBlack) = rememberPreference(com.convx.music.constants.PureBlackKey, false)
        val look = (preset as? PlayerPreset.Composed)?.look
        CompositionLocalProvider(LocalPlayerPreview provides PlayerPreviewOverrides(design, background, look)) {
            BottomSheetPlayer(state, navController, Modifier.fillMaxSize(), pureBlack = pureBlack,
                showDiyStickers = showStickers, isPreviewOnly = true)
        }
    }
}

private fun Float.toIntRounded() = kotlin.math.round(this).toInt()

@Composable
private fun StudioSelectorHeader(name: String, reducedMotion: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp).height(42.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).size(34.dp).clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.arrow_back_ios), stringResource(R.string.back_button_desc),
                tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.studio_styles), color = Color.White, style = AppTheme.typography.titleMedium)
            AnimatedContent(
                name, transitionSpec = {
                    fadeIn(Motion.gate(reducedMotion, Motion.appear())) togetherWith
                        fadeOut(Motion.gate(reducedMotion, Motion.appear()))
                }, label = "Studio style name",
            ) { value ->
                Text(value, color = Color.White.copy(alpha = 0.62f), style = AppTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun StudioSelectorButton(label: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, style = AppTheme.typography.bodyMedium)
    }
}

@Composable
private fun TopBar(
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    canSave: Boolean = false,
    onBack: () -> Unit,
    onUndo: (() -> Unit)? = null,
    onRedo: (() -> Unit)? = null,
    onSave: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.arrow_back), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.player_studio_title), color = Color.White, style = AppTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (onUndo != null && onRedo != null && onSave != null) {
            Pill(stringResource(R.string.undo), enabled = canUndo, onClick = onUndo)
            Spacer(Modifier.width(6.dp))
            Pill(stringResource(R.string.player_studio_redo), enabled = canRedo, onClick = onRedo)
            Spacer(Modifier.width(6.dp))
            Pill(stringResource(R.string.save), enabled = canSave, onClick = onSave, strong = true)
        }
    }
}

@Composable
private fun Pill(label: String, enabled: Boolean, onClick: () -> Unit, strong: Boolean = false) {
    val fill = if (strong && enabled) Color.White else Color.White.copy(alpha = 0.12f)
    val ink = if (strong && enabled) Color.Black else Color.White
    Box(
        Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(fill)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = ink, style = AppTheme.typography.bodyMedium)
    }
}

@Composable
private fun StudioPreview(
    look: PlayerLook,
    artworkUrl: String?,
    background: com.convx.music.constants.PlayerBackgroundStyle,
    context: ElementContext,
    tones: com.convx.music.ui.player.V2Tones,
    applySystemInsets: Boolean,
    spec: PlayerLookSpec,
) {
    Box(Modifier.fillMaxSize()) {
        if (look.nodes.none { it.type == com.convx.player.engine.look.ElementTypes.BACKGROUND }) {
            com.convx.music.ui.player.PlayerBackdropPreview(
                background, artworkUrl, false, spec = spec, modifier = Modifier.fillMaxSize(),
            )
        }
        CompositionLocalProvider(LocalPlayerTones provides tones) {
            PlayerCanvas(look, context, applySystemInsets = applySystemInsets, animateLayout = false)
        }
    }
}

@Composable
internal fun presetName(preset: PlayerPreset): String = when (preset) {
    is PlayerPreset.Composed -> preset.look.name
    is PlayerPreset.Legacy -> stringResource(R.string.player_studio_classic_name, stringResource(
        when (preset.design) {
            LegacyDesign.Card -> R.string.player_theme_card
            LegacyDesign.Vinyl -> R.string.player_theme_vinyl
            LegacyDesign.Clover -> R.string.player_theme_clover
            LegacyDesign.AppleSquared -> R.string.player_studio_design_apple_squared
            LegacyDesign.AppleHero -> R.string.player_studio_design_apple_hero
        },
    ))
}

private enum class StudioDock { Background, Motion, Alignment }

const val PLAYER_STUDIO_ROUTE = "player/studio"

// The reference phone the players are designed on: 393 by 852 dp.
private const val PHONE_ASPECT = 393f / 852f
