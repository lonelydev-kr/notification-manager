package kr.lonelydev.notificationmanager.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kr.lonelydev.notificationmanager.BuildConfig
import kr.lonelydev.notificationmanager.IPermissionService
import kr.lonelydev.notificationmanager.log.LogStore
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    NO_PERMISSION,
    CONNECTING,
    CONNECTED,
}

data class CommandResult(val exitCode: Int, val stdout: String, val stderr: String) {
    val isSuccess get() = exitCode == 0
}

/** Shizuku 상태 추적, 권한 요청, UserService 바인딩을 담당. */
class ShizukuManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())

    private val _status = MutableStateFlow(ShizukuStatus.NOT_RUNNING)
    val status: StateFlow<ShizukuStatus> = _status

    @Volatile
    private var service: IPermissionService? = null

    @Volatile
    private var binding = false

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, PermissionUserService::class.java.name),
    )
        .daemon(false)
        .processNameSuffix("permission")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            binding = false
            if (binder != null && binder.pingBinder()) {
                service = IPermissionService.Stub.asInterface(binder)
                LogStore.info("Shizuku UserService 연결됨")
            } else {
                LogStore.error("Shizuku UserService 바인더가 유효하지 않음")
            }
            refresh()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            binding = false
            service = null
            LogStore.info("Shizuku UserService 연결 끊김")
            refresh()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        LogStore.info("Shizuku 바인더 수신")
        refresh()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        LogStore.info("Shizuku 바인더 종료 (Shizuku 중지됨)")
        service = null
        binding = false
        refresh()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            LogStore.info("Shizuku 권한 요청 결과: ${if (granted) "허용" else "거부"}")
            refresh()
        }
    }

    fun start() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refresh()
    }

    /** 현재 상태를 다시 계산하고, 필요하면 UserService 바인딩을 시작한다. 어느 스레드에서 불러도 된다. */
    fun refresh() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { refresh() }
            return
        }
        val newStatus = computeStatus()
        if (newStatus == ShizukuStatus.CONNECTING && !binding) {
            bindService()
        }
        _status.value = newStatus
    }

    private fun computeStatus(): ShizukuStatus {
        val alive = try {
            Shizuku.pingBinder()
        } catch (t: Throwable) {
            false
        }
        if (!alive) {
            return if (isShizukuInstalled()) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
        }
        val granted = try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (t: Throwable) {
            LogStore.error("Shizuku 권한 확인 실패", t.toString())
            false
        }
        if (!granted) return ShizukuStatus.NO_PERMISSION
        val svc = service
        return if (svc != null && svc.asBinder().pingBinder()) ShizukuStatus.CONNECTED else ShizukuStatus.CONNECTING
    }

    private fun bindService() {
        binding = true
        try {
            LogStore.info("Shizuku UserService 바인딩 시작")
            Shizuku.bindUserService(userServiceArgs, connection)
        } catch (t: Throwable) {
            binding = false
            LogStore.error("Shizuku UserService 바인딩 실패", t.stackTraceToString())
        }
    }

    private fun isShizukuInstalled(): Boolean = try {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** @return false면 사용자가 '다시 묻지 않음'으로 거부한 상태라 요청 창을 띄울 수 없음 */
    fun requestPermission(): Boolean {
        return try {
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                LogStore.error("Shizuku 권한이 영구 거부됨")
                false
            } else {
                Shizuku.requestPermission(REQUEST_CODE)
                true
            }
        } catch (t: Throwable) {
            LogStore.error("Shizuku 권한 요청 실패", t.toString())
            false
        }
    }

    /** shell 권한으로 명령 실행. 블로킹 호출이므로 IO 디스패처에서 부를 것. */
    fun execute(command: List<String>): CommandResult {
        val svc = service ?: throw IllegalStateException("Shizuku UserService가 연결되지 않았습니다")
        val bundle = svc.execute(command.toTypedArray())
        return CommandResult(
            exitCode = bundle.getInt(PermissionUserService.KEY_EXIT_CODE, -1),
            stdout = bundle.getString(PermissionUserService.KEY_STDOUT).orEmpty(),
            stderr = bundle.getString(PermissionUserService.KEY_STDERR).orEmpty(),
        )
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE = 1001
    }
}
