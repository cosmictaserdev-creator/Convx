/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.studio

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.convx.music.R
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.look.ActionVisuals
import com.convx.music.ui.player.look.CHROME_KEY
import com.convx.music.ui.player.look.INSET_KEY
import com.convx.music.ui.player.look.TINT_KEY
import com.convx.music.ui.player.look.bool
import com.convx.music.ui.player.look.color
import com.convx.music.ui.player.look.elements.ActionTileElement
import com.convx.music.ui.player.look.float
import com.convx.music.ui.player.look.string
import com.convx.music.ui.player.look.toConfigHex
import com.convx.music.ui.player.look.with
import com.convx.player.engine.action.ActionCatalog
import com.convx.player.engine.grid.Orientation
import com.convx.player.engine.look.ACTION_KEY
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.actionId
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val PanelShape = RoundedCornerShape(24.dp)
private val PanelColor = Color(0xFF1C1C1E)
private val ChipColor = Color.White.copy(alpha = 0.1f)

/** The selected element's settings, in four tabs, with duplicate and delete on top. */
@Composable
fun StudioInspector(
    state: StudioEditState,
    nodeId: String,
    orientation: Orientation,
    onChangeAction: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val node = state.node(nodeId) ?: return
    val context = LocalContext.current
    var tab by remember(nodeId) { mutableIntStateOf(0) }
    Column(modifier.fillMaxWidth().clip(PanelShape).background(PanelColor).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = node.actionId()?.let { ActionVisuals.forAction(it)?.label }?.let { stringResource(it) }
                    ?: stringResource(StudioOptions.nameOf(node.type)),
                color = Color.White,
                style = AppTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            RoundIcon(R.drawable.content_copy, stringResource(R.string.studio_duplicate)) {
                if (state.duplicate(nodeId)) onDone() else toast(context, R.string.studio_no_room)
            }
            Spacer(Modifier.width(6.dp))
            RoundIcon(R.drawable.delete, stringResource(R.string.delete), enabled = state.canRemove(nodeId)) {
                state.remove(nodeId)
                onDone()
            }
            Spacer(Modifier.width(6.dp))
            RoundIcon(R.drawable.close, stringResource(R.string.done), onClick = onDone)
        }
        if (!state.canRemove(nodeId)) {
            Text(stringResource(R.string.studio_required), color = Color.White.copy(alpha = 0.5f), style = AppTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ChipColor).padding(3.dp)) {
            listOf(R.string.studio_tab_style, R.string.studio_tab_size, R.string.studio_tab_colour, R.string.studio_tab_motion)
                .forEachIndexed { index, label ->
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (tab == index) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable { tab = index }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(label), color = Color.White, style = AppTheme.typography.labelMedium) }
                }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
            when (tab) {
                0 -> StyleTab(state, node, onChangeAction)
                1 -> SizeTab(state, node, orientation)
                2 -> ColourTab(state, node)
                else -> MotionTab(state, node)
            }
        }
    }
}

@Composable
private fun ColumnScope.StyleTab(state: StudioEditState, node: LookNode, onChangeAction: () -> Unit) {
    val variants = StudioOptions.variants(node.type)
    var any = false
    if (variants.isNotEmpty()) {
        any = true
        Chips(variants.map { it.value to it.label }, selected = node.variant) { v -> state.updateNode(node.id) { it.copy(variant = v) } }
    }
    if (node.type == ElementTypes.ARTWORK) {
        any = true
        val shape = node.string("shape", "rounded")
        Chips(StudioOptions.shapes.map { it.value to it.label }, selected = shape) { v ->
            state.updateNode(node.id) { it.with("shape", JsonPrimitive(v)) }
        }
        if (shape == "rounded") {
            Stepper(stringResource(R.string.studio_corners), node.float("corner", 16f), step = 4f, range = 0f..48f) { v ->
                state.updateNode(node.id) { it.with("corner", JsonPrimitive(v)) }
            }
        }
    }
    if (node.type == ElementTypes.ACTION) {
        any = true
        Spacer(Modifier.height(10.dp))
        SmallButton(stringResource(R.string.studio_action_change), onClick = onChangeAction)
    }
    if (!any) Text(stringResource(R.string.studio_no_options), color = Color.White.copy(alpha = 0.6f), style = AppTheme.typography.bodyMedium)
}

