package com.killersparrow1.clashtrackers.ui

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.killersparrow1.clashtrackers.R

/** Whether the one-time swipe tip has been shown. */
object SwipeTipStore {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("swipe_tip", Context.MODE_PRIVATE)
    fun shouldShow(c: Context) = !prefs(c).getBoolean("seen", false)
    fun seen(c: Context) = prefs(c).edit().putBoolean("seen", true).apply()
}

/** A short note about the two swipe gestures: the account button (up and down) and the village on Road to max (sideways). */
@Composable
internal fun SwipeTipDialog(onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.swipe_tip_title)) },
        text = { Text(stringResource(R.string.swipe_tip_text)) },
        confirmButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.swipe_tip_ok)) } },
    )
}
