package app.recitation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A sheet that comes up from the foot of the screen over the page it belongs to, for a
 * thing to choose or to set: it stands where a dialog in the middle of the screen stood
 * until 1.116, and takes the same parts, so one is made into the other by its name alone.
 * [title] heads it; [text] is what it holds (scrolled by itself if it is long);
 * [confirmButton] and [dismissButton] stand at its foot, at the end. It is left by
 * dragging it down, by a touch on the page above it, or by Back. [padded] is for a sheet
 * whose rows bring their own margins.
 *
 * However much it holds, it comes up no further than leaves the top fifth of the screen to
 * the page: its handle stays well under the phone's camera and status bar, where it can be
 * taken hold of, and there is always page left to touch. What doesn't fit is scrolled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit = {},
    dismissButton: (@Composable () -> Unit)? = null,
    tag: String = "sheet",
    padded: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismissRequest, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = Corner.large, topEnd = Corner.large), containerColor = colors.surfaceContainerLow, tonalElevation = 0.dp,
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = LocalConfiguration.current.screenHeightDp.dp * SHEET_REACH).padding(bottom = 12.dp).testTag(tag)) {
            Box(Modifier.padding(horizontal = 24.dp).semantics { heading() }) { ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() } }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.weight(1f, fill = false).padding(horizontal = if (padded) 24.dp else 0.dp)) {
                ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text() }
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                dismissButton?.invoke()
                Spacer(Modifier.width(8.dp))
                confirmButton()
            }
        }
    }
}

/** How much of the screen's height a sheet's contents may take, under its handle. */
private const val SHEET_REACH = 0.72f

/**
 * A page with a sheet of its own that comes up over it when asked for: what belongs to
 * reading a surah. (Until 1.116 this was a panel that slid in beside the page.) [panel]'s
 * rows bring their own margins, and are scrolled if they are many.
 */
@Composable
fun SheetPanel(open: Boolean, onClose: () -> Unit, title: String, tag: String, panel: @Composable ColumnScope.() -> Unit, page: @Composable () -> Unit) {
    page()
    if (open) {
        SheetDialog(
            onDismissRequest = onClose, title = { Text(title) }, tag = tag, padded = false,
            text = { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { panel() } },
        )
    }
}
