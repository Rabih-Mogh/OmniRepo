package app.recitation.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.recitation.R
import app.recitation.core.Case
import app.recitation.core.Drills
import app.recitation.core.Rule
import app.recitation.core.Topic
import app.recitation.data.Hear

/**
 * What a lesson says: when the thing comes (none for letters, which come everywhere), how
 * it is said, the slip most often made with it, and words of the Quran that show it; and,
 * before all of that, what the thing is ([what]) and how it is told in a mushaf that has
 * no colours, from the signs it is written with ([spot]; none for letters). All but the
 * words are strings of the app, in its language.
 */
class Lesson(val whenItComes: Int?, val how: Int, val slip: Int?, val examples: String, val what: Int? = null, val spot: Int? = null)

/**
 * The lesson on [topic]; for letters, on the pair [letters]. What is taught is what the
 * books of tajweed agree on for the reading of Hafs from Asim: the rule, the letters that
 * bring it about, how it is made, and its length in counts.
 */
fun lessonOf(topic: Topic, letters: String = ""): Lesson = when (topic) {
    Topic.GHUNNAH -> Lesson(R.string.lesson_ghunnah_when, R.string.lesson_ghunnah_how, R.string.lesson_ghunnah_slip, "إِنَّ · ثُمَّ · ٱلنَّاسِ", R.string.lesson_ghunnah_what, R.string.lesson_ghunnah_spot)
    Topic.IKHFA -> Lesson(R.string.lesson_ikhfa_when, R.string.lesson_ikhfa_how, R.string.lesson_ikhfa_slip, "مِن قَبْلِ · أَنتُمْ · عَلِيمًا قَدِيرًا", R.string.lesson_ikhfa_what, R.string.lesson_ikhfa_spot)
    Topic.IQLAB -> Lesson(R.string.lesson_iqlab_when, R.string.lesson_iqlab_how, R.string.lesson_iqlab_slip, "مِنۢ بَعْدِ · سَمِيعٌۢ بَصِيرٌ · أَنۢبِئْهُم", R.string.lesson_iqlab_what, R.string.lesson_iqlab_spot)
    Topic.IDGHAM -> Lesson(R.string.lesson_idgham_when, R.string.lesson_idgham_how, R.string.lesson_idgham_slip, "مَن يَقُولُ · مِن وَلِىٍّ · مِن رَّبِّهِمْ · هُدًى لِّلْمُتَّقِينَ", R.string.lesson_idgham_what, R.string.lesson_idgham_spot)
    Topic.QALQALAH -> Lesson(R.string.lesson_qalqalah_when, R.string.lesson_qalqalah_how, R.string.lesson_qalqalah_slip, "يَخْلُقْ · ٱلْفَلَقِ · أَحَدٌ · وَتَبَّ", R.string.lesson_qalqalah_what, R.string.lesson_qalqalah_spot)
    Topic.MADD_NATURAL -> Lesson(R.string.lesson_madd_natural_when, R.string.lesson_madd_natural_how, R.string.lesson_madd_natural_slip, "قَالَ · يَقُولُ · قِيلَ", R.string.lesson_madd_natural_what, R.string.lesson_madd_natural_spot)
    Topic.MADD_MUNFASIL -> Lesson(R.string.lesson_madd_munfasil_when, R.string.lesson_madd_munfasil_how, R.string.lesson_madd_munfasil_slip, "بِمَآ أُنزِلَ · قُوٓا۟ أَنفُسَكُمْ · إِنَّآ أَعْطَيْنَـٰكَ", R.string.lesson_madd_munfasil_what, R.string.lesson_madd_munfasil_spot)
    Topic.MADD_MUTTASIL -> Lesson(R.string.lesson_madd_muttasil_when, R.string.lesson_madd_muttasil_how, R.string.lesson_madd_muttasil_slip, "ٱلسَّمَآءِ · جَآءَ · سُوٓءَ", R.string.lesson_madd_muttasil_what, R.string.lesson_madd_muttasil_spot)
    Topic.MADD_LAZIM -> Lesson(R.string.lesson_madd_lazim_when, R.string.lesson_madd_lazim_how, R.string.lesson_madd_lazim_slip, "ٱلضَّآلِّينَ · ٱلْحَآقَّةُ · الٓمٓ", R.string.lesson_madd_lazim_what, R.string.lesson_madd_lazim_spot)
    Topic.MADD_ARID -> Lesson(R.string.lesson_madd_arid_when, R.string.lesson_madd_arid_how, R.string.lesson_madd_arid_slip, "ٱلْعَـٰلَمِينَ · نَسْتَعِينُ · خَوْفٍ", R.string.lesson_madd_arid_what, R.string.lesson_madd_arid_spot)
    Topic.STOP -> Lesson(R.string.lesson_stop_when, R.string.lesson_stop_how, R.string.lesson_stop_slip, "عَلِيمًا ← عَلِيمَا · رَحْمَةً ← رَحْمَهْ · ٱلْفَلَقِ ← ٱلْفَلَقْ", R.string.lesson_stop_what, R.string.lesson_stop_spot)
    Topic.LETTERS -> Drills.PAIRS.indexOf(letters).coerceAtLeast(0).let { pair -> Lesson(null, PAIR_LESSONS[pair], null, PAIR_WORDS[pair], R.string.lesson_pair_what) }
}

