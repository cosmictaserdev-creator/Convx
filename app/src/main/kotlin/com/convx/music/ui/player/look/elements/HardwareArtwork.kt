package com.convx.music.ui.player.look.elements

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.convx.music.LocalListenTogetherManager
import com.convx.music.R
import com.convx.music.ui.component.rememberPlaybackFraction
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.LocalPageArtworkBitmaps
import com.convx.music.ui.player.PlayerMorph
import com.convx.music.ui.player.ThumbnailImage
import com.convx.music.ui.player.auxiliaryArtworkMorph
import com.convx.music.ui.player.fullArtworkMorphTarget
import com.convx.music.ui.player.look.ElementContext
import com.convx.music.ui.player.look.HardwareFinish
import com.convx.music.ui.player.look.HardwareFinishes
import com.convx.music.ui.player.look.HardwareShapes
import com.convx.music.ui.player.look.LocalFlightTargets
import com.convx.music.ui.player.look.LocalPageArtwork
import com.convx.music.ui.player.look.string
import com.convx.music.ui.utils.Motion
import com.convx.music.ui.utils.resize
import com.convx.player.engine.action.ActionIds
import com.convx.player.engine.action.ActionOrigin
import com.convx.player.engine.look.LookNode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.isActive

@Composable
internal fun HardwareArtwork(node: LookNode, context: ElementContext) {
    when (node.string("shape", "")) {
        HardwareShapes.Cassette -> Cassette(node, context)
        HardwareShapes.Mesh -> MeshArtwork(context)
        else -> Record(node, context)
    }
}

/** A shared label uses the same cover bitmap as the Lyrics and Queue header. */
@Composable
internal fun HardwarePhoto(
    context: ElementContext,
    modifier: Modifier = Modifier,
    circular: Boolean = true,
    attachArtwork: Boolean = true,
    artworkTreatment: Modifier = Modifier,
) {
    val metadata by context.connection.mediaMetadata.collectAsStateWithLifecycle()
    val shape = if (circular) CircleShape else RoundedCornerShape(9.dp)
    val registers = attachArtwork && LocalPageArtwork.current
    val clip = if (registers) modifier.auxiliaryArtworkMorph() else modifier
    BoxWithConstraints(clip) {
        val radius = with(LocalDensity.current) { (if (circular) minOf(maxWidth, maxHeight) / 2 else 9.dp).toPx() }
        val flight = if (registers && LocalFlightTargets.current) {
            Modifier.fullArtworkMorphTarget(radius, fadeEndpoints = true, videoPoster = false)
        } else Modifier
        val photo = Modifier.fillMaxSize().then(flight).clip(shape)
            .background(Color(0xFF2E3034)).then(artworkTreatment)
        val bitmaps = LocalPageArtworkBitmaps.current
        if (registers && bitmaps != null) {
            ThumbnailImage(
                metadata?.thumbnailUrl?.resize(1200, 1200), true, photo,
                contentKey = metadata?.id, bitmapStore = bitmaps,
            )
        } else {
            AsyncImage(
                model = metadata?.thumbnailUrl?.resize(600, 600),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.thumbnail_fallback),
                error = painterResource(R.drawable.thumbnail_fallback),
                modifier = photo,
            )
        }
    }
}

