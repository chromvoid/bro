package assistant.mobile.android

import android.animation.ValueAnimator
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import assistant.mobile.design.GeneratedColors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
internal fun DictationPreview(text: String, level: () -> Float, finalizing: Boolean) {
    val colors = MaterialTheme.colorScheme
    val palette = if (colors.background == GeneratedColors.dark.getValue("background"))
        GeneratedColors.dark else GeneratedColors.light
    val motion = ValueAnimator.areAnimatorsEnabled()
    val shaders = if (motion && Build.VERSION.SDK_INT >= 33) remember(palette) { DictationShaders(palette) } else null
    val style = MaterialTheme.typography.titleMedium
    val lines = with(LocalDensity.current) { style.lineHeight.toDp() * 2 }
    // Reserve the same space from the first audio frame through the final decode.
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(lines + 26.dp)) {
        val phase = if (motion) rememberInfiniteTransition(label = "dictation").animateFloat(
            0f, (2 * PI).toFloat(), infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "wave",
        ) else null
        val energy = remember { Animatable(0.12f) }
        LaunchedEffect(motion, finalizing, level) {
            if (!motion || finalizing) energy.snapTo(0.12f)
            else snapshotFlow { (sqrt(level()) * 2.5f).coerceAtMost(1f) }.collectLatest {
                energy.animateTo(it, tween(120))
            }
        }
        val compact = animateFloatAsState(if (text.isEmpty()) 0f else 1f, tween(220), label = "waveHeight")
        val path = remember { Path() }
        Canvas(Modifier.matchParentSize()) {
            val time = phase?.value ?: 0f
            val center = size.height / 2 + compact.value * (size.height / 2 - 13.dp.toPx())
            val amplitude = (3f + 7f * energy.value) * (2f - compact.value) * density
            if (Build.VERSION.SDK_INT >= 33 && shaders != null) {
                drawRect(shaders.wave(size.width, center, amplitude, time, density))
            } else {
                path.reset()
                for (i in 0..96) {
                    val x = i / 96f
                    val y = center + amplitude * sin(PI.toFloat() * x) * sin(19f * x - 3f * time)
                    if (i == 0) path.moveTo(0f, y) else path.lineTo(x * size.width, y)
                }
                drawPath(path, colors.primary, style = Stroke(1.5.dp.toPx()))
            }
        }
        if (text.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(lines).graphicsLayer {
                alpha = if (motion) compact.value else 1f
            }, contentAlignment = Alignment.CenterStart) {
                var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
                val reveal = if (motion) Modifier.revealDictation(text, { layout }, shaders) else Modifier
                Text(text, style = style, color = colors.onSurface,
                    onTextLayout = { layout = it },
                    modifier = Modifier.fillMaxWidth().testTag("assistant_dictation_partial")
                        .clipToBounds()
                        .then(reveal)
                        .wrapContentHeight(Alignment.Bottom, unbounded = true))
            }
        }
    }
}

// TinyASR may correct the middle of a hypothesis. Never flash the unchanged suffix.
internal fun dictationChange(previous: String, current: String): IntRange {
    var start = previous.commonPrefixWith(current).length
    val commonEnd = previous.commonSuffixWith(current).length
    val suffix = minOf(commonEnd, minOf(previous.length, current.length) - start)
    var end = current.length - suffix
    // Start the sweep on the first visible glyph, even when a word arrives with its separator.
    while (start < end && current[start].isWhitespace()) start++
    while (end > start && current[end - 1].isWhitespace()) end--
    return start until end
}

