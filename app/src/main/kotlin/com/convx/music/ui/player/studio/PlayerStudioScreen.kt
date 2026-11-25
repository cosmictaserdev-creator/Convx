/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.studio

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.LocalPlayerTones
import com.convx.music.ui.player.look.LookStore
import com.convx.music.ui.player.look.PlayerActionRouter
import com.convx.music.ui.player.look.PlayerCanvas
import com.convx.music.ui.player.look.PlayerPresetStore
import com.convx.music.ui.player.look.rememberActiveLook
import com.convx.music.ui.player.look.rememberPlayerTones
import com.convx.music.utils.dataStore
import com.convx.player.engine.grid.Orientation
import com.convx.player.engine.layout.DpRect
import com.convx.player.engine.layout.Scene
import com.convx.player.engine.look.LegacyDesign
import com.convx.player.engine.look.PlayerPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Where a player is picked and arranged: the live player in a phone-shaped frame, a strip of every
 * design and look, and editing on the player itself.
 */
@Composable
fun PlayerStudioScreen(navController: NavController) {
    val connection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val active = rememberActiveLook()
    val state = remember { StudioEditState(active) }
    var editing by remember { mutableStateOf(false) }
    var landscape by remember { mutableStateOf(false) }
    var gallery by remember { mutableStateOf(false) }
    var replacing by remember { mutableStateOf<String?>(null) }
    var dock by remember { mutableStateOf<StudioDock?>(null) }
    val pendingLook = com.convx.music.ui.player.look.LookSharing.pending
    var scene by remember { mutableStateOf<Scene?>(null) }
    val orientation = if (landscape) Orientation.Landscape else Orientation.Portrait
    var presets by remember { mutableStateOf(emptyList<PlayerPreset>()) }
    var current by remember { mutableStateOf<String?>(null) }
    val accent = AppTheme.colorScheme.primary

    androidx.compose.runtime.LaunchedEffect(Unit) {
        presets = withContext(Dispatchers.IO) { PlayerPresetStore.all(context) }
        current = PlayerPresetStore.current(context.dataStore.data.first()).id
    }
    val elementContext = remember(connection) {
        ElementContext(connection, PlayerActionRouter(connection) { _, _ -> })
    }
    val classicSelected = current?.let { PlayerPreset.Legacy.fromId(it) } != null

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        TopBar(
            canUndo = editing && state.canUndo,
            canRedo = editing && state.canRedo,
            canSave = state.edited,
            onBack = navController::navigateUp,
            onUndo = state::undo,
            onRedo = state::redo,
            onSave = {
                scope.launch {
                    val toSave = state.forSaving(System.currentTimeMillis())
                    val saved = withContext(Dispatchers.IO) { LookStore.save(context, toSave) }
                    if (saved) {
                        PlayerPresetStore.apply(context, PlayerPreset.Composed(toSave))
                        state.open(toSave)
                        current = toSave.id
                        presets = withContext(Dispatchers.IO) { PlayerPresetStore.all(context) }
                        editing = false
                    }
                    Toast.makeText(
                        context,
                        if (saved) R.string.player_studio_saved else R.string.player_studio_save_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp, vertical = 8.dp).clipToBounds(), contentAlignment = Alignment.Center) {
            val inspecting = editing && !gallery && state.selected != null
            val focus = if (inspecting) scene?.nodes?.firstOrNull { it.node.id == state.selected }?.rect else null
            Box(
                Modifier
                    .aspectRatio(if (landscape) 1f / PHONE_ASPECT else PHONE_ASPECT)
                    .zoomOnto(focus)
                    .clip(RoundedCornerShape(30.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(30.dp))
                    .background(Color(0xFF111111)),
            ) {
                if (classicSelected && !editing) {
                    Text(
                        text = stringResource(R.string.player_studio_classic_hint),
                        color = Color.White.copy(alpha = 0.7f),
                        style = AppTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    )
                } else {
                    // The look sits on the player's own background unless it paints one itself.
                    if (state.look.nodes.none { it.type == com.convx.player.engine.look.ElementTypes.BACKGROUND }) {
                        val metadata by connection.mediaMetadata.collectAsStateWithLifecycle()
                        val playing by connection.isPlaying.collectAsStateWithLifecycle()
                        val (background) = com.convx.music.utils.rememberEnumPreference(
                            com.convx.music.constants.PlayerBackgroundStyleKey,
                            com.convx.music.constants.PlayerBackgroundStyle.GRADIENT,
                        )
                        com.convx.music.ui.player.PlayerBackdropPreview(background, metadata?.thumbnailUrl, playing, spec = null, modifier = Modifier.fillMaxSize())
                    }
                    CompositionLocalProvider(LocalPlayerTones provides rememberPlayerTones(connection)) {
                        PlayerCanvas(
                            look = state.look,
                            context = elementContext,
                            applySystemInsets = false,
                            overlay = { laidOut, frame ->
                                androidx.compose.runtime.SideEffect { scene = laidOut }
                                if (editing) StudioEditOverlay(state, laidOut, frame, accent)
                            },
                        )
                    }
                    // The user's stickers, as the player draws them over every look; they take no touches.
                    val stickerOrientation = if (landscape) com.convx.music.ui.player.customize.DiyOrientation.LANDSCAPE
                        else com.convx.music.ui.player.customize.DiyOrientation.PORTRAIT
                    val stickers = com.convx.music.ui.player.customize.rememberDiyLayout()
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
                        if (added != null) state.open(added)
                        Toast.makeText(context, if (added != null) R.string.studio_import_added else R.string.studio_import_invalid, Toast.LENGTH_SHORT).show()
                    }
                },
                onCancel = { com.convx.music.ui.player.look.LookSharing.pending = null },
                modifier = panel,
            )
            editing && dock == StudioDock.Background -> StudioBackgroundPanel(onDone = { dock = null }, modifier = panel)
            editing && dock == StudioDock.Motion -> StudioMotionPanel(state, onDone = { dock = null }, modifier = panel)
            editing && gallery -> StudioGallery(
                state = state,
                replacing = replacing,
                onDone = { gallery = false; replacing = null },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            editing && selected != null -> StudioInspector(
                state = state,
                nodeId = selected,
                orientation = orientation,
                onChangeAction = { replacing = selected; gallery = true },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                    Pill(stringResource(R.string.studio_add), enabled = true, onClick = { replacing = null; gallery = true })
                    Pill(stringResource(R.string.studio_background), enabled = true, onClick = { dock = StudioDock.Background })
                    Pill(stringResource(R.string.studio_tab_motion), enabled = true, onClick = { dock = StudioDock.Motion })
                    Pill(stringResource(R.string.studio_stickers), enabled = true, onClick = { navController.navigate("settings/appearance/diy") })
                    Pill(stringResource(R.string.studio_icons), enabled = true, onClick = { navController.navigate("settings/appearance/playericons") })
                    Pill(
                        stringResource(if (landscape) R.string.studio_portrait else R.string.studio_landscape),
                        enabled = true,
                        onClick = { landscape = !landscape; state.selected = null },
                    )
                    Pill(stringResource(R.string.studio_share), enabled = true, onClick = { com.convx.music.ui.player.look.LookSharing.share(context, state.look) })
                }
            }
        }
        if (pendingLook == null && (!editing || (selected == null && !gallery && dock == null))) PresetStrip(
            presets = presets,
            current = current,
            editing = editing,
            onEditToggle = { editing = !editing; state.selected = null; gallery = false; dock = null },
            onPick = { preset ->
                scope.launch {
                    PlayerPresetStore.apply(context, preset)
                    current = preset.id
                    if (preset is PlayerPreset.Composed) state.open(preset.look)
                    editing = false
                    Toast.makeText(context, R.string.player_studio_applied, Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
}

@Composable
private fun TopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    canSave: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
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
        Pill(stringResource(R.string.undo), enabled = canUndo, onClick = onUndo)
        Spacer(Modifier.width(6.dp))
        Pill(stringResource(R.string.player_studio_redo), enabled = canRedo, onClick = onRedo)
        Spacer(Modifier.width(6.dp))
        Pill(stringResource(R.string.save), enabled = canSave, onClick = onSave, strong = true)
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
private fun PresetStrip(
    presets: List<PlayerPreset>,
    current: String?,
    editing: Boolean,
    onEditToggle: () -> Unit,
    onPick: (PlayerPreset) -> Unit,
) {
    val editable = current?.let { PlayerPreset.Legacy.fromId(it) } == null
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(presets, key = { it.id }) { preset ->
                val selected = preset.id == current
                Column(
                    Modifier
                        .width(112.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.1f))
                        .clickable { onPick(preset) }
                        .padding(12.dp),
                ) {
                    Text(
                        text = presetName(preset),
                        color = if (selected) Color.Black else Color.White,
                        style = AppTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (editable) {
            Box(Modifier.padding(end = 16.dp)) {
                Pill(stringResource(if (editing) R.string.done else R.string.edit), enabled = true, onClick = onEditToggle, strong = true)
            }
        }
    }
}

@Composable
private fun presetName(preset: PlayerPreset): String = when (preset) {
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

/**
 * The camera on the phone: with [focus] set it glides in until that element fills most of the
 * frame and sits in its middle; with none it glides back out to the whole phone.
 */
private fun Modifier.zoomOnto(focus: DpRect?): Modifier = composed {
    var size by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val target = if (focus == null || size.width == 0) Triple(1f, 0f, 0f) else {
        val w = size.width.toFloat()
        val h = size.height.toFloat()
        val rw = focus.width * density
        val rh = focus.height * density
        val scale = minOf(w * 0.82f / rw, h * 0.6f / rh, MAX_ZOOM).coerceAtLeast(1f)
        val cx = (focus.left + focus.width / 2f) * density
        val cy = (focus.top + focus.height / 2f) * density
        Triple(scale, (w / 2f - cx) * scale, (h / 2f - cy) * scale)
    }
    val spec = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.9f, stiffness = 260f)
    val scale by androidx.compose.animation.core.animateFloatAsState(target.first, spec, label = "studioZoom")
    val dx by androidx.compose.animation.core.animateFloatAsState(target.second, spec, label = "studioZoomX")
    val dy by androidx.compose.animation.core.animateFloatAsState(target.third, spec, label = "studioZoomY")
    this
        .onSizeChanged { size = it }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = dx
            translationY = dy
        }
}

private const val MAX_ZOOM = 2.2f

private enum class StudioDock { Background, Motion }

const val PLAYER_STUDIO_ROUTE = "player/studio"

// The reference phone the players are designed on: 393 by 852 dp.
private const val PHONE_ASPECT = 393f / 852f
