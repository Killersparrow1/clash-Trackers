package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.sync.AppIcon

/** Settings > Personalization > App icon: a row of launcher icons to swipe through; tap one to use it. */
@Composable
fun AppIconPicker() {
    val context = LocalContext.current
    val choices = remember { AppIcon.choices(context) }
    var current by remember { mutableStateOf(AppIcon.current(context)) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The Settings tab is a pager: whatever this row cannot scroll any further (or a fling at its ends) must not
        // reach the pager, or swiping through the icons changes the tab.
        val keepFromPager = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = Offset(available.x, 0f)
                override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity(available.x, 0f)
            }
        }
        Row(
            Modifier.nestedScroll(keepFromPager).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            choices.forEach { choice ->
                val selected = choice.component == current
                val picture = remember(choice.icon) {
                    // The launcher's own mask is applied by the adaptive icon, so this is what the home screen shows.
                    ContextCompat.getDrawable(context, choice.icon)?.toBitmap(192, 192)?.asImageBitmap()
                }
                Column(
                    Modifier.width(76.dp).clickable {
                        if (!selected) runCatching { AppIcon.select(context, choice.component) }.onSuccess { current = choice.component }
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    if (picture != null) Image(
                        picture, contentDescription = choice.label,
                        modifier = Modifier.size(68.dp).border(if (selected) 3.dp else 1.dp, ring, RoundedCornerShape(22.dp)).padding(4.dp).clip(RoundedCornerShape(18.dp)),
                    )
                    Text(
                        choice.label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(stringResource(R.string.icon_card_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
