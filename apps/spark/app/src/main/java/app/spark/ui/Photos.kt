package app.spark.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.spark.R
import app.spark.core.Visual
import app.spark.data.Images
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What became of a picture: still being fetched, here, or not to be had. */
private sealed interface Photo {
    data object Coming : Photo
    data object Missing : Photo
    class Here(val bitmap: Bitmap, val page: String) : Photo
}

/**
 * A photograph from Wikipedia, whole and uncropped, over a line saying where it is from; a
 * tap on the line opens its article. Its room is kept while it is fetched, so the page
 * doesn't jump when it lands, and given up if there is no picture to be had.
 */
@Composable
fun PhotoView(image: Visual.Image, ink: Color, modifier: Modifier = Modifier, compact: Boolean = false) {
    val context = LocalContext.current
    val photo by produceState<Photo>(Photo.Coming, image) {
        value = withContext(Dispatchers.IO) {
            val found = Images.find(context.applicationContext, image.article)
            val bitmap = found?.let { BitmapFactory.decodeFile(it.file.path) }
            if (found != null && bitmap != null && bitmap.width > 0 && bitmap.height > 0) Photo.Here(bitmap, found.page) else Photo.Missing
        }
    }
    val tall = if (compact) 120.dp else 170.dp
    when (val now = photo) {
        Photo.Missing -> Unit
        Photo.Coming -> Box(modifier.fillMaxWidth().height(tall + CREDIT).padding(bottom = CREDIT).clip(RoundedCornerShape(14.dp)).background(ink.copy(alpha = 0.08f)))
        is Photo.Here -> Column(modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.Center) {
                // As large as fits the room it has, in its own shape.
                val shape = now.bitmap.width / now.bitmap.height.toFloat()
                val wide = minOf(maxWidth, tall * shape)
                Image(
                    now.bitmap.asImageBitmap(),
                    image.alt,
                    // Many of Wikipedia's drawings are see-through, made to sit on a white page.
                    Modifier.size(wide, wide / shape).clip(RoundedCornerShape(14.dp)).background(Color.White),
                    contentScale = ContentScale.Fit,
                )
            }
            Text(
                stringResource(R.string.photo_credit),
                Modifier.clickable { openPage(context, Uri.parse(now.page)) }.padding(horizontal = 8.dp, vertical = 2.dp),
                color = ink.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

// The room the line under a picture takes.
private val CREDIT = 22.dp
