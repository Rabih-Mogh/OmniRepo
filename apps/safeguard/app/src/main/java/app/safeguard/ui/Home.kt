package app.safeguard.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.safeguard.R
import app.safeguard.core.Book
import app.safeguard.core.Change
import app.safeguard.core.Limit
import app.safeguard.core.Listed
import app.safeguard.core.Page
import app.safeguard.data.Store
import app.safeguard.guard.Admin
import app.safeguard.guard.Watch
import kotlinx.coroutines.delay
import java.time.LocalDate

/** The pages of the app: the first one lists the others, and each kind of rule has its own. */
private enum class Screen { HOME, LIMITS, APPS, SITES, WORDS, LOCK, SETUP }

/** What the phone has switched on for the app. */
internal data class Setup(val watching: Boolean, val admin: Boolean, val installs: Boolean)

/** The app's screens, and the way between them. */
@Composable
fun Home() {
    val context = LocalContext.current
    val book by Store.book.collectAsStateWithLifecycle()
    val used by Store.used.collectAsStateWithLifecycle()
    val rules = book.rules

    // Looked at again each time the screen comes back.
    fun switchedOn() = Setup(Watch.on(context), Admin.active(context), context.packageManager.canRequestPackageInstalls())
    var setup by remember { mutableStateOf(switchedOn()) }
    LifecycleResumeEffect(Unit) {
        setup = switchedOn()
        Store.tick(context)
        onPauseOrDispose {}
    }
    // Counts the waits down while they are on screen.
    if (book.pending.isNotEmpty() || book.fresh.isNotEmpty()) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(1_000)
                Store.tick(context)
            }
        }
    }

    // What is blocked is kept out of sight like a password: shown only once the phone's own
    // lock has been entered, and out of sight again as soon as the app is left.
    var shown by remember { mutableStateOf(false) }
    LifecycleStartEffect(Unit) { onStopOrDispose { shown = false } }
    val show = rememberOwnerCheck(stringResource(R.string.show_prompt)) { shown = true }
    val sight = Sight(hidden = !shown, onShow = show, onHide = { shown = false })

    val ask: (Change) -> Unit = { change ->
        if (Store.ask(context, change)) {
            Toast.makeText(context, context.getString(R.string.queued, Words.period(context, rules.waitHours)), Toast.LENGTH_LONG).show()
        }
    }

    UpdateDialog()

    var page by rememberSaveable { mutableStateOf(Screen.HOME) }
    val back = { page = Screen.HOME }
    BackHandler(enabled = page != Screen.HOME, onBack = back)

    // A limit being changed has the screen to itself, over the page of limits.
    var editing by remember { mutableStateOf<Limit?>(null) }
    editing?.let { limit ->
        LimitEditor(
            limit = limit,
            fresh = rules.limits.none { it.id == limit.id },
            wait = if (rules.locked) Words.period(context, rules.waitHours) else null,
            onSave = {
                ask(Change.PutLimit(it))
                editing = null
            },
            onRemove = {
                ask(Change.DropLimit(limit.id))
                editing = null
            },
            onClose = { editing = null },
        )
        return
    }

    // One of the blocked lists as its page shows it.
    fun shelf(list: Listed) = Shelf(
        items = rules.listed(list),
        leaving = book.pending.mapNotNull { p -> (p.change as? Change.Drop)?.takeIf { it.list == list }?.let { it.value to p.left } }.toMap(),
        fresh = book.fresh.mapNotNull { (it.change as? Change.Add)?.takeIf { add -> add.list == list }?.value }.toSet(),
        wait = Words.period(context, rules.waitHours),
        add = { ask(Change.Add(list, it)) },
        drop = { ask(Change.Drop(list, it)) },
        keep = { Store.cancel(context, Change.Drop(list, it)) },
    )
    when (page) {
        Screen.HOME -> Overview(book, setup, hidden = !shown) { page = it }
        Screen.LIMITS -> LimitsPage(
            limits = rules.limits,
            today = used.millis.takeIf { used.day == LocalDate.now().toString() }.orEmpty(),
            onOpen = { editing = it },
            onBack = back,
        )
        Screen.APPS -> AppsPage(shelf(Listed.APP), sight, back)
        Screen.SITES -> ListPage(
            stringResource(R.string.sites_title), stringResource(R.string.sites_about), stringResource(R.string.sites_hint), Glyph.GLOBE,
            shelf = shelf(Listed.SITE), sight = sight, clean = Page::site, error = stringResource(R.string.sites_error), onBack = back,
        )
        Screen.WORDS -> ListPage(
            stringResource(R.string.keywords_title), stringResource(R.string.keywords_about), stringResource(R.string.keywords_hint), Glyph.WORDS,
            shelf = shelf(Listed.KEYWORD), sight = sight, clean = { it.trim().lowercase().ifEmpty { null } }, onBack = back,
        )
        Screen.LOCK -> LockPage(book, hidden = !shown, ask = ask, onBack = back)
        Screen.SETUP -> SetupPage(
            setup = setup,
            locked = rules.locked,
            onStopAdmin = {
                Admin.stop(context)
                setup = setup.copy(admin = false)
            },
            onBack = back,
        )
    }
}

