package com.convx.music.ui.player.look

import com.convx.music.ui.player.look.elements.ActionTileElement
import com.convx.music.ui.player.look.elements.SeekBarElement
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.grid.CellRect
import com.convx.player.engine.look.ACTION_KEY
import com.convx.player.engine.look.DesignBounds
import com.convx.player.engine.look.ElementTypes
import com.convx.player.engine.look.LookNode
import com.convx.player.engine.look.Placement
import com.convx.player.engine.look.PlayerLook
import com.convx.player.engine.motion.TrackTransitionStyle
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Measured phone and wide frames for the hardware collection. The grid remains the edit fallback. */
internal object HardwareLooks {
    private data class Slot(val node: LookNode, val phone: Placement.Cell, val wide: Placement.Cell)

    val all by lazy {
        listOf(
            Groove, PocketWheel, Cassette, PocketHiFi, Mesh, CdDeck, StickerStudio, Turntable, DjDeck,
        )
    }

    private val Groove = look(
        "groove", "Groove", "groove", "#FF091C42", "#FFF2F6FF",
        hardware(HardwareShapes.Vinyl, "black", box(0, 1, 8, 8, 30, 105, 330, 330), wide(0, 0, 8, 8, 29, 27, 336, 336)),
        lyrics(box(0, 9, 8, 2, 36, 481, 318, 131), wide(8, 0, 8, 2, 428, 45, 365, 85)),
        info(box(0, 11, 8, 1, 44, 630, 302, 47), wide(8, 2, 8, 1, 432, 136, 350, 48)),
        transport("groove", box(0, 12, 8, 2, 38, 692, 314, 67), wide(8, 4, 8, 2, 428, 235, 365, 67)),
        action("library", ActionIds.OPEN_LIBRARY, box(0, 0, 2, 1, 25, 55, 48, 40), wide(9, 6, 2, 1, 442, 314, 58, 48)),
        action("queue", ActionIds.QUEUE, box(3, 0, 2, 1, 170, 52, 50, 44), wide(12, 6, 2, 1, 590, 314, 58, 48)),
        action("more", ActionIds.MENU, box(6, 0, 2, 1, 317, 55, 48, 40), wide(14, 6, 2, 1, 731, 314, 58, 48)),
    )

    private val PocketWheel = look(
        "pocket-wheel", "Pocket Wheel", "pocket", "#FF100D1C", "#FFF7F0FF",
        cover(box(1, 0, 6, 6, 73, 73, 244, 244), wide(0, 0, 6, 6, 44, 34, 245, 245)),
        info(box(0, 6, 8, 1, 28, 325, 334, 46), wide(0, 6, 7, 1, 38, 288, 275, 43), center = true),
        seek(box(0, 7, 8, 1, 36, 380, 318, 34), wide(0, 7, 7, 1, 38, 333, 275, 38)),
        transport("clickwheel", box(1, 8, 6, 6, 71, 455, 248, 248), wide(9, 1, 6, 6, 470, 45, 286, 286)),
        action("repeat", ActionIds.REPEAT, box(0, 14, 2, 1, 28, 728, 50, 48), wide(7, 1, 2, 1, 354, 90, 65, 48)),
        action("shuffle", ActionIds.SHUFFLE, box(3, 14, 2, 1, 170, 728, 50, 48), wide(7, 3, 2, 1, 354, 170, 65, 48)),
        action("lyrics", ActionIds.LYRICS, box(6, 14, 2, 1, 312, 728, 50, 48), wide(7, 5, 2, 1, 354, 250, 65, 48)),
    )

    private val Cassette = look(
        "cassette", "Cassette Deck", "tape", "#FF151419", "#FFF2E6D4",
        hardware(HardwareShapes.Cassette, "cyan", box(0, 2, 8, 6, 27, 135, 336, 268), wide(0, 1, 8, 6, 28, 50, 370, 285)),
        info(box(0, 8, 8, 2, 35, 432, 320, 74), wide(8, 1, 8, 2, 434, 76, 369, 72)),
        seek(box(0, 10, 8, 1, 35, 520, 320, 49), wide(8, 3, 8, 1, 434, 160, 369, 47)),
        transport("cassette", box(0, 11, 8, 2, 35, 597, 320, 75), wide(8, 4, 8, 2, 434, 226, 369, 68)),
        action("lyrics", ActionIds.LYRICS, box(0, 14, 2, 1, 34, 724, 48, 52), wide(9, 7, 2, 1, 450, 312, 48, 52)),
        action("queue", ActionIds.QUEUE, box(3, 14, 2, 1, 171, 724, 48, 52), wide(12, 7, 2, 1, 591, 312, 48, 52)),
        action("more", ActionIds.MENU, box(6, 14, 2, 1, 308, 724, 48, 52), wide(14, 7, 2, 1, 733, 312, 48, 52)),
    )

