/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.convx.music.R
import kotlinx.coroutines.launch
import kotlin.math.ceil

/*
 * Sign-in as a sheet. The browser slides up from the bottom over an animated page: a dot grid with
 * rows of giant outlined "sign in" words in many languages, each row drifting the other way to the
 * one above. While the sheet is open the page behind it shrinks and dims a little, leaving a strip
 * of itself showing above the sheet, like a covered popup. Dragging the bar down closes it.
 */

/** One spring drives the sheet and the page behind it, so the two never drift apart. */
private val SheetSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessLow,
    visibilityThreshold = 0.0005f,
)

private const val BehindScale = 0.92f
private val SheetPeek = 26.dp
private val BarSolidHeight = 76.dp
private val BarFadeHeight = 28.dp

private val PageColor = Color(0xFF1C1C1C)
private val DotColor = Color(0xFF2F2F2F)
private val OutlineColor = Color(0xFF343434)

private val SignInWords = listOf(
    "Sign in", "Connexion", "ログイン", "登录", "로그인", "Anmelden", "Iniciar sesión",
    "Accedi", "Entrar", "Войти", "تسجيل الدخول", "Inloggen", "Logga in", "Giriş", "साइन इन",
)

/**
 * The sign-in sheet over its animated page. [content] fills the sheet below the bar; give it the
 * modifier it is handed. [onClose] runs once the sheet has slid away.
 */
@Composable
fun SignInSheetHost(
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val presence = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { presence.animateTo(1f, SheetSpring) }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            presence.animateTo(0f, SheetSpring)
            onClose()
        }
    }

    BackHandler(enabled = !closing) { close() }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = presence.value
                    val s = 1f - (1f - BehindScale) * p
                    scaleX = s
                    scaleY = s
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    alpha = 1f - 0.35f * p
                },
        ) {
            SignInBackdrop()
        }
        SignInSheet(presence = presence, title = title, subtitle = subtitle, onClose = ::close, content = content)
    }
}

@Composable
private fun SignInSheet(
    presence: Animatable<Float, *>,
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var dragPx by remember { mutableFloatStateOf(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(1f) }

    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = SheetPeek)
            .onSizeChanged { sheetHeightPx = it.height.toFloat().coerceAtLeast(1f) }
            .graphicsLayer { translationY = (1f - presence.value) * size.height + dragPx }
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Color(0xFF1C1C1C)),
    ) {
        // The page starts right under the bar's solid part; the bar's fade lies over the page.
        content(Modifier.fillMaxSize().padding(top = BarSolidHeight).navigationBarsPadding())

        Column(
            Modifier
                .fillMaxWidth()
                .height(BarSolidHeight + BarFadeHeight)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xFF4A4A4A),
                        BarSolidHeight / (BarSolidHeight + BarFadeHeight) to Color(0xFF3A3A3A),
                        1f to Color(0x003A3A3A),
                    ),
                )
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragPx > sheetHeightPx * 0.22f) {
                                onClose()
                            } else {
                                scope.launch {
                                    animate(dragPx, 0f, animationSpec = SheetSpring) { v, _ -> dragPx = v }
                                }
                            }
                        },
                    ) { change, delta ->
                        change.consume()
                        dragPx = (dragPx + delta).coerceAtLeast(0f)
                    }
                },
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(120.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)))
            }
            Row(
                Modifier.padding(start = 22.dp, end = 14.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.close),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** The animated page behind the sheet: a still dot grid under drifting outlined words. */
@Composable
fun SignInBackdrop(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(PageColor)) {
        SignInDots(spacing = 22.dp)
        SignInWords(fontSize = 64.dp, firstRowTop = 72.dp)
    }
}

@Composable
private fun SignInDots(spacing: Dp, modifier: Modifier = Modifier) {
    Spacer(
        modifier
            .fillMaxSize()
            .drawWithCache {
                val step = spacing.toPx()
                val dot = 1.6.dp.toPx()
                val w = size.width
                val h = size.height
                val points = buildList {
                    var y = step / 2f
                    while (y < h) {
                        var x = step / 2f
                        while (x < w) {
                            add(Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
                onDrawBehind { drawPoints(points, PointMode.Points, DotColor, strokeWidth = dot, cap = StrokeCap.Round) }
            },
    )
}

@Composable
private fun SignInWords(fontSize: Dp, firstRowTop: Dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val transition = rememberInfiniteTransition(label = "signInWords")
    val seconds by transition.animateFloat(
        initialValue = 0f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(tween(600_000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift",
    )
    Spacer(
        modifier
            .fillMaxSize()
            .drawWithCache {
                val font = fontSize.toPx()
                val style = TextStyle(fontSize = (font / density / fontScale).sp, fontWeight = FontWeight.Bold)
                val layouts = SignInWords.map { measurer.measure(it, style, softWrap = false, maxLines = 1) }
                val gap = font * 0.45f
                val pitch = font * 0.92f
                val top = firstRowTop.toPx()
                val rows = ceil((size.height - top) / pitch).toInt().coerceAtLeast(1)
                // Each row starts somewhere else in the list, so no two rows say the same word at once.
                val order = Array(rows) { row -> IntArray(layouts.size) { (it + row * 7) % layouts.size } }
                val starts = Array(rows) { FloatArray(layouts.size) }
                var length = 0f
                for (row in 0 until rows) {
                    var x = 0f
                    for (i in order[row].indices) {
                        starts[row][i] = x
                        x += layouts[order[row][i]].size.width + gap
                    }
                    length = x
                }
                val speed = font * 0.18f
                val outline = Stroke(width = 1.dp.toPx())
                onDrawBehind {
                    val t = seconds
                    if (length <= 0f) return@onDrawBehind
                    for (row in 0 until rows) {
                        val direction = if (row % 2 == 0) 1f else -1f
                        val shift = ((t * speed * direction + row * length * 0.37f) % length + length) % length
                        val y = top + row * pitch
                        for (i in order[row].indices) {
                            val layout = layouts[order[row][i]]
                            val home = starts[row][i] - shift
                            for (loop in -1..1) {
                                val x = home + loop * length
                                if (x > size.width || x + layout.size.width < 0f) continue
                                drawText(layout, color = OutlineColor, topLeft = Offset(x, y), drawStyle = outline)
                            }
                        }
                    }
                }
            },
    )
}
