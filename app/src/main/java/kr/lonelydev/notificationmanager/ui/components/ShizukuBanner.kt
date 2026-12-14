package kr.lonelydev.notificationmanager.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kr.lonelydev.notificationmanager.R
import kr.lonelydev.notificationmanager.shizuku.ShizukuStatus

/** Shizuku가 연결되지 않았을 때 보여주는 안내 카드. 연결되면 아무것도 그리지 않는다. */
@Composable
fun ShizukuBanner(
    status: ShizukuStatus,
    onInstall: () -> Unit,
    onOpenShizuku: () -> Unit,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (status == ShizukuStatus.CONNECTED) return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (status == ShizukuStatus.CONNECTING) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Warning, contentDescription = null)
                }
                Text(
                    text = stringResource(
                        when (status) {
                            ShizukuStatus.NOT_INSTALLED -> R.string.shizuku_not_installed
                            ShizukuStatus.NOT_RUNNING -> R.string.shizuku_not_running
                            ShizukuStatus.NO_PERMISSION -> R.string.shizuku_no_permission
                            else -> R.string.shizuku_connecting
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = stringResource(R.string.shizuku_hint_row_click),
                style = MaterialTheme.typography.bodySmall,
            )
            when (status) {
                ShizukuStatus.NOT_INSTALLED -> FilledTonalButton(onClick = onInstall) {
                    Text(stringResource(R.string.shizuku_action_install))
                }
                ShizukuStatus.NOT_RUNNING -> FilledTonalButton(onClick = onOpenShizuku) {
                    Text(stringResource(R.string.shizuku_action_open))
                }
                ShizukuStatus.NO_PERMISSION -> FilledTonalButton(onClick = onRequestPermission) {
                    Text(stringResource(R.string.shizuku_action_grant))
                }
                else -> Unit
            }
        }
    }
}