    private val PocketHiFi = look(
        "pocket-hifi", "Pocket Hi-Fi", "hifi", "#FF0D1011", "#FFDAEEE4",
        cover(box(0, 1, 4, 4, 40, 105, 99, 99), wide(0, 1, 4, 4, 60, 98, 102, 102)),
        info(box(4, 2, 4, 2, 156, 111, 190, 81), wide(4, 2, 4, 2, 183, 100, 205, 87)),
        seek(box(0, 5, 8, 1, 40, 217, 310, 34), wide(0, 5, 8, 1, 60, 220, 325, 37)),
        action("output", ActionIds.AUDIO_OUTPUT, box(0, 6, 2, 1, 43, 263, 56, 48), wide(0, 6, 2, 1, 58, 274, 56, 48)),
        action("lyrics", ActionIds.LYRICS, box(3, 6, 2, 1, 166, 263, 56, 48), wide(3, 6, 2, 1, 195, 274, 56, 48)),
        action("more", ActionIds.MENU, box(6, 6, 2, 1, 294, 263, 56, 48), wide(6, 6, 2, 1, 328, 274, 56, 48)),
        transport("clickwheel", box(1, 9, 6, 6, 67, 419, 256, 256), wide(9, 1, 6, 6, 475, 48, 285, 285)),
    )

    private val Mesh = look(
        "mesh", "Mesh Halo", "mesh", "#FF131313", "#FFF2F0EF",
        hardware(HardwareShapes.Mesh, "", box(0, 1, 8, 8, 16, 119, 358, 358), wide(0, 0, 8, 8, 24, 17, 354, 354)),
        info(box(0, 9, 8, 2, 32, 492, 326, 84), wide(8, 1, 8, 2, 427, 63, 368, 76), center = true),
        seek(box(0, 11, 8, 1, 49, 587, 292, 40), wide(8, 3, 8, 1, 452, 154, 320, 38)),
        transport("halo", box(0, 12, 8, 2, 62, 632, 266, 63), wide(8, 4, 8, 2, 466, 217, 290, 64)),
        action("lyrics", ActionIds.LYRICS, box(0, 14, 2, 1, 40, 719, 48, 52), wide(9, 7, 2, 1, 452, 313, 48, 52)),
        action("queue", ActionIds.QUEUE, box(3, 14, 2, 1, 171, 719, 48, 52), wide(12, 7, 2, 1, 587, 313, 48, 52)),
        action("more", ActionIds.MENU, box(6, 14, 2, 1, 302, 719, 48, 52), wide(14, 7, 2, 1, 723, 313, 48, 52)),
    )

    private val CdDeck = look(
        "cd-deck-v2", "CD Deck · V2", "cd", "#FF15171B", "#FFF2E8EC",
        hardware(HardwareShapes.Cd, "", box(0, 1, 8, 8, 45, 200, 300, 300), wide(6, 0, 8, 8, 260, 23, 344, 344)),
        info(box(0, 9, 8, 1, 27, 564, 336, 42), wide(0, 1, 5, 1, 25, 65, 188, 41)),
        lyrics(box(0, 10, 8, 2, 28, 608, 334, 91), wide(0, 2, 5, 2, 25, 108, 188, 85)),
        transport("cd", box(0, 12, 8, 2, 16, 728, 358, 44), wide(0, 4, 6, 2, 16, 208, 214, 38)),
        Slot(node("play", ElementTypes.ACTION, "hardware_cd_play", ACTION_KEY to ActionIds.PLAY_PAUSE),
            box(6, 14, 2, 1, 302, 484, 61, 61), wide(0, 6, 2, 1, 33, 290, 66, 66)),
    )

    private val StickerStudio = look(
        "sticker-studio", "Sticker Studio", "sticker", "#FF25251F", "#FF24241C",
        hardware(HardwareShapes.Sticker, "black", box(0, 8, 8, 8, 0, 534, 390, 310), wide(8, 0, 8, 8, 455, 26, 355, 345)),
        cover(box(0, 1, 4, 4, 28, 202, 99, 99), wide(0, 0, 4, 4, 25, 122, 77, 77), tilt = true, id = "cover"),
        info(box(4, 1, 4, 2, 157, 234, 197, 83), wide(4, 0, 4, 2, 135, 126, 220, 69)),
        lyrics(box(0, 5, 8, 2, 29, 370, 327, 89), wide(0, 4, 8, 2, 28, 207, 338, 68)),
        transport("sticker", box(0, 7, 8, 1, 24, 474, 342, 48), wide(0, 6, 8, 1, 30, 278, 336, 47)),
    )

