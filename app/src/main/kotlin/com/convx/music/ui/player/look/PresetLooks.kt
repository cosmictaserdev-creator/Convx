/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player.look

import com.convx.music.ui.player.look.elements.ActionTileElement
import com.convx.music.ui.player.look.elements.ArtworkElement
import com.convx.music.ui.player.look.elements.SeekBarElement
import com.convx.music.ui.player.look.elements.TransportElement
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.look.ACTION_KEY
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.DesignBounds
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import com.convx.player.engine.look.LookLayout
import com.convx.player.engine.motion.TrackTransitionStyle
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * The presets that ship besides the starter: today's designs rebuilt from the engine's parts, the
 * video look, and the eight design studies. Each is placed in both orientations, nothing overlaps.
 */
internal object PresetLooks {

    // Today's classic player: cover, title row, its own seek bar, transport, and the bottom tabs.
    private fun classic(id: String, name: String, shape: String, corner: String = "16", artInset: String = "28") = PlayerLook(
        id = id,
        name = name,
        nodes = listOf(
            node("art", ElementTypes.ARTWORK, "normal", "shape" to shape, "corner" to corner, "inset" to artInset, "insetVertical" to artInset),
            node("info", ElementTypes.TRACK_INFO, "default", "inset" to "28"),
            glyph("like", ActionIds.LIKE),
            glyph("more", ActionIds.MENU),
            node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_DEFAULT, "inset" to "20"),
            node("transport", ElementTypes.TRANSPORT, "default", "inset" to "40"),
            glyph("lyrics", ActionIds.LYRICS),
            glyph("output", ActionIds.AUDIO_OUTPUT),
            glyph("queue", ActionIds.QUEUE),
        ),
        portrait = mapOf(
            "art" to cell(0, 1, 8, 8), "info" to cell(0, 9, 6, 1), "like" to cell(6, 9, 1, 1), "more" to cell(7, 9, 1, 1),
            "seek" to cell(0, 10, 8, 1), "transport" to cell(0, 11, 8, 2),
            "lyrics" to cell(0, 14, 3, 1), "output" to cell(3, 14, 2, 1), "queue" to cell(5, 14, 3, 1),
        ),
        landscape = classicLandscape,
        trackTransition = TrackTransitionStyle.Slide,
    )

    private val classicLandscape = mapOf(
        "art" to cell(0, 0, 8, 8), "info" to cell(9, 1, 5, 1), "like" to cell(14, 1, 1, 1), "more" to cell(15, 1, 1, 1),
        "seek" to cell(9, 2, 7, 1), "transport" to cell(9, 3, 7, 2),
        "lyrics" to cell(9, 6, 2, 1), "output" to cell(11, 6, 3, 1), "queue" to cell(14, 6, 2, 1),
    )

    val Card = classic("builtin-card", "Card", "rounded").copy(layout = LookLayout.ClassicCard)
    val Vinyl = classic("builtin-vinyl", "Vinyl", ArtworkElement.SHAPE_VINYL, artInset = "20").copy(layout = LookLayout.ClassicVinyl)
    val Clover = classic("builtin-clover", "Clover", ArtworkElement.SHAPE_CLOVER, artInset = "24").copy(layout = LookLayout.ClassicClover)

    // A look with its cover as a hero across the top in portrait; a hero cover keeps no margin.
    private fun hero(base: PlayerLook, id: String, name: String) = base.copy(
        id = id,
        name = name,
        layout = LookLayout.Grid,
        nodes = base.nodes.map { if (it.type == ElementTypes.ARTWORK) it.copy(config = kotlinx.serialization.json.JsonObject(emptyMap())) else it },
        portrait = base.portrait + ("art" to Placement.FullBleed),
    )

    // The classic player's Apple Music design, and the Apple-style player's hero look.
    val AppleMusic = hero(Card, "builtin-apple-music", "Apple Music")
    val AppleHero = hero(BuiltInLooks.Starter, "builtin-apple-hero", "Apple Music Hero")

    // The song's video in the cover's place; songs without a video show the cover.
    val Video = BuiltInLooks.Starter.copy(
        id = "builtin-video",
        name = "Video",
        nodes = BuiltInLooks.Starter.nodes.map {
            if (it.type == ElementTypes.ARTWORK) node("art", ElementTypes.ARTWORK, "normal", "shape" to ArtworkElement.SHAPE_VIDEO, "corner" to "12", "inset" to "16", "insetVertical" to "16") else it
        },
    )

    /** A design study: its own background colour and ink, laid out on the grid. */
    private fun study(
        id: String,
        name: String,
        paper: String,
        ink: String,
        nodes: List<LookNode>,
        portrait: Map<String, Placement>,
        landscape: Map<String, Placement>,
    ) = PlayerLook(
        id = "builtin-study-$id",
        name = name,
        nodes = listOf(node("bg", ElementTypes.BACKGROUND, "solid", "color" to paper)) +
            nodes.map { it.with(TINT_KEY, JsonPrimitive(ink)) },
        portrait = portrait + ("bg" to Placement.FullBleed),
        landscape = landscape + ("bg" to Placement.FullBleed),
    )

    private val tabs = listOf(glyph("lyrics", ActionIds.LYRICS), glyph("output", ActionIds.AUDIO_OUTPUT), glyph("queue", ActionIds.QUEUE))
    private val tabsPortrait = mapOf("lyrics" to cell(0, 15, 3, 1), "output" to cell(3, 15, 2, 1), "queue" to cell(5, 15, 3, 1))
    private val tabsLandscape = mapOf("lyrics" to cell(9, 7, 2, 1), "output" to cell(11, 7, 3, 1), "queue" to cell(14, 7, 2, 1))

    val Tachometer = study(
        "tachometer", "Tachometer", "#FFFF542A", "#FF191510",
        listOf(
            node("info", ElementTypes.TRACK_INFO, "default", "font" to "mono", "titleSize" to "32", "weight" to "black", "inset" to "20"),
            glyph("like", ActionIds.LIKE),
            node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_GAUGE, "inset" to "12"),
            node("transport", ElementTypes.TRANSPORT, "default", "inset" to "36"),
        ) + tabs,
        mapOf("info" to cell(0, 1, 7, 2), "like" to cell(7, 1, 1, 1), "seek" to cell(0, 4, 8, 8), "transport" to cell(0, 12, 8, 2)) + tabsPortrait,
        mapOf("seek" to cell(0, 0, 8, 8), "info" to cell(9, 0, 6, 2), "like" to cell(15, 0, 1, 1), "transport" to cell(9, 4, 7, 2)) + tabsLandscape,
    )

    val Reels = study(
        "reels", "Reels", "#FFC7D1AC", "#FF1D291E",
        listOf(
            node("art", ElementTypes.ARTWORK, "normal", "shape" to ArtworkElement.SHAPE_REELS, "inset" to "16"),
            node("info", ElementTypes.TRACK_INFO, "default", "font" to "mono", "titleSize" to "24", "align" to "center", "inset" to "20"),
            node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_WAVEFORM, "inset" to "20"),
            node("transport", ElementTypes.TRANSPORT, "default", "inset" to "36"),
        ) + tabs,
        mapOf("art" to cell(0, 1, 8, 5), "info" to cell(0, 6, 8, 2), "seek" to cell(0, 8, 8, 1), "transport" to cell(0, 10, 8, 2)) + tabsPortrait,
        mapOf("art" to cell(0, 1, 8, 5), "info" to cell(9, 0, 7, 2), "seek" to cell(9, 2, 7, 1), "transport" to cell(9, 4, 7, 2)) + tabsLandscape,
    )

    val Cutout = study(
        "cutout", "Cutout", "#FFECE6F6", "#FF281527",
        listOf(
            node("art", ElementTypes.ARTWORK, "normal", "shape" to ArtworkElement.SHAPE_CUTOUT, "inset" to "16"),
            node("info", ElementTypes.TRACK_INFO, "default", "titleSize" to "30", "weight" to "black", "inset" to "20"),
            node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_DEFAULT, "inset" to "16"),
            node("transport", ElementTypes.TRANSPORT, "default", "inset" to "36"),
            node("next", ElementTypes.UP_NEXT, "default", "inset" to "20"),
        ) + tabs,
        mapOf(
            "art" to cell(0, 1, 8, 8), "info" to cell(0, 9, 8, 2), "seek" to cell(0, 11, 8, 1),
            "transport" to cell(0, 12, 8, 2), "next" to cell(0, 14, 8, 1),
        ) + tabsPortrait,
        mapOf("art" to cell(0, 0, 7, 8), "info" to cell(8, 0, 8, 2), "seek" to cell(8, 2, 8, 1), "transport" to cell(8, 3, 8, 2), "next" to cell(8, 5, 8, 1)) +
            mapOf("lyrics" to cell(8, 7, 3, 1), "output" to cell(11, 7, 2, 1), "queue" to cell(13, 7, 3, 1)),
    )

    val HiFi = study(
        "hifi", "Hi-Fi", "#FFF3EDE1", "#FF262921",
        listOf(
            node("art", ElementTypes.ARTWORK, "normal", "shape" to ArtworkElement.SHAPE_VINYL, "inset" to "20", "insetVertical" to "20"),
            node("info", ElementTypes.TRACK_INFO, "default", "font" to "serif", "titleSize" to "28", "align" to "center", "inset" to "24"),
            node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_STRAIGHT, "inset" to "24"),
            node("transport", ElementTypes.TRANSPORT, "default", "inset" to "40"),
        ) + tabs,
        mapOf("art" to cell(0, 1, 8, 8), "info" to cell(0, 9, 8, 2), "seek" to cell(0, 11, 8, 1), "transport" to cell(0, 12, 8, 2)) + tabsPortrait,
        mapOf("art" to cell(0, 0, 8, 8), "info" to cell(9, 0, 7, 2), "seek" to cell(9, 2, 7, 1), "transport" to cell(9, 4, 7, 2)) + tabsLandscape,
    )

    private fun remote(id: String, name: String, paper: String, ink: String, seek: String, corner: String) = study(
        id, name, paper, ink,
        listOf(
            node("art", ElementTypes.ARTWORK, "normal", "corner" to corner, "inset" to "12", "insetVertical" to "12"),
            node("info", ElementTypes.TRACK_INFO, "default", "font" to if (id == "arcade") "mono" else "", "align" to "center", "inset" to "20"),
            node("seek", ElementTypes.SEEK_BAR, seek, "inset" to "24"),
            node("transport", ElementTypes.TRANSPORT, TransportElement.VARIANT_WHEEL, "inset" to "8", "insetVertical" to "8"),
        ) + tabs,
        mapOf("art" to cell(1, 1, 6, 6), "info" to cell(0, 7, 8, 2), "seek" to cell(0, 9, 8, 1), "transport" to cell(2, 10, 4, 4)) + tabsPortrait,
        mapOf("art" to cell(0, 1, 6, 6), "info" to cell(7, 0, 9, 2), "seek" to cell(7, 2, 8, 1), "transport" to cell(9, 3, 4, 4)) +
            mapOf("lyrics" to cell(7, 7, 3, 1), "output" to cell(10, 7, 3, 1), "queue" to cell(13, 7, 3, 1)),
    )

    val Arcade = remote("arcade", "Arcade", "#FF120F1C", "#FFD8FC82", SeekBarElement.VARIANT_PIXEL, "4")
    val Pocket = remote("pocket", "Pocket", "#FF0B1717", "#FFA4E5CE", SeekBarElement.VARIANT_SLIM, "24")

    val Halo = study(
        "halo", "Halo", "#FF0F1C58", "#FFF3F5FF",
        listOf(
            node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_GAUGE, "inset" to "16"),
            node("lyrics", ElementTypes.LYRICS, "default", "inset" to "16"),
            node("info", ElementTypes.TRACK_INFO, "default", "align" to "center", "inset" to "20"),
            node("transport", ElementTypes.TRANSPORT, "default", "inset" to "40"),
            glyph("output", ActionIds.AUDIO_OUTPUT),
            glyph("queue", ActionIds.QUEUE),
        ),
        mapOf(
            "seek" to cell(0, 1, 8, 8), "lyrics" to cell(0, 9, 8, 2), "info" to cell(0, 11, 8, 1),
            "transport" to cell(0, 12, 8, 2), "output" to cell(0, 15, 4, 1), "queue" to cell(4, 15, 4, 1),
        ),
        mapOf(
            "seek" to cell(0, 0, 8, 8), "info" to cell(9, 0, 7, 1), "lyrics" to cell(9, 1, 7, 3),
            "transport" to cell(9, 4, 7, 2), "output" to cell(9, 7, 3, 1), "queue" to cell(13, 7, 3, 1),
        ),
    )

    val Atlas = study(
        "atlas", "Atlas", "#FF141E45", "#FFE8F889",
        listOf(
            node("art", ElementTypes.ARTWORK, "normal", "corner" to "6", "inset" to "24", "insetVertical" to "24"),
            node("info", ElementTypes.TRACK_INFO, "default", "inset" to "24"),
            node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_PIXEL, "inset" to "24"),
            node("transport", ElementTypes.TRANSPORT, "default", "inset" to "40"),
        ) + tabs,
        mapOf("art" to cell(0, 1, 8, 8), "info" to cell(0, 9, 8, 2), "seek" to cell(0, 11, 8, 2), "transport" to cell(0, 13, 8, 2)) + tabsPortrait,
        mapOf("art" to cell(0, 0, 8, 8), "info" to cell(9, 0, 7, 2), "seek" to cell(9, 2, 7, 2), "transport" to cell(9, 4, 7, 2)) + tabsLandscape,
    )

    private const val EmberInk = "#FF161616"
    private const val EmberOrange = "#FFFF3B0B"

    // First phone colourway of the supplied Dial Player kit.
    val DialEmber = PlayerLook(
        id = "builtin-dial-ember",
        name = "Dial · Ember",
        nodes = listOf(
            node("bg", ElementTypes.BACKGROUND, "dial_paper", "color" to EmberOrange),
            node("lib", ElementTypes.ACTION, "dial_label", ACTION_KEY to ActionIds.OPEN_LIBRARY, "label" to "LIB"),
            node("mode", ElementTypes.TRACK_INFO, "dial_header", "label" to "NOW PLAYING"),
            node("channel", ElementTypes.TRACK_INFO, "dial_channel"),
            node("info", ElementTypes.TRACK_INFO, "dial_track"),
            node("lyrics", ElementTypes.ACTION, "dial_label", ACTION_KEY to ActionIds.LYRICS, "label" to "LYRICS", "outline" to "true"),
            node("art", ElementTypes.ARTWORK, "normal", "shape" to ArtworkElement.SHAPE_DIAL_RECORD),
            node("dial", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_DIAL, "color" to EmberOrange),
            node("like", ElementTypes.ACTION, "dial_button", ACTION_KEY to ActionIds.LIKE),
            node("queue", ElementTypes.ACTION, "dial_button", ACTION_KEY to ActionIds.QUEUE),
            node("words", ElementTypes.ACTION, "dial_button", ACTION_KEY to ActionIds.LYRICS),
            node("menu", ElementTypes.ACTION, "dial_button", ACTION_KEY to ActionIds.MENU),
            node("transport", ElementTypes.TRANSPORT, TransportElement.VARIANT_DIAL),
        ).map { it.with(TINT_KEY, JsonPrimitive(EmberInk)) },
        portrait = mapOf(
            "bg" to Placement.FullBleed,
            "lib" to dialCell(0, 0, 2, 1, 22, 60, 56, 26),
            "mode" to dialCell(2, 0, 4, 1, 102, 60, 186, 26),
            "channel" to dialCell(6, 0, 2, 1, 304, 60, 64, 26),
            "info" to dialCell(0, 1, 5, 2, 22, 108, 237, 103),
            "lyrics" to dialCell(5, 2, 2, 1, 262, 160, 108, 36),
            "art" to dialCell(0, 3, 4, 4, 20, 215, 168, 168),
            "like" to dialCell(0, 7, 1, 1, 13, 392, 30, 30),
            "queue" to dialCell(0, 8, 1, 1, 13, 428, 30, 30),
            "words" to dialCell(0, 9, 1, 1, 13, 464, 30, 30),
            "menu" to dialCell(0, 10, 1, 1, 13, 500, 30, 30),
            "dial" to dialCell(1, 7, 7, 7, 60, 255, 330, 560),
            "transport" to dialCell(0, 14, 5, 2, 20, 741, 212, 86),
        ),
        landscape = mapOf(
            "bg" to Placement.FullBleed,
            "lib" to dialCell(0, 0, 2, 1, 36, 26, 56, 26, wide = true),
            "mode" to dialCell(2, 0, 4, 1, 118, 26, 192, 26, wide = true),
            "channel" to dialCell(6, 0, 2, 1, 320, 26, 64, 26, wide = true),
            "info" to dialCell(0, 1, 7, 2, 36, 75, 237, 100, wide = true),
            "lyrics" to dialCell(0, 3, 2, 1, 276, 140, 104, 34, wide = true),
            "art" to dialCell(8, 0, 4, 4, 419, 9, 128, 128, wide = true),
            "like" to dialCell(8, 4, 1, 1, 413, 143, 23, 23, wide = true),
            "queue" to dialCell(8, 5, 1, 1, 413, 171, 23, 23, wide = true),
            "words" to dialCell(8, 6, 1, 1, 413, 198, 23, 23, wide = true),
            "menu" to dialCell(8, 7, 1, 1, 413, 225, 23, 23, wide = true),
            "dial" to dialCell(9, 4, 7, 4, 449, 39, 395, 351, wide = true),
            "transport" to dialCell(0, 6, 7, 2, 55, 238, 236, 120, wide = true),
        ),
    )

    private fun dialCell(col: Int, row: Int, cols: Int, rows: Int, x: Int, y: Int, width: Int, height: Int, wide: Boolean = false) =
        Placement.Cell(
            CellRect(col, row, cols, rows),
            DesignBounds(x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat(), if (wide) 844f else 390f, if (wide) 390f else 844f),
        )

    val all: List<PlayerLook> = listOf(
        DialEmber, Card, Vinyl, Clover, AppleMusic, AppleHero, Video,
        Tachometer, Reels, Cutout, HiFi, Arcade, Pocket, Halo, Atlas,
    ) + HardwareLooks.all

    private fun node(id: String, type: String, variant: String, vararg config: Pair<String, String>) =
        LookNode(id, type, variant, buildJsonObject { config.filter { it.second.isNotEmpty() }.forEach { (key, value) -> put(key, JsonPrimitive(value)) } })

    private fun glyph(id: String, action: String) = node(id, ElementTypes.ACTION, ActionTileElement.VARIANT_GLYPH, ACTION_KEY to action)

    private fun cell(col: Int, row: Int, cols: Int, rows: Int) = Placement.Cell(CellRect(col, row, cols, rows))
}
