package kr.lonelydev.notificationmanager.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kr.lonelydev.notificationmanager.NotificationManagerApp
import kr.lonelydev.notificationmanager.R
import kr.lonelydev.notificationmanager.data.AppInfo
import kr.lonelydev.notificationmanager.data.SleepState
import kr.lonelydev.notificationmanager.log.LogStore
import kr.lonelydev.notificationmanager.shizuku.ShizukuStatus

enum class AppFilter { ALL, ALLOWED, BLOCKED }

data class AppListUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val apps: List<AppInfo> = emptyList(),
    val query: String = "",
    val filter: AppFilter = AppFilter.ALL,
    val showSystem: Boolean = false,
    val showNoPermission: Boolean = true,
    val pending: Set<String> = emptySet(),
    val sleepingOnly: Boolean = false,
) {
    /** 검색어·시스템 앱 설정까지 적용한 목록 (탭 개수 계산 기준) */
    private val base: List<AppInfo> by lazy {
        val q = query.trim()
        apps.filter { app ->
            (showSystem || !app.isSystem) &&
                (!sleepingOnly || app.sleepState != SleepState.NONE) &&
                (q.isEmpty() || app.label.contains(q, ignoreCase = true) || app.packageName.contains(q, ignoreCase = true))
        }
    }

    val allCount: Int by lazy { base.count { showNoPermission || it.requestsNotificationPermission } }
    val allowedCount: Int by lazy { base.count { it.requestsNotificationPermission && it.notificationAllowed } }
    val blockedCount: Int by lazy { base.count { it.requestsNotificationPermission && !it.notificationAllowed } }

    val visibleApps: List<AppInfo> by lazy {
        when (filter) {
            AppFilter.ALL -> base.filter { showNoPermission || it.requestsNotificationPermission }
            AppFilter.ALLOWED -> base.filter { it.requestsNotificationPermission && it.notificationAllowed }
            AppFilter.BLOCKED -> base.filter { it.requestsNotificationPermission && !it.notificationAllowed }
        }
    }
}

class AppListViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as NotificationManagerApp
    private val repository = app.repository
    private val shizuku = app.shizukuManager
    private val prefs = application.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        AppListUiState(
            showSystem = prefs.getBoolean(KEY_SHOW_SYSTEM, false),
            showNoPermission = prefs.getBoolean(KEY_SHOW_NO_PERMISSION, true),
        ),
    )
    val uiState: StateFlow<AppListUiState> = _uiState

    val shizukuStatus: StateFlow<ShizukuStatus> = shizuku.status

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        refresh()
        // Shizuku가 나중에 연결되면 절전 앱 정보까지 포함해 다시 읽는다
        viewModelScope.launch {
            var wasConnected = shizuku.status.value == ShizukuStatus.CONNECTED
            shizuku.status.collect { status ->
                val connected = status == ShizukuStatus.CONNECTED
                if (connected && !wasConnected) refresh(force = true)
                wasConnected = connected
            }
        }
    }

    /** 화면이 다시 보일 때: 설정 앱에서 직접 바꾼 경우를 반영 */
    fun onResume() {
        shizuku.refresh()
        if (!_uiState.value.loading) refresh()
    }

    fun refresh(userInitiated: Boolean = false, force: Boolean = false) {
        if (loadJob?.isActive == true) {
            if (!force) return
            loadJob?.cancel()
        }
        if (userInitiated) shizuku.refresh()
        _uiState.update { it.copy(refreshing = userInitiated) }
        loadJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.loadApps() } }
            result.onFailure { LogStore.error("앱 목록 조회 실패", it.stackTraceToString()) }
            _uiState.update { state ->
                val loaded = result.getOrNull()
                if (loaded == null) {
                    state.copy(loading = false, refreshing = false)
                } else {
                    // 변경 중인 앱은 낙관적 상태를 유지
                    val current = state.apps.associateBy { it.packageName }
                    val merged = loaded.map { a ->
                        if (a.packageName in state.pending) current[a.packageName] ?: a else a
                    }
                    state.copy(loading = false, refreshing = false, apps = merged)
                }
            }
        }
    }

    fun setQuery(query: String) = _uiState.update { it.copy(query = query) }

    fun setFilter(filter: AppFilter) = _uiState.update { it.copy(filter = filter) }

    fun setShowSystem(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_SYSTEM, show).apply()
        _uiState.update { it.copy(showSystem = show) }
    }

    fun setShowNoPermission(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_NO_PERMISSION, show).apply()
        _uiState.update { it.copy(showNoPermission = show) }
    }

    fun setSleepingOnly(only: Boolean) = _uiState.update { it.copy(sleepingOnly = only) }

    fun requestShizukuPermission() {
        if (!shizuku.requestPermission()) {
            sendMessage(getApplication<Application>().getString(R.string.shizuku_permission_denied_permanently))
        }
    }

    fun setNotificationAllowed(target: AppInfo, allow: Boolean) {
        val ctx = getApplication<Application>()
        if (shizuku.status.value != ShizukuStatus.CONNECTED) {
            sendMessage(ctx.getString(R.string.toggle_need_shizuku))
            return
        }
        val pkg = target.packageName
        if (pkg in _uiState.value.pending) return

        // 낙관적 반영
        _uiState.update { state ->
            state.copy(
                apps = state.apps.map { if (it.packageName == pkg) it.copy(notificationAllowed = allow) else it },
                pending = state.pending + pkg,
            )
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { repository.setNotificationAllowed(pkg, allow) }
            }
            val actual = withContext(Dispatchers.IO) {
                runCatching { repository.logDiagnostics(pkg) }
                repository.isAllowed(pkg)
            }
            _uiState.update { state ->
                state.copy(
                    apps = state.apps.map { if (it.packageName == pkg) it.copy(notificationAllowed = actual) else it },
                    pending = state.pending - pkg,
                )
            }
            val error = result.exceptionOrNull()
            when {
                error != null -> sendMessage(ctx.getString(R.string.toggle_failed, target.label, error.message ?: "?"))
                actual != allow -> {
                    LogStore.error("${target.label}: 명령 후 상태 불일치 (기대 $allow, 실제 $actual)")
                    sendMessage(ctx.getString(R.string.toggle_not_applied, target.label))
                }
                allow && target.sleepState == SleepState.DEEP_SLEEPING -> {
                    LogStore.info("허용 완료(초절전 앱): $pkg")
                    sendMessage(ctx.getString(R.string.allowed_but_deep_sleeping, target.label))
                }
                allow && target.sleepState == SleepState.SLEEPING -> {
                    LogStore.info("허용 완료(절전 앱): $pkg")
                    sendMessage(ctx.getString(R.string.allowed_but_sleeping, target.label))
                }
                else -> LogStore.info("${if (allow) "허용" else "차단"} 완료: $pkg")
            }
        }
    }

    /** 행 길게 누르기: 현재 시스템 상태를 로그에 기록 */
    fun diagnose(target: AppInfo) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { repository.logDiagnostics(target.packageName) } }
            sendMessage(getApplication<Application>().getString(R.string.diagnose_logged, target.label))
        }
    }

    /** 메뉴: 절전/초절전 관련 설정값을 로그에 기록 */
    fun diagnosePower() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { repository.logPowerDiagnostics() }
                    .onFailure { LogStore.error("절전 설정 진단 실패", it.stackTraceToString()) }
            }
            sendMessage(getApplication<Application>().getString(R.string.power_diagnose_logged))
        }
    }

    private fun sendMessage(message: String) {
        _messages.trySend(message)
    }

    companion object {
        private const val KEY_SHOW_SYSTEM = "show_system"
        private const val KEY_SHOW_NO_PERMISSION = "show_no_permission"
    }
}
