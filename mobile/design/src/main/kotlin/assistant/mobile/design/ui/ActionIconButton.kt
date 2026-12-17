package assistant.mobile.design.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

/** Accessible icon action keeps a 48 dp touch target around a 24 dp Lucide icon. */
@Composable
fun ActionIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    testTag: String? = null,
    modifier: Modifier = Modifier,
) {
    ActionIconButton(painterResource(icon), contentDescription, onClick, enabled, testTag, modifier)
}
