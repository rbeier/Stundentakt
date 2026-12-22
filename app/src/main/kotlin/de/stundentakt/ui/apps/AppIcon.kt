package de.stundentakt.ui.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import de.stundentakt.R

/**
 * Zeigt das App-Symbol oder den dezenten Platzhalter (bei fehlendem Icon / deinstallierter App).
 * Deinstallierte Apps werden ausgegraut dargestellt (PLAN-14).
 */
@Composable
fun AppIcon(
    app: InstalledAppInfo,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val bitmap = remember(app.packageName, app.icon) {
        app.icon?.toBitmapOrNull(ICON_RENDER_PX)
    }
    if (bitmap != null) {
        val grayscaleFilter = if (!app.isInstalled) {
            remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
        } else {
            null
        }
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = contentDescription,
            colorFilter = grayscaleFilter,
            alpha = if (app.isInstalled) 1f else 0.4f,
            modifier = modifier,
        )
    } else {
        val desc = contentDescription ?: if (!app.isInstalled) {
            stringResource(R.string.overview_app_uninstalled_cd, app.label)
        } else {
            null
        }
        Icon(
            painter = painterResource(R.drawable.ic_app_placeholder),
            contentDescription = desc,
            tint = if (app.isInstalled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            },
            modifier = modifier,
        )
    }
}

private const val ICON_RENDER_PX = 96

private fun Drawable.toBitmapOrNull(sizePx: Int): Bitmap? = runCatching {
    val w = if (intrinsicWidth > 0) intrinsicWidth.coerceAtMost(sizePx) else sizePx
    val h = if (intrinsicHeight > 0) intrinsicHeight.coerceAtMost(sizePx) else sizePx
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    bitmap
}.getOrNull()
