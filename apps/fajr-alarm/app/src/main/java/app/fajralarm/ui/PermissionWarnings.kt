package app.fajralarm.ui

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import app.fajralarm.R

/** One thing that can stop the alarm: what it is, the word on its button, and what the button does. */
private class Problem(@StringRes val text: Int, @StringRes val action: Int, val fix: () -> Unit)

/**
 * A card for every setting that can stop the alarm screen from appearing on its own.
 * Shown on the main screen and on sink setup; pass a value that changes on resume as
 * [tick] so the state is re-read after the user comes back from system settings.
 *
 * With [oneLine], two or more of them fold into a single line that says how many there
 * are and opens to show them, so that they don't push the page's own content down.
 */
@Composable
fun PermissionWarnings(
    context: Context,
    @Suppress("UNUSED_PARAMETER") tick: Int,
    oneLine: Boolean = false,
    onRequestNotifications: () -> Unit,
) {
    val notificationsOff = !NotificationManagerCompat.from(context).areNotificationsEnabled()
    val exactOff = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    val fullScreenOff = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    val overlayOff = !Settings.canDrawOverlays(context)
    val batteryOptimised = !context.getSystemService(PowerManager::class.java)
        .isIgnoringBatteryOptimizations(context.packageName)

    val problems = buildList {
        if (notificationsOff) add(Problem(R.string.warning_notifications, R.string.allow, onRequestNotifications))
        if (exactOff && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Problem(R.string.warning_exact_alarms, R.string.fix) {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                )
            })
        }
        if (fullScreenOff && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            add(Problem(R.string.warning_full_screen, R.string.fix) {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")),
                )
            })
        }
        if (overlayOff) {
            add(Problem(R.string.warning_overlay, R.string.allow) {
                try {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                    )
                } catch (_: ActivityNotFoundException) {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
                    )
                }
            })
        }
        if (batteryOptimised) {
            add(Problem(R.string.warning_battery, R.string.fix) {
                try {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
                    )
                } catch (_: ActivityNotFoundException) {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            })
        }
    }

    if (oneLine && problems.size > 1) {
        var open by rememberSaveable { mutableStateOf(false) }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth().animateContentSize(),
        ) {
            Row(
                Modifier.clickable { open = !open }.padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    pluralStringResource(R.plurals.warnings_count, problems.size, problems.size),
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.titleSmall,
                )
                TextButton(onClick = { open = !open }) { Text(stringResource(if (open) R.string.hide else R.string.fix)) }
            }
            if (open) {
                problems.forEach { problem ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.12f))
                    Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(problem.text), Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onClick = problem.fix) { Text(stringResource(problem.action)) }
                    }
                }
            }
        }
    } else {
        problems.forEach { Warning(it.text, it.action, it.fix) }
    }
    SamsungTip(context)
}

/**
 * Samsung's "Sleeping apps" lists can freeze the app even with battery optimisation
 * off, and apps can't read those lists, so this is a one-off reminder the user hides.
 */
@Composable
private fun SamsungTip(context: Context) {
    if (!Build.MANUFACTURER.equals("samsung", ignoreCase = true)) return
    val prefs = remember { context.getSharedPreferences(TIPS_PREFS, Context.MODE_PRIVATE) }
    var hidden by remember { mutableStateOf(prefs.getBoolean(SAMSUNG_TIP, false)) }
    if (hidden) return

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                stringResource(R.string.samsung_tip),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(end = 8.dp),
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
                    )
                }) { Text(stringResource(R.string.app_settings)) }
                TextButton(onClick = {
                    prefs.edit().putBoolean(SAMSUNG_TIP, true).apply()
                    hidden = true
                }) { Text(stringResource(R.string.done)) }
            }
        }
    }
}

@Composable
private fun Warning(@StringRes text: Int, @StringRes action: Int, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(text), Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(onClick = onClick) { Text(stringResource(action)) }
        }
    }
}

private const val TIPS_PREFS = "tips"
private const val SAMSUNG_TIP = "samsung_never_sleeping_done"
