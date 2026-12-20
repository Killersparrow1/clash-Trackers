package com.killersparrow1.clashtrackers.ui

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

/*
 * Liquid glass for the app itself (phase 2).
 *
 * The lens shader below is a Compose port of the single-shape path of the AGSL lens in "Liquid-Glass-Android" by pandadog
 * (https://github.com/QWEA0/Liquid-Glass-Android, MIT licence, Copyright (c) 2025-2026 pandadog): rounded-box SDF, bevel
 * thickness profile with inverse-power falloff, SDF-gradient normal, inward refraction, per-channel dispersion, two-lobe rim
 * light and an adaptive tint. That library is View-based and says not to wrap it in AndroidView from Compose, so only the
 * optics are ported here, onto Compose graphics layers. Touch bump, shape blending and the API 36 colour filters are left out.
 */

/** Glass look styles, chosen in Settings. */
object GlassStyle {
    const val FROST = 0
    const val LIQUID = 1
}

/** The calm colour field behind the pages; what cards, sheets and dialogs look through. Null when glass is off. */
internal val LocalGlassAmbient = compositionLocalOf<GraphicsLayer?> { null }

private const val LENS_AGSL = """
uniform shader content;
uniform float2 viewSize;
uniform float radius;
uniform float bevel;
uniform float refractPx;
uniform float falloff;
uniform float dispersion;
uniform float2 lightDir;
uniform float specStrength;
uniform float satFactor;
uniform float dark;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float sdf(float2 p) { return sdRoundedBox(p - viewSize * 0.5, viewSize * 0.5, radius); }

half4 main(float2 p) {
    float d = sdf(p);
    float cov = clamp(0.5 - d / 1.5, 0.0, 1.0);
    if (cov <= 0.004) { return half4(0.0); }
    float2 n = float2(sdf(p + float2(1.0, 0.0)) - sdf(p - float2(1.0, 0.0)),
                      sdf(p + float2(0.0, 1.0)) - sdf(p - float2(0.0, 1.0)));
    float nLen = length(n);
    n = nLen > 0.0001 ? n / nLen : float2(0.0, -1.0);

    float t = clamp(-d / max(bevel, 1.0), 0.0, 1.0);
    float gB = pow(5.0, -falloff);
    float slope = (pow(1.0 + 4.0 * t, -falloff) - gB) / (1.0 - gB);
    float2 offset = n * (-slope * refractPx);

    float2 lo = float2(0.5);
    float2 hi = viewSize - 0.5;
    float2 cR = clamp(p + offset * (1.0 - dispersion * slope), lo, hi);
    float2 cG = clamp(p + offset, lo, hi);
    float2 cB = clamp(p + offset * (1.0 + dispersion * slope), lo, hi);
    float3 col = float3(content.eval(cR).r, content.eval(cG).g, content.eval(cB).b);

    float lum = dot(col, float3(0.2126, 0.7152, 0.0722));
    float satNow = max(col.r, max(col.g, col.b)) - min(col.r, min(col.g, col.b));
    float room = 1.0 - smoothstep(0.2, 0.85, satNow);
    float hl = 1.0 - smoothstep(0.75, 0.98, lum);
    float amount = 1.0 + (satFactor - 1.0) * mix(0.3, 1.0, room * hl);
    col = clamp(mix(float3(lum), col, amount), float3(0.0), float3(1.0));

    float e = smoothstep(0.35, 0.75, dot(col, float3(0.2126, 0.7152, 0.0722)));
    col = mix(col, float3(dark > 0.5 ? 0.0 : 1.0 - e), dark > 0.5 ? 0.22 : 0.14 + 0.08 * e);

    float facing = dot(n, -lightDir);
    float lobeF = pow(max(facing, 0.0), 4.5);
    float lobeB = pow(max(-facing, 0.0), 4.5);
    float bandW = clamp(bevel * 0.3, 2.0, 6.0);
    float glowIn = clamp((-d - 1.0) / 2.0, 0.0, 1.0);
    float glow = glowIn * pow(clamp(1.0 - (-d - 3.0) / bandW, 0.0, 1.0), 1.5) * cov;
    float hair = clamp(1.0 - abs(d + 1.0) / 2.0, 0.0, 1.0) * cov;
    col += float3((hair * 0.70 * (lobeF + lobeB) + glow * 0.10 * lobeF) * specStrength);
    col = clamp(col, float3(0.0), float3(1.0));
    return half4(half3(col * cov), half(cov));
}
"""