@Composable
private fun Modifier.revealDictation(
    text: String,
    layout: () -> TextLayoutResult?,
    shaders: DictationShaders?,
): Modifier {
    var previous by remember { mutableStateOf("") }
    val change = remember(text) { dictationChange(previous, text) }
    SideEffect { previous = text }
    if (change.isEmpty()) return this
    val progress = remember(text) { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f, tween(360, easing = LinearEasing)) }
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val result = layout()?.takeIf { it.layoutInput.text.text == text }
        val path = result?.getPathForRange(change.first, change.last + 1)?.apply {
            // The full paragraph is bottom-aligned inside a two-line viewport.
            translate(Offset(0f, size.height - result.size.height))
        }
        val bounds = path?.getBounds()
        onDrawWithContent {
            drawContent()
            val t = progress.value
            if (path != null && bounds != null && !bounds.isEmpty && t < 1f) {
                val brush = if (Build.VERSION.SDK_INT >= 33 && shaders != null) {
                    shaders.ink(bounds.left, bounds.width, t, density)
                } else {
                    val x = bounds.left + t * (bounds.width + 48.dp.toPx())
                    Brush.horizontalGradient(listOf(ink, accent, accent.copy(alpha = 0.5f)), x - 48.dp.toPx(), x)
                }
                // The source fills only the existing glyphs, never their line boxes.
                drawPath(path, brush, blendMode = BlendMode.SrcIn)
            }
        }
    }
}

@RequiresApi(33)
internal class DictationShaders(palette: Map<String, Color>) {
    private val ribbon = RuntimeShader("""
        uniform float4 wave;
        uniform float pixel;
        layout(color) uniform half4 primary;
        layout(color) uniform half4 cool;
        layout(color) uniform half4 violet;

        float strand(float d) {
            return 0.74 * (1.0 - smoothstep(0.15, 1.05, d)) + 0.26 / (1.0 + 0.15 * d * d);
        }

        half4 main(float2 p) {
            float x = p.x / wave.x;
            float y = (p.y - wave.y) / pixel;
            float t = wave.w;
            float envelope = sin(3.141593 * x);
            float a = wave.z / pixel * envelope;
            float bend = 0.25 * sin(12.57 * x + 2.0 * t);
            float u = a * (0.73 * sin(18.85 * x - 3.0 * t) + bend);
            float v = a * (0.63 * sin(25.13 * x + 2.0 * t) - bend);
            float w = a * (0.52 * sin(12.57 * x - 4.0 * t) + bend);
            float3 lines = float3(strand(abs(y-u)), strand(abs(y-v)), strand(abs(y-w)));
            float intensity = lines.x + 0.78 * lines.y + 0.65 * lines.z;
            float3 hue = (primary.rgb * lines.x + cool.rgb * (0.78 * lines.y)
                         + violet.rgb * (0.65 * lines.z)) / max(0.001, intensity);
            float alpha = min(1.0, intensity) * smoothstep(0.0, 0.48, envelope);
            return half4(hue * alpha, alpha);
        }
    """).apply {
        setColorUniform("primary", palette.getValue("primary").toArgb())
        setColorUniform("cool", palette.getValue("chart-2").toArgb())
        setColorUniform("violet", palette.getValue("chart-3").toArgb())
    }
    private val letters = RuntimeShader("""
        uniform float4 sweep;
        layout(color) uniform half4 ink;
        layout(color) uniform half4 accent;
        layout(color) uniform half4 violet;

        half4 main(float2 p) {
            float y = p.y / sweep.w;
            float edge = (p.x - sweep.x - sweep.z * sweep.y) / sweep.w
                       + 3.0 * sin(y * 0.28 + sweep.z * 7.0);
            float lit = smoothstep(-36.0, -7.0, edge);
            float mist = smoothstep(-6.0, 16.0, edge);
            float3 glow = mix(accent.rgb, violet.rgb, 0.5 + 0.5 * sin(y * 0.22 + sweep.z * 9.0));
            float alpha = 1.0 - 0.54 * mist;
            return half4(mix(ink.rgb, glow, lit) * alpha, alpha);
        }
    """).apply {
        setColorUniform("ink", palette.getValue("card-foreground").toArgb())
        setColorUniform("accent", palette.getValue("primary").toArgb())
        setColorUniform("violet", palette.getValue("chart-3").toArgb())
    }
    private val waveBrush = ShaderBrush(ribbon)
    private val inkBrush = ShaderBrush(letters)

    fun wave(width: Float, center: Float, amplitude: Float, time: Float, density: Float): Brush {
        ribbon.setFloatUniform("wave", width, center, amplitude, time)
        ribbon.setFloatUniform("pixel", density)
        return waveBrush
    }

    fun ink(left: Float, width: Float, progress: Float, density: Float): Brush {
        letters.setFloatUniform("sweep", left, width + 40f * density, progress, density)
        return inkBrush
    }
}
