/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.studio

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .aspectRatio(PHONE_ASPECT)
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
                    CompositionLocalProvider(LocalPlayerTones provides rememberPlayerTones(connection)) {
                        PlayerCanvas(
                            look = state.look,
                            context = elementContext,
                            applySystemInsets = false,
                            overlay = { scene, frame -> if (editing) StudioEditOverlay(state, scene, frame, accent) },
                        )
                    }
                }
            }
        }
        if (editing) {
            Text(
                text = stringResource(R.string.player_studio_edit_hint),
                color = Color.White.copy(alpha = 0.6f),
                style = AppTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
            )
        }
        PresetStrip(
            presets = presets,
            current = current,
            editing = editing,
            onEditToggle = { editing = !editing; state.selected = null },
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
    is PlayerPreset.Legacy -> stringResource(
        when (preset.design) {
            LegacyDesign.Card -> R.string.player_theme_card
            LegacyDesign.Vinyl -> R.string.player_theme_vinyl
            LegacyDesign.Clover -> R.string.player_theme_clover
            LegacyDesign.AppleSquared -> R.string.player_studio_design_apple_squared
            LegacyDesign.AppleHero -> R.string.player_studio_design_apple_hero
        },
    )
}

const val PLAYER_STUDIO_ROUTE = "player/studio"

// The reference phone the players are designed on: 393 by 852 dp.
private const val PHONE_ASPECT = 393f / 852f
