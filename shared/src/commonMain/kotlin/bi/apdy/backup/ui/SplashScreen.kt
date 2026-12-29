package bi.apdy.backup.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.ui.components.VaultLogo
import bi.apdy.backup.ui.theme.Tw
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Size of the gradient tile in the Android system splash (48/108 of its 288dp icon). */
private val TileSize = 128.dp

/**
 * Animated launch screen. It starts exactly where the system splash ends (the gradient tile in the
 * centre of a slate-900 screen), draws the lock, snaps the shackle shut with a pulse, then lifts
 * the logo to reveal the name, and calls [onFinished] after about two seconds.
 */
@Composable
fun VaultSplashScreen(onFinished: () -> Unit) {
    val body = remember { Animatable(0f) }
    val shackle = remember { Animatable(0f) }
    val lift = remember { Animatable(3f) }
    val keyhole = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    val ripple = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val rise = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }
    val loader = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        launch { glow.animateTo(1f, tween(1000)) }
        launch { body.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
        delay(250)
        launch { shackle.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
        delay(600)
        // The lock clicks shut.
        launch { lift.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 700f)) }
        launch { keyhole.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 500f)) }
        launch {
            press.animateTo(0.92f, tween(90))
            press.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 400f))
        }
        launch { ripple.animateTo(1f, tween(1000, easing = LinearOutSlowInEasing)) }
        delay(250)
        launch { rise.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 180f)) }
        delay(180)
        launch { tagline.animateTo(1f, tween(450)) }
        delay(220)
        launch { loader.animateTo(1f, tween(300)) }
        delay(800)
        finish()
    }

    val density = LocalDensity.current
    val liftPx = with(density) { 60.dp.toPx() }
    val textOffsetPx = with(density) { 18.dp.toPx() }

    Box(Modifier.fillMaxSize().background(Tw.Slate900)) {
        // Soft indigo glow and expanding pulse rings behind the tile.
        Canvas(Modifier.fillMaxSize()) {
            val logoCenter = Offset(center.x, center.y - liftPx * rise.value)
            drawCircle(
                Brush.radialGradient(
                    listOf(Tw.Indigo500.copy(alpha = 0.35f * glow.value), Color.Transparent),
                    center = logoCenter,
                    radius = size.minDimension * 0.6f
                ),
                radius = size.minDimension * 0.6f,
                center = logoCenter
            )
            val tile = TileSize.toPx() * (1f - 0.2f * rise.value)
            listOf(ripple.value, ((ripple.value - 0.2f) / 0.8f).coerceIn(0f, 1f)).forEach { r ->
                if (r <= 0f || r >= 1f) return@forEach
                val side = tile * (1f + 0.9f * r)
                drawRoundRect(
                    color = Tw.Indigo400.copy(alpha = 0.45f * (1f - r)),
                    topLeft = Offset(logoCenter.x - side / 2, logoCenter.y - side / 2),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(side * 0.25f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        VaultLogo(
            size = TileSize,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    val scale = press.value * (1f - 0.2f * rise.value)
                    scaleX = scale
                    scaleY = scale
                    translationY = -liftPx * rise.value
                },
            bodyProgress = body.value,
            shackleProgress = shackle.value,
            shackleLift = lift.value,
            keyholeProgress = keyhole.value
        )

        Column(
            Modifier.align(Alignment.Center).offset(y = 72.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Vault",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = rise.value.coerceIn(0f, 1f)
                    translationY = textOffsetPx * (1f - rise.value)
                }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Your credentials, protected.",
                color = Tw.Indigo300,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.graphicsLayer {
                    alpha = tagline.value
                    translationY = textOffsetPx * 0.6f * (1f - tagline.value)
                }
            )
            Spacer(Modifier.height(28.dp))
            LoadingBar(Modifier.graphicsLayer { alpha = loader.value })
        }
    }
}

/** Thin track with a gradient segment sliding across it. */
@Composable
private fun LoadingBar(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition()
    val position by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart)
    )
    Canvas(modifier.width(112.dp).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))) {
        val segment = size.width * 0.4f
        val start = size.width * position
        drawRect(
            Brush.horizontalGradient(listOf(Tw.Blue500, Tw.Purple500), startX = start, endX = start + segment),
            topLeft = Offset(start, 0f),
            size = Size(segment, size.height)
        )
    }
}
