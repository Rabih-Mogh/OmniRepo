package app.safeguard.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.safeguard.R
import app.safeguard.core.Book
import app.safeguard.core.Change
import app.safeguard.core.Feed
import app.safeguard.core.Limit
import app.safeguard.core.Listed
import app.safeguard.core.Page
import app.safeguard.data.Store
import app.safeguard.guard.Admin
import app.safeguard.guard.Dns
import app.safeguard.guard.Watch
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * The pages of the app. The first says how things stand; each kind of rule has its own;
 * Setup is two steps in when it is opened from Locking.
 */
internal enum class Screen { HOME, WAITING, LIMITS, APPS, SITES, WORDS, FEED, SAFE, LOCK, SETUP }

/** What the phone has switched on for the app. */
internal data class Setup(val watching: Boolean, val admin: Boolean, val installs: Boolean) {
    /** How many of the three are on. */
    val on: Int get() = listOf(watching, admin, installs).count { it }
}

/** The app's screens, and the way between them. */
@Composable
fun Home() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val book by Store.book.collectAsStateWithLifecycle()
    val used by Store.used.collectAsStateWithLifecycle()
    val rules = book.rules

    // Looked at again each time the screen comes back.
    fun switchedOn() = Setup(Watch.on(context), Admin.active(context), context.packageManager.canRequestPackageInstalls())
    var setup by remember { mutableStateOf(switchedOn()) }
    // So is the phone's Private DNS setting, which is changed outside the app.
    var dns by remember { mutableStateOf(Dns.read(context)) }
    LifecycleResumeEffect(Unit) {
        setup = switchedOn()
        dns = Dns.read(context)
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

    // Whether [change] is turned away because it is working hours; if so it says from when it can be asked.
    val held: (Change) -> Boolean = { change ->
        Store.held(context, change).also {
            if (it) {
                val from = Store.workEnds()?.let { ends -> Words.at(context, ends) }.orEmpty()
                Toast.makeText(context, context.getString(R.string.work_held, from), Toast.LENGTH_LONG).show()
            }
        }
    }
    val ask: (Change) -> Unit = { change ->
        if (held(change)) {
            // Not taken up at all.
        } else if (Store.ask(context, change)) {
            val said = if (change is Change.Forever) {
                context.getString(R.string.forever_queued, Words.warmUp(context))
            } else {
                context.getString(R.string.queued, Words.period(context, rules.waitHours))
            }
            Toast.makeText(context, said, Toast.LENGTH_LONG).show()
        }
        // Locking is felt as well as seen.
        if (change == Change.Lock) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    UpdateDialog()

    var page by rememberSaveable { mutableStateOf(Screen.HOME) }
    // The page Setup was opened from, to go back to.
    var under by rememberSaveable { mutableStateOf(Screen.HOME) }
    val open: (Screen) -> Unit = {
        under = page
        page = it
    }
    val back = { page = if (page == Screen.SETUP && under == Screen.LOCK) Screen.LOCK else Screen.HOME }
    BackHandler(enabled = page != Screen.HOME, onBack = back)

    // Asking to lock is answered on whichever page it was asked from.
    var locking by remember { mutableStateOf(false) }
    if (locking) {
        LockConfirm(
            period = Words.period(context, rules.waitHours),
            onLock = {
                ask(Change.Lock)
                locking = false
            },
            onClose = { locking = false },
        )
    }

    // A limit being changed has the screen to itself, over the page it was opened from.
    var editing by remember { mutableStateOf<Limit?>(null) }
    editing?.let { limit ->
        LimitEditor(
            limit = limit,
            fresh = rules.limits.none { it.id == limit.id },
            // Said unless the limit was made or changed a moment ago, when it can still be put back at once.
            wait = Words.period(context, rules.waitHours).takeIf {
                book.fresh.none { f -> (f.change as? Change.PutLimit)?.limit?.id == limit.id || f.change == Change.DropLimit(limit.id) }
            },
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
        forever = rules.forever(list),
        warming = book.pending.mapNotNull { p -> (p.change as? Change.Forever)?.takeIf { it.list == list }?.let { it.value to p.left } }.toMap(),
        refused = { held(Change.Drop(list, it)) },
        bind = { ask(Change.Forever(list, it)) },
        unbind = { Store.cancel(context, Change.Forever(list, it)) },
    )
    val today = used.millis.takeIf { used.day == LocalDate.now().toString() }.orEmpty()

    // A page comes in from the side one is heading to, and leaves by the other; in Arabic the sides swap.
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val side = if (targetState.depth > initialState.depth) SlideDirection.Start else SlideDirection.End
            (slideIntoContainer(side, tween(220)) + fadeIn(tween(220))) togetherWith (slideOutOfContainer(side, tween(220)) + fadeOut(tween(160)))
        },
        label = "page",
    ) { screen ->
        when (screen) {
            Screen.HOME -> Overview(book, setup, dns, today, open, onLimit = { editing = it }, onLock = { locking = true })
            Screen.FEED -> FeedPage(book, today[Feed.KEY] ?: 0, ask, back)
            Screen.SAFE -> SafePage(book, dns, ask, back)
            Screen.WAITING -> WaitingPage(book, sight, back)
            Screen.LIMITS -> LimitsPage(limits = rules.limits, today = today, onOpen = { editing = it }, onBack = back)
            Screen.APPS -> AppsPage(shelf(Listed.APP), sight, back)
            Screen.SITES -> ListPage(
                stringResource(R.string.sites_title), stringResource(R.string.sites_about), stringResource(R.string.sites_hint), Glyph.GLOBE,
                shelf = shelf(Listed.SITE), sight = sight, clean = Page::site, error = stringResource(R.string.sites_error), onBack = back,
            )
            Screen.WORDS -> ListPage(
                stringResource(R.string.keywords_title), stringResource(R.string.keywords_about), stringResource(R.string.keywords_hint), Glyph.WORDS,
                shelf = shelf(Listed.KEYWORD), sight = sight, clean = { it.trim().lowercase().ifEmpty { null } }, onBack = back,
            )
            Screen.LOCK -> LockPage(book, setup, ask = ask, onLock = { locking = true }, onSetup = { open(Screen.SETUP) }, onBack = back)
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
}

// How many steps a page is from the first one.
private val Screen.depth: Int
    get() = when (this) {
        Screen.HOME -> 0
        Screen.SETUP -> 2
        else -> 1
    }

/**
 * One of the blocked lists as its page shows it: its entries; the ones waiting to come off
 * ([leaving]), with the milliseconds each still has to wait; the ones only just added
 * ([fresh]), which come off at once; how long taking one off takes ([wait]), in words; and
 * the ways to add one, to ask for one to come off, and to keep one that is leaving. Then
 * the ones that are there for good ([forever]); the ones warming up to be ([warming]),
 * with the milliseconds each has left; and the ways to ask for that and to withdraw it.
 */
internal class Shelf(
    val items: Set<String>,
    val leaving: Map<String, Long>,
    val fresh: Set<String>,
    val wait: String,
    val add: (String) -> Unit,
    val drop: (String) -> Unit,
    val keep: (String) -> Unit,
    val forever: Set<String> = emptySet(),
    val warming: Map<String, Long> = emptyMap(),
    val bind: (String) -> Unit = {},
    val unbind: (String) -> Unit = {},
    /** Whether asking for an entry to come off is turned away just now, as it is in working hours; it says so itself. */
    val refused: (String) -> Boolean = { false },
)

/** Whether what is blocked is out of sight, and the ways to bring it into sight and put it away again. */
internal class Sight(val hidden: Boolean, val onShow: () -> Unit, val onHide: () -> Unit)

/**
 * The first page. It says how things stand before anything else: whether Safeguard is
 * watching and locked, and what is waiting; then how much of each limit is used today;
 * then how much is on each blocked list, counted and never named.
 */
@Composable
private fun Overview(
    book: Book,
    setup: Setup,
    dns: Dns.Reading,
    today: Map<String, Long>,
    open: (Screen) -> Unit,
    onLimit: (Limit) -> Unit,
    onLock: () -> Unit,
) {
    val rules = book.rules
    val colors = MaterialTheme.colorScheme
    val comma = stringResource(R.string.comma)

    PageColumn(spacing = 12) {
        Row(
            Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Sign(Glyph.SHIELD, size = 28.dp, tint = colors.primary)
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
        }

        StateBand(book, setup, open, onLock)

        // Not watching, the band is about that and leads to Setup, so Locking has a row of its own.
        if (!setup.watching) {
            Panel(tone = if (rules.locked) Tone.GOOD else Tone.PLAIN, onClick = { open(Screen.LOCK) }) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Sign(if (rules.locked) Glyph.LOCK else Glyph.UNLOCK, size = 22.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.lock_page), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(if (rules.locked) R.string.lock_on_title else R.string.lock_off_title),
                            style = MaterialTheme.typography.bodyMedium, color = soft(),
                        )
                    }
                    Sign(Glyph.FORWARD, size = 20.dp)
                }
            }
        }

        // Watching, with something else still off: said quietly. Not watching, the band says it.
        if (setup.watching && setup.on < 3) {
            val missing = listOfNotNull(
                stringResource(R.string.setup_admin).takeIf { !setup.admin },
                stringResource(R.string.setup_installs).takeIf { !setup.installs },
            )
            Panel(onClick = { open(Screen.SETUP) }) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Sign(Glyph.ALERT, size = 22.dp, tint = colors.onSurfaceVariant)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.setup_missing, missing.joinToString(comma)), style = MaterialTheme.typography.bodyMedium, color = soft())
                    }
                    Sign(Glyph.FORWARD, size = 20.dp, tint = colors.onSurfaceVariant)
                }
            }
        }

        Label(stringResource(R.string.today_title))
        Panel {
            Column {
                val now = LocalDateTime.now()
                for (limit in rules.limits) {
                    LimitRow(limit, (today[limit.id] ?: 0) / 60_000, now, detail = false) { onLimit(limit) }
                    Hairline()
                }
                Row(
                    Modifier.fillMaxWidth().clickable { open(Screen.LIMITS) }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(if (rules.limits.isEmpty()) R.string.limit_add else R.string.limits_change),
                        Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = colors.primary,
                    )
                    Sign(Glyph.FORWARD, size = 18.dp, tint = colors.onSurfaceVariant)
                }
            }
        }

        // What is blocked is only counted here; its page shows it once the phone's lock is entered.
        Label(stringResource(R.string.blocked_title))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(Glyph.APPS, rules.apps.size, stringResource(R.string.tile_apps), stringResource(R.string.apps_title), Modifier.weight(1f)) { open(Screen.APPS) }
            Tile(Glyph.GLOBE, rules.sites.size, stringResource(R.string.tile_sites), stringResource(R.string.sites_title), Modifier.weight(1f)) { open(Screen.SITES) }
            Tile(Glyph.WORDS, rules.keywords.size, stringResource(R.string.tile_words), stringResource(R.string.keywords_title), Modifier.weight(1f)) { open(Screen.WORDS) }
        }

        // Scrolling on through short videos, counted for the day.
        Panel(onClick = { open(Screen.FEED) }) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Sign(Glyph.CLOSED, size = 22.dp, tint = colors.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.feed_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        rules.feedSwipes?.let { stringResource(R.string.feed_used, today[Feed.KEY] ?: 0, it) } ?: stringResource(R.string.feed_off),
                        style = MaterialTheme.typography.bodyMedium, color = soft(),
                    )
                }
                Sign(Glyph.FORWARD, size = 20.dp, tint = colors.onSurfaceVariant)
            }
        }

        // Safe search rests on a setting of the phone's; when that isn't as it should be, the row says so.
        val unset = rules.safeSearch && (dns.state == Dns.State.OFF || dns.state == Dns.State.OTHER)
        Panel(onClick = { open(Screen.SAFE) }) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Sign(if (unset) Glyph.ALERT else Glyph.SEARCH, size = 22.dp, tint = colors.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.safe_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(
                            when {
                                unset -> R.string.safe_unset
                                rules.safeSearch -> R.string.safe_on
                                else -> R.string.safe_off
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium, color = soft(),
                    )
                }
                Sign(Glyph.FORWARD, size = 20.dp, tint = colors.onSurfaceVariant)
            }
        }

        VersionFooter()
    }
}

