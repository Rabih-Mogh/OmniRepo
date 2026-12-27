package app.safeguard.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.safeguard.R
import app.safeguard.core.Book
import app.safeguard.core.Change
import app.safeguard.core.Limit
import app.safeguard.core.Presets
import app.safeguard.core.SafeSearch
import app.safeguard.data.Store
import app.safeguard.guard.Admin
import app.safeguard.guard.Dns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDateTime

/** The time limits: each one's use today as a bar, and its closed hours, opening to be changed. */
@Composable
internal fun LimitsPage(limits: List<Limit>, today: Map<String, Long>, onOpen: (Limit) -> Unit, onBack: () -> Unit) {
    PageFrame(stringResource(R.string.limits_title), onBack, spacing = 12) {
        About(stringResource(R.string.limits_about))
        if (limits.isNotEmpty()) {
            Panel {
                Column {
                    val now = LocalDateTime.now()
                    limits.forEachIndexed { index, limit ->
                        if (index > 0) Hairline()
                        LimitRow(limit, (today[limit.id] ?: 0) / 60_000, now, detail = true) { onOpen(limit) }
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

/**
 * Everything on its way out: the changes that loosen something, each with the time it
 * still has to wait and the way to call it off. Until its time is up nothing has changed.
 * Out of sight, a change doesn't name the entry it is about.
 */
@Composable
internal fun WaitingPage(book: Book, sight: Sight, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    PageFrame(stringResource(R.string.waiting_title), onBack) {
        About(stringResource(if (book.pending.isEmpty()) R.string.waiting_none else R.string.waiting_about))
        if (book.pending.isNotEmpty()) {
            if (sight.hidden && book.pending.any { it.change is Change.Drop || it.change is Change.Forever }) {
                TextButton(onClick = sight.onShow) {
                    Sign(Glyph.EYE, size = 18.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.show))
                }
            }
            Panel {
                Column {
                    book.pending.forEachIndexed { index, pending ->
                        if (index > 0) Hairline()
                        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(Words.change(context, pending.change, book.rules, sight.hidden), style = MaterialTheme.typography.bodyLarge)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Sign(Glyph.HOURGLASS, size = 14.dp, tint = colors.tertiary)
                                    Text(stringResource(R.string.waiting_in, Words.left(context, pending.left)), style = figures(12.sp), color = colors.tertiary)
                                }
                            }
                            TextButton(onClick = { Store.cancel(context, pending.change) }) {
                                Text(stringResource(if (pending.change is Change.Drop) R.string.keep else R.string.withdraw))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The blocked apps. They go by name, so one that isn't on the phone can be blocked as well as one that is. */
@Composable
internal fun AppsPage(shelf: Shelf, sight: Sight, onBack: () -> Unit) {
    val context = LocalContext.current
    var choosing by remember { mutableStateOf(false) }
    var ticked by remember { mutableStateOf(emptySet<String>()) }
    // An app that is on the phone is shown with its own icon, once the entries are in sight.
    var icons by remember { mutableStateOf(emptyMap<String, ImageBitmap>()) }
    LaunchedEffect(shelf.items, sight.hidden) {
        if (!sight.hidden) icons = withContext(Dispatchers.IO) { appIcons(context, shelf.items) }
    }
    ListPage(
        stringResource(R.string.apps_title), stringResource(R.string.apps_about), stringResource(R.string.apps_hint), Glyph.APPS,
        shelf = shelf, sight = sight, clean = { it.trim().ifEmpty { null } }, onBack = onBack,
        detail = stringResource(R.string.apps_detail), icons = icons,
    ) {
        TextButton(onClick = { choosing = true }) {
            Sign(Glyph.PLUS, size = 18.dp)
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
 * though more can be added. In sight, each can be asked to come off, in words and not with
 * a cross, because it is neither quick nor a deletion: it is made slow on purpose (see
 * [RemovalPage]) and then takes the waiting period. One that is waiting is struck through,
 * with the time it has left and a way to keep it. Only an entry added a moment ago comes
 * off at once. [detail] is the longer telling of [about], opened on request; [icons], when
 * given, puts an icon or a letter at the head of each entry; [more] goes under the box.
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
    detail: String? = null,
    icons: Map<String, ImageBitmap>? = null,
    more: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val items = shelf.items
    var entry by rememberSaveable { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var explained by rememberSaveable { mutableStateOf(false) }
    // The entry being asked to come off, or to stay for good, while its page is up. Out of sight, nothing is.
    var removing by remember { mutableStateOf<String?>(null) }
    var binding by remember { mutableStateOf<String?>(null) }
    if (sight.hidden) {
        removing = null
        binding = null
    }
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

    // So has asking for one to stay for good.
    binding?.takeIf { it in items && it !in shelf.forever && it !in shelf.warming }?.let { item ->
        ForeverPage(
            item = item,
            warm = Words.warmUp(context),
            onConfirm = {
                shelf.bind(item)
                binding = null
            },
            onCancel = { binding = null },
        )
        return
    }

    PageFrame(title, onBack) {
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(about, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            if (detail != null) {
                if (explained) Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Text(
                    stringResource(if (explained) R.string.how_less else R.string.how_it_works),
                    Modifier.clickable { explained = !explained }.padding(vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge, color = colors.primary,
                )
            }
        }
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
            Button(onClick = add, enabled = entry.isNotBlank(), modifier = Modifier.padding(top = 4.dp).height(48.dp)) {
                Text(stringResource(R.string.add))
            }
        }
        more()

        when {
            items.isEmpty() -> About(stringResource(R.string.none_yet))
            sight.hidden -> Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Sign(Glyph.EYE_OFF, size = 24.dp, tint = colors.onSurfaceVariant)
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
                        style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant,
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
                            if (index > 0) Hairline()
                            val left = shelf.leaving[item]
                            val fresh = item in shelf.fresh
                            val bound = item in shelf.forever
                            val warming = shelf.warming[item]
                            Row(
                                Modifier.padding(start = 14.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (icons != null) {
                                    Avatar(item, icons[item])
                                    Spacer(Modifier.size(8.dp))
                                }
                                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                                    Struck(item, struck = left != null)
                                    when {
                                        bound -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Sign(Glyph.LOCK, size = 13.dp, tint = colors.primary)
                                            Text(stringResource(R.string.forever_done), style = MaterialTheme.typography.bodySmall, color = colors.primary)
                                        }
                                        warming != null -> Text(stringResource(R.string.forever_in, Words.left(context, warming)), style = figures(12.sp), color = colors.tertiary)
                                        left != null -> Text(stringResource(R.string.leaving_in, Words.left(context, left)), style = figures(12.sp), color = colors.tertiary)
                                        fresh -> Text(stringResource(R.string.fresh_note), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    }
                                }
                                val remove = stringResource(R.string.remove_item, item)
                                val keepForGood = stringResource(R.string.forever_item, item)
                                when {
                                    // There for good, nothing is left to ask.
                                    bound -> Spacer(Modifier.size(12.dp))
                                    warming != null -> TextButton(onClick = { shelf.unbind(item) }) { Text(stringResource(R.string.withdraw)) }
                                    left != null -> TextButton(onClick = { shelf.keep(item) }) { Text(stringResource(R.string.keep)) }
                                    else -> {
                                        IconButton(onClick = { binding = item }, modifier = Modifier.semantics { contentDescription = keepForGood }) {
                                            Sign(Glyph.LOCK, size = 20.dp, tint = colors.onSurfaceVariant)
                                        }
                                        if (fresh) {
                                            // Just added, it comes off at once; after that, only the slow way.
                                            TextButton(onClick = { shelf.drop(item) }, modifier = Modifier.semantics { contentDescription = remove }) {
                                                Text(stringResource(R.string.undo))
                                            }
                                        } else {
                                            TextButton(
                                                // In working hours it is turned away before the page, not after it.
                                                onClick = { if (!shelf.refused(item)) removing = item },
                                                modifier = Modifier.semantics { contentDescription = remove },
                                                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
                                            ) { Text(stringResource(R.string.take_off)) }
                                        }
                                    }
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

/** An entry's name, with a line that draws itself through it when the entry starts leaving. */
@Composable
private fun Struck(text: String, struck: Boolean) {
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val part by animateFloatAsState(if (struck) 1f else 0f, tween(250), label = "strike")
    val color = if (struck) colors.onSurfaceVariant else LocalContentColor.current
    Text(
        text,
        Modifier.drawWithContent {
            drawContent()
            if (part > 0f) {
                val y = size.height * 0.55f
                val reach = size.width * part
                drawLine(color, Offset(if (rtl) size.width else 0f, y), Offset(if (rtl) size.width - reach else reach, y), 1.5.dp.toPx())
            }
        },
        style = MaterialTheme.typography.bodyLarge, color = color,
    )
}

/**
 * Short videos: the switch that limits scrolling on from one to the next, how many times
 * a day, today's count, and where it is counted. Raising or lifting the limit waits like
 * any other loosening; a limit set a moment ago can still be put back.
 */
@Composable
internal fun FeedPage(book: Book, used: Long, ask: (Change) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val rules = book.rules
    val limit = rules.feedSwipes
    val waiting = book.pending.firstOrNull { it.change is Change.Feed }

    PageFrame(stringResource(R.string.feed_title), onBack) {
        About(stringResource(R.string.feed_about))
        Panel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.feed_switch), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.feed_switch_about, Words.period(context, rules.waitHours)),
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        )
                    }
                    val name = stringResource(R.string.feed_switch)
                    Switch(
                        checked = limit != null, onCheckedChange = { ask(Change.Feed(if (it) FEED_START else null)) },
                        modifier = Modifier.semantics { contentDescription = name },
                    )
                }
                if (limit != null) {
                    Text(stringResource(R.string.feed_per_day), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Stops(
                        FEED_STOPS, chosen = { it == limit },
                        short = { context.getString(R.string.number, it) }, long = { context.getString(R.string.feed_stop, it) },
                    ) { if (it != limit) ask(Change.Feed(it)) }
                    Bar(if (limit == 0) 1f else used.toFloat() / limit, full = used >= limit)
                    Text(stringResource(R.string.feed_used, used, limit), style = MaterialTheme.typography.bodyMedium)
                }
                waiting?.let {
                    WaitChip(stringResource(R.string.wait_entry, Words.change(context, it.change, rules), Words.left(context, it.left))) {
                        TextButton(onClick = { Store.cancel(context, it.change) }, colors = ButtonDefaults.textButtonColors(contentColor = Hue.OnLantern)) {
                            Text(stringResource(R.string.withdraw))
                        }
                    }
                }
            }
        }

        Label(stringResource(R.string.feed_where))
        Panel {
            Column {
                val places = listOf(
                    Glyph.CHECK to stringResource(R.string.feed_where_apps),
                    Glyph.CHECK to stringResource(R.string.feed_where_web),
                    Glyph.CLOSED to stringResource(R.string.feed_where_not),
                )
                places.forEachIndexed { index, (glyph, text) ->
                    if (index > 0) Hairline()
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Sign(glyph, size = 20.dp, tint = if (glyph == Glyph.CHECK) colors.primary else colors.onSurfaceVariant)
                        Text(text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        About(stringResource(R.string.feed_note))
    }
}

// The scroll limits on offer, a day, and the one the switch starts with.
private val FEED_STOPS = listOf(0, 3, 5, 10, 20, 30)
private const val FEED_START = 10

/**
 * The working hours, on the Locking page: whether there are any, from when to when and
 * on which days, and that they hold just now when they do. Fewer of them wait like any
 * other loosening, and can't be asked for while they hold.
 */
@Composable
private fun WorkPanel(book: Book, ask: (Change) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val work = book.rules.work
    // The end of the hours being set: true for the start, false for the end.
    var setting by remember { mutableStateOf<Boolean?>(null) }

    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.work_switch), style = MaterialTheme.typography.titleMedium)
                    Text(
                        work?.let { Words.span(context, it) } ?: stringResource(R.string.work_none),
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    )
                }
                val name = stringResource(R.string.work_switch)
                Switch(
                    checked = work != null, onCheckedChange = { ask(Change.Work(if (it) Presets.working else null)) },
                    modifier = Modifier.semantics { contentDescription = name },
                )
            }
            if (work != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { setting = true }) { Text(stringResource(R.string.limit_from, Words.time(context, work.from))) }
                    OutlinedButton(onClick = { setting = false }) { Text(stringResource(R.string.limit_to, Words.time(context, work.to))) }
                }
                Stops(
                    DayOfWeek.values().toList(), chosen = { it in work.days },
                    short = { Words.initial(context, it) }, long = { Words.dayName(context, it) },
                ) { day ->
                    val days = if (day in work.days) work.days - day else work.days + day
                    // No days left is no working hours.
                    ask(Change.Work(if (days.isEmpty()) null else work.copy(days = days)))
                }
                Store.workEnds()?.let {
                    Text(stringResource(R.string.work_now, Words.at(context, it)), style = MaterialTheme.typography.bodyMedium, color = colors.primary)
                }
            }
            Text(stringResource(R.string.work_about), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            book.pending.firstOrNull { it.change is Change.Work }?.let {
                WaitChip(stringResource(R.string.wait_entry, Words.change(context, it.change, book.rules), Words.left(context, it.left))) {
                    TextButton(onClick = { Store.cancel(context, it.change) }, colors = ButtonDefaults.textButtonColors(contentColor = Hue.OnLantern)) {
                        Text(stringResource(R.string.withdraw))
                    }
                }
            }
        }
    }
    val hours = work
    val which = setting
    if (hours != null && which != null) {
        TimeDialog(
            minute = if (which) hours.from else hours.to,
            onPick = {
                ask(Change.Work(if (which) hours.copy(from = it) else hours.copy(to = it)))
                setting = null
            },
            onClose = { setting = null },
        )
    }
}

/**
 * Safe search: the switch that keeps it on, what the phone's Private DNS is set to, and,
 * until that names the filter, the three steps that set it. Switching it off waits like
 * taking any other block off.
 */
@Composable
internal fun SafePage(book: Book, dns: Dns.Reading, ask: (Change) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    val rules = book.rules
    val leaving = book.pending.firstOrNull { it.change == Change.Safe(false) }

    PageFrame(stringResource(R.string.safe_title), onBack) {
        About(stringResource(R.string.safe_about))
        Panel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.safe_switch), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.safe_switch_about, Words.period(context, rules.waitHours)),
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        )
                    }
                    val name = stringResource(R.string.safe_switch)
                    Switch(
                        checked = rules.safeSearch, onCheckedChange = { ask(Change.Safe(it)) },
                        modifier = Modifier.semantics { contentDescription = name },
                    )
                }
                leaving?.let {
                    WaitChip(stringResource(R.string.safe_leaving, Words.left(context, it.left))) {
                        TextButton(onClick = { Store.cancel(context, it.change) }, colors = ButtonDefaults.textButtonColors(contentColor = Hue.OnLantern)) {
                            Text(stringResource(R.string.withdraw))
                        }
                    }
                }
            }
        }

        Label(stringResource(R.string.safe_dns_title))
        Panel {
            Column {
                val safe = dns.state == Dns.State.SAFE
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (safe) Sign(Glyph.CHECK, size = 22.dp, tint = colors.primary) else Sign(Glyph.ALERT, size = 22.dp, tint = colors.onSurfaceVariant)
                    Text(
                        when (dns.state) {
                            Dns.State.SAFE -> stringResource(R.string.safe_state_safe, dns.host.orEmpty())
                            Dns.State.OTHER -> stringResource(R.string.safe_state_other, dns.host.orEmpty())
                            Dns.State.OFF -> stringResource(R.string.safe_state_off)
                            Dns.State.UNKNOWN -> stringResource(R.string.safe_state_unknown)
                            Dns.State.MISSING -> stringResource(R.string.safe_state_missing)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                // The steps are a sequence, so they are numbered.
                if (!safe && dns.state != Dns.State.MISSING) {
                    Hairline()
                    Stage(1, stringResource(R.string.safe_step_copy)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(SafeSearch.HOST, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            var copied by remember { mutableStateOf(false) }
                            TextButton(onClick = {
                                clipboard.setText(AnnotatedString(SafeSearch.HOST))
                                copied = true
                            }) { Text(stringResource(if (copied) R.string.copied else R.string.copy)) }
                        }
                    }
                    Hairline()
                    Stage(2, stringResource(R.string.safe_step_open)) {
                        Button(onClick = { context.open(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }) { Text(stringResource(R.string.safe_open)) }
                    }
                    Hairline()
                    Stage(3, stringResource(R.string.safe_step_paste)) {}
                }
            }
        }
        About(stringResource(R.string.safe_notes))
    }
}

/** One numbered step of a few: what to do, and under it whatever does it. */
@Composable
private fun Stage(number: Int, text: String, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(24.dp).background(colors.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.number, number), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

/** Asked before locking: what locking means from then on. */
@Composable
internal fun LockConfirm(period: String, onLock: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.lock_confirm_title)) },
        text = { Text(stringResource(R.string.lock_confirm_body, period)) },
        confirmButton = { TextButton(onClick = onLock) { Text(stringResource(R.string.lock)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Whether the rules are locked, with the way in and the way out; how long loosening
 * waits, as stops on one row; and the way to Setup. What is waiting has its own page,
 * but an unlock that is on its way is said here, where it was asked for.
 */
@Composable
internal fun LockPage(book: Book, setup: Setup, ask: (Change) -> Unit, onLock: () -> Unit, onSetup: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val rules = book.rules
    val period = Words.period(context, rules.waitHours)
    val colors = MaterialTheme.colorScheme

    PageFrame(stringResource(R.string.lock_page), onBack) {
        Panel(tone = if (rules.locked) Tone.GOOD else Tone.PLAIN) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Crossfade(rules.locked, animationSpec = tween(200), label = "lock") { Sign(if (it) Glyph.LOCK else Glyph.UNLOCK, size = 26.dp) }
                    Text(stringResource(if (rules.locked) R.string.lock_on_title else R.string.lock_off_title), style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    when {
                        rules.bound -> stringResource(R.string.lock_bound_body, period)
                        rules.locked -> stringResource(R.string.lock_on_body, period)
                        else -> stringResource(R.string.lock_off_body)
                    },
                    style = MaterialTheme.typography.bodyMedium, color = soft(),
                )
                val unlock = book.pending.firstOrNull { it.change == Change.Unlock }
                when {
                    // Something is blocked for good: there is no way out to offer.
                    rules.bound -> {}
                    !rules.locked -> Button(onClick = onLock) {
                        Sign(Glyph.LOCK, size = 18.dp)
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.lock))
                    }
                    // Already asked for: the time it has left stands where the button was.
                    unlock != null -> WaitChip(stringResource(R.string.unlock_in, Words.left(context, unlock.left))) {
                        TextButton(onClick = { Store.cancel(context, Change.Unlock) }, colors = ButtonDefaults.textButtonColors(contentColor = Hue.OnLantern)) {
                            Text(stringResource(R.string.withdraw))
                        }
                    }
                    else -> OutlinedButton(
                        onClick = { ask(Change.Unlock) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
                        border = BorderStroke(1.dp, soft()),
                    ) { Text(stringResource(R.string.unlock_ask)) }
                }
            }
        }

        Label(stringResource(R.string.wait_title))
        Panel {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Stops(
                    WAITS, chosen = { it == rules.waitHours },
                    short = { Words.stop(context, it) }, long = { Words.period(context, it) },
                ) { if (it != rules.waitHours) ask(Change.Wait(it)) }
                Text(stringResource(R.string.wait_about), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                book.pending.firstOrNull { it.change is Change.Wait }?.let { shorter ->
                    val to = Words.period(context, (shorter.change as Change.Wait).hours)
                    WaitChip(stringResource(R.string.wait_shorter, to, Words.left(context, shorter.left))) {
                        TextButton(onClick = { Store.cancel(context, shorter.change) }, colors = ButtonDefaults.textButtonColors(contentColor = Hue.OnLantern)) {
                            Text(stringResource(R.string.withdraw))
                        }
                    }
                }
            }
        }

        Label(stringResource(R.string.work_title))
        WorkPanel(book, ask)

        Panel(onClick = onSetup) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (setup.on == 3) Sign(Glyph.CHECK, size = 22.dp, tint = colors.primary) else Sign(Glyph.ALERT, size = 22.dp, tint = colors.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (setup.on == 3) stringResource(R.string.setup_done) else stringResource(R.string.setup_progress, setup.on, 3),
                        style = MaterialTheme.typography.bodyMedium, color = soft(),
                    )
                }
                Sign(Glyph.FORWARD, size = 20.dp, tint = colors.onSurfaceVariant)
            }
        }
    }
}

// The waiting periods on offer, in hours: from one hour to a week.
private val WAITS = listOf(1, 6, 12, 24, 48, 72, 168)

/**
 * What the phone has to have switched on for the app to do its work: three steps, in the
 * order they matter, with how many are done. The first that is still off stands open
 * with the way to its settings page; the others open when tapped. Only the first step is
 * marked in red, because it is the one without which nothing is closed at all.
 */
@Composable
internal fun SetupPage(setup: Setup, locked: Boolean, onStopAdmin: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val first = listOf(setup.watching, setup.admin, setup.installs).indexOf(false)
    // The step tapped open, or -1 to follow the first that is off.
    var tapped by rememberSaveable { mutableIntStateOf(-1) }
    val current = if (tapped >= 0) tapped else first
    var help by rememberSaveable { mutableStateOf(false) }

    PageFrame(stringResource(R.string.setup_title), onBack, spacing = 12) {
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) { Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (it < setup.on) colors.primary else colors.surfaceVariant)) }
            }
            Text(stringResource(R.string.setup_progress, setup.on, 3), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Panel {
            Column {
                Step(
                    1, on = setup.watching, onTitle = stringResource(R.string.watch_on_title), offTitle = stringResource(R.string.step_watch),
                    hint = stringResource(R.string.step_watch_hint), open = current == 0, urgent = true, onOpen = { tapped = 0 },
                ) {
                    if (!setup.watching) {
                        Text(stringResource(R.string.watch_off_body), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        Button(onClick = { context.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text(stringResource(R.string.watch_open)) }
                        Text(
                            stringResource(R.string.watch_help),
                            Modifier.clickable { help = !help }.padding(vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge, color = colors.primary,
                        )
                        if (help) {
                            Text(stringResource(R.string.watch_restricted), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                            OutlinedButton(onClick = { context.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, context.me())) }) {
                                Text(stringResource(R.string.watch_info))
                            }
                        }
                    }
                }
                Hairline()
                Step(
                    2, on = setup.admin, onTitle = stringResource(R.string.admin_on_title), offTitle = stringResource(R.string.step_admin),
                    hint = stringResource(R.string.admin_allow), open = current == 1, urgent = false, onOpen = { tapped = 1 },
                ) {
                    if (!setup.admin) {
                        Text(stringResource(R.string.admin_off_body), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        Button(onClick = { context.open(Admin.ask(context)) }) { Text(stringResource(R.string.admin_allow)) }
                    } else if (!locked) {
                        // Unlocked, this is the first step of removing the app.
                        TextButton(onClick = onStopAdmin) { Text(stringResource(R.string.admin_stop)) }
                    }
                }
                Hairline()
                Step(
                    3, on = setup.installs, onTitle = stringResource(R.string.installs_on_title), offTitle = stringResource(R.string.step_installs),
                    hint = stringResource(R.string.step_installs_hint), open = current == 2, urgent = false, onOpen = { tapped = 2 },
                ) {
                    if (!setup.installs) {
                        Text(stringResource(R.string.installs_off_body), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        Button(onClick = { context.open(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, context.me())) }) {
                            Text(stringResource(R.string.installs_allow))
                        }
                    }
                }
            }
        }
    }
}

/**
 * One thing the phone has to be told, as a numbered step: ticked and said in a line once
 * it is [on]; until then named for what it does, with a hint while shut and with what to
 * do about it ([content]) while [open].
 */
@Composable
private fun Step(
    number: Int,
    on: Boolean,
    onTitle: String,
    offTitle: String,
    hint: String,
    open: Boolean,
    urgent: Boolean,
    onOpen: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clickable(enabled = !open, onClick = onOpen).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val patch = when {
                on -> colors.primary
                urgent -> colors.error
                else -> colors.surfaceVariant
            }
            Box(Modifier.size(24.dp).background(patch, CircleShape), contentAlignment = Alignment.Center) {
                if (on) {
                    Sign(Glyph.CHECK, size = 14.dp, tint = colors.onPrimary)
                } else {
                    Text(
                        stringResource(R.string.number, number),
                        style = MaterialTheme.typography.labelMedium, color = if (urgent) colors.onError else colors.onSurfaceVariant,
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(if (on) onTitle else offTitle, style = MaterialTheme.typography.titleMedium)
                if (!on && !open) Text(hint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Text(
                stringResource(if (on) R.string.setup_on else R.string.setup_off),
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    on -> colors.primary
                    urgent -> colors.error
                    else -> colors.onSurfaceVariant
                },
            )
        }
        if (open) content()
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
