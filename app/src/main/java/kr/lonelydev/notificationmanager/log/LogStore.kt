package kr.lonelydev.notificationmanager.log

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

enum class LogLevel { INFO, COMMAND, ERROR }

data class LogEntry(
    val id: Long,
    val timeMillis: Long,
    val level: LogLevel,
    val message: String,
    val detail: String? = null,
)

/** 앱 안 로그 화면용 메모리 로그 (실기기 디버깅 대용). */
object LogStore {
    private const val TAG = "NotiManager"
    private const val MAX_ENTRIES = 300

    private var nextId = 0L
    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries

    fun info(message: String, detail: String? = null) = add(LogLevel.INFO, message, detail)
    fun command(message: String, detail: String? = null) = add(LogLevel.COMMAND, message, detail)
    fun error(message: String, detail: String? = null) = add(LogLevel.ERROR, message, detail)

    fun clear() = _entries.update { emptyList() }

    @Synchronized
    private fun add(level: LogLevel, message: String, detail: String?) {
        val entry = LogEntry(nextId++, System.currentTimeMillis(), level, message, detail?.trim()?.ifEmpty { null })
        when (level) {
            LogLevel.ERROR -> Log.e(TAG, "$message ${detail.orEmpty()}")
            else -> Log.i(TAG, "$message ${detail.orEmpty()}")
        }
        _entries.update { (listOf(entry) + it).take(MAX_ENTRIES) }
    }
}
