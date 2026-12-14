package kr.lonelydev.notificationmanager.shizuku

import android.content.Context
import android.os.Bundle
import androidx.annotation.Keep
import kr.lonelydev.notificationmanager.IPermissionService
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/**
 * Shizuku가 shell(uid 2000) 권한으로 띄우는 별도 프로세스에서 실행되는 서비스.
 * 이 클래스 안에서는 앱의 다른 객체(LogStore 등)에 접근할 수 없다 (다른 프로세스).
 */
@Keep
class PermissionUserService() : IPermissionService.Stub() {

    // Shizuku 13+는 Context 생성자를 먼저 찾는다
    @Keep
    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context) : this()

    override fun destroy() {
        exitProcess(0)
    }

    override fun execute(command: Array<out String>?): Bundle {
        val result = Bundle()
        if (command.isNullOrEmpty()) {
            result.putInt(KEY_EXIT_CODE, -1)
            result.putString(KEY_STDERR, "empty command")
            return result
        }
        try {
            val process = ProcessBuilder(*command).start()
            var stderr = ""
            val errThread = thread { stderr = process.errorStream.bufferedReader().use { it.readText() } }
            val stdout = process.inputStream.bufferedReader().use { it.readText() }
            errThread.join()
            val exitCode = process.waitFor()
            result.putInt(KEY_EXIT_CODE, exitCode)
            result.putString(KEY_STDOUT, stdout)
            result.putString(KEY_STDERR, stderr)
        } catch (t: Throwable) {
            result.putInt(KEY_EXIT_CODE, -1)
            result.putString(KEY_STDERR, t.toString())
        }
        return result
    }

    companion object {
        const val KEY_EXIT_CODE = "exitCode"
        const val KEY_STDOUT = "stdout"
        const val KEY_STDERR = "stderr"
    }
}