private val PAIR_LESSONS = intArrayOf(
    R.string.lesson_pair_1, R.string.lesson_pair_2, R.string.lesson_pair_3, R.string.lesson_pair_4, R.string.lesson_pair_5, R.string.lesson_pair_6, R.string.lesson_pair_7,
)

/** Words of the Quran with each letter of a pair, in the pairs' order. */
private val PAIR_WORDS = listOf(
    "ٱلصِّرَٰطَ · نَسْتَعِينُ", "ٱلضَّآلِّينَ · ٱلدِّينِ", "ٱلصِّرَٰطَ · أَنْعَمْتَ", "ٱلظَّـٰلِمِينَ · ٱلَّذِينَ", "ٱلْمُسْتَقِيمَ · مَـٰلِكِ", "ٱلرَّحِيمِ · ٱهْدِنَا", "ٱلْعَـٰلَمِينَ · إِيَّاكَ",
)

/** The colour a topic has: its rule's, in the legend of the colours; none for a stop and for letters. */
@Composable
fun Topic.ink(): Color? = rule()?.let { LocalTajweed.current.ink(it.family) }

/** The counts to aim for when a madd is counted aloud from its lesson; null for what isn't a madd. */
fun Topic.countsToHold(): Int? = when (this) {
    Topic.MADD_NATURAL -> 2
    Topic.MADD_MUNFASIL, Topic.MADD_MUTTASIL, Topic.MADD_ARID -> 4
    Topic.MADD_LAZIM -> 6
    else -> null
}

