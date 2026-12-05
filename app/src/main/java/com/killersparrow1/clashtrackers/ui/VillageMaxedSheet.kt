package com.killersparrow1.clashtrackers.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.RoadToMaxCalc
import com.killersparrow1.clashtrackers.core.VillageExport
import com.killersparrow1.clashtrackers.data.MaxDataStore
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Which accounts have seen the "village maxed" sheet for which Town Hall (kept on the phone, so it shows once per Town Hall). */
private object VillageMaxedStore {
    private const val PREFS = "village_maxed"
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun isDone(c: Context, key: String) = runCatching { key in (prefs(c).getStringSet("done", emptySet()) ?: emptySet()) }.getOrDefault(true)
    fun markDone(c: Context, key: String) {
        runCatching {
            val p = prefs(c)
            p.edit().putStringSet("done", (p.getStringSet("done", emptySet()) ?: emptySet()) + key).apply()
        }
    }
}

/**
 * Shows the celebration when every item of the selected village is at the maximum for its Town Hall (the same check as the
 * Road to Max tab, walls included). It shows once for each account and Town Hall; closing it in any way counts as seen.
 */
@Composable
fun VillageMaxedGate(export: VillageExport?, accountTag: String?, playerName: String) {
    val context = LocalContext.current
    val data = remember(MaxDataStore.version) { MaxDataStore.get(context) }
    val maxed by produceState<Boolean?>(null, export, data) {
        value = export?.let { e ->
            withContext(Dispatchers.Default) { RoadToMaxCalc.compute(data, e)?.let { r -> r.items.isNotEmpty() && r.items.all { it.maxed } } }
        }
    }
    val th = export?.townHallLevel
    val key = "${accountTag.orEmpty()}|$th"
    var seen by remember(key) { mutableStateOf(VillageMaxedStore.isDone(context, key)) }
    if (maxed == true && th != null && !seen) {
        VillageMaxedSheet(playerName.ifBlank { "Chief" }, th) {
            VillageMaxedStore.markDone(context, key)
            seen = true
        }
    }
}

private fun assetImage(c: Context, path: String): ImageBitmap? =
    runCatching { c.assets.open(path).use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VillageMaxedSheet(name: String, townHall: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sticker = remember { assetImage(context, "celebration/villager_clapping.webp") }
    val tick = remember { assetImage(context, "celebration/Icon_DC_Tick.png") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
                if (!motionReduced(context)) ConfettiPop(Modifier.fillMaxSize())
                AnimatedSticker("celebration/villager_clapping.webp", stringResource(R.string.maxed_sticker), sticker, Modifier.size(150.dp))
            }
            Text(stringResource(R.string.maxed_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.maxed_congrats, name), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (line in listOf(R.string.maxed_upgrades, R.string.maxed_troops, R.string.maxed_walls)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (tick != null) Image(tick, null, Modifier.size(18.dp))
                        Text(stringResource(line), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Text(stringResource(R.string.maxed_body, townHall), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Text(stringResource(R.string.maxed_glory), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Button(onClick = onDismiss, modifier = Modifier.padding(top = 6.dp)) { Text(stringResource(R.string.maxed_button)) }
        }
    }
}

private class Bit(val angle: Float, val speed: Float, val size: Float, val spin: Float, val color: Int)

/** A small burst of confetti behind the sticker that plays once, then is gone. Draws only; no touches. */
@Composable
private fun ConfettiPop(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val colors = remember(scheme) { listOf(scheme.primary, scheme.secondary, scheme.tertiary, Color(0xFFFFC83D), Color(0xFFFFFFFF)) }
    val bits = remember { List(30) { Bit(Random.nextFloat() * 2f * Math.PI.toFloat(), 0.7f + Random.nextFloat() * 0.9f, 4f + Random.nextFloat() * 4f, Random.nextFloat() * 540f - 270f, Random.nextInt(5)) } }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(1500, easing = LinearOutSlowInEasing)) }
    Canvas(modifier) {
        val p = t.value
        if (p >= 1f) return@Canvas
        val d = density
        val origin = Offset(size.width / 2f, size.height / 2f)
        val alpha = if (p > 0.6f) ((1f - p) / 0.4f).coerceIn(0f, 1f) else 1f
        for (b in bits) {
            val dist = b.speed * p * 130f * d
            val x = origin.x + cos(b.angle) * dist * 1.5f
            val y = origin.y + sin(b.angle) * dist - 30f * d * p + 90f * d * p * p // thrown out, then pulled down
            rotate(b.spin * p, Offset(x, y)) {
                drawRect(colors[b.color].copy(alpha = alpha), Offset(x - b.size * d / 2, y - b.size * d / 3), Size(b.size * d, b.size * d * 0.6f))
            }
        }
    }
}

/** An animated WebP from the assets, looping (Android 9+); older phones and "remove animations" show the first frame. */
@Composable
private fun AnimatedSticker(path: String, description: String, fallback: ImageBitmap?, modifier: Modifier) {
    val context = LocalContext.current
    val animate = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P && !motionReduced(context)
    if (!animate) {
        if (fallback != null) Image(fallback, description, modifier)
        return
    }
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { ctx ->
            android.widget.ImageView(ctx).apply {
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                contentDescription = description
                runCatching {
                    val d = android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(ctx.assets, path))
                    setImageDrawable(d)
                    if (d is android.graphics.drawable.AnimatedImageDrawable) { d.repeatCount = android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE; d.start() }
                }.onFailure { fallback?.let { setImageBitmap(it.asAndroidBitmap()) } }
            }
        },
    )
}