@Composable
private fun Record(node: LookNode, context: ElementContext) {
    val style = node.string("shape", "")
    val cd = style == HardwareShapes.Cd
    val turntable = style == HardwareShapes.Turntable || style == HardwareShapes.Dj
    val dj = style == HardwareShapes.Dj
    val sticker = style == HardwareShapes.Sticker
    val controller = context.connection
    val player = controller.player
    val playing by controller.isPlaying.collectAsStateWithLifecycle()
    val media by controller.mediaMetadata.collectAsStateWithLifecycle()
    val allowed = LocalListenTogetherManager.current?.canControl?.collectAsStateWithLifecycle(initialValue = true)
    val canSeek = context.interactive && allowed?.value != false
    val reduce = hardwareReduceMotion()
    val fraction = rememberPlaybackFraction(player, playing && context.interactive)
    val rotation = rememberMechanicalRotation(playing && context.interactive, reduce) { if (cd) 45f else 33.333f }
    val finish = HardwareFinishes.selected(node)
    val accent = when {
        dj -> Color(0xFFC8F36C)
        cd -> Color(0xFFFF698B)
        sticker -> Color(0xFFFF743A)
        else -> Color(0xFFEBEFFF)
    }
    var scrub by remember(media?.id) { mutableStateOf<Float?>(null) }
    var angleOffset by remember(media?.id) { mutableFloatStateOf(0f) }
    var seekEnd by remember(media?.id) { mutableStateOf<Float?>(null) }
    val shown = { scrub ?: seekEnd ?: fraction.value }
    val degreesPerFraction = if (dj) 360f / JogRange else 360f
    LaunchedEffect(seekEnd) {
        if (seekEnd != null) {
            kotlinx.coroutines.delay(230)
            seekEnd = null
        }
    }
    val arm = (style == HardwareShapes.Turntable)
    val diameterFraction = if (turntable) 0.79f else 0.93f

    fun seek(position: Float, keepAngle: Boolean = false) {
        val duration = player.duration
        if (canSeek && duration > 0) {
            if (keepAngle) angleOffset = (angleOffset + (position - (seekEnd ?: fraction.value)) * degreesPerFraction) % 360f
            seekEnd = position
            controller.seekTo((duration * position.coerceIn(0f, 1f)).toLong())
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(if (sticker) 0.dp else 14.dp)), contentAlignment = Alignment.Center) {
        val diameter = minOf(maxWidth / diameterFraction, maxHeight / diameterFraction) * diameterFraction
        val platter = if (sticker) Modifier.absoluteOffset((maxWidth - diameter) / 2f, 22.dp)
        else Modifier.align(Alignment.Center).absoluteOffset(if (arm) -diameter * 0.074f else 0.dp)
        if (dj) DeckPhoto(node, Modifier.fillMaxSize())
        if (arm) Box(
            Modifier.fillMaxSize().padding(vertical = 4.dp).clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF605047), Color(0xFF30251F), Color(0xFF1E1A16)))),
        )
        Box(
            platter.size(diameter).then(if (canSeek && !arm) Modifier.recordSeekGesture(
                identity = media?.id,
                onScrub = { scrub = it },
                onCommit = { seek(it, keepAngle = true) },
                current = { seekEnd ?: fraction.value },
                jog = dj,
            ) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                if (cd) {
                    drawCircle(Brush.sweepGradient(listOf(Color(0xFFD5E9F2), Color(0xFFF5D9DA), Color(0xFFA7BCD7), Color(0xFFE3E4CF), Color(0xFFD5E9F2))))
                    drawCircle(Color.White.copy(alpha = 0.65f), r * .98f, style = Stroke(r * .008f))
                } else {
                    drawCircle(Brush.linearGradient(listOf(Color(0xFF3A3836), Color(0xFF0E0D0F), Color(0xFF222121))))
                    for (i in 9..32) drawCircle(Color.White.copy(alpha = if (i % 4 == 0) .11f else .048f), r * i / 34f, style = Stroke(1.dp.toPx()))
                }
            }
            Box(
                Modifier.fillMaxSize(if (cd) 0.93f else 0.96f).clip(CircleShape).graphicsLayer {
                    val base = seekEnd ?: fraction.value
                    rotationZ = rotation.value + angleOffset + ((scrub ?: base) - base) * degreesPerFraction
                },
                contentAlignment = Alignment.Center,
            ) {
                if (finish != null) {
                    val fill = if (finish.printedLabel) 0.48f else 1f
                    Image(painterResource(finish.image), null, Modifier.fillMaxSize(fill).clip(CircleShape),
                        contentScale = ContentScale.Crop)
                }
                val labelSize = diameter * when {
                    cd -> 0.86f
                    finish?.printedLabel == true -> 0.25f
                    else -> 0.33f
                }
                if (sticker && finish?.printedLabel != true) {
                    StickerLabel(Modifier.size(labelSize))
                } else if (!sticker) {
                    HardwarePhoto(context, Modifier.size(labelSize))
                }
                if (cd) {
                    Box(
                        Modifier.size(diameter * .22f).clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color(0xFF24262A), Color(0xFF0C0C11), Color(0xFFDCE0E3)))),
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = .20f), Color.Transparent, Color.White.copy(alpha = .38f), Color.Transparent))
                        ),
                    )
                }
            }
            RecordGauge(shown, accent, Modifier.fillMaxSize(), ticks = style == HardwareShapes.Vinyl || cd || dj)
            if (style == HardwareShapes.Vinyl) {
                GrooveAdjustments(node.id, context, Modifier.fillMaxSize())
            }
            if (canSeek) {
                val seekLabel = stringResource(R.string.seek_bar_description)
                val current = fraction.value
                Box(Modifier.fillMaxSize().semantics {
                    contentDescription = seekLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(current, 0f..1f)
                    setProgress { seek(it); true }
                })
            }
        }
        if (arm || dj) {
            ToneArm(
                progress = shown,
                straight = dj,
                modifier = Modifier.fillMaxSize().then(if (canSeek && arm) Modifier.recordSeekGesture(
                    media?.id, { scrub = it }, { seek(it) },
                    current = { seekEnd ?: fraction.value }, tonearm = true,
                ) else Modifier),
            )
        }
    }
}

