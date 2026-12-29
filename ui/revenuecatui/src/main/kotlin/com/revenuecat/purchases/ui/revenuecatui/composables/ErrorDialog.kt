@file:JvmSynthetic

package com.revenuecat.purchases.ui.revenuecatui.composables

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.revenuecat.purchases.ui.revenuecatui.R
import com.revenuecat.purchases.ui.revenuecatui.helpers.TestTag

@Composable
@JvmSynthetic internal fun ErrorDialog(
    dismissRequest: () -> Unit,
    error: String,
    confirmButtonText: String? = null,
    showErrorIcon: Boolean = true,
) {
    // The dialog window provides its own context. Resolve the label in the caller's locale.
    val buttonText = confirmButtonText ?: stringResource(id = R.string.OK)
    AlertDialog(
        onDismissRequest = dismissRequest,
        confirmButton = {
            TextButton(
                onClick = dismissRequest,
            ) {
                Text(
                    text = buttonText,
                    textAlign = TextAlign.Center,
                )
            }
        },
        icon = if (showErrorIcon) {
            {
                Icon(
                    painter = painterResource(id = R.drawable.error),
                    contentDescription = null,
                    modifier = Modifier.testTag(TestTag.ERROR_DIALOG_ICON),
                )
            }
        } else {
            null
        },
        text = {
            Text(text = error)
        },
    )
}
