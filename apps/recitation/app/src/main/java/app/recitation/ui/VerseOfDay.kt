package app.recitation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.recitation.R
import app.recitation.core.Surah
import app.recitation.data.Verse

/**
 * The verse of the day, in the first screen's menu under the app's opening line: its
 * words as the Madinah mushaf writes them, its translation as the reader chose it, and
 * under them the surah it is from and its number. A tap on the verse opens it in its
 * surah ([onOpen]); the play button recites on from it, where a recitation of the surah
 * is on the phone ([onListen], null where none is); the cap opens its explanation
 * ([onExplain]). Once any of the three has been done today ([opened]) a gilded tick
 * stands beside the heading: gold is for what the reader did, and it comes only after.
 *
 * It is all there all day and isn't folded once opened: the menu has the room. A line
 * under it parts it from what follows.
 */
@Composable
fun VerseOfTheDay(surah: Surah, number: Int, verse: Verse, opened: Boolean, onOpen: () -> Unit, onListen: (() -> Unit)?, onExplain: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    Column(Modifier.fillMaxWidth().testTag("verse-of-day")) {
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = stringResource(R.string.verse_day_open), onClick = onOpen)
                .padding(horizontal = 24.dp).padding(bottom = 2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.verse_day), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
                if (opened) {
                    Box(Modifier.size(18.dp).clip(CircleShape).background(gilding()).testTag("verse-of-day-opened"), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Check, stringResource(R.string.verse_day_opened), Modifier.size(12.dp), tint = colors.surface)
                    }
                }
            }
            // Arabic runs from the right, whatever the phone's language.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    verse.words.joinToString(" ") { it.madinah }, Modifier.fillMaxWidth().padding(top = 4.dp).testTag("verse-of-day-words"),
                    fontFamily = MadinahFont, fontSize = 22.sp, lineHeight = 40.sp, color = colors.onSurface, style = TextStyle(textDirection = TextDirection.Rtl),
                )
            }
            if (verse.translation.isNotEmpty()) {
                Text(
                    verse.translation, Modifier.fillMaxWidth().testTag("verse-of-day-translation"),
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content), color = colors.onSurfaceVariant,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SurahTitle(surah, 22.sp, colors.primary)
            Spacer(Modifier.width(8.dp))
            // In Arabic the calligraphy is the name; elsewhere its Latin spelling stands beside it, with the place as surah:verse.
            Text(
                if (arabic) stringResource(R.string.verse, number) else stringResource(R.string.verse_day_place, surah.latin, surah.number, number),
                Modifier.weight(1f).testTag("verse-of-day-place"), style = MaterialTheme.typography.titleSmall, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (onListen != null) {
                IconButton(onClick = onListen, Modifier.testTag("verse-of-day-listen")) { Icon(AppIcons.Play, stringResource(R.string.verse_day_listen), tint = colors.primary) }
            }
            IconButton(onClick = onExplain, Modifier.testTag("verse-of-day-explain")) { Icon(AppIcons.Exegesis, stringResource(R.string.verse_day_explain), Modifier.size(22.dp), tint = colors.primary) }
        }
        HorizontalDivider(Modifier.padding(top = 4.dp, bottom = 12.dp), color = colors.outlineVariant)
    }
}
