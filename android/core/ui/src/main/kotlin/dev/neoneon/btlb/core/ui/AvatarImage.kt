package dev.neoneon.btlb.core.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import dev.neoneon.btlb.core.model.Avatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The picture of the avatar, exported from iOS's `Media.xcassets` in `LibraryUI` */
@get:DrawableRes
val Avatar.drawableRes: Int
    get() = when (this) {
        Avatar.CAT -> R.drawable.avatar_cat
        Avatar.DUCK -> R.drawable.avatar_duck
        Avatar.FOX -> R.drawable.avatar_fox
        Avatar.HORSE -> R.drawable.avatar_horse
        Avatar.LION -> R.drawable.avatar_lion
        Avatar.MOUSE -> R.drawable.avatar_mouse
        Avatar.PANDA -> R.drawable.avatar_panda
        Avatar.POODLE -> R.drawable.avatar_poodle
        Avatar.RABBIT -> R.drawable.avatar_rabbit
        Avatar.TIGER -> R.drawable.avatar_tiger
        Avatar.TURTLE -> R.drawable.avatar_turtle
        Avatar.WOLF -> R.drawable.avatar_wolf
    }

/**
 * The name of the avatar, for example "Reading Cat": the name a new account gets with it, and what
 * TalkBack says for it in the avatar picker
 */
@get:StringRes
val Avatar.nameRes: Int
    get() = when (this) {
        Avatar.CAT -> R.string.avatar_name_cat
        Avatar.DUCK -> R.string.avatar_name_duck
        Avatar.FOX -> R.string.avatar_name_fox
        Avatar.HORSE -> R.string.avatar_name_horse
        Avatar.LION -> R.string.avatar_name_lion
        Avatar.MOUSE -> R.string.avatar_name_mouse
        Avatar.PANDA -> R.string.avatar_name_panda
        Avatar.POODLE -> R.string.avatar_name_poodle
        Avatar.RABBIT -> R.string.avatar_name_rabbit
        Avatar.TIGER -> R.string.avatar_name_tiger
        Avatar.TURTLE -> R.string.avatar_name_turtle
        Avatar.WOLF -> R.string.avatar_name_wolf
    }

/**
 * The avatar in a circle of the given size. The image is decorative, as on iOS: where the avatar
 * is chosen, the control around it carries its name.
 *
 * The pictures are 1024 pixels wide, so they are decoded at about the size they are shown, off the
 * main thread; until then the circle shows the surface colour.
 */
@Composable
fun AvatarImage(avatar: Avatar, size: Dp, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val bitmap by produceState<Bitmap?>(initialValue = null, avatar, sizePx, resources) {
        value = withContext(Dispatchers.IO) { decodeAvatar(resources, avatar.drawableRes, sizePx) }
    }
    val circle = modifier
        .size(size)
        .clip(CircleShape)

    val image = bitmap
    if (image == null) {
        Box(circle.background(MaterialTheme.colorScheme.surfaceVariant))
    } else {
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = circle,
        )
    }
}

/** The picture sampled down by powers of two to no less than [sizePx], `null` if it can't be read */
private fun decodeAvatar(resources: Resources, @DrawableRes id: Int, sizePx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(resources, id, bounds)
    var sampleSize = 1
    val shortestSide = minOf(bounds.outWidth, bounds.outHeight)
    while (sizePx > 0 && shortestSide / (sampleSize * 2) >= sizePx) {
        sampleSize *= 2
    }
    return BitmapFactory.decodeResource(
        resources,
        id,
        BitmapFactory.Options().apply { inSampleSize = sampleSize },
    )
}
