package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.core.MdBlock
import com.killersparrow1.clashtrackers.core.MdSpan
import com.killersparrow1.clashtrackers.core.MiniMarkdown
import com.killersparrow1.clashtrackers.update.WhatsNew
import kotlinx.coroutines.delay

/**
 * After an update, once: the release notes of the new version in a bottom sheet that opens at about half the screen;
 * the notes scroll inside it. If the notes cannot be fetched (no network)
 * nothing shows and it is tried again next time. With [test] it fetches and shows regardless and remembers nothing.
 */
@Composable
fun WhatsNewPrompt(blocked: Boolean, test: Boolean, onTestDone: () -> Unit) {
    val context = LocalContext.current
    var notes by remember { mutableStateOf<WhatsNew.Notes?>(null) }
    LaunchedEffect(blocked, test) {
        if (test) {
            notes = WhatsNew.fetch(context) ?: WhatsNew.Notes("CT0", "0", "", SAMPLE_NOTES)
            return@LaunchedEffect
        }
        if (blocked || notes != null || !WhatsNew.due(context)) return@LaunchedEffect
        delay(3_000) // let the app and the other prompts settle first
        val fetched = WhatsNew.fetch(context) ?: return@LaunchedEffect
        // Remembered before it shows, so a problem while drawing the notes can never repeat on every start.
        WhatsNew.markSeen(context)
        if (fetched.body.isNotBlank()) notes = fetched
    }
    notes?.let { n ->
        WhatsNewSheet(n) {
            notes = null
            if (test) onTestDone()
        }
    }
}

private const val SAMPLE_NOTES = "## Sample\n\n- This is only a test, the release notes could not be fetched.\n- **Bold**, *italic*, `code` and [links](https://github.com/Killersparrow1/clash-Trackers) work.\n- A long list scrolls once expanded.\n- One more line.\n- And another one.\n- And one more.\n- Last line."

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WhatsNewSheet(notes: WhatsNew.Notes, onDismiss: () -> Unit) {
    val blocks = remember(notes.body) { runCatching { MiniMarkdown.parse(notes.body) }.getOrDefault(emptyList()) }
    // Opens at about half the screen; the notes scroll inside it, and the sheet can be dragged up for more room.
    val notesHeight = (LocalConfiguration.current.screenHeightDp * 0.42f).dp
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.whats_new_title), style = MaterialTheme.typography.titleLarge)
            Text(
                listOf(stringResource(R.string.whats_new_version, notes.version), notes.date).filter { it.isNotBlank() }.joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.heightIn(max = notesHeight).verticalScroll(rememberScrollState())) { MarkdownBlocks(blocks, notes.body) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onDismiss) { Text(stringResource(R.string.whats_new_close)) }
            }
        }
    }
}

/** Release notes as text blocks. Falls back to the plain text if anything about them cannot be drawn. */
@Composable
internal fun MarkdownBlocks(blocks: List<MdBlock>, plain: String) {
    if (blocks.isEmpty()) {
        Text(plain, style = MaterialTheme.typography.bodyMedium)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> Text(
                    styled(block.spans),
                    style = if (block.level <= 1) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                is MdBlock.Bullet -> Row(Modifier.padding(start = (block.depth * 16).dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", style = MaterialTheme.typography.bodyMedium)
                    Text(styled(block.spans), style = MaterialTheme.typography.bodyMedium)
                }
                is MdBlock.Numbered -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${block.number}.", style = MaterialTheme.typography.bodyMedium)
                    Text(styled(block.spans), style = MaterialTheme.typography.bodyMedium)
                }
                is MdBlock.Paragraph -> Text(styled(block.spans), style = MaterialTheme.typography.bodyMedium)
                MdBlock.Rule -> HorizontalDivider()
            }
        }
    }
}

@Composable
private fun styled(spans: List<MdSpan>): AnnotatedString {
    val link = MaterialTheme.colorScheme.primary
    val codeBackground = MaterialTheme.colorScheme.surfaceContainerHighest
    return buildAnnotatedString {
        spans.forEach { s ->
            val look = SpanStyle(
                fontWeight = if (s.bold) FontWeight.Bold else null,
                fontStyle = if (s.italic) FontStyle.Italic else null,
                fontFamily = if (s.code) FontFamily.Monospace else null,
                background = if (s.code) codeBackground else Color.Unspecified,
            )
            val url = s.link
            if (url != null) {
                withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = link, textDecoration = TextDecoration.Underline)))) { append(s.text) }
            } else {
                withStyle(look) { append(s.text) }
            }
        }
    }
}
