package app.spark.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.spark.R
import app.spark.core.Chime
import app.spark.core.Kind
import app.spark.core.Lesson
import app.spark.core.Reel
import app.spark.core.Visual
import app.spark.data.Asker
import app.spark.data.Images
import app.spark.data.Library
import app.spark.data.Store
import app.spark.data.Writer
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Everything about one reel that isn't on the reel: when it was made and by what, its
 * subject, where what it says and shows comes from, and the questions the user has asked
 * about it, with a box to ask another. With a key the question is answered here; without
 * one it can go on the list of things to learn.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReelDetails(reel: Reel, origin: Library.Origin?, kept: Store.Kept, lesson: Lesson?, onBack: () -> Unit, onLesson: (Lesson) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feel = rememberFeel()
    val keyed = Writer.key.collectAsStateWithLifecycle().value != null
    val asked = kept.asked[reel.id].orEmpty()
    var question by rememberSaveable(reel.id) { mutableStateOf("") }
    var asking by remember(reel.id) { mutableStateOf(false) }
    var failed by remember(reel.id) { mutableStateOf<Asker.Reply.Failed?>(null) }
    var wished by remember(reel.id) { mutableStateOf(false) }
    val faint = MaterialTheme.colorScheme.onSurfaceVariant

    fun ask() {
        val text = question.trim()
        if (text.isEmpty() || asking) return
        if (!keyed) {
            // No one to answer it now: it goes where the next reels are made from.
            Store.wish(text)
            wished = true
            question = ""
            feel(Chime.TAP)
            return
        }
        asking = true
        failed = null
        scope.launch {
            when (val reply = Asker.ask(context, reel, text)) {
                is Asker.Reply.Answer -> {
                    question = ""
                    feel(Chime.REVEAL)
                }
                is Asker.Reply.Failed -> failed = reply
            }
            asking = false
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            // The sheet's handle, its name, and the way to send it back down.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.padding(top = 4.dp).size(36.dp, 4.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.outlineVariant))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.about_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onBack) { Icon(AppIcons.Close, stringResource(R.string.close)) }
                }
            }
        }

        item {
            // The reel's own words are in English whatever the phone's language.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
                        Text(reel.hook, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(reel.takeaway, style = MaterialTheme.typography.bodyMedium, color = faint)
                    }
                }
            }
        }

        item {
            // More of this kind, or fewer: said once, it moves the feed now and the next reels written.
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(reel.id in kept.more, onClick = {
                        feel(Chime.TAP)
                        Store.lean(reel, if (reel.id in kept.more) null else true)
                    }, label = { Text(stringResource(R.string.lean_more)) })
                    FilterChip(reel.id in kept.fewer, onClick = {
                        feel(Chime.POP)
                        Store.lean(reel, if (reel.id in kept.fewer) null else false)
                    }, label = { Text(stringResource(R.string.lean_fewer)) })
                }
                Text(
                    stringResource(
                        when {
                            reel.id in kept.more -> if (keyed) R.string.lean_more_said_key else R.string.lean_more_said
                            reel.id in kept.fewer -> if (keyed) R.string.lean_fewer_said_key else R.string.lean_fewer_said
                            else -> R.string.lean_about
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = faint,
                )
            }
        }

        item {
            Fact(stringResource(R.string.about_made)) {
                val day = remember(reel.day) { LocalDate.ofEpochDay(reel.day).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) }
                Text(day, style = MaterialTheme.typography.bodyLarge)
                Text(
                    when (origin?.where) {
                        Library.Where.MADE -> stringResource(R.string.about_made_here, origin.by ?: "Gemini")
                        Library.Where.FETCHED -> origin.by?.let { stringResource(R.string.about_made_fetched_by, it) } ?: stringResource(R.string.about_made_fetched)
                        else -> stringResource(R.string.about_made_starter)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = faint,
                )
            }
        }

        item {
            Fact(stringResource(R.string.about_subject)) {
                val kind = when (reel.kind) {
                    Kind.NEWS -> stringResource(R.string.kind_news)
                    Kind.PUZZLE -> stringResource(R.string.kind_puzzle)
                    Kind.IDEA -> stringResource(R.string.kind_idea)
                }
                Text(topicName(reel.topic) + " · " + kind, style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (tag in reel.tags) {
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(tag, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        item {
            Fact(stringResource(R.string.about_sources)) {
                reel.source?.let { Link(stringResource(R.string.about_source_story, it.title), it.url) }
                (reel.visual as? Visual.Image)?.let { Link(stringResource(R.string.about_source_picture, it.article), Images.page(it.article)) }
                reel.backdrop?.let { Link(stringResource(R.string.about_source_backdrop, it), Images.page(it)) }
                // What its facts were checked against, where they were.
                val checked = origin?.checked == true
                reel.basis?.let { Link(stringResource(if (checked) R.string.about_source_checked else R.string.about_source_basis, it), Images.page(it)) }
                reel.doubt?.let { Text(stringResource(R.string.about_doubt, it), style = MaterialTheme.typography.bodyMedium, color = Amber.ink) }
                // What a model wrote is said to be just that, checked or not.
                if (checked) {
                    Text(stringResource(R.string.about_checked), style = MaterialTheme.typography.bodyMedium, color = faint)
                } else if (reel.source == null) {
                    Text(stringResource(R.string.about_source_none), style = MaterialTheme.typography.bodyMedium, color = faint)
                }
            }
        }

        lesson?.let {
            item {
                Fact(stringResource(R.string.about_lesson)) {
                    Text(it.title, style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(onClick = { onLesson(it) }) {
                        Text(stringResource(if (it.id in kept.lessons) R.string.about_lesson_again else R.string.reel_lesson))
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ask_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(if (keyed) R.string.ask_about else R.string.ask_about_no_key), style = MaterialTheme.typography.bodyMedium, color = faint)
            }
        }

        items(asked, key = { it.question + it.day + it.answer.hashCode() }) { one ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(one.question, style = MaterialTheme.typography.titleSmall)
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(one.answer, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    question,
                    { question = it.take(300) },
                    Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.ask_hint)) },
                    enabled = !asking,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { ask() }),
                )
                SparkButton(onClick = ::ask, enabled = question.isNotBlank() && !asking) {
                    Text(stringResource(if (keyed) R.string.ask_send else R.string.ask_wish))
                }
                if (asking) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = Amber.fill)
                    Text(stringResource(R.string.ask_waiting), style = MaterialTheme.typography.bodyMedium, color = faint)
                }
                if (wished) Text(stringResource(R.string.ask_wished), style = MaterialTheme.typography.bodyMedium, color = faint)
                failed?.let { reply ->
                    Text(
                        stringResource(
                            when (reply.why) {
                                Writer.Why.OFFLINE -> R.string.writer_failed_offline
                                Writer.Why.KEY -> R.string.writer_failed_key
                                Writer.Why.QUOTA -> R.string.writer_failed_quota
                                else -> R.string.writer_failed_other
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = faint,
                    )
                    reply.said?.let {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = faint)
                        }
                    }
                }
                if (keyed) Text(stringResource(R.string.ask_caution), style = MaterialTheme.typography.bodySmall, color = faint)
            }
        }
    }
}

/** One thing known about the reel, under its name. */
@Composable
private fun Fact(name: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

/** A line that opens a web page. */
@Composable
private fun Link(text: String, url: String) {
    val context = LocalContext.current
    Text(
        text,
        Modifier.clickable { openPage(context, Uri.parse(url)) }.padding(vertical = 2.dp),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodyLarge,
        textDecoration = TextDecoration.Underline,
    )
}