/**
 * Fills a pane with what is behind it as glass: [source] is the layer to look through (the page for the tab bar, the ambient
 * colour field for cards). Frosted = optional blur, saturation, milky tint, sheen and a hairline. Liquid (Android 13+) = the
 * lens above. [radius] null gives a pill. [blur] off skips the blur (cards look through a smooth field, so it would do nothing).
 */
@Composable
internal fun Modifier.glassPane(
    source: GraphicsLayer,
    layer: GraphicsLayer,
    level: Int,
    radius: Dp? = null,
    blur: Boolean = true,
    allowLens: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
): Modifier {
    val density = LocalDensity.current
    val dark = MaterialTheme.colorScheme.background.luminanceIsLow()
    val liquid = allowLens && GlassSetting.style == GlassStyle.LIQUID && Build.VERSION.SDK_INT >= 33
    val blurPx = if (blur) with(density) { GlassSetting.blurDp(level).dp.toPx() } else 0f
    val tintAlpha = GlassSetting.tintAlpha(level) * (if (liquid) 0.55f else 1f)
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(LENS_AGSL) }.getOrNull() else null }
    var origin by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawBehind {
            val w = size.width
            val h = size.height
            if (w < 2f || h < 2f) return@drawBehind
            val r = radius?.toPx() ?: (min(w, h) / 2f)
            val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r))) }
            val lens = liquid && shader != null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val blurEffect = if (blurPx > 0f) BlurEffect(blurPx, blurPx, TileMode.Clamp) else null
                if (lens) {
                    shader!!.setFloatUniform("viewSize", w, h)
                    shader.setFloatUniform("radius", r)
                    shader.setFloatUniform("bevel", min(min(w, h) * 0.5f, 14.dp.toPx()))
                    shader.setFloatUniform("refractPx", 9.dp.toPx())
                    shader.setFloatUniform("falloff", 2f)
                    shader.setFloatUniform("dispersion", 0.12f)
                    shader.setFloatUniform("lightDir", 0.7071f, 0.7071f)
                    shader.setFloatUniform("specStrength", if (dark) 0.8f else 1f)
                    shader.setFloatUniform("satFactor", 1.25f)
                    shader.setFloatUniform("dark", if (dark) 1f else 0f)
                    val lensEffect = PlatformRenderEffect.createRuntimeShaderEffect(shader, "content")
                    layer.renderEffect = if (blurPx > 0f) {
                        PlatformRenderEffect.createChainEffect(
                            lensEffect,
                            PlatformRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP),
                        ).asComposeRenderEffect()
                    } else lensEffect.asComposeRenderEffect()
                } else {
                    layer.renderEffect = blurEffect
                }
                layer.record { translate(-origin.x, -origin.y) { drawLayer(source) } }
                if (lens) {
                    drawLayer(layer)
                    clipPath(shape) { drawRect(tint.copy(alpha = tintAlpha * 0.6f)) }
                } else {
                    clipPath(shape) {
                        drawLayer(layer)
                        drawRect(tint.copy(alpha = tintAlpha))
                        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.10f else 0.20f), Color.Transparent), endY = h * 0.6f))
                    }
                    drawPath(shape, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.08f)), Offset.Zero, Offset(w, h)), style = Stroke(1.dp.toPx()))
                }
            } else {
                clipPath(shape) { drawRect(tint.copy(alpha = 0.9f)) }
            }
        }
}

/** Luminance of a background colour; true when the app is in its dark theme. */
private fun Color.luminanceIsLow() = (0.2126f * red + 0.7152f * green + 0.0722f * blue) < 0.4f

/** Records what is drawn into [layer] (and still draws it): the soft colour field behind every page. */
internal fun Modifier.glassAmbient(layer: GraphicsLayer, active: Boolean, a: Color, b: Color, c: Color): Modifier =
    if (!active) this else drawWithContent {
        layer.record {
            drawRect(Brush.verticalGradient(listOf(a.copy(alpha = 0.10f), Color.Transparent)))
            drawRect(Brush.radialGradient(listOf(a.copy(alpha = 0.45f), Color.Transparent), Offset(size.width * 0.15f, size.height * 0.10f), size.width * 0.9f))
            drawRect(Brush.radialGradient(listOf(b.copy(alpha = 0.38f), Color.Transparent), Offset(size.width * 0.95f, size.height * 0.45f), size.width * 0.9f))
            drawRect(Brush.radialGradient(listOf(c.copy(alpha = 0.35f), Color.Transparent), Offset(size.width * 0.2f, size.height * 0.92f), size.width * 0.95f))
        }
        drawLayer(layer)
        drawContent()
    }

