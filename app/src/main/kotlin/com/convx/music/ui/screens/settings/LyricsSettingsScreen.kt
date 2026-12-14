/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.convx.music.R
import com.convx.music.constants.AppleMusicLyricsBlurKey
import com.convx.music.constants.LyricsGlowEffectKey
import com.convx.music.constants.FlamingoBrightSingingWordsKey
import com.convx.music.constants.FlamingoWordSwellKey
import com.convx.music.constants.FlamingoGlowColorKey
import com.convx.music.constants.LyricsStandardBlurKey
import com.convx.music.ui.component.IosSettingsGroup
import com.convx.music.ui.component.IosSettingsItem
import com.convx.music.ui.ios.compat.Switch
import com.convx.music.ui.ios.compat.Text
import com.convx.music.utils.rememberPreference
import com.convx.music.utils.rememberEnumPreference
import com.convx.music.constants.LyricsAnimationStyle
import com.convx.music.constants.LyricsAnimationStyleKey
import com.convx.music.ui.component.EnumDialog
import com.convx.music.ui.component.ColorPickerDialog
import com.convx.music.ui.component.lyricsStyleLabel
import androidx.compose.runtime.saveable.rememberSaveable

/** Lyrics look: glow and the two blur modes. Kept apart from the animation style and text layout. */
@Composable
fun LyricsSettingsScreen(navController: NavController) {
    val (animationStyle, selectAnimationStyle) = rememberEnumPreference(LyricsAnimationStyleKey, LyricsAnimationStyle.FLAMINGO)
    var showStyleDialog by rememberSaveable { mutableStateOf(false) }
    if (showStyleDialog) {
        EnumDialog(
            onDismiss = { showStyleDialog = false },
            onSelect = { selectAnimationStyle(it); showStyleDialog = false },
            title = stringResource(R.string.lyrics_animation_style),
            current = animationStyle,
            values = LyricsAnimationStyle.entries,
            valueText = { lyricsStyleLabel(it) },
        )
    }
    val (dotMood, onDotMoodChange) = rememberPreference(com.convx.music.ui.component.DotMoodKey, defaultValue = "auto")
    var showMoodDialog by rememberSaveable { mutableStateOf(false) }
    if (showMoodDialog) {
        EnumDialog(
            onDismiss = { showMoodDialog = false },
            onSelect = { onDotMoodChange(it); showMoodDialog = false },
            title = "Style mood",
            current = dotMood,
            values = com.convx.music.ui.component.DotMoodChoices,
            valueText = { com.convx.music.ui.component.dotMoodLabel(it) },
        )
    }
    val (dotFontMode, onDotFontModeChange) = rememberPreference(com.convx.music.ui.component.DotFontModeKey, defaultValue = "mood")
    val (dotFontPick, onDotFontPickChange) = rememberPreference(com.convx.music.ui.component.DotFontPickKey, defaultValue = "katmandu")
    val (dotAccent, onDotAccentChange) = rememberPreference(com.convx.music.ui.component.DotAccentKey, defaultValue = "random")
    var showFontModeDialog by rememberSaveable { mutableStateOf(false) }
    var showFontPickDialog by rememberSaveable { mutableStateOf(false) }
    var showAccentDialog by rememberSaveable { mutableStateOf(false) }
    if (showFontModeDialog) {
        EnumDialog(
            onDismiss = { showFontModeDialog = false },
            onSelect = { onDotFontModeChange(it); showFontModeDialog = false },
            title = "Devanagari font",
            current = dotFontMode,
            values = com.convx.music.ui.component.DotFontModeChoices,
            valueText = { com.convx.music.ui.component.dotFontModeLabel(it) },
        )
    }
    if (showFontPickDialog) {
        EnumDialog(
            onDismiss = { showFontPickDialog = false },
            onSelect = { onDotFontPickChange(it); showFontPickDialog = false },
            title = "Devanagari font",
            current = dotFontPick,
            values = com.convx.music.ui.component.DevFonts.ids,
            valueText = { com.convx.music.ui.component.DevFonts.label(it) },
        )
    }
    if (showAccentDialog) {
        EnumDialog(
            onDismiss = { showAccentDialog = false },
            onSelect = { onDotAccentChange(it); showAccentDialog = false },
            title = "Album colour word",
            current = dotAccent,
            values = com.convx.music.ui.component.DotAccentChoices,
            valueText = { com.convx.music.ui.component.dotAccentLabel(it) },
        )
    }
    val (genLang, onGenLangChange) = rememberPreference(com.convx.music.lyrics.GenLangKey, defaultValue = "auto")
    val (genModel, onGenModelChange) = rememberPreference(com.convx.music.lyrics.GenModelKey, defaultValue = "best")
    var showGenLangDialog by rememberSaveable { mutableStateOf(false) }
    var showGenModelDialog by rememberSaveable { mutableStateOf(false) }
    if (showGenLangDialog) {
        EnumDialog(
            onDismiss = { showGenLangDialog = false },
            onSelect = { onGenLangChange(it); showGenLangDialog = false },
            title = "Generated lyrics language",
            current = genLang,
            values = com.convx.music.lyrics.GenLangChoices,
            valueText = { com.convx.music.lyrics.genLangLabel(it) },
        )
    }
    if (showGenModelDialog) {
        EnumDialog(
            onDismiss = { showGenModelDialog = false },
            onSelect = { onGenModelChange(it); showGenModelDialog = false },
            title = "Generated lyrics accuracy",
            current = genModel,
            values = com.convx.music.lyrics.GenModelChoices,
            valueText = { com.convx.music.lyrics.genModelLabel(it) },
        )
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val credentials = remember(context) { context.getSharedPreferences("lyrics_credentials", android.content.Context.MODE_PRIVATE) }
    var paxKey by remember { mutableStateOf(credentials.getString("paxsenix_api_key", "").orEmpty()) }
    val (glow, onGlowChange) = rememberPreference(LyricsGlowEffectKey, defaultValue = true)
    val (brightSingingWords, onBrightSingingWordsChange) = rememberPreference(FlamingoBrightSingingWordsKey, defaultValue = true)
    val (wordSwell, onWordSwellChange) = rememberPreference(FlamingoWordSwellKey, defaultValue = true)
    val (glowColorInt, onGlowColorChange) = rememberPreference(FlamingoGlowColorKey, defaultValue = Color.White.toArgb())
    val glowColor = Color(glowColorInt)
    var showGlowColorPicker by rememberSaveable { mutableStateOf(false) }
    val (appleBlur, onAppleBlurChange) = rememberPreference(AppleMusicLyricsBlurKey, defaultValue = true)
    val (standardBlur, onStandardBlurChange) = rememberPreference(LyricsStandardBlurKey, defaultValue = false)

    if (showGlowColorPicker) {
        ColorPickerDialog(
            initialColor = glowColor,
            title = stringResource(R.string.flamingo_glow_color),
            onDismiss = { showGlowColorPicker = false },
            onConfirm = {
                onGlowColorChange(it.toArgb())
                showGlowColorPicker = false
            },
            defaultColor = Color.White,
            onReset = {
                onGlowColorChange(Color.White.toArgb())
                showGlowColorPicker = false
            },
        )
    }

    SettingsPage(navController = navController, title = stringResource(R.string.lyrics), horizontalPadding = 16.dp) {
        val isDotStyle = animationStyle == LyricsAnimationStyle.DOT_KINETIC ||
            animationStyle == LyricsAnimationStyle.DOT_CASCADE ||
            animationStyle == LyricsAnimationStyle.DOT_FADE
        IosSettingsGroup(title = stringResource(R.string.lyrics_animation_style), items = buildList<IosSettingsItem> {
            add(
                IosSettingsItem(
                    icon = painterResource(R.drawable.lyrics),
                    title = { Text(lyricsStyleLabel(animationStyle)) },
                    description = { Text(stringResource(R.string.lyrics_centered_scroll_description)) },
                    onClick = { showStyleDialog = true },
                ),
            )
            if (isDotStyle) {
                add(
                    IosSettingsItem(
                        icon = painterResource(R.drawable.lyrics),
                        title = { Text("Style mood: " + com.convx.music.ui.component.dotMoodLabel(dotMood)) },
                        description = { Text("Auto picks a mood from the song. Choose one to force its fonts, motion and layouts; it applies to the lyrics straight away.") },
                        onClick = { showMoodDialog = true },
                    ),
                )
                add(
                    IosSettingsItem(
                        icon = painterResource(R.drawable.lyrics),
                        title = { Text("Devanagari font: " + com.convx.music.ui.component.dotFontModeLabel(dotFontMode)) },
                        description = { Text("Applies to Hindi, Marathi and other Devanagari words shown in their own script (turn Romanize off for the song). Random per song or per line picks from the six bundled fonts. Latin and Gurmukhi words keep the mood's font.") },
                        onClick = { showFontModeDialog = true },
                    ),
                )
                if (dotFontMode == "manual") {
                    add(
                        IosSettingsItem(
                            icon = painterResource(R.drawable.lyrics),
                            title = { Text("Font: " + com.convx.music.ui.component.DevFonts.label(dotFontPick)) },
                            description = { Text("Katmandu, Noorisha, Ganga, CV Bihani, Chandra Head or Annapurna.") },
                            onClick = { showFontPickDialog = true },
                        ),
                    )
                }
                add(
                    IosSettingsItem(
                        icon = painterResource(R.drawable.lyrics),
                        title = { Text("Album colour word: " + com.convx.music.ui.component.dotAccentLabel(dotAccent)) },
                        description = { Text("One word of each line takes a bright colour from the song's cover. Random picks a word of the line; the other choice uses the big word.") },
                        onClick = { showAccentDialog = true },
                    ),
                )
            }
        })
        LyricsFontSettings()
        IosSettingsGroup(title = "Generate lyrics", items = listOf(
            IosSettingsItem(
                icon = painterResource(R.drawable.translate),
                title = { Text("Language: " + com.convx.music.lyrics.genLangLabel(genLang)) },
                description = { Text("Tell it what the song is sung in. Auto-detect often picks the wrong language on music. Latin letters writes Hindi, Punjabi or Urdu in Roman script.") },
                onClick = { showGenLangDialog = true },
            ),
            IosSettingsItem(
                icon = painterResource(R.drawable.speed),
                title = { Text("Accuracy: " + com.convx.music.lyrics.genModelLabel(genModel)) },
                description = { Text("Best accuracy is slower but gets more words right on songs.") },
                onClick = { showGenModelDialog = true },
            ),
        ))
        if (animationStyle == LyricsAnimationStyle.FLAMINGO) {
            IosSettingsGroup(title = stringResource(R.string.lyrics_style_flamingo), items = listOf(
                IosSettingsItem(
                    icon = painterResource(R.drawable.lyrics),
                    title = { Text(stringResource(R.string.flamingo_bright_singing_words)) },
                    description = { Text(stringResource(R.string.flamingo_bright_singing_words_desc)) },
                    trailingContent = { Switch(checked = brightSingingWords, onCheckedChange = onBrightSingingWordsChange) },
                    onClick = { onBrightSingingWordsChange(!brightSingingWords) },
                ),
                IosSettingsItem(
                    icon = painterResource(R.drawable.lyrics),
                    title = { Text(stringResource(R.string.flamingo_word_swell)) },
                    description = { Text(stringResource(R.string.flamingo_word_swell_desc)) },
                    trailingContent = { Switch(checked = wordSwell, onCheckedChange = onWordSwellChange) },
                    onClick = { onWordSwellChange(!wordSwell) },
                ),
                IosSettingsItem(
                    icon = painterResource(R.drawable.palette),
                    title = { Text(stringResource(R.string.flamingo_glow_color)) },
                    description = { Text(stringResource(R.string.flamingo_glow_color_desc)) },
                    trailingContent = {
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(glowColor)
                                .border(1.dp, Color.Gray, CircleShape),
                        )
                    },
                    onClick = { showGlowColorPicker = true },
                ),
            ))
        }
        IosSettingsGroup(title = "Lyrics sources", items = listOf(
            IosSettingsItem(
                icon = painterResource(R.drawable.lyrics),
                title = { Text("Provider order and availability") },
                description = { Text("Drag to reorder sources and enable or disable each provider") },
                onClick = { navController.navigate("settings/content/advanced") },
            ),
        ))
        com.convx.music.ui.ios.compat.OutlinedTextField(
            value = paxKey,
            onValueChange = {
                paxKey = it
                credentials.edit().putString("paxsenix_api_key", it.trim()).apply()
            },
            label = { Text("PaxSenix API key") },
            supportingText = { Text("Used by PaxSenix Spotify and Musixmatch sources") },
            singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
        )
        IosSettingsGroup(
            title = "Lyrics effects",
            items = listOf(
                IosSettingsItem(
                    icon = painterResource(R.drawable.lyrics),
                    title = { Text(stringResource(R.string.lyrics_glow_effect)) },
                    description = { Text(stringResource(R.string.lyrics_glow_effect_desc)) },
                    trailingContent = { Switch(checked = glow, onCheckedChange = onGlowChange) },
                    onClick = { onGlowChange(!glow) },
                ),
                IosSettingsItem(
                    icon = painterResource(R.drawable.lyrics),
                    title = { Text(stringResource(R.string.apple_music_lyrics_blur)) },
                    description = { Text(stringResource(R.string.apple_music_lyrics_blur_desc)) },
                    trailingContent = { Switch(checked = appleBlur, onCheckedChange = onAppleBlurChange) },
                    onClick = { onAppleBlurChange(!appleBlur) },
                ),
                IosSettingsItem(
                    icon = painterResource(R.drawable.lyrics),
                    title = { Text(stringResource(R.string.standard_lyrics_blur)) },
                    description = { Text(stringResource(R.string.apple_music_lyrics_blur_desc)) },
                    trailingContent = { Switch(checked = standardBlur, onCheckedChange = onStandardBlurChange) },
                    onClick = { onStandardBlurChange(!standardBlur) },
                ),
            ),
        )
        Spacer(Modifier.height(32.dp))
    }
}