/**
 * How things stand, in a band whose colour says it: red when Safeguard isn't watching,
 * deep green when it is watching and locked, plain when it is watching and not locked.
 * Whatever is waiting is counted on it in amber, with the time the soonest has left.
 */
@Composable
private fun StateBand(book: Book, setup: Setup, open: (Screen) -> Unit, onLock: () -> Unit) {
    val context = LocalContext.current
    val rules = book.rules
    val colors = MaterialTheme.colorScheme
    val tone = when {
        !setup.watching -> Tone.WARN
        rules.locked -> Tone.GOOD
        else -> Tone.PLAIN
    }
    val glyph = when (tone) {
        Tone.WARN -> Glyph.ALERT
        Tone.GOOD -> Glyph.LOCK
        else -> Glyph.UNLOCK
    }
    Panel(tone = tone, onClick = { open(if (setup.watching) Screen.LOCK else Screen.SETUP) }) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // The padlock closes, or opens, in place.
                Crossfade(glyph, animationSpec = tween(200), label = "state") { Sign(it, size = 24.dp) }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            when (tone) {
                                Tone.WARN -> R.string.state_off_title
                                Tone.GOOD -> R.string.state_locked_title
                                else -> R.string.state_open_title
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        when (tone) {
                            Tone.WARN -> stringResource(R.string.state_off_body)
                            Tone.GOOD ->
                                if (rules.bound) stringResource(R.string.state_bound_body) else stringResource(R.string.state_locked_body, Words.period(context, rules.waitHours))
                            else -> stringResource(R.string.state_open_body)
                        },
                        style = MaterialTheme.typography.bodyMedium, color = soft(),
                    )
                }
                Sign(Glyph.FORWARD, size = 20.dp)
            }
            when (tone) {
                Tone.WARN -> Button(
                    onClick = { open(Screen.SETUP) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.onError, contentColor = colors.error),
                ) { Text(stringResource(R.string.setup_finish, setup.on, 3)) }
                Tone.PLAIN -> Button(onClick = onLock) {
                    Sign(Glyph.LOCK, size = 18.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.lock))
                }
                else -> {}
            }
            if (book.pending.isNotEmpty()) {
                val soonest = Words.left(context, book.pending.minOf { it.left })
                WaitChip(pluralStringResource(R.plurals.waiting_count, book.pending.size, book.pending.size), onClick = { open(Screen.WAITING) }) {
                    Text(
                        stringResource(if (book.pending.size == 1) R.string.waiting_in else R.string.waiting_next, soonest),
                        Modifier.padding(end = 8.dp), style = figures(13.sp),
                    )
                }
            }
        }
    }
}

