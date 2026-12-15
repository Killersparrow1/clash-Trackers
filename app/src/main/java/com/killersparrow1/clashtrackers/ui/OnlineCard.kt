package com.killersparrow1.clashtrackers.ui

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.online.CocApi
import com.killersparrow1.clashtrackers.online.CocClient
import com.killersparrow1.clashtrackers.online.OnlineData
import com.killersparrow1.clashtrackers.online.OnlineKeyStore
import kotlinx.coroutines.launch

/** Settings: optional online features. Needs the user's own Clash of Clans API key; nothing is sent until one is saved. */
@Composable
internal fun OnlineCard(selectedTag: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var saved by remember { mutableStateOf(OnlineKeyStore.hasKey(context)) }
    var input by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(OnlineKeyStore.enabled(context)) }

    SectionCard(stringResource(R.string.online_title)) {
        // The setup steps and the two helper buttons are only needed until a key is saved.
        if (!saved) {
            Text(stringResource(R.string.online_desc), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.online_steps, CocApi.PROXY_IP), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CocApi.DEVELOPER_SITE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.online_open_site)) }
            OutlinedButton(
                onClick = { clipboard.setText(AnnotatedString(CocApi.PROXY_IP)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.online_copy_ip, CocApi.PROXY_IP)) }
        }

        if (!saved) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it; status = null },
                label = { Text(stringResource(R.string.online_key_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (CocApi.looksLikeKey(input)) {
                        OnlineKeyStore.save(context, input)
                        OnlineData.syncEnabled(context)
                        input = ""; saved = true; status = null
                    } else {
                        isError = true; status = context.getString(R.string.online_key_bad)
                    }
                },
                enabled = input.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.online_save)) }
        } else {
            // Switched off: only this switch stays, the rest of the card is hidden.
            androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(stringResource(R.string.online_enable), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                androidx.compose.material3.Switch(checked = enabled, onCheckedChange = {
                    enabled = it
                    OnlineKeyStore.setEnabled(context, it)
                    OnlineData.syncEnabled(context)
                })
            }
            if (enabled) {
                Text(stringResource(R.string.online_saved), style = MaterialTheme.typography.titleSmall)
                var remind by remember { mutableStateOf(OnlineKeyStore.warReminder(context)) }
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(stringResource(R.string.war_reminder_setting), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    androidx.compose.material3.Switch(checked = remind, onCheckedChange = { remind = it; OnlineKeyStore.setWarReminder(context, it) })
                }
                Text(stringResource(R.string.leader_section), style = MaterialTheme.typography.titleSmall)
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.game_clan_castle), contentDescription = null, modifier = Modifier.size(32.dp))
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.leader_mode), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.leader_mode_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Switch(checked = OnlineData.leaderMode, onCheckedChange = {
                        OnlineKeyStore.setLeaderOverride(context, it)
                        OnlineData.syncLeader(context)
                    })
                }
                Button(
                    onClick = {
                        val tag = selectedTag
                        if (tag == null) {
                            isError = true; status = context.getString(R.string.online_no_account); return@Button
                        }
                        busy = true; status = null
                        scope.launch {
                            when (val r = CocClient.player(context, tag)) {
                                is CocClient.Result.Ok -> {
                                    isError = false
                                    val p = r.value
                                    OnlineKeyStore.setClanTag(context, p.clanTag)
                                    status = context.getString(
                                        R.string.online_ok, p.name, p.townHall?.toString() ?: "?", p.clanName ?: context.getString(R.string.online_no_clan),
                                    )
                                }
                                is CocClient.Result.Failed -> {
                                    isError = true
                                    status = when (r.error) {
                                        CocApi.Error.InvalidKey -> context.getString(R.string.online_err_key, CocApi.PROXY_IP)
                                        CocApi.Error.NotFound -> context.getString(R.string.online_err_notfound)
                                        CocApi.Error.Busy -> context.getString(R.string.online_err_busy)
                                        CocApi.Error.Maintenance -> context.getString(R.string.online_err_maint)
                                        else -> context.getString(R.string.online_err_other, r.message)
                                    }
                                }
                            }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(if (busy) R.string.update_checking else R.string.online_test)) }
                OutlinedButton(
                    onClick = {
                        OnlineKeyStore.remove(context); OnlineData.clear(context); OnlineData.syncEnabled(context)
                        saved = false; status = null
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.online_remove)) }
            }
        }
        if (!saved || enabled) status?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
        if (!saved || enabled) Text(
            stringResource(R.string.online_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
