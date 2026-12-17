package assistant.mobile.design.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource

/** A destination and its optional icon, description and test tag. */
data class NavigationItem(
    @DrawableRes val icon: Int?,
    val title: String,
    val supporting: String? = null,
    val testTag: String? = null,
    val onClick: () -> Unit,
)

/** Full-width destination row with an optional decorative icon, description and chevron. */
@Composable
fun NavigationRow(
    @DrawableRes icon: Int? = null,
    title: String,
    supporting: String? = null,
    onClick: () -> Unit,
    testTag: String? = null,
    supportingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
) {
    NavigationRow(
        icon = icon?.let { painterResource(it) },
        title = title,
        supporting = supporting,
        onClick = onClick,
        testTag = testTag,
        supportingColor = supportingColor,
        modifier = modifier,
    )
}

/** A padding-free card automatically separates its destination rows with dividers. */
@Composable
fun NavigationGroup(
    items: List<NavigationItem>,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    AppCardSurface(
        modifier = modifier.fillMaxWidth().then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
    ) {
        Column(Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationRow(
                    icon = item.icon,
                    title = item.title,
                    supporting = item.supporting,
                    onClick = item.onClick,
                    testTag = item.testTag,
                )
            }
        }
    }
}