/**
 * One limit as a row: its name, how much of its allowance is used today, as figures and
 * as a bar, and that it is closed just now when it is. With [detail], the row also spells
 * out the allowance and gives its closed hours in full, as the page of limits does.
 */
@Composable
internal fun LimitRow(limit: Limit, spent: Long, now: LocalDateTime, detail: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val minutes = limit.minutesPerDay
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(limit.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail) {
                Sign(Glyph.FORWARD, size = 20.dp, tint = colors.onSurfaceVariant)
            } else if (minutes != null) {
                Text(stringResource(R.string.limit_spent, spent, minutes), style = figures(14.sp), color = colors.onSurfaceVariant)
            }
        }
        if (minutes != null) Bar(if (minutes == 0) 1f else spent.toFloat() / minutes, full = spent >= minutes)
        if (detail) {
            Text(
                if (minutes != null) stringResource(R.string.limit_used, spent, minutes) else stringResource(R.string.limit_no_allowance),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val closed = limit.hours?.takeIf { it.holds(now) }
        when {
            closed != null -> Note(Glyph.CLOSED, closed.until(now)?.let { stringResource(R.string.limit_closed_until, Words.at(context, it)) } ?: stringResource(R.string.limit_closed_always))
            !detail && minutes == null -> Note(Glyph.CLOCK, stringResource(R.string.limit_no_allowance))
        }
        if (detail) Note(Glyph.CLOCK, Words.hours(context, limit.hours))
    }
}

/** A quiet line with a small sign at its head. */
@Composable
private fun Note(glyph: Glyph, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Sign(glyph, size = 16.dp, tint = colors.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}