    private val Turntable = turntable("turntable", "Tonearm", HardwareShapes.Turntable, "#FF221B15", "#FFF1DFBE")
    private val DjDeck = turntable("dj-deck", "DJ Deck", HardwareShapes.Dj, "#FF181B14", "#FFE0EC9C")

    private fun turntable(id: String, title: String, shape: String, color: String, ink: String) = look(
        id, title, id, color, ink,
        hardware(shape, if (shape == HardwareShapes.Dj) "multicolor" else "red",
            box(0, 1, 8, 8, 20, 127, 350, 350), wide(0, 0, 8, 8, 20, 17, 358, 358)),
        info(box(0, 9, 8, 2, 35, 493, 320, 76), wide(8, 1, 8, 2, 434, 86, 365, 65)),
        seek(box(0, 11, 8, 1, 35, 576, 320, 43), wide(8, 3, 8, 1, 434, 164, 365, 45)),
        transport("deck", box(0, 12, 8, 2, 33, 636, 324, 65), wide(8, 4, 8, 2, 434, 227, 365, 62)),
        action("lyrics", ActionIds.LYRICS, box(0, 14, 2, 1, 39, 732, 50, 50), wide(9, 7, 2, 1, 445, 313, 50, 48)),
        action("queue", ActionIds.QUEUE, box(3, 14, 2, 1, 170, 732, 50, 50), wide(12, 7, 2, 1, 587, 313, 50, 48)),
        action("more", ActionIds.MENU, box(6, 14, 2, 1, 301, 732, 50, 50), wide(14, 7, 2, 1, 728, 313, 50, 48)),
    )

    private fun look(id: String, name: String, surface: String, background: String, ink: String, vararg slots: Slot) = PlayerLook(
        id = "builtin-hardware-$id",
        name = name,
        nodes = listOf(node("bg", ElementTypes.BACKGROUND, "hardware_$surface", "color" to background)) +
            slots.map { it.node.with(TINT_KEY, kotlinx.serialization.json.JsonPrimitive(ink)) },
        portrait = slots.associate { it.node.id to it.phone } + ("bg" to Placement.FullBleed),
        landscape = slots.associate { it.node.id to it.wide } + ("bg" to Placement.FullBleed),
        trackTransition = TrackTransitionStyle.Slide,
    )

    private fun cover(p: Placement.Cell, w: Placement.Cell, tilt: Boolean = false, id: String = "art") =
        Slot(node(id, ElementTypes.ARTWORK, "normal", "corner" to "11", "shape" to if (tilt) "hardware_sticker_cover" else "rounded"), p, w)

    private fun hardware(shape: String, finish: String, p: Placement.Cell, w: Placement.Cell) =
        Slot(node("device", ElementTypes.ARTWORK, "normal", "shape" to shape, "finish" to finish), p, w)

    private fun seek(p: Placement.Cell, w: Placement.Cell) = Slot(node("seek", ElementTypes.SEEK_BAR, SeekBarElement.VARIANT_STRAIGHT), p, w)

    private fun info(p: Placement.Cell, w: Placement.Cell, center: Boolean = false) =
        Slot(node("info", ElementTypes.TRACK_INFO, "default", "align" to if (center) "center" else "", "titleSize" to "22"), p, w)

    private fun lyrics(p: Placement.Cell, w: Placement.Cell) = Slot(node("words", ElementTypes.LYRICS, "hardware"), p, w)

    private fun transport(style: String, p: Placement.Cell, w: Placement.Cell) = Slot(node("controls", ElementTypes.TRANSPORT, "hardware_$style"), p, w)

    private fun action(id: String, action: String, p: Placement.Cell, w: Placement.Cell) =
        Slot(node(id, ElementTypes.ACTION, ActionTileElement.VARIANT_GLYPH, ACTION_KEY to action), p, w)

    private fun node(id: String, type: String, variant: String, vararg config: Pair<String, String>) =
        LookNode(id, type, variant, buildJsonObject { config.forEach { (key, value) -> put(key, value) } })

    private fun box(col: Int, row: Int, cols: Int, rows: Int, x: Int, y: Int, w: Int, h: Int) =
        cell(col, row, cols, rows, x, y, w, h, 390f, 844f)

    private fun wide(col: Int, row: Int, cols: Int, rows: Int, x: Int, y: Int, w: Int, h: Int) =
        cell(col, row, cols, rows, x, y, w, h, 844f, 390f)

    private fun cell(col: Int, row: Int, cols: Int, rows: Int, x: Int, y: Int, w: Int, h: Int, frameW: Float, frameH: Float) =
        Placement.Cell(CellRect(col, row, cols, rows), DesignBounds(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), frameW, frameH))
}
