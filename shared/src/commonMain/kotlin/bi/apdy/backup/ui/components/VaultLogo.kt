package bi.apdy.backup.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import bi.apdy.backup.ui.theme.VaultBrush

/** The lock of the web favicon (`frontend/public/vault.svg`), split so each part can animate. */
private object LockPaths {
    val body: Path by lazy { parse("M6 21h12a2 2 0 0 0 2-2v-6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2z") }
    val shackle: Path by lazy { parse("M16 11V7a4 4 0 0 0-8 0v4") }
    val keyhole: Path by lazy { parse("M12 15v2") }
    private fun parse(d: String) = PathParser().parsePathString(d).toPath()
}

/** Share of the tile the 24-unit lock grid takes up. */
private const val LockScale = 0.55f

/**
 * The Vault logo: white lock on the indigo-to-purple tile. The progress parameters let the splash
 * screen draw it in; with the defaults it is the finished, static logo.
 */
@Composable
fun VaultLogo(
    size: Dp,
    modifier: Modifier = Modifier,
    bodyProgress: Float = 1f,
    shackleProgress: Float = 1f,
    shackleLift: Float = 0f,
    keyholeProgress: Float = 1f
) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.25f))
            .background(VaultBrush.NavLogo)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val unit = this.size.minDimension / 24f * LockScale
            val origin = Offset(center.x - 12f * unit, center.y - 12f * unit)
            withTransform({
                translate(origin.x, origin.y)
                scale(unit, unit, pivot = Offset.Zero)
            }) {
                drawTrimmed(LockPaths.body, bodyProgress)
                translate(top = -shackleLift) { drawTrimmed(LockPaths.shackle, shackleProgress) }
                if (keyholeProgress > 0f) {
                    withTransform({ scale(keyholeProgress, keyholeProgress, pivot = Offset(12f, 16f)) }) {
                        drawTrimmed(LockPaths.keyhole, 1f, alpha = keyholeProgress.coerceIn(0f, 1f))
                    }
                }
            }
        }
    }
}

private val LockStroke = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** Draws the first [progress] of the path's length, for a "pen drawing" effect. */
private fun DrawScope.drawTrimmed(path: Path, progress: Float, alpha: Float = 1f) {
    if (progress <= 0f) return
    val segment = if (progress >= 1f) path else {
        val measure = PathMeasure().apply { setPath(path, false) }
        Path().also { measure.getSegment(0f, measure.length * progress, it, true) }
    }
    drawPath(segment, Color.White, alpha = alpha, style = LockStroke)
}
