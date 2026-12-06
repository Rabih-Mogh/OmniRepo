package app.safeguard.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.safeguard.R
import app.safeguard.core.Book
import app.safeguard.core.Change
import app.safeguard.core.Limit
import app.safeguard.data.Store
import app.safeguard.guard.Admin

/** The time limits: each one's use today as a bar, and its closed hours, opening to be changed. */
@Composable
internal fun LimitsPage(limits: List<Limit>, today: Map<String, Long>, onOpen: (Limit) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    PageFrame(stringResource(R.string.limits_title), onBack, spacing = 12) {
        About(stringResource(R.string.limits_about))
        for (limit in limits) {
            Panel(onClick = { onOpen(limit) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(limit.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Sign(Glyph.FORWARD, size = 20.dp, tint = colors.onSurfaceVariant)
                    }
                    val minutes = limit.minutesPerDay
                    if (minutes != null) {
                        val spent = (today[limit.id] ?: 0) / 60_000
                        Bar(if (minutes == 0) 1f else spent.toFloat() / minutes, full = spent >= minutes)
                        Text(stringResource(R.string.limit_used, spent, minutes), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(stringResource(R.string.limit_no_allowance), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Sign(Glyph.CLOCK, size = 16.dp, tint = colors.onSurfaceVariant)
                        Text(Words.hours(context, limit.hours), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
        FilledTonalButton(onClick = { onOpen(Limit(id = "limit-" + System.currentTimeMillis(), name = "")) }) {
            Sign(Glyph.PLUS, size = 18.dp)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.limit_add))
        }
    }
}

/** The blocked apps. They go by name, so one that isn't on the phone can be blocked as well as one that is. */
@Composable
internal fun AppsPage(shelf: Shelf, sight: Sight, onBack: () -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    var ticked by remember { mutableStateOf(emptySet<String>()) }
    ListPage(
        stringResource(R.string.apps_title), stringResource(R.string.apps_about), stringResource(R.string.apps_hint), Glyph.APPS,
        shelf = shelf, sight = sight, clean = { it.trim().ifEmpty { null } }, onBack = onBack,
    ) {
        OutlinedButton(onClick = { choosing = true }) {
            Sign(Glyph.APPS, size = 18.dp)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.apps_choose))
        }
    }
    if (choosing) {
        AppPicker(
            chosen = ticked,
            onChange = { ticked = it },
            onClose = {
                ticked.forEach(shelf.add)
                ticked = emptySet()
                choosing = false
            },
            title = stringResource(R.string.apps_choose),
            byName = true,
            // Out of sight, the picker doesn't give away which apps are already blocked.
            fixed = if (sight.hidden) emptySet() else shelf.items,
        )
    }
}

/**
 * A page holding a list of short entries, with a box to add one. The entries are kept out
 * of sight like a password: until the phone's lock is entered only their number is shown,
 * though more can be added. In sight, each has a button that asks for it to come off, which
 * is made slow on purpose (see [RemovalPage]) and then takes the waiting period; one that
 * is waiting is struck through, with the time it has left and a way to keep it. Only an
 * entry added a moment ago comes off at once. [more] goes under the box.
 */
@Composable
internal fun ListPage(
    title: String,
    about: String,
    hint: String,
    glyph: Glyph,
    shelf: Shelf,
    sight: Sight,
    clean: (String) -> String?,
    onBack: () -> Unit,
    error: String? = null,
    more: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val items = shelf.items
    var entry by rememberSaveable { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    // The entry being asked to come off, while its dialog is up. Out of sight, nothing is.
    var removing by remember { mutableStateOf<String?>(null) }
    if (sight.hidden) removing = null
    val add = {
        val value = clean(entry)
        if (value == null) {
            wrong = entry.isNotBlank()
        } else {
            shelf.add(value)
            entry = ""
        }
    }
    val colors = MaterialTheme.colorScheme

    // Asking for an entry to come off has the screen to itself.
    removing?.takeIf { it in items && it !in shelf.leaving }?.let { item ->
        RemovalPage(
            item = item,
            wait = shelf.wait,
            onConfirm = {
                shelf.drop(item)
                removing = null
            },
            onKeep = { removing = null },
        )
        return
    }

    PageFrame(title, onBack) {
        About(about)
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(
                value = entry,
                onValueChange = {
                    entry = it
                    wrong = false
                },
                modifier = Modifier.weight(1f),
                hint = hint,
                glyph = glyph,
                wrong = wrong,
                note = error.takeIf { wrong },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
            )
            val adding = stringResource(R.string.add)
            FilledIconButton(
                onClick = add, enabled = entry.isNotBlank(),
                modifier = Modifier.padding(top = 4.dp).size(48.dp).semantics { contentDescription = adding },
            ) { Sign(Glyph.PLUS) }
        }
        more()

        when {
            items.isEmpty() -> About(stringResource(R.string.none_yet))
            sight.hidden -> Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ToneBadge(Glyph.LOCK)
                        Column {
                            Text(pluralStringResource(R.plurals.entries, items.size, items.size), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.hidden_title), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                    Text(stringResource(R.string.hidden_body), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Button(onClick = sight.onShow) {
                        Sign(Glyph.EYE, size = 18.dp)
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.show))
                    }
                }
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        pluralStringResource(R.plurals.entries, items.size, items.size),
                        Modifier.weight(1f).padding(start = 4.dp),
                        style = MaterialTheme.typography.titleSmall, color = colors.primary,
                    )
                    TextButton(onClick = sight.onHide) {
                        Sign(Glyph.EYE_OFF, size = 18.dp)
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.hide))
                    }
                }
                Panel {
                    Column {
                        items.forEachIndexed { index, item ->
                            if (index > 0) HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                            val left = shelf.leaving[item]
                            Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                                    Text(
                                        item,
                                        textDecoration = if (left != null) TextDecoration.LineThrough else null,
                                        color = if (left != null) colors.onSurfaceVariant else LocalContentColor.current,
                                    )
                                    when {
                                        left != null -> Text(
                                            stringResource(R.string.leaving_in, Words.left(context, left)),
                                            style = MaterialTheme.typography.bodySmall, color = colors.tertiary,
                                        )
                                        item in shelf.fresh -> Text(
                                            stringResource(R.string.fresh_note),
                                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (left != null) {
                                    TextButton(onClick = { shelf.keep(item) }) { Text(stringResource(R.string.keep)) }
                                } else {
                                    val remove = stringResource(R.string.remove_item, item)
                                    IconButton(
                                        // Just added, it comes off at once; after that, only the slow way.
                                        onClick = { if (item in shelf.fresh) shelf.drop(item) else removing = item },
                                        modifier = Modifier.semantics { contentDescription = remove },
                                    ) { Sign(Glyph.CLOSE, size = 18.dp, tint = colors.onSurfaceVariant) }
                                }
                            }
                        }
                    }
                }
            }
        }
        About(stringResource(R.string.removal_note, shelf.wait))
    }
}