@Composable
private fun SizeTab(state: StudioEditState, node: LookNode, orientation: Orientation) {
    val context = LocalContext.current
    val rect = state.cells(node.id, orientation)
    if (rect != null) {
        val divisor = (1..minOf(rect.cols, rect.rows)).last { rect.cols % it == 0 && rect.rows % it == 0 }
        val widthStep = rect.cols / divisor
        val heightStep = rect.rows / divisor
        Stepper(stringResource(R.string.studio_tab_size), divisor.toFloat(), step = 1f, range = 1f..16f,
            format = { "${it.toInt() * widthStep} × ${it.toInt() * heightStep}" }) { value ->
            val change = value.toInt() - divisor
            if (!state.resizeBy(node.id, orientation, change * widthStep, change * heightStep)) toast(context, R.string.studio_cant_resize)
        }
    }
    Stepper(stringResource(R.string.studio_margin), node.float(INSET_KEY, 0f), step = 4f, range = 0f..64f) { v ->
        state.updateNode(node.id) { it.with(INSET_KEY, JsonPrimitive(v)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColourTab(state: StudioEditState, node: LookNode) {
    val tint = node.color(TINT_KEY, Color.Unspecified)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Swatch(null, selected = tint == Color.Unspecified) { state.updateNode(node.id) { it.with(TINT_KEY, null) } }
        StudioOptions.tints.forEach { colour ->
            Swatch(colour, selected = tint == colour) { state.updateNode(node.id) { it.with(TINT_KEY, JsonPrimitive(colour.toConfigHex())) } }
        }
    }
    Spacer(Modifier.height(14.dp))
    val chrome = node.bool(CHROME_KEY, true)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ChipColor)
            .clickable { state.updateNode(node.id) { it.with(CHROME_KEY, if (chrome) JsonPrimitive(false) else null) } }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.studio_chrome), color = Color.White, style = AppTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Toggle(chrome && tint == Color.Unspecified)
    }
}

@Composable
private fun MotionTab(state: StudioEditState, node: LookNode) {
    val motion = state.look.motionFor(node.id)
    Label(R.string.studio_enter)
    Chips(StudioOptions.entrances.map { it.first.name to it.second }, selected = motion.enter.name) { v ->
        state.setMotion(node.id, motion.copy(enter = enumValueOf(v)))
    }
    Label(R.string.studio_exit)
    Chips(StudioOptions.entrances.map { it.first.name to it.second }, selected = motion.exit.name) { v ->
        state.setMotion(node.id, motion.copy(exit = enumValueOf(v)))
    }
    Label(R.string.studio_spring)
    Chips(StudioOptions.springs.map { it.first.name to it.second }, selected = motion.spring.name) { v ->
        state.setMotion(node.id, motion.copy(spring = enumValueOf(v)))
    }
}