/**
 * A lesson: the rule by name with its colour; the rule in pictures (the mouth as it is
 * made, and an example laid out in time: see [RulePicture]); words from the reader's own
 * recordings that show it, to hear it in their reciter's voice ([hears]); then when it
 * comes, how it is said, the slip most often made, and words of the Quran that show it,
 * the letters it falls on in its colour. At its foot, the way to practising it; a madd can
 * be counted aloud first ([onCount]). [learned] is whether an exercise on it has gone well
 * already. It is in the language chosen for teaching (see [Taught]), which its top bar
 * changes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonContent(
    topic: Topic, letters: String, hears: List<Hear>, learned: Boolean, onHear: (Hear) -> Unit, onPractise: () -> Unit, onBack: () -> Unit, onCount: (() -> Unit)? = null,
    startStep: Int = 0,
) = Taught {
    val colors = MaterialTheme.colorScheme
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val lesson = lessonOf(topic, letters)
    val rule: Rule? = topic.rule()
    val ink = topic.ink() ?: colors.primary
    // Which of the words to hear was played last: its case is told under it.
    var told by remember(topic, letters) { mutableIntStateOf(-1) }
    // A lesson is taken a step at a time: what the rule is, how to spot it, how it looks and sounds; the fourth step is saying it, in its exercise.
    var step by rememberSaveable(topic, letters) { mutableIntStateOf(startStep.coerceIn(0, LESSON_STEPS.lastIndex - 1)) }
    Column(Modifier.fillMaxSize()) {
        Banner {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(if (topic == Topic.LETTERS) stringResource(R.string.practice_pairs_title) else topic.named(letters), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    // Under the name in Latin letters, the rule's own name.
                    if (!arabic && rule != null) Text(rule.named().arabic, style = MaterialTheme.typography.bodySmall, color = LocalBanner.current.quiet, maxLines = 1)
                }
                if (learned) Icon(AppIcons.Check, stringResource(R.string.lesson_learned), Modifier.padding(end = 10.dp).size(22.dp))
                TeachSwitch(Modifier.padding(end = 10.dp))
            }
        }
        // The steps, across the top: the ones gone through gilded, the one on show filled. A press goes to any of them.
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 12.dp, end = 8.dp, bottom = 4.dp)) {
            for ((i, label) in LESSON_STEPS.withIndex()) {
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(Corner.medium)).clickable(role = Role.Tab) { if (i < LESSON_STEPS.lastIndex) step = i else onPractise() }.padding(vertical = 4.dp).testTag("lesson-step-$i"),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StarNumber(i + 1, size = 30.dp, color = if (i < step) gilding() else if (i == step) colors.primary else colors.outline)
                    Text(
                        stringResource(label), style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (i == step) FontWeight.Bold else FontWeight.Normal),
                        color = if (i == step) colors.onSurface else colors.onSurfaceVariant, maxLines = 1,
                    )
                }
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
        key(step) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp).testTag("lesson"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // The rule by its own name, in the colour it has on the page.
            if (step == 0 && rule != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(14.dp).background(ink, CircleShape))
                    Text(rule.named().arabic, fontFamily = QuranFont, fontSize = 26.sp, lineHeight = 44.sp, color = ink)
                }
            }
            // First of all, what the thing is; then how to tell it in a mushaf with no colours, from its signs.
            if (step == 0) {
                lesson.what?.let { Part(stringResource(R.string.lesson_what), stringResource(it), Modifier.testTag("lesson-what")) }
                lesson.whenItComes?.let { Part(stringResource(R.string.lesson_when), stringResource(it)) }
            }
            if (step == 1) lesson.spot?.let { Part(stringResource(R.string.lesson_spot), stringResource(it), Modifier.testTag("lesson-spot")) }
            // Then the rule in pictures: how the mouth makes it, and how long it lasts.
            if (step == 2 && hasPicture(topic, letters)) {
                Text(stringResource(R.string.lesson_see), Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = colors.primary)
                RulePicture(topic, letters, ink)
                if (onCount != null && topic.countsToHold() != null) ThemeButton(stringResource(R.string.lesson_count_it), onCount, Modifier.testTag("lesson-count"), icon = AppIcons.Steady)
            }
            if (step == 2 && topic == Topic.LETTERS) {
                // Where each of the two is made.
                val tips = stringArrayResource(R.array.letter_tips)
                for (letter in letters) TIP_LETTERS.indexOf(letter).takeIf { it >= 0 }?.let { Text(tips[it], style = MaterialTheme.typography.bodyLarge) }
            }
            // Then how it sounds: words from the reader's own recordings that show it, in their
            // reciter's voice, each played at a tap. Nothing is played until one is tapped.
            if (step == 2) Text(stringResource(R.string.lesson_hear), Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = colors.primary)
            if (step != 2) {
                // (Heard on the third step.)
            } else if (hears.isEmpty()) {
                Text(stringResource(R.string.lesson_hear_none), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                for ((i, hear) in hears.withIndex()) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Corner.medium)).background(colors.surfaceContainerLow)) {
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = stringResource(R.string.spot_play)) { told = i; onHear(hear) }
                                .padding(horizontal = 14.dp, vertical = 6.dp).testTag("lesson-hear"),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(AppIcons.Sound, null, Modifier.size(22.dp), tint = colors.primary)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                // A word and the one it runs into are shown as recited on; a word alone, as the reciter left it.
                                val stopped = hear.case?.let { it.stopped && ' ' !in hear.words } ?: (topic != Topic.MADD_NATURAL)
                                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Shown(hear.words, topic, letters, ink, 26.sp, 54.sp, stopped) }
                            }
                        }
                        // Once it has been played: what makes these very words an example of the rule.
                        val comment = hear.case?.let { commentOn(it, topic) }
                        AnimatedVisibility(told == i && comment != null) {
                            Text(
                                comment.orEmpty(), Modifier.fillMaxWidth().background(ink.copy(alpha = 0.1f)).padding(horizontal = 14.dp, vertical = 10.dp).testTag("lesson-case"),
                                style = MaterialTheme.typography.bodyMedium, color = colors.onSurface,
                            )
                        }
                    }
                }
            }
            if (step == 2) {
                Part(stringResource(if (topic == Topic.LETTERS) R.string.lesson_differ else R.string.lesson_how), stringResource(lesson.how))
                lesson.slip?.let { Part(stringResource(R.string.lesson_slip), stringResource(it), mark = colors.error) }
            }
            // Words of the Quran that show it, from the right whatever the phone's language, the letters it falls on in its colour.
            if (step == 1) Text(stringResource(R.string.lesson_examples), Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = colors.primary)
            if (step == 1) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                FlowRow(Modifier.fillMaxWidth().testTag("lesson-examples"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((i, example) in lesson.examples.split(" · ").withIndex()) {
                        if (i > 0) Text("·", fontFamily = QuranFont, fontSize = 28.sp, lineHeight = 58.sp, color = colors.outline)
                        // A natural madd is shown recited on: stopped on, a long vowel before the last letter is another madd.
                        Shown(example, topic, letters, ink, 28.sp, 58.sp, stopped = topic != Topic.MADD_NATURAL)
                    }
                }
            }
        }
        }
        // Back a step, or on to the next; after the third, on to saying it.
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) TextButton(onClick = { step-- }, Modifier.testTag("lesson-back")) { Text(stringResource(R.string.lesson_back)) }
            Spacer(Modifier.weight(1f))
            if (step < LESSON_STEPS.lastIndex - 1) {
                ThemeButton(stringResource(R.string.lesson_next, stringResource(LESSON_STEPS[step + 1])), { step++ }, Modifier.testTag("lesson-next"), filled = true)
            } else {
                ThemeButton(stringResource(R.string.lesson_practise), onPractise, Modifier.testTag("lesson-practise"), icon = AppIcons.Mic, filled = true)
            }
        }
    }
}

/**
 * A few words of the Quran ([words], with spaces between) that show [topic], each as a
 * piece of a row, the letters the topic falls on in [ink]. [stopped] says the reciter
 * stops on the last of them. Words that show a stop are left as they are: there the whole
 * word is the point.
 */
