package app.fajralarm.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import android.util.SizeF
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.viewinterop.AndroidView
import app.fajralarm.core.PrayerClock
import app.fajralarm.widget.PrayerWidgets
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.rounded.Done
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import java.time.Duration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.fajralarm.R
import app.fajralarm.alarm.AlarmScheduler
import app.fajralarm.alarm.AlarmService
import app.fajralarm.core.AlarmAnchor
import app.fajralarm.core.AlarmHold
import app.fajralarm.core.AlarmPlanner
import app.fajralarm.core.AlarmSettings
import app.fajralarm.core.AsrEnd
import app.fajralarm.core.AsrRule
import app.fajralarm.core.IshaEnd
import app.fajralarm.core.LockScreenCountdown
import app.fajralarm.core.WidgetTheme
import app.fajralarm.core.CalculationMethod
import app.fajralarm.core.DismissMission
import app.fajralarm.core.HighLatitudeRule
import app.fajralarm.core.PrayerTime
import app.fajralarm.core.PrayerTimeCalculator
import app.fajralarm.core.parseCoordinate
import app.fajralarm.data.LocationHelper
import app.fajralarm.data.SettingsStore
import app.fajralarm.data.SinkProof
import app.fajralarm.data.StopReason
import app.fajralarm.data.appExitSince
import app.fajralarm.widget.PrayerTimesWidget
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FajrTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SettingsScreen()
                }
            }
        }
    }
}

/** The four pages on the bar at the bottom, in its order. The app opens on the first. */
private enum class Tab(@StringRes val label: Int) {
    TODAY(R.string.today),
    ALARM(R.string.section_alarm),
    QIBLA(R.string.tab_qibla),
    SETTINGS(R.string.tab_settings),
}

/** What is set once and then left: each group has a page of its own, listed on the Settings page in this order. */
private enum class SettingsPage(@StringRes val title: Int) {
    LOCATION(R.string.section_location),
    CALCULATION(R.string.section_calculation),
    NOTIFICATIONS(R.string.page_notifications),
    STRIP(R.string.strip_times),
    WIDGETS(R.string.page_widgets),
    ABOUT(R.string.times_about),
}

