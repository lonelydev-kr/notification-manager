package kr.lonelydev.notificationmanager.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kr.lonelydev.notificationmanager.R
import kr.lonelydev.notificationmanager.data.AppInfo

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRow(
    app: AppInfo,
    toggleEnabled: Boolean,
    pending: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        modifier = modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        leadingContent = { AppIcon(app.packageName) },
        headlineContent = {
            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            val suffix = if (app.isSystem) " · " + stringResource(R.string.system_app_badge) else ""
            Text(
                text = app.packageName + suffix,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            if (app.requestsNotificationPermission) {
                Switch(
                    checked = app.notificationAllowed,
                    onCheckedChange = onToggle,
                    enabled = toggleEnabled && !pending,
                )
            } else {
                Text(
                    text = stringResource(R.string.no_notification_permission),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