@Composable
private fun GrooveAdjustments(nodeId: String, context: ElementContext, modifier: Modifier) {
    val player = context.connection.player
    val canControl = LocalListenTogetherManager.current?.canControl?.collectAsStateWithLifecycle(initialValue = true)
    val enabled = context.interactive && canControl?.value != false
    var speed by remember { mutableFloatStateOf(player.playbackParameters.speed) }
    androidx.compose.runtime.DisposableEffect(player) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onPlaybackParametersChanged(parameters: androidx.media3.common.PlaybackParameters) {
                speed = parameters.speed
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    BoxWithConstraints(modifier) {
        val center = maxWidth / 2f
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = maxHeight * .15f).clip(RoundedCornerShape(18.dp))
                .background(Color(0xCF141B2E)).padding(horizontal = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for (rate in listOf(.5f, 1f, 2f)) {
                val active = abs(rate - speed) < 0.01f
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(if (active) Color(0xFF405683) else Color.Transparent)
                        .clickable(enabled = enabled) {
                            player.playbackParameters = player.playbackParameters.withSpeed(rate)
                        }.padding(horizontal = 8.dp, vertical = 5.dp),
                ) { Text("×" + (if (rate == .5f) "0.5" else rate.toInt().toString()), color = Color.White, fontSize = 11.sp) }
            }
        }
        Box(Modifier.absoluteOffset(center * .36f, maxHeight * .43f)) {
            HardwareButton(context, nodeId, ActionIds.SEEK_BACK_10, Color.White, Modifier.size(38.dp))
        }
        Box(Modifier.absoluteOffset(center * 1.4f, maxHeight * .43f)) {
            HardwareButton(context, nodeId, ActionIds.SEEK_FORWARD_10, Color.White, Modifier.size(38.dp))
        }
    }
}

@Composable
private fun RecordGauge(progress: () -> Float, ink: Color, modifier: Modifier, ticks: Boolean) {
    Canvas(modifier) {
        val radius = size.minDimension / 2f
        val edge = radius * .96f
        if (ticks) {
            repeat(72) { i ->
                val a = i * PI.toFloat() / 36
                val dir = Offset(cos(a), sin(a))
                drawLine(ink.copy(alpha = if (i % 6 == 0) .52f else .21f), center + dir * (edge * if (i % 6 == 0) .91f else .95f),
                    center + dir * edge, strokeWidth = 1.dp.toPx())
            }
        }
        val d = edge * 1.92f
        drawArc(
            ink.copy(alpha = .93f), -90f, 360f * progress().coerceIn(0f, 1f), false,
            topLeft = center - Offset(d / 2f, d / 2f), size = Size(d, d),
            style = Stroke(radius * .031f, cap = StrokeCap.Round),
        )
    }
}