/**
 * Drop-in for [Card]. With the glass look off it is exactly a Card. On, the container becomes a glass pane that looks through
 * the ambient colour field; the card's own container colour is used as the tint.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ambient = LocalGlassAmbient.current
    val on = ambient != null && GlassSetting.enabled && GlassSetting.supported
    val layer = rememberGraphicsLayer()
    val glassMod = if (on) {
        Modifier.glassPane(ambient!!, layer, level = GlassSetting.strength, radius = cornerOf(shape), blur = false, tint = colors.containerColor)
    } else Modifier
    val c = if (on) colors.copy(containerColor = Color.Transparent) else colors
    val b = if (on) null else border
    if (onClick != null) Card(onClick = onClick, modifier = modifier.then(glassMod), shape = shape, colors = c, border = b, content = content)
    else Card(modifier = modifier.then(glassMod), shape = shape, colors = c, border = b, content = content)
}

/** Corner size of the usual card shapes in dp; other shapes fall back to the Material card radius. */
@Composable
private fun cornerOf(shape: Shape): Dp {
    val density = LocalDensity.current
    val probe = remember(shape, density) {
        val o = shape.createOutline(Size(1000f, 1000f), androidx.compose.ui.unit.LayoutDirection.Ltr, density)
        (o as? androidx.compose.ui.graphics.Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 48f
    }
    return with(density) { probe.toDp() }
}

// ---- sheets and dialogs: separate windows, so they blur the screen behind them (Android 12+ when the phone allows it) ----

private fun glassOn() = GlassSetting.enabled && GlassSetting.supported

/** Asks Android to blur what is behind this sheet or dialog window. Emits nothing; call it inside the window's content. */
@Composable
internal fun GlassWindowBlur() {
    val view = androidx.compose.ui.platform.LocalView.current
    val on = glassOn()
    val radius = with(LocalDensity.current) { (GlassSetting.blurDp(GlassSetting.strength) * 0.9f).dp.toPx() }.toInt()
    androidx.compose.runtime.SideEffect {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@SideEffect
        val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@SideEffect
        if (on) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.also { it.blurBehindRadius = radius }
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
    }
}

/** How see-through a sheet or dialog is: the glass look's tint, a little firmer than a pane because text sits on it. */
@Composable
internal fun windowGlassColor(base: Color): Color {
    if (!glassOn()) return base
    val a = (1f - (1f - GlassSetting.tintAlpha(GlassSetting.strength)) * 0.55f).coerceIn(0.55f, 0.95f)
    return base.copy(alpha = a * (if (GlassSetting.style == GlassStyle.LIQUID) 0.88f else 1f))
}

/** Light on the edge of a glass window: a sheen from the top and a hairline lit from the top left. */
private fun Modifier.windowRim(radius: Dp, topOnly: Boolean): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    val r = radius.toPx()
    val path = Path().apply {
        addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r), CornerRadius(r), if (topOnly) CornerRadius.Zero else CornerRadius(r), if (topOnly) CornerRadius.Zero else CornerRadius(r)))
    }
    clipPath(path) { drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent), endY = h * 0.45f)) }
    drawPath(path, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.08f)), Offset.Zero, Offset(w, h)), style = Stroke(1.dp.toPx()))
}

/** Drop-in for ModalBottomSheet; unchanged while the glass look is off. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: androidx.compose.material3.SheetState = androidx.compose.material3.rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val on = glassOn()
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        containerColor = if (on) windowGlassColor(MaterialTheme.colorScheme.surfaceContainerLow) else androidx.compose.material3.BottomSheetDefaults.ContainerColor,
        tonalElevation = if (on) 0.dp else androidx.compose.material3.BottomSheetDefaults.Elevation,
    ) {
        if (on) {
            GlassWindowBlur()
            androidx.compose.foundation.layout.Column(Modifier.windowRim(28.dp, topOnly = true)) { content() }
        } else content()
    }
}

/** Drop-in for AlertDialog; unchanged while the glass look is off. */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = androidx.compose.material3.AlertDialogDefaults.shape,
) {
    val on = glassOn()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = if (on) modifier.windowRim(28.dp, topOnly = false) else modifier,
        dismissButton = dismissButton,
        title = title,
        text = if (on) ({ GlassWindowBlur(); if (text != null) text() }) else text,
        shape = shape,
        containerColor = if (on) windowGlassColor(MaterialTheme.colorScheme.surfaceContainerHigh) else androidx.compose.material3.AlertDialogDefaults.containerColor,
        tonalElevation = if (on) 0.dp else androidx.compose.material3.AlertDialogDefaults.TonalElevation,
    )
}
