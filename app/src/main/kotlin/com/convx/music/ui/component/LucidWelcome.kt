/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import com.convx.music.constants.LucidNameKey
import com.convx.music.constants.LucidWelcomeDoneKey
import com.convx.music.ui.theme.LucidFontFamily
import com.convx.music.utils.dataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Cream = Color(0xFFF2EADF)
private val Dim = Color(0xFF9A948B)

private class WelcomePage(val title: String, val body: String)

private val Pages = listOf(
    WelcomePage("WELCOME", "Lucid is a music player that lives on your phone. Your files, your queue, your sound."),
    WelcomePage("FEEL IT", "Music haptics follow the bass and treble of whatever is playing, so you can feel the beat in your hand."),
    WelcomePage("SCRATCH IT", "Disc Mode puts the song on a record. Drag it to rewind, fast-forward and scratch, with the sound following your finger."),
    WelcomePage("ALL YOURS", "Local files, Navidrome, WebDAV, SMB and YouTube Music sit side by side in one library."),
)

/** First-run introduction: a few pages about the app, then asks what to call you. Shown once. */
@Composable
fun LucidWelcome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val done by remember { context.dataStore.data.map { it[LucidWelcomeDoneKey] == true } }.collectAsState(initial = true)
    if (done) return

    var page by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    val last = Pages.size
    BackHandler { if (page > 0) page-- }

    fun finish() {
        scope.launch {
            context.dataStore.edit {
                it[LucidNameKey] = name.trim()
                it[LucidWelcomeDoneKey] = true
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 28.dp),
    ) {
        Crossfade(targetState = page, label = "welcome", modifier = Modifier.fillMaxSize()) { p ->
            Column(
                Modifier.fillMaxSize().padding(bottom = 120.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (p < last) {
                    Text(
                        text = Pages[p].title,
                        fontFamily = LucidFontFamily,
                        fontSize = 56.sp,
                        color = Cream,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = Pages[p].body,
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        color = Dim,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = "ONE LAST THING",
                        fontFamily = LucidFontFamily,
                        fontSize = 40.sp,
                        color = Cream,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "What should we call you?",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 32) name = it },
                        singleLine = true,
                        placeholder = { Text("Your name", color = Dim) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Cream,
                            unfocusedBorderColor = Dim,
                            cursorColor = Cream,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(Pages.size + 1) { i ->
                    Box(
                        Modifier
                            .size(if (i == page) 9.dp else 7.dp)
                            .clip(CircleShape)
                            .background(if (i == page) Cream else Dim.copy(alpha = 0.5f)),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(27.dp))
                    .background(Cream)
                    .clickable { if (page < last) page++ else finish() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (page < last) "Next" else if (name.isBlank()) "Skip" else "Let's go",
                    color = Color.Black,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
