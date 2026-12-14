package com.revenuecat.purchases.ui.revenuecatui.composables

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.drawable.toBitmap
import com.revenuecat.purchases.ui.revenuecatui.R

@Composable
internal fun AppIcon(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val appIcon: Drawable? = remember {
        val packageManager = context.packageManager
        context.applicationInfo.loadIcon(packageManager)
    }
    if (appIcon != null) {
        Image(
            bitmap = appIcon.toBitmap(config = Bitmap.Config.ARGB_8888).asImageBitmap(),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    } else {
        Image(
            painter = painterResource(R.drawable.android),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    }
}