@Composable
private fun Shown(words: String, topic: Topic, letters: String, ink: Color, fontSize: TextUnit, lineHeight: TextUnit, stopped: Boolean) {
    val each = words.split(' ').filter { it.isNotEmpty() }
    val ranges = remember(words, topic, letters, stopped) {
        if (topic == Topic.STOP) emptyList() else runCatching { Drills.letters(each, topic, letters, stopped = stopped) }.getOrDefault(emptyList())
    }
    for ((w, word) in each.withIndex()) RuledWord(word, ranges.getOrNull(w).orEmpty(), ink, fontSize = fontSize, lineHeight = lineHeight)
}

/**
 * What makes some words an example of a rule, said of those very words: which letter the
 * rule falls on in them, what brings it about, and what the reciter does with it there.
 * Null where there is nothing to say beyond the lesson.
 */
@Composable
fun commentOn(case: Case, topic: Topic): String? {
    val word = case.word
    val into = case.into
    return when {
        topic == Topic.STOP -> stringResource(R.string.case_stop, word)
        topic == Topic.LETTERS -> {
            // Where the letter is made, as the lesson has it.
            val tip = TIP_LETTERS.indexOf(case.letter.firstOrNull() ?: ' ').takeIf { it >= 0 }?.let { stringArrayResource(R.array.letter_tips)[it] }
            listOfNotNull(stringResource(R.string.case_letter, word, case.letter), tip).joinToString(" ")
        }
        else -> when (case.rule) {
            Rule.GHUNNAH -> stringResource(R.string.case_ghunnah, word, case.letter + "ّ")
            Rule.IKHFA -> if (into.isEmpty()) null else listOfNotNull(
                stringResource(if (case.tanween) R.string.case_ikhfa_tanween else R.string.case_ikhfa, word, into),
                if (case.heavy) stringResource(R.string.case_ikhfa_heavy, into) else null,
            ).joinToString(" ")
            Rule.IKHFA_SHAFAWI -> stringResource(R.string.case_ikhfa_shafawi, word)
            Rule.IQLAB -> stringResource(if (case.tanween) R.string.case_iqlab_tanween else R.string.case_iqlab, word)
            Rule.IDGHAM_GHUNNAH -> if (into.isEmpty()) null else stringResource(if (case.tanween) R.string.case_idgham_ghunnah_tanween else R.string.case_idgham_ghunnah, word, into)
            Rule.IDGHAM_BILA_GHUNNAH -> if (into.isEmpty()) null else stringResource(if (case.tanween) R.string.case_idgham_bila_tanween else R.string.case_idgham_bila, word, into)
            Rule.IDGHAM_SHAFAWI -> stringResource(R.string.case_idgham_shafawi, word)
            Rule.QALQALAH -> stringResource(if (case.stopped && into.isEmpty()) R.string.case_qalqalah_stop else R.string.case_qalqalah, word, case.letter)
            Rule.MADD_TABII, null -> stringResource(R.string.case_madd_natural, word)
            Rule.MADD_SILAH_SUGHRA -> stringResource(R.string.case_madd_silah, word)
            Rule.MADD_IWAD -> stringResource(R.string.case_madd_iwad, word)
            Rule.MADD_MUNFASIL, Rule.MADD_SILAH_KUBRA -> stringResource(R.string.case_madd_munfasil, word)
            Rule.MADD_MUTTASIL -> stringResource(R.string.case_madd_muttasil, word)
            Rule.MADD_LAZIM -> stringResource(R.string.case_madd_lazim, word)
            Rule.MADD_ARID -> stringResource(R.string.case_madd_arid, word)
            Rule.MADD_LIN -> stringResource(R.string.case_madd_lin, word)
            else -> null
        }
    }
}

/** A part of a lesson: its heading and what it says. */
@Composable
private fun Part(heading: String, text: String, modifier: Modifier = Modifier, mark: Color = MaterialTheme.colorScheme.primary) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(heading, Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = mark)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** A lesson, with its words played from the reader's recordings: each when it is tapped, and none before. */
@Composable
fun LessonScreen(topic: Topic, letters: String, hears: List<Hear>, learned: Boolean, onPractise: () -> Unit, onBack: () -> Unit, onCount: () -> Unit = {}) {
    val clip = rememberClip()
    LessonContent(topic, letters, hears, learned, onHear = { clip.play(it.sound, it.fromMs, it.untilMs) }, onPractise = onPractise, onBack = onBack, onCount = onCount)
}

/** The steps of a lesson, by name: what the rule is, spotting it, seeing and hearing it, and saying it (which is its exercise). */
private val LESSON_STEPS = listOf(R.string.lesson_step_what, R.string.lesson_step_spot, R.string.lesson_step_hear, R.string.lesson_step_say)
