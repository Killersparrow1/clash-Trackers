package com.killersparrow1.clashtrackers.ui

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.killersparrow1.clashtrackers.R

/** The little cat at the bottom of the Support page, peeking in from the corner with a thank-you line. Needs Android 9 for the animation; older phones simply do not show it. */
@Composable
internal fun SupportCat() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AndroidView(
            modifier = Modifier.size(132.dp),
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_END
                    contentDescription = null
                    runCatching {
                        val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(ctx.resources, R.raw.support_cat))
                        setImageDrawable(d)
                        if (d is AnimatedImageDrawable) {
                            d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            d.start()
                        }
                    }
                }
            },
        )
        Text(
            stringResource(R.string.support_cat_thanks),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 20.dp),
        )
    }
}
