@file:OptIn(ExperimentalMaterial3Api::class)

package kr.lonelydev.notificationmanager.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.lonelydev.notificationmanager.R
import kr.lonelydev.notificationmanager.data.AppInfo
import kr.lonelydev.notificationmanager.shizuku.ShizukuStatus
import kr.lonelydev.notificationmanager.ui.components.AppRow
import kr.lonelydev.notificationmanager.ui.components.ShizukuBanner
import kr.lonelydev.notificationmanager.ui.viewmodel.AppFilter
import kr.lonelydev.notificationmanager.ui.viewmodel.AppListViewModel

@Composable
fun AppListScreen(
    viewModel: AppListViewModel,
    widthSizeClass: WindowWidthSizeClass,
    onOpenLog: () -> Unit,
    onOpenAppNotificationSettings: (AppInfo) -> Unit,
    onInstallShizuku: () -> Unit,
    onOpenShizuku: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val connected = shizukuStatus == ShizukuStatus.CONNECTED

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name))
                        if (connected) {
                            Text(
                                text = stringResource(R.string.shizuku_connected),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh(userInitiated = true) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_refresh))
                    }
                    OverflowMenu(
                        showSystem = state.showSystem,
                        showNoPermission = state.showNoPermission,
                        onShowSystemChange = viewModel::setShowSystem,
                        onShowNoPermissionChange = viewModel::setShowNoPermission,
                        onOpenLog = onOpenLog,
                        onDiagnosePower = viewModel::diagnosePower,
                        sleepingOnly = state.sleepingOnly,
                        onSleepingOnlyChange = viewModel::setSleepingOnly,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            SearchField(query = state.query, onQueryChange = viewModel::setQuery)

            val tabs = listOf(
                AppFilter.ALL to stringResource(R.string.tab_all, state.allCount),
                AppFilter.ALLOWED to stringResource(R.string.tab_allowed, state.allowedCount),
                AppFilter.BLOCKED to stringResource(R.string.tab_blocked, state.blockedCount),
            )
            PrimaryTabRow(selectedTabIndex = tabs.indexOfFirst { it.first == state.filter }) {
                tabs.forEach { (filter, title) ->
                    Tab(
                        selected = state.filter == filter,
                        onClick = { viewModel.setFilter(filter) },
                        text = { Text(title, maxLines = 1) },
                    )
                }
            }

            ShizukuBanner(
                status = shizukuStatus,
                onInstall = onInstallShizuku,
                onOpenShizuku = onOpenShizuku,
                onRequestPermission = viewModel::requestShizukuPermission,
            )

            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = { viewModel.refresh(userInitiated = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.loading -> CenterMessage(stringResource(R.string.loading), progress = true)
                    state.visibleApps.isEmpty() -> CenterMessage(stringResource(R.string.list_empty))
                    else -> {
                        // 커버 화면(좁음)은 1열, 메인 화면(넓음)은 2열
                        val columns = if (widthSizeClass == WindowWidthSizeClass.Compact) 1 else 2
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                        ) {
                            items(state.visibleApps, key = { it.packageName }) { app ->
                                AppRow(
                                    app = app,
                                    toggleEnabled = connected,
                                    pending = app.packageName in state.pending,
                                    onToggle = { allow -> viewModel.setNotificationAllowed(app, allow) },
                                    onClick = { onOpenAppNotificationSettings(app) },
                                    onLongClick = { viewModel.diagnose(app) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

@Composable
private fun OverflowMenu(
    showSystem: Boolean,
    showNoPermission: Boolean,
    onShowSystemChange: (Boolean) -> Unit,
    onShowNoPermissionChange: (Boolean) -> Unit,
    onOpenLog: () -> Unit,
    onDiagnosePower: () -> Unit,
    sleepingOnly: Boolean,
    onSleepingOnlyChange: (Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_show_system)) },
                trailingIcon = { Checkbox(checked = showSystem, onCheckedChange = null) },
                onClick = { onShowSystemChange(!showSystem) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_show_no_permission)) },
                trailingIcon = { Checkbox(checked = showNoPermission, onCheckedChange = null) },
                onClick = { onShowNoPermissionChange(!showNoPermission) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_sleeping_only)) },
                trailingIcon = { Checkbox(checked = sleepingOnly, onCheckedChange = null) },
                onClick = { onSleepingOnlyChange(!sleepingOnly) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_power_diagnose)) },
                onClick = {
                    expanded = false
                    onDiagnosePower()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_log)) },
                onClick = {
                    expanded = false
                    onOpenLog()
                },
            )
        }
    }
}

@Composable
private fun CenterMessage(text: String, progress: Boolean = false) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (progress) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
            }
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
