package kr.lonelydev.notificationmanager.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kr.lonelydev.notificationmanager.R
import kr.lonelydev.notificationmanager.data.AppInfo
import kr.lonelydev.notificationmanager.data.SleepState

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
            val sleepColor = sleepStateColor(app.sleepState)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = app.label,
                    color = sleepColor ?: Color.Unspecified,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (app.sleepState != SleepState.NONE && sleepColor != null) {
                    Text(
                        text = stringResource(
                            if (app.sleepState == SleepState.DEEP_SLEEPING) R.string.badge_deep_sleeping else R.string.badge_sleeping,
                        ),
                        color = sleepColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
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

/** 초절전 = 빨강, 절전 = 주황, 그 외 = null(기본색) */
@Composable
fun sleepStateColor(state: SleepState): Color? {
    val dark = isSystemInDarkTheme()
    return when (state) {
        SleepState.DEEP_SLEEPING -> if (dark) Color(0xFFFF8A80) else Color(0xFFC62828)
        SleepState.SLEEPING -> if (dark) Color(0xFFFFB74D) else Color(0xFFE65100)
        SleepState.NONE -> null
    }
}