private const val ArmPivotX = .88f
private const val ArmPivotY = .16f
private const val ArmTravel = 30f
private const val JogRange = .22f

@Composable
private fun ToneArm(progress: () -> Float, straight: Boolean, modifier: Modifier) {
    val reduce = hardwareReduceMotion()
    val armAngle by animateFloatAsState(
        if (straight) 16f + 16f * progress() else 6f + ArmTravel * progress(),
        animationSpec = Motion.gate(reduce, Motion.select()),
        label = "Tonearm angle",
    )
    BoxWithConstraints(modifier) {
        val assetWidth = maxWidth * .41f
        val assetHeight = maxHeight * .70f
        val assetPivot = if (straight) .113f else .16f
        Image(
            painterResource(if (straight) R.drawable.hardware_arm_straight else R.drawable.hardware_arm_curved),
            null,
            Modifier.absoluteOffset(maxWidth * ArmPivotX - assetWidth * .5f, maxHeight * ArmPivotY - assetHeight * assetPivot)
                .size(assetWidth, assetHeight).graphicsLayer {
                    transformOrigin = TransformOrigin(.5f, assetPivot)
                    rotationZ = armAngle
                },
            contentScale = ContentScale.FillBounds,
        )
    }
}

@Composable
private fun StickerLabel(modifier: Modifier) {
    val image = ImageBitmap.imageResource(R.drawable.hardware_sticker_label)
    Canvas(modifier.clip(CircleShape)) {
        drawImage(
            image,
            srcOffset = IntOffset((image.width * .354f).roundToInt(), (image.height * .839f).roundToInt()),
            srcSize = IntSize((image.width * .30f).roundToInt(), (image.height * .139f).roundToInt()),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        )
    }
}

private fun Modifier.recordSeekGesture(
    identity: String?,
    onScrub: (Float?) -> Unit,
    onCommit: (Float) -> Unit,
    current: () -> Float,
    tonearm: Boolean = false,
    jog: Boolean = false,
): Modifier = pointerInput(identity, tonearm, jog) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) / 2f
        if (radius <= 0) return@awaitEachGesture
        val pivot = Offset(size.width * ArmPivotX, size.height * ArmPivotY)
        fun angle(position: Offset, anchor: Offset): Float {
            val d = position - anchor
            return atan2(d.y, d.x) * 180f / PI.toFloat()
        }
        fun shortest(from: Float, to: Float): Float = (to - from + 540f) % 360f - 180f

        val initial = current().coerceIn(0f, 1f)
        val delta = down.position - center
        if (tonearm) {
            val armDirection = 103f + ArmTravel * initial
            val nearShaft = abs(shortest(armDirection, angle(down.position, pivot))) <= 23f
            if (!nearShaft || (down.position - pivot).getDistance() !in radius * .30f..radius * 1.5f) return@awaitEachGesture
        } else if (delta.getDistance() !in (radius * .76f)..radius) {
            return@awaitEachGesture
        }
        down.consume()
        val anchor = if (tonearm) pivot else center
        var lastAngle = angle(down.position, anchor)
        var target = if (tonearm || jog) initial else ((lastAngle + 450f) % 360f) / 360f
        onScrub(target)
        try {
            val ended = drag(down.id) { change ->
                val nextAngle = angle(change.position, anchor)
                target = when {
                    tonearm -> (target + shortest(lastAngle, nextAngle) / ArmTravel).coerceIn(0f, 1f)
                    jog -> (target + shortest(lastAngle, nextAngle) * JogRange / 360f).coerceIn(0f, 1f)
                    else -> ((nextAngle + 450f) % 360f) / 360f
                }
                lastAngle = nextAngle
                onScrub(target)
                change.consume()
            }
            if (ended) onCommit(target)
        } finally {
            onScrub(null)
        }
    }
}

