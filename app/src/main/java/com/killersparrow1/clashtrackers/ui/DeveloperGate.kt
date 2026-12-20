package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.security.MessageDigest

/**
 * The code asked after the 11 taps: a 6-digit time-based code (TOTP, RFC 6238) from an authenticator app.
 * The secret is not in the source. The build reads it from the `DEV_TOTP_SECRET` environment variable (a GitHub Actions secret)
 * and a build without it never unlocks developer options.
 */
object DeveloperGate {
    private const val STEP_SECONDS = 30L
    private const val DIGITS = 6

    fun accepts(context: android.content.Context, input: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val secret = context.getString(com.killersparrow1.clashtrackers.R.string.dev_totp_secret)
        return accepts(secret, input, nowMillis)
    }

    /** True if [input] is the code for the current 30 second window, or the one before or after it (clock drift). */
    internal fun accepts(secret: String, input: String, nowMillis: Long): Boolean {
        val key = decodeBase32(secret) ?: return false
        if (key.isEmpty()) return false
        val typed = input.trim()
        if (typed.length != DIGITS || typed.any { it !in '0'..'9' }) return false
        val counter = nowMillis / 1000 / STEP_SECONDS
        var ok = false
        for (delta in -1L..1L) {
            // No early exit, so the time taken does not depend on which window matched.
            if (MessageDigest.isEqual(code(key, counter + delta).toByteArray(), typed.toByteArray())) ok = true
        }
        return ok
    }

    internal fun code(key: ByteArray, counter: Long): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA1")
        mac.init(javax.crypto.spec.SecretKeySpec(key, "HmacSHA1"))
        val h = mac.doFinal(java.nio.ByteBuffer.allocate(8).putLong(counter).array())
        val o = h[h.size - 1].toInt() and 0x0f
        val bin = ((h[o].toInt() and 0x7f) shl 24) or ((h[o + 1].toInt() and 0xff) shl 16) or
            ((h[o + 2].toInt() and 0xff) shl 8) or (h[o + 3].toInt() and 0xff)
        var mod = 1
        repeat(DIGITS) { mod *= 10 }
        return (bin % mod).toString().padStart(DIGITS, '0')
    }

    internal fun decodeBase32(text: String): ByteArray? {
        val clean = text.trim().replace(" ", "").replace("=", "").uppercase()
        if (clean.isEmpty()) return null
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val out = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (ch in clean) {
            val v = alphabet.indexOf(ch)
            if (v < 0) return null
            buffer = (buffer shl 5) or v
            bits += 5
            if (bits >= 8) { bits -= 8; out.write((buffer shr bits) and 0xff) }
        }
        return out.toByteArray()
    }
}

@Composable
fun DeveloperPasswordDialog(onUnlocked: () -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    fun submit() { if (DeveloperGate.accepts(context, text)) onUnlocked() else { wrong = true; text = "" } }
    // A six-digit code already on the clipboard is used straight away; otherwise the box waits for typing or a tap.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        val clip = runCatching {
            (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .primaryClip?.getItemAt(0)?.text?.toString()
        }.getOrNull().orEmpty().filter { !it.isWhitespace() }
        if (text.isEmpty() && clip.length == 6 && clip.all(Char::isDigit)) {
            text = clip
            if (DeveloperGate.accepts(context, clip)) onUnlocked() else { wrong = true; text = "" }
        }
    }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Developer options") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(6); wrong = false },
                    label = { Text("Authenticator code") },
                    singleLine = true,
                    isError = wrong,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = androidx.compose.ui.Modifier.onFocusChanged { focus ->
                        // Tapping the box pastes a six-digit code from the clipboard, so the code can be copied from the authenticator first.
                        if (focus.isFocused && text.isEmpty()) {
                            val clip = runCatching {
                                (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                                    .primaryClip?.getItemAt(0)?.text?.toString()
                            }.getOrNull().orEmpty().filter { !it.isWhitespace() }
                            if (clip.length == 6 && clip.all(Char::isDigit)) { text = clip; wrong = false }
                        }
                    },
                )
                if (wrong) Text("Wrong code", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { submit() }) { Text("Unlock") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}
