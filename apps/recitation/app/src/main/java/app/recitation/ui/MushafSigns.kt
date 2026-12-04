package app.recitation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.recitation.R

/**
 * The signs the mushaf writes over the end of a word to say whether to stop there: صلى,
 * قلى, مـ, لا, ج, the three dots, and the س of a silence. In the text they are part of the
 * word they follow, drawn no larger than a vowel sign.
 */
internal const val PAUSE_SIGNS = "ۖۗۘۙۚۛۜ"

/** The signs for pausing that [word] carries, in order; empty for most words. */
internal fun pauseSigns(word: String): String = if (word.none { it in PAUSE_SIGNS }) "" else word.filter { it in PAUSE_SIGNS }

/** [word] without its signs for pausing, and without the space some texts set before them. */
internal fun withoutPauseSigns(word: String): String = if (word.none { it in PAUSE_SIGNS }) word else word.filter { it !in PAUSE_SIGNS && it != '‌' }.trimEnd()

/** One sign of the mushaf: as it is [shown], its [name] in Arabic, and what it [says] (a string of the app). */
class MushafSign(val shown: String, val name: String, val says: Int)

/** What a sign for pausing says, by the sign. */
internal fun pauseSign(sign: Char): MushafSign? = PAUSING.firstOrNull { it.shown.last() == sign }

/** On what a sign is shown when it stands alone: a space that takes it, so no dotted circle is drawn under it. */
private const val SEAT = " "

/** The signs for pausing, from the one that binds most to the one that binds least, then the silence. */
val PAUSING = listOf(
    MushafSign(SEAT + "ۘ", "الوقف اللازم", R.string.sign_must_stop),
    MushafSign(SEAT + "ۙ", "الوقف الممنوع", R.string.sign_no_stop),
    MushafSign(SEAT + "ۗ", "الوقف أولى", R.string.sign_stop_better),
    MushafSign(SEAT + "ۚ", "الوقف الجائز", R.string.sign_may_stop),
    MushafSign(SEAT + "ۖ", "الوصل أولى", R.string.sign_go_on_better),
    MushafSign(SEAT + "ۛ", "تعانق الوقف", R.string.sign_one_of_two),
    MushafSign(SEAT + "ۜ", "السكتة", R.string.sign_silence),
)

/** The other signs a reader meets: what marks a place, and what tells how a letter is said. */
val OTHER_SIGNS = listOf(
    MushafSign("\u06E9", "السجدة", R.string.sign_sajdah),
    MushafSign("\u06DE", "ربع الحزب", R.string.sign_rub),
    MushafSign("\u0645\u0650\u0646\u06E2", "الميم الصغيرة", R.string.sign_small_mim),
    MushafSign("\u0645\u064E\u0622", "علامة المدّ", R.string.sign_maddah),
    MushafSign("\u0644\u064E\u0647\u064F\u06E5", "الصلة", R.string.sign_small_letters),
    MushafSign("\u0623\u064F\u0648\u0652\u0644\u064E\u0670\u0653\u0626\u0650\u0643\u064E", "الصفر المستدير", R.string.sign_round_zero),
    MushafSign("\u0623\u064E\u0646\u064E\u0627\u06E0", "الصفر المستطيل", R.string.sign_long_zero),
    MushafSign("\u0639\u064E\u0644\u0650\u064A\u0645\u064C \u00B7 \u0639\u064E\u0644\u0650\u064A\u0645\u065E", "تركيب التنوين وتتابعه", R.string.sign_tanween),
    MushafSign("\u0645\u0650\u0646\u06E1 \u00B7 \u0645\u0650\u0646", "السكون وتركه", R.string.sign_sukun),
    MushafSign("\u0645\u064E\u062C\u06E1\u0631\u06EA\u0649\u0670\u0647\u064E\u0627", "الإمالة", R.string.sign_imalah),
    MushafSign("\u062A\u064E\u0623\u06E1\u0645\u064E\u06EC\u0646\u0651\u064E\u0627", "الإشمام", R.string.sign_ishmam),
    MushafSign("\u0621\u064E\u0627\u06EC\u0639\u06E1\u062C\u064E\u0645\u0650\u064A\u0651\u065E", "التسهيل", R.string.sign_tasheel),
)

/**
 * A word's signs for pausing, written after it in their own colour and large enough to be
 * read: on the word itself they are no larger than a vowel sign, and are easily missed.
 */
@Composable
internal fun PauseSign(signs: String, size: TextUnit, line: TextUnit, color: Color, modifier: Modifier = Modifier) {
    val says = signs.mapNotNull { pauseSign(it) }.map { it.name + ": " + stringResource(it.says) }.joinToString(" · ")
    Text(
        SEAT + signs,
        // It takes room across, after the word, and none down: larger than the word's letters, it would otherwise
        // push the rows of the verse apart.
        modifier.padding(start = 3.dp).layout { measurable, constraints ->
            val placed = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            layout(placed.width, 0) { placed.place(0, 0) }
        }.testTag("pause-sign").semantics { contentDescription = says },
        fontFamily = MadinahFont, fontSize = size, lineHeight = line, color = color,
    )
}

/** The signs of the mushaf with what each says, as rows: for the page that explains what the verses are marked with. */
@Composable
fun MushafSignRows(signs: List<MushafSign>) {
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (sign in signs) {
            Row(Modifier.fillMaxWidth().testTag("mushaf-sign"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    sign.shown, Modifier.width(96.dp), textAlign = TextAlign.Center, color = colors.primary,
                    style = TextStyle(fontFamily = MadinahFont, fontSize = if (sign.shown.length <= 2) 46.sp else 24.sp, lineHeight = 56.sp, textDirection = TextDirection.Rtl),
                )
                Column(Modifier.weight(1f)) {
                    Text(sign.name, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(sign.says), Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = if (arabic) colors.onSurface else colors.onSurfaceVariant)
                }
            }
        }
    }
}