@Composable
private fun DeckPhoto(node: LookNode, modifier: Modifier) {
    val finish = HardwareFinishes.deck(node)
    if (finish.id == "rugged") {
        Image(painterResource(finish.image), null, modifier, contentScale = ContentScale.Fit)
    } else {
        // The supplied sheet has the empty deck at left and the standalone platter at right.
        val art = ImageBitmap.imageResource(finish.image)
        Canvas(modifier) {
            val side = size.minDimension.roundToInt()
            drawImage(
                art,
                srcOffset = IntOffset((art.width * .523f).roundToInt(), 0),
                srcSize = IntSize((art.width * .471f).roundToInt(), art.height),
                dstOffset = IntOffset((center.x - side / 2f).roundToInt(), (center.y - side / 2f).roundToInt()),
                dstSize = IntSize(side, side),
            )
        }
    }
}

@Composable
private fun Cassette(node: LookNode, context: ElementContext) {
    val finish = HardwareFinishes.selected(node) ?: return
    val connection = context.connection
    val playing by connection.isPlaying.collectAsStateWithLifecycle()
    val fraction = rememberPlaybackFraction(connection.player, playing && context.interactive)
    val reduced = hardwareReduceMotion()
    val leftReel = rememberMechanicalRotation(playing && context.interactive, reduced) { 84f + 61f * fraction.value }
    val rightReel = rememberMechanicalRotation(playing && context.interactive, reduced) { 145f - 61f * fraction.value }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val shell = ImageBitmap.imageResource(finish.image)
        val ratio = shell.width.toFloat() / shell.height
        val width = minOf(maxWidth, maxHeight * ratio)
        Box(Modifier.size(width, width / ratio)) {
            Image(shell, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Canvas(Modifier.fillMaxSize()) {
                val p = fraction.value
                for ((index, x) in listOf(finish.reelLeft, finish.reelRight).withIndex()) {
                    val c = Offset(size.width * x, size.height * finish.reelY)
                    val r = size.width * finish.hub
                    val fill = if (index == 0) 1f - p else p
                    drawCircle(Color(0xF21D2226), r, c)
                    drawCircle(Color(0x8AB8DAE2), r * .84f, c, style = Stroke(r * .16f))
                    drawCircle(Color(0xF21B2024), r * (.46f + .29f * fill), c)
                    rotate(if (index == 0) leftReel.value else rightReel.value, c) {
                        repeat(6) { tooth ->
                            val a = tooth * PI.toFloat() / 3f
                            val direction = Offset(cos(a), sin(a))
                            drawLine(Color(0xFFB1B8BA), c + direction * (r * .5f), c + direction * (r * .78f),
                                r * .16f, StrokeCap.Round)
                        }
                    }
                    drawCircle(Color(0xFF15191E), r * .28f, c)
                }
            }
            val label = width * .10f
            HardwarePhoto(context, Modifier.size(label).align(Alignment.BottomCenter).padding(bottom = 4.dp), circular = false)
        }
    }
}

@Composable
private fun rememberMechanicalRotation(playing: Boolean, reduced: Boolean, rpm: () -> Float): State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    val currentRpm by rememberUpdatedState(rpm)
    val visible by remember { derivedStateOf { PlayerMorph.progress > .85f } }
    LaunchedEffect(playing, reduced, visible) {
        if (!playing || reduced || !visible) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (isActive) withFrameNanos { time ->
            val seconds = ((time - previous) * 1e-9).coerceIn(0.0, .05)
            angle.floatValue = (angle.floatValue + (currentRpm() * 6 * seconds).toFloat()) % 360f
            previous = time
        }
    }
    return angle
}

@Composable
internal fun hardwareReduceMotion(): Boolean {
    val (reduce) = com.convx.music.utils.rememberPreference(com.convx.music.constants.ReduceDynamicBlurKey, false)
    return reduce || !android.animation.ValueAnimator.areAnimatorsEnabled()
}