/**
 * Everything that can go on the player, laid out like a control centre: elements first, then
 * every button by what it's for. With [replacing] set, a pick changes that button instead.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioGallery(
    state: StudioEditState,
    replacing: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    fun pick(added: Boolean) {
        if (!added) toast(context, R.string.studio_no_room) else onDone()
    }
    Column(modifier.fillMaxWidth().clip(PanelShape).background(PanelColor).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.studio_gallery_title), color = Color.White, style = AppTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            RoundIcon(R.drawable.close, onClick = onDone)
        }
        Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
            if (replacing == null) {
                Label(R.string.studio_gallery_elements)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioOptions.addable.forEach { (type, variant) ->
                        Chip(stringResource(StudioOptions.nameOf(type)), selected = false) {
                            pick(state.add(LookNode(id = type, type = type, variant = variant)))
                        }
                    }
                }
            }
            ActionCatalog.all.groupBy { it.category }.forEach { (category, actions) ->
                Label(StudioOptions.categoryName(category))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { action ->
                        val visual = ActionVisuals.forAction(action.id) ?: return@forEach
                        ControlTile(visual.icon, stringResource(visual.label)) {
                            if (replacing != null) {
                                state.updateNode(replacing) { it.with(ACTION_KEY, JsonPrimitive(action.id)) }
                                onDone()
                            } else {
                                pick(
                                    state.add(
                                        LookNode(
                                            id = ElementTypes.ACTION,
                                            type = ElementTypes.ACTION,
                                            variant = ActionTileElement.VARIANT_GLYPH,
                                            config = JsonObject(mapOf(ACTION_KEY to JsonPrimitive(action.id))),
                                        ),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlTile(icon: Int, label: String, onClick: () -> Unit) {
    Column(
        Modifier.width(74.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(ChipColor), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White.copy(alpha = 0.8f), style = AppTheme.typography.labelSmall, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Label(@StringRes text: Int) {
    Text(
        stringResource(text),
        color = Color.White.copy(alpha = 0.55f),
        style = AppTheme.typography.labelMedium,
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
    )
}

@Composable
private fun Chips(options: List<Pair<String, Int>>, selected: String, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) -> Chip(stringResource(label), selected = value == selected) { onPick(value) } }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Color.White else ChipColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(label, color = if (selected) Color.Black else Color.White, style = AppTheme.typography.bodyMedium) }
}

@Composable
private fun Stepper(
    label: String,
    value: Float,
    step: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String = { "${it.toInt()} dp" },
    onChange: (Float) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, style = AppTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        RoundText("−", enabled = value - step >= range.start) { onChange((value - step).coerceIn(range)) }
        Text(format(value), color = Color.White, style = AppTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
        RoundText("+", enabled = value + step <= range.endInclusive) { onChange((value + step).coerceIn(range)) }
    }
}

@Composable
private fun Swatch(colour: Color?, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(colour ?: ChipColor)
            .border(if (selected) 3.dp else 0.dp, if (selected) Color.White else Color.Transparent, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (colour == null) Text(stringResource(R.string.studio_colour_auto).take(1), color = Color.White, style = AppTheme.typography.labelMedium)
    }
}

@Composable
private fun Toggle(on: Boolean) {
    Box(
        Modifier.size(width = 46.dp, height = 28.dp).clip(CircleShape).background(if (on) Color(0xFF34C759) else Color.White.copy(alpha = 0.2f)).padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White)) }
}

@Composable
private fun SmallButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ChipColor)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, style = AppTheme.typography.bodyMedium) }
}

@Composable
private fun RoundText(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(ChipColor).clickable(enabled = enabled, onClick = onClick).alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, style = AppTheme.typography.titleMedium) }
}

@Composable
private fun RoundIcon(icon: Int, label: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(ChipColor).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = label, tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(18.dp))
    }
}

@Composable
fun StudioAlignmentPanel(
    state: StudioEditState,
    nodeId: String,
    orientation: Orientation,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val labels = mapOf(
        StudioAlignment.Start to R.string.studio_align_start,
        StudioAlignment.Center to R.string.studio_align_center,
        StudioAlignment.End to R.string.studio_align_end,
        StudioAlignment.Top to R.string.studio_align_top,
        StudioAlignment.Middle to R.string.studio_align_middle,
        StudioAlignment.Bottom to R.string.studio_align_bottom,
    )
    Column(modifier.fillMaxWidth().clip(PanelShape).background(PanelColor).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.studio_align), Modifier.weight(1f), color = Color.White)
            RoundIcon(R.drawable.close, stringResource(R.string.done), onClick = onDone)
        }
        labels.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (alignment, label) ->
                    SmallButton(stringResource(label)) {
                        if (!state.align(nodeId, orientation, alignment)) toast(context, R.string.studio_align_blocked)
                    }
                }
            }
        }
    }
}

private fun toast(context: android.content.Context, @StringRes text: Int) =
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

/** How the whole look moves: what a song change looks like, and how everything comes in. */
@Composable
fun StudioMotionPanel(state: StudioEditState, onDone: () -> Unit, modifier: Modifier = Modifier) {
    PanelFrame(R.string.studio_tab_motion, onDone, modifier) {
        Label(R.string.studio_skip)
        Chips(
            listOf(
                com.convx.player.engine.motion.TrackTransitionStyle.Card.name to R.string.studio_skip_card,
                com.convx.player.engine.motion.TrackTransitionStyle.Slide.name to R.string.studio_skip_slide,
                com.convx.player.engine.motion.TrackTransitionStyle.Crossfade.name to R.string.studio_skip_crossfade,
                com.convx.player.engine.motion.TrackTransitionStyle.Automix.name to R.string.studio_skip_automix,
            ),
            selected = state.look.trackTransition.name,
        ) { state.setTrackTransition(enumValueOf(it)) }
        Label(R.string.studio_everything_enters)
        val shared = state.look.nodes.map { state.look.motionFor(it.id).enter }.distinct().singleOrNull()?.name ?: ""
        Chips(StudioOptions.entrances.map { it.first.name to it.second }, selected = shared) { state.setAllEntrances(enumValueOf(it)) }
    }
}

/** A look that arrived by link: shown by name, added only when the user says so. */
@Composable
fun StudioImportPanel(name: String, onAdd: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    PanelFrame(R.string.studio_import_title, onCancel, modifier) {
        Text(stringResource(R.string.studio_import_body, name), color = Color.White.copy(alpha = 0.8f), style = AppTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(stringResource(R.string.studio_add), selected = true, onClick = onAdd)
            Chip(stringResource(R.string.cancel), selected = false, onClick = onCancel)
        }
    }
}

@Composable
private fun PanelFrame(@StringRes title: Int, onDone: () -> Unit, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(PanelShape).background(PanelColor).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(title), color = Color.White, style = AppTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            RoundIcon(R.drawable.close, onClick = onDone)
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()), content = content)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Wrap(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