/** Whether the rules are locked, with the way in and the way out; the changes that are waiting; and how long they wait. */
@Composable
internal fun LockPage(book: Book, hidden: Boolean, ask: (Change) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val rules = book.rules
    val period = Words.period(context, rules.waitHours)
    var confirming by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val tone = if (rules.locked) Tone.GOOD else Tone.PLAIN

    PageFrame(stringResource(R.string.lock_page), onBack) {
        Panel(tone = tone) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToneBadge(if (rules.locked) Glyph.LOCK else Glyph.UNLOCK, tone)
                    Text(stringResource(if (rules.locked) R.string.lock_on_title else R.string.lock_off_title), style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    if (rules.locked) stringResource(R.string.lock_on_body, period) else stringResource(R.string.lock_off_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (rules.locked) {
                    OutlinedButton(onClick = { ask(Change.Unlock) }, enabled = book.pending.none { it.change == Change.Unlock }) {
                        Text(stringResource(R.string.unlock_ask))
                    }
                } else {
                    Button(onClick = { confirming = true }) {
                        Sign(Glyph.LOCK, size = 18.dp)
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.lock))
                    }
                }
            }
        }

        if (book.pending.isNotEmpty()) {
            Label(stringResource(R.string.waiting_title))
            Panel {
                Column {
                    book.pending.forEachIndexed { index, pending ->
                        if (index > 0) HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(Words.change(context, pending.change, rules, hidden))
                                Text(
                                    stringResource(R.string.waiting_in, Words.left(context, pending.left)),
                                    style = MaterialTheme.typography.bodySmall, color = colors.tertiary,
                                )
                            }
                            TextButton(onClick = { Store.cancel(context, pending.change) }) { Text(stringResource(R.string.withdraw)) }
                        }
                    }
                }
            }
        }

        Label(stringResource(R.string.wait_title))
        About(stringResource(R.string.wait_about))
        Panel {
            Column(Modifier.padding(vertical = 4.dp)) {
                for (hours in WAITS) {
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = hours != rules.waitHours) { ask(Change.Wait(hours)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = hours == rules.waitHours, onClick = null, modifier = Modifier.padding(12.dp))
                        Text(Words.period(context, hours))
                    }
                }
            }
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.lock_confirm_title)) },
            text = { Text(stringResource(R.string.lock_confirm_body, period)) },
            confirmButton = {
                TextButton(onClick = {
                    ask(Change.Lock)
                    confirming = false
                }) { Text(stringResource(R.string.lock)) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

// The waiting periods on offer, in hours: from one hour to a week.
private val WAITS = listOf(1, 6, 12, 24, 48, 72, 168)

/** What the phone has to have switched on for the app to do its work, each with the way to its settings page. */
@Composable
internal fun SetupPage(setup: Setup, locked: Boolean, onStopAdmin: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    PageFrame(stringResource(R.string.setup_title), onBack, spacing = 12) {
        Step(
            on = setup.watching, onTitle = stringResource(R.string.watch_on_title),
            offTitle = stringResource(R.string.watch_off_title), body = stringResource(R.string.watch_off_body),
            action = stringResource(R.string.watch_open), onAction = { context.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
        ) {
            if (!setup.watching) {
                TextButton(onClick = { context.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, context.me())) }) {
                    Text(stringResource(R.string.watch_info), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
        Step(
            on = setup.admin, onTitle = stringResource(R.string.admin_on_title),
            offTitle = stringResource(R.string.admin_off_title), body = stringResource(R.string.admin_off_body),
            action = stringResource(R.string.admin_allow), onAction = { context.open(Admin.ask(context)) },
        ) {
            // Unlocked, this is the first step of removing the app.
            if (setup.admin && !locked) TextButton(onClick = onStopAdmin) { Text(stringResource(R.string.admin_stop)) }
        }
        Step(
            on = setup.installs, onTitle = stringResource(R.string.installs_on_title),
            offTitle = stringResource(R.string.installs_off_title), body = stringResource(R.string.installs_off_body),
            action = stringResource(R.string.installs_allow),
            onAction = { context.open(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, context.me())) },
        )
    }
}

/** One thing the phone has to be told: said in a line once it is [on], and with what to do about it until then. */
@Composable
private fun Step(
    on: Boolean,
    onTitle: String,
    offTitle: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    more: @Composable () -> Unit = {},
) {
    val tone = if (on) Tone.PLAIN else Tone.WARN
    Panel(tone = tone) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (on) ToneBadge(Glyph.CHECK, Tone.GOOD) else ToneBadge(Glyph.ALERT, Tone.WARN)
                Text(if (on) onTitle else offTitle, style = MaterialTheme.typography.titleMedium)
            }
            if (!on) {
                Text(body, style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onAction) { Text(action) }
            }
            more()
        }
    }
}

private fun Context.me(): Uri = Uri.parse("package:$packageName")

// Phones differ in which settings pages they have; a missing one is not worth a crash.
private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: Exception) {
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: Exception) {
            // No settings to open.
        }
    }
}
