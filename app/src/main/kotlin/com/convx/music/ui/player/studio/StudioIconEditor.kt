package com.convx.music.ui.player.studio

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.convx.music.R
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.look.iconChoices
import com.convx.music.ui.player.look.iconName
import com.convx.music.ui.player.look.lookIconDir
import com.convx.music.ui.player.look.withIcon
import com.convx.music.ui.screens.settings.diy.importErrorRes
import com.convx.music.utils.MediaImport
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun StudioIconEditor(state: StudioEditState, nodeId: String, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val node = state.node(nodeId) ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val action = pendingAction
        pendingAction = null
        if (uri != null && action != null) {
            importing = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        MediaImport.import(context, uri, MediaImport.Kind.PLAYER_ICON, lookIconDir(context), "lookicon_${UUID.randomUUID()}")
                    }
                    when (result) {
                        is MediaImport.Result.Ok -> state.updateIcon(nodeId) { it.withIcon(action, result.file.name) }
                        is MediaImport.Result.Failed -> Toast.makeText(context, importErrorRes(result.error), Toast.LENGTH_SHORT).show()
                    }
                } finally {
                    importing = false
                }
            }
        }
    }
    Column(modifier.padding(16.dp)) {
        Text(stringResource(R.string.studio_icons), color = Color.White)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            for (choice in node.iconChoices()) {
                Text(stringResource(choice.label), color = Color.White, modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedButton(
                        enabled = !importing,
                        onClick = {
                            pendingAction = choice.action
                            picker.launch(arrayOf("image/*", "image/svg+xml"))
                        },
                    ) { Text(stringResource(R.string.studio_choose_icon)) }
                    if (node.iconName(choice.action) != null) {
                        androidx.compose.material3.TextButton(onClick = { state.updateIcon(nodeId) { it.withIcon(choice.action, null) } }) {
                            Text(stringResource(R.string.studio_reset_icon))
                        }
                    }
                }
            }
        }
        androidx.compose.material3.Button(onClick = onDone, enabled = !importing, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.done))
        }
    }
}
