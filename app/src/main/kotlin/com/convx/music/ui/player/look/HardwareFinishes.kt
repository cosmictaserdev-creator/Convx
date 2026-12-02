package com.convx.music.ui.player.look

import androidx.annotation.DrawableRes
import com.convx.music.R
import com.convx.player.engine.look.LookNode

internal object HardwareShapes {
    const val Vinyl = "hardware_vinyl"
    const val Turntable = "hardware_turntable"
    const val Dj = "hardware_dj"
    const val Cassette = "hardware_cassette"
    const val Cd = "hardware_cd"
    const val Mesh = "hardware_mesh"
    const val Sticker = "hardware_sticker"

    val all = setOf(Vinyl, Turntable, Dj, Cassette, Cd, Mesh, Sticker)
}

internal data class HardwareFinish(
    val id: String,
    val name: String,
    @DrawableRes val image: Int,
    val printedLabel: Boolean = false,
    // Reels sit in different places on different photographs. Coordinates are in each texture.
    val reelLeft: Float = 0.288f,
    val reelRight: Float = 0.709f,
    val reelY: Float = 0.454f,
    val hub: Float = 0.052f,
)

internal object HardwareFinishes {
    val vinyl = listOf(
        HardwareFinish("black", "Black", R.drawable.hardware_vinyl_black),
        HardwareFinish("yellow", "Yellow", R.drawable.hardware_vinyl_yellow),
        HardwareFinish("red", "Red", R.drawable.hardware_vinyl_red),
        HardwareFinish("blue", "Blue", R.drawable.hardware_vinyl_blue),
        HardwareFinish("multicolor", "Multicolor", R.drawable.hardware_vinyl_multicolor),
        HardwareFinish("spiral", "Blue spiral", R.drawable.hardware_label_spiral, printedLabel = true),
        HardwareFinish("scribble", "Cream scribble", R.drawable.hardware_label_scribble, printedLabel = true),
        HardwareFinish("paint", "Color blocks", R.drawable.hardware_label_paint, printedLabel = true),
        HardwareFinish("sunburst", "Sunburst", R.drawable.hardware_label_sunburst, printedLabel = true),
        HardwareFinish("splatter", "Splatter", R.drawable.hardware_label_splatter, printedLabel = true),
        HardwareFinish("ink", "Ink", R.drawable.hardware_label_ink, printedLabel = true),
    )
    val cassette = listOf(
        HardwareFinish("cyan", "Clear cyan", R.drawable.hardware_tape_17),
        HardwareFinish("aqua", "Aqua shell", R.drawable.hardware_tape_16, reelY = .456f),
        HardwareFinish("green", "Clear green", R.drawable.hardware_tape_00, reelY = .468f),
        HardwareFinish("pink", "Clear pink", R.drawable.hardware_tape_01, reelY = .472f),
        HardwareFinish("wave", "Wave", R.drawable.hardware_tape_02, reelY = .47f),
        HardwareFinish("mono", "Edition 4", R.drawable.hardware_tape_03, reelY = .48f),
        HardwareFinish("rainbow", "Rainbow", R.drawable.hardware_tape_05, reelY = .504f),
        HardwareFinish("mix", "Clear mix", R.drawable.hardware_tape_06, reelY = .482f),
        HardwareFinish("red", "Red stripe", R.drawable.hardware_tape_07, reelY = .473f, hub = .043f),
        HardwareFinish("gold", "Gold type", R.drawable.hardware_tape_08, reelY = .48f),
        HardwareFinish("blue", "Clear blue", R.drawable.hardware_tape_09, reelY = .471f),
        HardwareFinish("chrome", "Chrome", R.drawable.hardware_tape_10, reelY = .472f),
        HardwareFinish("orange", "Clear orange", R.drawable.hardware_tape_11, reelY = .457f),
        HardwareFinish("yellow", "Clear yellow", R.drawable.hardware_tape_12, reelY = .47f),
        HardwareFinish("black-gold", "Black and gold", R.drawable.hardware_tape_13, reelY = .486f),
        HardwareFinish("graphite", "Graphite", R.drawable.hardware_tape_14, reelY = .473f),
        HardwareFinish("purple", "Clear purple", R.drawable.hardware_tape_15, reelY = .471f),
    )

    val decks = listOf(
        HardwareFinish("carbon", "Carbon deck", R.drawable.hardware_dj_ring),
        HardwareFinish("rugged", "Rugged deck", R.drawable.hardware_dj_rugged),
    )

    fun options(node: LookNode): List<HardwareFinish> = when (node.string("shape", "")) {
        HardwareShapes.Vinyl, HardwareShapes.Turntable, HardwareShapes.Dj, HardwareShapes.Sticker -> vinyl
        HardwareShapes.Cassette -> cassette
        else -> emptyList()
    }

    fun selected(node: LookNode): HardwareFinish? {
        val options = options(node)
        val id = node.string("finish", "")
        return options.firstOrNull { it.id == id } ?: options.firstOrNull()
    }

    fun deck(node: LookNode): HardwareFinish =
        decks.firstOrNull { it.id == node.string("deck", "") } ?: decks.first()
}