/**
 * One of the blocked lists as its page shows it: its entries; the ones waiting to come off
 * ([leaving]), with the milliseconds each still has to wait; the ones only just added
 * ([fresh]), which come off at once; how long taking one off takes ([wait]), in words; and
 * the ways to add one, to ask for one to come off, and to keep one that is leaving.
 */
internal class Shelf(
    val items: Set<String>,
    val leaving: Map<String, Long>,
    val fresh: Set<String>,
    val wait: String,
    val add: (String) -> Unit,
    val drop: (String) -> Unit,
    val keep: (String) -> Unit,
)

/** Whether what is blocked is out of sight, and the ways to bring it into sight and put it away again. */
internal class Sight(val hidden: Boolean, val onShow: () -> Unit, val onHide: () -> Unit)

/** The first page: how things stand, and one row for each of the other pages, saying what is on it. */
@Composable
private fun Overview(book: Book, setup: Setup, hidden: Boolean, open: (Screen) -> Unit) {
    val context = LocalContext.current
    val rules = book.rules
    val comma = stringResource(R.string.comma)
    val none = stringResource(R.string.none_yet)
    val colors = MaterialTheme.colorScheme

    PageColumn(spacing = 10) {
        Row(
            Modifier.padding(top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (setup.watching) IconBadge(Glyph.SHIELD, colors.primary, colors.onPrimary, 52.dp) else IconBadge(Glyph.ALERT, colors.error, colors.onError, 52.dp)
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(if (setup.watching) R.string.watch_on_title else R.string.watch_off_title),
                    style = MaterialTheme.typography.bodyMedium, color = if (setup.watching) colors.primary else colors.error,
                )
            }
        }

        val missing = listOfNotNull(
            stringResource(R.string.setup_watch).takeIf { !setup.watching },
            stringResource(R.string.setup_admin).takeIf { !setup.admin },
            stringResource(R.string.setup_installs).takeIf { !setup.installs },
        )
        // Until the phone has everything switched on, that comes first.
        if (missing.isNotEmpty()) {
            Entry(
                Glyph.ALERT, stringResource(R.string.setup_title),
                listOf(stringResource(R.string.setup_missing, missing.joinToString(comma))), Tone.WARN,
            ) { open(Screen.SETUP) }
        }

        Label(stringResource(R.string.rules_title))
        Entry(Glyph.CLOCK, stringResource(R.string.limits_title), listOf(rules.limits.joinToString(comma) { it.name }.ifEmpty { none })) {
            open(Screen.LIMITS)
        }
        // What is blocked is only counted here; its page shows it once the phone's lock is entered.
        Entry(Glyph.APPS, stringResource(R.string.apps_title), listOf(count(rules.apps.size, none))) { open(Screen.APPS) }
        Entry(Glyph.GLOBE, stringResource(R.string.sites_title), listOf(count(rules.sites.size, none))) { open(Screen.SITES) }
        Entry(Glyph.WORDS, stringResource(R.string.keywords_title), listOf(count(rules.keywords.size, none))) { open(Screen.WORDS) }

        Label(stringResource(R.string.protection_title))
        Entry(
            if (rules.locked) Glyph.LOCK else Glyph.UNLOCK,
            stringResource(R.string.lock_page),
            listOfNotNull(
                stringResource(if (rules.locked) R.string.lock_on_title else R.string.lock_off_title),
                stringResource(R.string.wait_change, Words.period(context, rules.waitHours)),
                book.pending.takeIf { it.isNotEmpty() }
                    ?.let { waiting -> stringResource(R.string.waiting_list, waiting.joinToString(comma) { Words.change(context, it.change, rules, hidden) }) },
            ),
            if (rules.locked) Tone.GOOD else Tone.PLAIN,
        ) { open(Screen.LOCK) }

        if (missing.isEmpty()) {
            Entry(Glyph.CHECK, stringResource(R.string.setup_title), listOf(stringResource(R.string.setup_done))) { open(Screen.SETUP) }
        }

        VersionFooter()
    }
}

@Composable
private fun count(size: Int, none: String): String = if (size == 0) none else pluralStringResource(R.plurals.entries, size, size)

/** A row of the first page: an icon, the name of a page, what is on it in a line or more, and an arrow into it. */
@Composable
private fun Entry(glyph: Glyph, title: String, lines: List<String>, tone: Tone = Tone.PLAIN, onClick: () -> Unit) {
    Panel(tone = tone, onClick = onClick) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToneBadge(glyph, tone)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                for (line in lines) {
                    Text(
                        line, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = LocalContentColor.current.copy(alpha = 0.78f),
                    )
                }
            }
            Sign(Glyph.FORWARD, size = 20.dp)
        }
    }
}