@Composable
private fun SettingsScreen() {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    var settings by remember { mutableStateOf(store.load()) }
    var resumeTick by remember { mutableIntStateOf(0) }

    LifecycleResumeEffect(Unit) {
        AlarmScheduler.reschedule(context)
        // An alarm that had been off for three days was just turned on again.
        settings = settings.copy(enabled = store.load().enabled)
        resumeTick++
        onPauseOrDispose { }
    }

    fun update(new: AlarmSettings) {
        // In the hours before Fajr the alarm stays on, and so does the day it is about to ring on.
        val kept = AlarmHold.keep(settings, new, ZonedDateTime.now(ZoneId.systemDefault()))
        if (kept != new) {
            Toast.makeText(
                context,
                context.getString(R.string.toast_alarm_held, AlarmHold.HOURS_BEFORE_FAJR.toInt()),
                Toast.LENGTH_LONG,
            ).show()
        }
        settings = kept
        store.save(kept)
        AlarmScheduler.reschedule(context)
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        resumeTick++
    }
    /** Asks for the notification permission if it is still missing; the setting is kept either way. */
    fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationManagerCompat.from(context).areNotificationsEnabled()
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    var locating by remember { mutableStateOf(false) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            locating = true
            fetchLocation(context) { lat, lng ->
                locating = false
                if (lat != null && lng != null) {
                    update(settings.copy(latitude = lat, longitude = lng, locationLabel = LOCATION_CURRENT))
                }
            }
        } else {
            Toast.makeText(context, R.string.toast_enter_coordinates, Toast.LENGTH_LONG).show()
        }
    }
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val uri = IntentCompat.getParcelableExtra(data, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        update(settings.copy(soundUri = uri?.toString()))
    }


    // Four pages on a bar at the bottom. Settings is a list, and each row of it opens a page of its own.
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var sub by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    // The year's page is opened from today's and stands in its place until it is left.
    var year by rememberSaveable { mutableStateOf(false) }
    // Back leaves the year for today, a settings page for the list, then any page for today's, then the app.
    BackHandler(enabled = year || sub != null || tab != Tab.TODAY) {
        when {
            year -> year = false
            sub != null -> sub = null
            else -> tab = Tab.TODAY
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Tab.values().forEach { item ->
                    NavigationBarItem(
                        selected = item == tab,
                        onClick = {
                            tab = item
                            sub = null
                            year = false
                        },
                        icon = {
                            when (item) {
                                Tab.TODAY -> Icon(painterResource(R.drawable.ic_prayer_dhuhr), contentDescription = null)
                                Tab.ALARM -> Icon(painterResource(R.drawable.ic_alert_alarm), contentDescription = null)
                                Tab.QIBLA -> Icon(painterResource(R.drawable.ic_qibla), contentDescription = null)
                                Tab.SETTINGS -> Icon(Icons.Rounded.Settings, contentDescription = null)
                            }
                        },
                        label = { Text(stringResource(item.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }
        },
    ) { inner ->
        UpdateDialog()
        // One page gives way to the next with a short fade. Each keeps its own place when scrolled.
        AnimatedContent(
            targetState = Triple(tab, sub, year),
            transitionSpec = { fadeIn(tween(200, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
            label = "page",
            modifier = Modifier.padding(inner),
        ) { (shownTab, shownSub, shownYear) ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // What can stop the alarm or a notification, on the two pages that depend on it: one line when
                // there are several. resumeTick makes this re-read permission state whenever we return to the screen.
                val warnings: @Composable () -> Unit = {
                    PermissionWarnings(context, resumeTick, oneLine = true, onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    })
                }
                when {
                    shownTab == Tab.TODAY && shownYear -> YearPage(settings) { year = false }

                    shownTab == Tab.TODAY -> TodayPage(
                        settings, resumeTick, warnings,
                        onSetLocation = {
                            tab = Tab.SETTINGS
                            sub = SettingsPage.LOCATION
                        },
                        onOpenYear = { year = true },
                        onStripTimesChange = { update(settings.copy(stripTimes = it)) },
                    ) { alerts ->
                        // Something was set or changed, not just taken off: it will need to be allowed to notify.
                        if (alerts.any { (time, alert) -> settings.alerts[time] != alert }) askForNotifications()
                        update(settings.copy(alerts = alerts))
                    }

                    shownTab == Tab.QIBLA -> QiblaPage(settings, resumeTick) {
                        tab = Tab.SETTINGS
                        sub = SettingsPage.LOCATION
                    }

                    // The alarm that wakes you for Fajr. Its settings are folded up to rows that say what is set.
                    shownTab == Tab.ALARM -> {
                        PageTitle(stringResource(R.string.tab_fajr_alarm))
                        warnings()
                        SummaryCard(context, settings, resumeTick) { on ->
                            if (on && !settings.hasLocation) {
                                Toast.makeText(context, R.string.toast_set_location_first, Toast.LENGTH_SHORT).show()
                            }
                            if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NotificationManagerCompat.from(context).areNotificationsEnabled()
                            ) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            update(settings.copy(enabled = on))
                        }

                        // What is set, as rows of the kind the Settings page has: each says what it holds and opens where it is.
                        FoldCard {
                            FoldRow(
                                stringResource(R.string.section_alarm),
                                ImageVector.vectorResource(R.drawable.ic_alert_alarm),
                                settings.describeOffset(context) + " · " + settings.describeDays(context),
                                divider = false,
                            ) {
                                Text(stringResource(R.string.ring_relative_to), style = MaterialTheme.typography.labelLarge)
                                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                    val anchors = AlarmAnchor.values()
                                    anchors.forEachIndexed { i, a ->
                                        SegmentedButton(
                                            selected = settings.anchor == a,
                                            onClick = { update(settings.copy(anchor = a)) },
                                            shape = SegmentedButtonDefaults.itemShape(i, anchors.size),
                                        ) { Text(stringResource(a.label)) }
                                    }
                                }

                                Text(
                                    settings.describeOffset(context),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                                Slider(
                                    value = settings.offsetMinutes.toFloat(),
                                    onValueChange = { v ->
                                        val snapped = (v / 5f).roundToInt() * 5
                                        if (snapped != settings.offsetMinutes) settings = settings.copy(offsetMinutes = snapped)
                                    },
                                    onValueChangeFinished = { update(settings) },
                                    valueRange = -120f..60f,
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        stringResource(R.string.offset_earliest),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        stringResource(R.string.offset_latest),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Text(stringResource(R.string.days), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                                DayPicker(settings.days) { update(settings.copy(days = it)) }
                            }

                            val soundName = remember(settings.soundUri) { soundTitle(context, settings.soundUri) }
                            val snoozeLabel: @Composable (Int) -> String =
                                { if (it == 0) stringResource(R.string.snooze_off) else pluralStringResource(R.plurals.minutes, it, it) }
                            FoldRow(
                                stringResource(R.string.section_sound),
                                ImageVector.vectorResource(R.drawable.ic_volume),
                                "$soundName · ${stringResource(R.string.snooze)}: ${snoozeLabel(settings.snoozeMinutes)}",
                            ) {
                                val pickerTitle = stringResource(R.string.sound_picker_title)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, pickerTitle)
                                                .putExtra(
                                                    RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                                    settings.soundUri?.let(Uri::parse)
                                                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                                                )
                                            soundPicker.launch(intent)
                                        }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(stringResource(R.string.alarm_sound), style = MaterialTheme.typography.bodyLarge)
                                    ValueWithChevron(soundName)
                                }
                                SwitchRow(stringResource(R.string.vibrate), settings.vibrate) { update(settings.copy(vibrate = it)) }
                                SwitchRow(stringResource(R.string.gentle_start), settings.gradualVolume) { update(settings.copy(gradualVolume = it)) }

                                ChoiceRow(
                                    title = stringResource(R.string.snooze),
                                    current = settings.snoozeMinutes,
                                    options = listOf(0, 3, 5, 10, 15),
                                    label = snoozeLabel,
                                ) { update(settings.copy(snoozeMinutes = it)) }
                                if (settings.snoozeMinutes > 0) {
                                    Stepper(stringResource(R.string.max_snoozes), settings.maxSnoozes, "", 1..10) { update(settings.copy(maxSnoozes = it)) }
                                }
                            }

                            FoldRow(
                                stringResource(R.string.section_turn_off),
                                settings.dismissMission.icon?.let { ImageVector.vectorResource(it) } ?: Icons.Rounded.Done,
                                stringResource(settings.dismissMission.label),
                            ) {
                                ChoiceRow(
                                    title = stringResource(R.string.mission),
                                    current = settings.dismissMission,
                                    options = DismissMission.values().toList(),
                                    label = { stringResource(it.label) },
                                ) { mission ->
                                    update(settings.copy(dismissMission = mission))
                                    // The test screen asks for the camera, which the mission can't work without.
                                    if (mission == DismissMission.SINK_PHOTO &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        context.startActivity(Intent(context, SinkSetupActivity::class.java))
                                    }
                                }
                                Text(
                                    stringResource(settings.dismissMission.summary),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                if (settings.dismissMission == DismissMission.SINK_PHOTO) {
                                    val cameraOk = remember(resumeTick) {
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(stringResource(R.string.sink_no_photos), Modifier.weight(1f))
                                        TextButton(onClick = { context.startActivity(Intent(context, SinkSetupActivity::class.java)) }) {
                                            Text(stringResource(R.string.test_it))
                                        }
                                    }
                                    if (!cameraOk) {
                                        Text(
                                            stringResource(R.string.camera_off_falls_back),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    if (settings.snoozeMinutes > 0) {
                                        Text(
                                            stringResource(R.string.sink_snooze_sunrise),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        LastAlarmCard(context, resumeTick)

                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !NotificationManagerCompat.from(context).areNotificationsEnabled()
                                ) {
                                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    ContextCompat.startForegroundService(context, AlarmService.startIntent(context))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.test_alarm_now))
                        }
                    }

                    // Settings: a list that says what is set in each group, so that most visits end here.
                    shownSub == null -> {
                        PageTitle(stringResource(R.string.tab_settings))
                        val minutes: @Composable (Int) -> String = { pluralStringResource(R.plurals.minutes, it, it) }
                        SettingsList(
                            listOf(
                                SettingsEntry(
                                    SettingsPage.LOCATION, Icons.Rounded.LocationOn,
                                    if (settings.hasLocation) {
                                        settings.locationName(context) + ": " +
                                            "%.2f, %.2f".format(Locale.US, settings.latitude, settings.longitude).leftToRight()
                                    } else {
                                        stringResource(R.string.location_none)
                                    },
                                ),
                                SettingsEntry(
                                    SettingsPage.CALCULATION, ImageVector.vectorResource(R.drawable.ic_clock),
                                    stringResource(settings.method.label) + ", " + stringResource(settings.asrRule.label),
                                ),
                                SettingsEntry(
                                    SettingsPage.NOTIFICATIONS, Icons.Rounded.Notifications,
                                    stringResource(
                                        R.string.settings_reminders_summary,
                                        minutes(settings.alertBeforeMinutes), minutes(settings.alertEndingMinutes),
                                    ),
                                ),
                                SettingsEntry(
                                    SettingsPage.STRIP, ImageVector.vectorResource(R.drawable.ic_strip),
                                    PrayerTime.values().filter { it in settings.stripTimes }.map { stringResource(it.shortLabel) }
                                        .ifEmpty { listOf(stringResource(R.string.strip_times_none)) }.joinToString(stringResource(R.string.list_separator)),
                                ),
                                SettingsEntry(
                                    SettingsPage.WIDGETS, ImageVector.vectorResource(R.drawable.ic_alert_banner),
                                    stringResource(settings.widgetTheme.label),
                                ),
                                SettingsEntry(SettingsPage.ABOUT, Icons.Rounded.Info, stringResource(R.string.about_times_summary)),
                            ),
                        ) { sub = it }
                        VersionFooter()
                    }

                    // Where the times are for.
                    shownSub == SettingsPage.LOCATION -> {
                        PageTitle(stringResource(SettingsPage.LOCATION.title)) { sub = null }
                        val locationText = if (settings.hasLocation) {
                            stringResource(
                                R.string.location_value,
                                settings.locationName(context),
                                "%.4f, %.4f".format(Locale.US, settings.latitude, settings.longitude).leftToRight(),
                            )
                        } else {
                            stringResource(R.string.location_none)
                        }
                        Section(title = null) {
                            Text(locationText, style = MaterialTheme.typography.bodyMedium)
                            FilledTonalButton(
                                enabled = !locating,
                                onClick = {
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                                        == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        locating = true
                                        fetchLocation(context) { lat, lng ->
                                            locating = false
                                            if (lat != null && lng != null) {
                                                update(settings.copy(latitude = lat, longitude = lng, locationLabel = LOCATION_CURRENT))
                                            }
                                        }
                                    } else {
                                        locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(if (locating) R.string.locating else R.string.use_current_location))
                            }

                            ManualLocation(settings) { lat, lng ->
                                update(settings.copy(latitude = lat, longitude = lng, locationLabel = LOCATION_MANUAL))
                            }
                        }
                    }

                    // How they are worked out. What a choice means is said in its list, not on the page.
                    shownSub == SettingsPage.CALCULATION -> {
                        PageTitle(stringResource(SettingsPage.CALCULATION.title)) { sub = null }
                        val methodLabel: @Composable (CalculationMethod) -> String = { m ->
                            if (m == CalculationMethod.CUSTOM) {
                                stringResource(m.label)
                            } else {
                                stringResource(R.string.method_with_angle, stringResource(m.label), m.fajrAngle)
                            }
                        }
                        Section(title = null) {
                            ChoiceRow(
                                title = stringResource(R.string.method),
                                current = settings.method,
                                options = CalculationMethod.values().toList(),
                                label = methodLabel,
                                note = stringResource(R.string.method_dar_al_fatwa_note),
                            ) { update(settings.copy(method = it)) }

                            if (settings.method == CalculationMethod.CUSTOM) {
                                Text(stringResource(R.string.fajr_angle, settings.customFajrAngle), style = MaterialTheme.typography.bodyMedium)
                                Slider(
                                    value = settings.customFajrAngle.toFloat(),
                                    onValueChange = { settings = settings.copy(customFajrAngle = (it * 2).roundToInt() / 2.0) },
                                    onValueChangeFinished = { update(settings) },
                                    valueRange = 10f..21f,
                                )
                            }

                            if (settings.method == CalculationMethod.CUSTOM) {
                                Text(stringResource(R.string.isha_angle, settings.customIshaAngle), style = MaterialTheme.typography.bodyMedium)
                                Slider(
                                    value = settings.customIshaAngle.toFloat(),
                                    onValueChange = { settings = settings.copy(customIshaAngle = (it * 2).roundToInt() / 2.0) },
                                    onValueChangeFinished = { update(settings) },
                                    valueRange = 10f..21f,
                                )
                            }

                            ChoiceRow(
                                title = stringResource(R.string.asr_rule),
                                current = settings.asrRule,
                                options = AsrRule.values().toList(),
                                label = { stringResource(it.label) },
                            ) { update(settings.copy(asrRule = it)) }

                            ChoiceRow(
                                title = stringResource(R.string.asr_end),
                                current = settings.asrEnd,
                                options = AsrEnd.values().toList(),
                                label = { stringResource(it.label) },
                                stacked = true,
                                note = stringResource(R.string.ends_hint),
                            ) { update(settings.copy(asrEnd = it)) }

                            ChoiceRow(
                                title = stringResource(R.string.isha_end),
                                current = settings.ishaEnd,
                                options = IshaEnd.values().toList(),
                                label = { stringResource(it.label) },
                                stacked = true,
                                note = stringResource(R.string.ends_hint),
                            ) { update(settings.copy(ishaEnd = it)) }

                            ChoiceRow(
                                title = stringResource(R.string.high_latitude_rule),
                                current = settings.highLatitudeRule,
                                options = HighLatitudeRule.values().toList(),
                                label = { stringResource(it.label) },
                                stacked = true,
                            ) { update(settings.copy(highLatitudeRule = it)) }

                            Stepper(
                                title = stringResource(R.string.imsak_minutes),
                                value = settings.imsakMinutes,
                                suffix = stringResource(R.string.minutes_short),
                                range = 0..30,
                            ) { update(settings.copy(imsakMinutes = it)) }
                            Text(
                                stringResource(R.string.imsak_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Stepper(
                                title = stringResource(R.string.hijri_adjust),
                                value = settings.hijriAdjustDays,
                                suffix = stringResource(R.string.days_short),
                                range = -2..2,
                            ) { update(settings.copy(hijriAdjustDays = it)) }
                            Text(
                                stringResource(R.string.hijri_adjust_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            // The minutes that are not zero, e.g. "Fajr +2, Maghrib -1".
                            val adjusted = (listOf(PrayerTime.FAJR to settings.fajrAdjustMinutes) + settings.adjustMinutes.toList())
                                .filter { it.second != 0 }
                                .map { (prayer, minutes) -> stringResource(prayer.label) + " " + "%+d".format(Locale.US, minutes).leftToRight() }
                            Fold(
                                stringResource(R.string.adjustments_title),
                                summary = adjusted.joinToString().ifEmpty { stringResource(R.string.adjustments_none) },
                            ) {
                                Stepper(
                                    title = stringResource(R.string.fajr_adjustment),
                                    value = settings.fajrAdjustMinutes,
                                    suffix = stringResource(R.string.minutes_short),
                                    range = -30..30,
                                ) { update(settings.copy(fajrAdjustMinutes = it)) }
                                listOf(PrayerTime.DHUHR, PrayerTime.ASR, PrayerTime.MAGHRIB, PrayerTime.ISHA).forEach { prayer ->
                                    Stepper(
                                        title = stringResource(R.string.prayer_adjustment, stringResource(prayer.label)),
                                        value = settings.adjustMinutes[prayer] ?: 0,
                                        suffix = stringResource(R.string.minutes_short),
                                        range = -30..30,
                                    ) { update(settings.copy(adjustMinutes = settings.adjustMinutes + (prayer to it))) }
                                }
                                Text(
                                    stringResource(R.string.fajr_adjustment_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // When the phone reminds, how long what it shows stays, and the lock screen's own notification.
                    shownSub == SettingsPage.NOTIFICATIONS -> {
                        PageTitle(stringResource(SettingsPage.NOTIFICATIONS.title)) { sub = null }
                        Section(stringResource(R.string.notif_reminders)) { ReminderLeads(settings) { update(it) } }
                        Section(stringResource(R.string.notif_arrival)) {
                            ArrivalSettings(settings) { update(it) }
                            Text(
                                stringResource(R.string.notif_arrival_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Section(stringResource(R.string.notif_lock_screen)) {
                            ChoiceRow(
                                title = stringResource(R.string.lock_screen_countdown),
                                current = settings.lockScreenCountdown,
                                options = LockScreenCountdown.values().toList(),
                                label = { stringResource(it.label) },
                                stacked = true,
                                note = stringResource(R.string.lock_screen_countdown_hint),
                            ) { choice ->
                                if (choice != LockScreenCountdown.OFF) askForNotifications()
                                update(settings.copy(lockScreenCountdown = choice))
                            }
                        }
                        Text(
                            stringResource(R.string.notif_bells_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }

                    // The home-screen widgets: how they look now, then what changes that.
                    // Which times are on the day's strip, wherever it is drawn.
                    shownSub == SettingsPage.STRIP -> {
                        PageTitle(stringResource(SettingsPage.STRIP.title)) { sub = null }
                        Section(title = null) {
                            Text(
                                stringResource(R.string.strip_times_about),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            StripTimesList(settings.stripTimes) { update(settings.copy(stripTimes = it)) }
                        }
                    }

                    shownSub == SettingsPage.WIDGETS -> {
                        PageTitle(stringResource(SettingsPage.WIDGETS.title)) { sub = null }
                        WidgetPreview(settings, resumeTick)
                        Section(stringResource(R.string.widget_colours)) {
                            ChoiceRow(
                                title = stringResource(R.string.widget_theme),
                                current = settings.widgetTheme,
                                options = WidgetTheme.values().toList(),
                                label = { stringResource(it.label) },
                                stacked = true,
                            ) { update(settings.copy(widgetTheme = it)) }
                            // Any of its colours can be picked from a palette; doing so makes the theme your own.
                            WidgetColorsEditor(settings) { colors ->
                                update(settings.copy(widgetTheme = WidgetTheme.CUSTOM, widgetColors = colors))
                            }
                        }
                        // Which times the widgets' table lists: one that is shown is filled and ticked.
                        Section(stringResource(R.string.widget_times)) {
                            PrayerTime.values().toList().chunked(3).forEach { times ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    times.forEach { time ->
                                        val shown = time in settings.widgetTimes
                                        FilterChip(
                                            selected = shown,
                                            onClick = {
                                                update(settings.copy(widgetTimes = if (shown) settings.widgetTimes - time else settings.widgetTimes + time))
                                            },
                                            label = { Text(stringResource(time.shortLabel)) },
                                            leadingIcon = if (shown) {
                                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                            } else {
                                                null
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        Section(stringResource(R.string.widget_add)) {
                            Text(stringResource(R.string.widgets_intro), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { addWidget(context, PrayerTimesWidget::class.java) }) {
                                Text(stringResource(R.string.widget_add_times))
                            }
                            Text(
                                stringResource(R.string.widget_add_by_hand),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // What the icons and the optional times mean, as a key.
                    else -> {
                        PageTitle(stringResource(SettingsPage.ABOUT.title)) { sub = null }
                        AboutTimes(settings.imsakMinutes)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

/** A page's name at its top, with an arrow back to the list it was opened from where there is one. */
@Composable
internal fun PageTitle(title: String, onBack: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = if (onBack != null) 4.dp else 8.dp),
        )
    }
}

/** A row of the Settings page: the page it opens, its icon, and what is set there now. */
private class SettingsEntry(val page: SettingsPage, val icon: ImageVector, val summary: String)

/** The Settings page's list, in one card: each row names a group, says what is set in it, and opens it. */
@Composable
private fun SettingsList(entries: List<SettingsEntry>, onOpen: (SettingsPage) -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpen(entry.page) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    Modifier.size(40.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(entry.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(entry.page.title), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        entry.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The widget at four cells by two, where it is "All times", as it looks with the settings as they are, drawn by the code
 * that draws it on the home screen, over something like a wallpaper so that a
 * see-through theme shows as one. It changes as the settings under it do. Touching it
 * does nothing.
 */
@Composable
private fun WidgetPreview(settings: AlarmSettings, tick: Int) {
    val context = LocalContext.current
    val params = settings.calcParams() ?: return
    val state = remember(params, tick) { PrayerClock.at(ZonedDateTime.now(), params) } ?: return
    val description = stringResource(R.string.widget_preview)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Color(0xFF31504A), Color(0xFF1B2A3B))))
            .padding(16.dp)
            .semantics { contentDescription = description },
    ) {
        val size = SizeF(maxWidth.value, WIDGET_PREVIEW_HEIGHT)
        AndroidView(
            factory = {
                object : FrameLayout(it) {
                    override fun onInterceptTouchEvent(event: MotionEvent) = true
                }
            },
            update = { frame ->
                frame.removeAllViews()
                frame.addView(PrayerWidgets.timesViews(context, state, settings, size).apply(context, frame))
            },
            modifier = Modifier.fillMaxWidth().height(WIDGET_PREVIEW_HEIGHT.dp),
        )
    }
}

/** How tall the widget is drawn in its preview, in dp: tall enough for its two columns of times. */
private const val WIDGET_PREVIEW_HEIGHT = 180f


/** Asks the home screen to place [widget]; where it can't, says how to add it by hand. */
private fun addWidget(context: Context, widget: Class<*>) {
    val manager = AppWidgetManager.getInstance(context)
    if (manager == null || !manager.isRequestPinAppWidgetSupported ||
        !manager.requestPinAppWidget(ComponentName(context, widget), null, null)
    ) {
        Toast.makeText(context, R.string.widget_add_by_hand, Toast.LENGTH_LONG).show()
    }
}

private fun fetchLocation(context: Context, done: (Double?, Double?) -> Unit) {
    LocationHelper.requestOnce(context) { loc ->
        if (loc == null) {
            Toast.makeText(context, R.string.toast_location_failed, Toast.LENGTH_LONG).show()
            done(null, null)
        } else {
            done(loc.latitude, loc.longitude)
        }
    }
}

@Composable
private fun SummaryCard(context: Context, settings: AlarmSettings, tick: Int, onEnabledChange: (Boolean) -> Unit) {
    val zone = ZoneId.systemDefault()
    val now = remember(settings, tick) { ZonedDateTime.now(zone) }
    val params = settings.calcParams()
    val planned = remember(settings, now) { AlarmPlanner.nextAlarm(settings, now) }
    val times = remember(settings, now) {
        planned?.times ?: params?.let { PrayerTimeCalculator.compute(LocalDate.now(zone), zone, it) }
    }
    val snoozeUntil = remember(tick) { SettingsStore(context).snoozeUntil }
    // Why the switch won't go off, or when an alarm that is off comes back by itself.
    val held = remember(settings, now) { AlarmHold.heldFor(settings, now) != null }
    val backOnAt = remember(settings, tick) {
        SettingsStore(context).alarmOffSince.takeIf { !settings.enabled && it > 0L }
            ?.let { Instant.ofEpochMilli(AlarmHold.rearmAt(it)).atZone(zone) }
    }
    val timeFmt = remember { android.text.format.DateFormat.getTimeFormat(context) }
    fun fmt(t: ZonedDateTime?) = t?.let { timeFmt.format(Date.from(it.toInstant())) } ?: "—"
    val dayFmt = remember {
        // The phone's own digits, to match the times beside it.
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern("EEEE d MMM", locale).withDecimalStyle(DecimalStyle.of(locale))
    }
    val today = now.toLocalDate()
    // How long until it rings is counted on the clock as it runs, not from when the page was opened.
    var clock by remember(tick) { mutableStateOf(ZonedDateTime.now(zone)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            clock = ZonedDateTime.now(zone)
        }
    }
    // The page's one filled card, with the text that goes on it.
    val hero = heroColors()
    val onHero = hero.content

    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(hero.container),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (settings.enabled) R.string.next_alarm else R.string.alarm_off),
                    style = MaterialTheme.typography.titleMedium,
                    color = onHero.copy(alpha = HERO_QUIET),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = settings.enabled,
                    onCheckedChange = onEnabledChange,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = onHero,
                        checkedThumbColor = hero.container,
                        checkedIconColor = onHero,
                        checkedBorderColor = onHero,
                        uncheckedTrackColor = Color.Transparent,
                        uncheckedThumbColor = onHero,
                        uncheckedBorderColor = onHero,
                    ),
                )
            }
            when {
                !settings.hasLocation -> Text(
                    stringResource(R.string.summary_set_location),
                    style = MaterialTheme.typography.titleLarge,
                    color = onHero,
                )
                planned != null -> {
                    Text(fmt(planned.triggerAt), style = MaterialTheme.typography.displayLarge, color = onHero)
                    // The day, and for today and tomorrow how long that is from now: "Tomorrow · in 17 h 9 min".
                    val day = when (planned.triggerAt.toLocalDate()) {
                        today -> stringResource(R.string.today)
                        today.plusDays(1) -> stringResource(R.string.tomorrow)
                        else -> null
                    }
                    val left = Duration.between(clock, planned.triggerAt)
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(day ?: planned.triggerAt.format(dayFmt)) }
                            if (day != null && !left.isNegative && !left.isZero) {
                                append(" · ")
                                append(stringResource(R.string.alarm_in, left.describe(context)))
                            }
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Normal,
                        color = onHero.copy(alpha = HERO_QUIET),
                    )
                }
                settings.enabled && settings.days.isEmpty() -> Text(
                    stringResource(R.string.summary_no_days),
                    style = MaterialTheme.typography.titleLarge,
                    color = onHero,
                )
                settings.enabled -> Text(
                    stringResource(R.string.summary_polar),
                    style = MaterialTheme.typography.titleMedium,
                    color = onHero,
                )
                else -> Text(stringResource(R.string.summary_turn_on), style = MaterialTheme.typography.titleLarge, color = onHero)
            }
            if (held) {
                Text(
                    stringResource(R.string.alarm_held_until_rung),
                    style = MaterialTheme.typography.bodyMedium,
                    color = onHero.copy(alpha = HERO_QUIET),
                )
            }
            if (backOnAt != null) {
                Text(
                    stringResource(R.string.alarm_back_on_at, backOnAt.format(dayFmt), fmt(backOnAt)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = onHero.copy(alpha = HERO_QUIET),
                )
            }
            if (times != null) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimePill(stringResource(R.string.anchor_fajr), fmt(times.fajr), onHero, Modifier.weight(1f))
                    TimePill(stringResource(R.string.anchor_sunrise), fmt(times.sunrise), onHero, Modifier.weight(1f))
                }
                Text(
                    when (times.date) {
                        today -> stringResource(R.string.prayer_times_today)
                        today.plusDays(1) -> stringResource(R.string.prayer_times_tomorrow)
                        else -> stringResource(R.string.prayer_times_date, times.date.format(dayFmt))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = onHero.copy(alpha = HERO_QUIET),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (snoozeUntil > System.currentTimeMillis()) {
                Text(
                    stringResource(R.string.snoozed_until, timeFmt.format(Date(snoozeUntil))),
                    style = MaterialTheme.typography.bodyMedium,
                    color = onHero,
                )
            }
        }
    }
}

/** What happened the last time the alarm rang, so an alarm that stopped by itself can be explained. */
@Composable
private fun LastAlarmCard(context: Context, tick: Int) {
    val last = remember(tick) { SettingsStore(context).lastAlarm() } ?: return
    if (AlarmService.ringing.value) return
    val exit = remember(tick) { if (last.reason == null) appExitSince(context, last.rangAt) else null }
    val proof = remember(tick) {
        SinkProof.path(context)?.takeIf { last.reason == StopReason.SINK }
            ?.let { runCatching { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }.getOrNull() }
    }
    val timeFmt = remember { android.text.format.DateFormat.getTimeFormat(context) }
    val dateFmt = remember { android.text.format.DateFormat.getMediumDateFormat(context) }
    val rangAt = timeFmt.format(Date(last.rangAt))
    val rangOn = dateFmt.format(Date(last.rangAt))
    Section(stringResource(R.string.section_last_alarm)) {
        Text(
            when {
                last.reason != null && last.stoppedAt > 0 ->
                    stringResource(last.reason.sentence, rangAt, rangOn, timeFmt.format(Date(last.stoppedAt)))
                // The app was closed while ringing without getting the chance to note why.
                exit != null -> stringResource(exit, rangAt, rangOn)
                else -> stringResource(R.string.last_unknown, rangAt, rangOn)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        proof?.let {
            Text(
                stringResource(R.string.sink_proof_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Image(
                it,
                contentDescription = stringResource(R.string.sink_proof_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(MaterialTheme.shapes.medium),
            )
        }
    }
}

@Composable
private fun TimePill(label: String, value: String, ink: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(ink.copy(alpha = 0.14f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = HERO_QUIET))
        Text(value, style = MaterialTheme.typography.titleLarge, color = ink)
    }
}

/**
 * A card, under its title if it has one. With a [summary] it starts folded up to that
 * one line and opens when tapped, so the page stays short until a setting is wanted.
 */
@Composable
internal fun Section(title: String?, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // A page of its own already has its name at the top.
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp),
            )
        }
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            // Anything inside that opens moves what is under it rather than jumping.
            modifier = Modifier.fillMaxWidth().animateContentSize(),
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content()
            }
        }
    }
}

/** The card the Alarm page's [FoldRow]s stand in, one under the other. */
@Composable
private fun FoldCard(content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        // Opening and closing a row moves what is under it rather than jumping.
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) { content() }
}

/**
 * A group of settings as one row of a [FoldCard], made like a row of the Settings list:
 * its [icon] on a tile, its [title], and under that what is set, in a line. Tapping it
 * opens the settings themselves where the row is, in place of the line. Every row but the
 * first has a [divider] over it.
 */
@Composable
private fun FoldRow(title: String, icon: ImageVector, summary: String, divider: Boolean = true, content: @Composable () -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    if (divider) HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { open = !open }
            .semantics {
                if (open) collapse { open = false; true } else expand { open = true; true }
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!open) {
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FoldArrow(open)
    }
    if (open) {
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

/** A row inside a section that opens to show more: its title, and what is set while it is closed. */
@Composable
internal fun Fold(title: String, summary: String? = null, content: @Composable () -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { open = !open }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (!open && summary != null) {
            Text(
                summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        FoldArrow(open)
    }
    AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

/** An arrow that points down while its fold is closed and turns to point up as it opens. */
@Composable
private fun FoldArrow(open: Boolean) {
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "fold arrow")
    Icon(
        Icons.Rounded.KeyboardArrowDown,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp).rotate(turn),
    )
}

@Composable
internal fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Seven equal circles on one line, whatever the screen width or language. */
@Composable
private fun DayPicker(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    // Start the week on the user's locale-preferred first day.
    val first = java.time.temporal.WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val ordered = (0L until 7L).map { first.plus(it) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ordered.forEach { d ->
            val on = d in days
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                    .toggleable(value = on, role = Role.Checkbox) { onChange(if (on) days - d else days + d) }
                    .semantics { contentDescription = d.getDisplayName(TextStyle.FULL, Locale.getDefault()) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    d.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ValueWithChevron(value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * A setting chosen from a list: its title and the choice, which opens the list when
 * tapped. [stacked] puts the choice under the title rather than beside it, for
 * choices too long to share a line. A [note] on what the choices mean is under them
 * in the list, where it is wanted, rather than on the page.
 */
@Composable
internal fun <T> ChoiceRow(
    title: String,
    current: T,
    options: List<T>,
    label: @Composable (T) -> String,
    stacked: Boolean = false,
    note: String? = null,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    if (stacked) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = true }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(label(current), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = true }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.width(16.dp))
            ValueWithChevron(label(current))
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { opt ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .selectable(selected = opt == current, onClick = { onSelect(opt); open = false })
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = opt == current, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(label(opt))
                        }
                    }
                    if (note != null) {
                        Text(
                            note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun Stepper(title: String, value: Int, suffix: String, range: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        FilledTonalIconButton(onClick = { onChange((value - 1).coerceIn(range)) }, enabled = value > range.first) { Text("−") }
        // The phone's own digits, with a "+" on values above zero when the range also goes below it.
        val number = String.format(Locale.getDefault(), if (value > 0 && range.first < 0) "%+d" else "%d", value)
        Text(
            number.leftToRight() + if (suffix.isNotEmpty()) " $suffix" else "",
            Modifier.width(72.dp),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        FilledTonalIconButton(onClick = { onChange((value + 1).coerceIn(range)) }, enabled = value < range.last) { Text("+") }
    }
}

@Composable
private fun ManualLocation(settings: AlarmSettings, onSave: (Double, Double) -> Unit) {
    var lat by remember(settings.latitude) { mutableStateOf(settings.latitude?.toString() ?: "") }
    var lng by remember(settings.longitude) { mutableStateOf(settings.longitude?.toString() ?: "") }
    val latVal = parseCoordinate(lat)
    val lngVal = parseCoordinate(lng)
    val valid = latVal != null && lngVal != null && latVal in -90.0..90.0 && lngVal in -180.0..180.0

    Text(stringResource(R.string.or_enter_coordinates), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = lat, onValueChange = { lat = it }, label = { Text(stringResource(R.string.latitude)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = lng, onValueChange = { lng = it }, label = { Text(stringResource(R.string.longitude)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
        )
    }
    TextButton(enabled = valid, onClick = { onSave(latVal!!, lngVal!!) }) { Text(stringResource(R.string.save_coordinates)) }
}

private fun soundTitle(context: Context, uri: String?): String =
    if (uri == null) {
        context.getString(R.string.sound_default)
    } else {
        runCatching { RingtoneManager.getRingtone(context, Uri.parse(uri))?.getTitle(context) }.getOrNull()
            ?: context.getString(R.string.sound_custom)
    }
