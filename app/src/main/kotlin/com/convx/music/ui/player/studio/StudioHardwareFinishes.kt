package com.convx.music.ui.player.studio

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.convx.music.R
import com.convx.music.ui.ios.compat.AppTheme
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.look.HardwareFinish
import com.convx.music.ui.player.look.HardwareFinishes
import com.convx.music.ui.player.look.HardwareShapes
import com.convx.music.ui.player.look.string
import com.convx.music.ui.player.look.with
import kotlinx.serialization.json.JsonPrimitive

@Composable
internal fun StudioHardwareFinishes(state: StudioEditState, nodeId: String, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val node = state.node(nodeId) ?: return
    val shape = node.string("shape", "")
    val choices = HardwareFinishes.options(node)
    val selected = HardwareFinishes.selected(node) ?: return
    Column(modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val title = if (shape == HardwareShapes.Cassette) R.string.studio_cassette_shell else R.string.studio_record_finish
        Text(stringResource(title), color = Color.White, style = AppTheme.typography.titleMedium)
        FinishRow(choices, selected.id) { finish ->
            state.updateIcon(nodeId) { it.with("finish", JsonPrimitive(finish.id)) }
        }
        if (shape == HardwareShapes.Dj) {
            Text(stringResource(R.string.studio_deck_shell), color = Color.White, style = AppTheme.typography.titleMedium)
            FinishRow(HardwareFinishes.decks, HardwareFinishes.deck(node).id) { finish ->
                state.updateIcon(nodeId) { it.with("deck", JsonPrimitive(finish.id)) }
            }
        }
        androidx.compose.material3.Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.done))
        }
    }
}

@Composable
private fun FinishRow(choices: List<HardwareFinish>, active: String, onPick: (HardwareFinish) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(choices, key = { it.id }) { finish ->
            val selected = finish.id == active
            val shape = RoundedCornerShape(13.dp)
            Column(
                Modifier.size(width = 90.dp, height = 88.dp).clip(shape)
                    .background(Color.White.copy(alpha = if (selected) .22f else .08f))
                    .border(1.dp, Color.White.copy(alpha = if (selected) .75f else .12f), shape)
                    .semantics { this.selected = selected }
                    .clickable(role = Role.RadioButton) { onPick(finish) }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().height(55.dp), contentAlignment = Alignment.Center) {
                    Image(painterResource(finish.image), null, Modifier.size(57.dp, 55.dp), contentScale = ContentScale.Fit)
                }
                Text(finish.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = AppTheme.typography.labelSmall)
            }
        }
    }
}
