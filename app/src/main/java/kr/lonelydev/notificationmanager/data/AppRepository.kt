package kr.lonelydev.notificationmanager.data

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import kr.lonelydev.notificationmanager.log.LogStore
import kr.lonelydev.notificationmanager.shizuku.ShizukuManager
import java.text.Collator
import java.util.Locale

class AppRepository(
    private val context: Context,
    private val shizuku: ShizukuManager,
) {
    private val pm: PackageManager get() = context.packageManager

    /** 현재 사용자(기본 0)의 user id. pm 명령의 --user 인자로 사용. */
    private val userId: Int = Process.myUid() / 100_000

    /** 설치된 모든 앱과 알림 권한 상태. 블로킹 — IO 스레드에서 호출. */
    fun loadApps(): List<AppInfo> {
        val packages = pm.getInstalledPackages(
            PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
        )
        val collator = Collator.getInstance(Locale.KOREAN)
        return packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            if (pkg.packageName == context.packageName) return@mapNotNull null
            val requests = pkg.requestedPermissions?.contains(POST_NOTIFICATIONS) == true
            AppInfo(
                packageName = pkg.packageName,
                label = appInfo.loadLabel(pm).toString().ifBlank { pkg.packageName },
                isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                requestsNotificationPermission = requests,
                notificationAllowed = requests && isAllowed(pkg.packageName),
                targetSdk = appInfo.targetSdkVersion,
            )
        }.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    fun isAllowed(packageName: String): Boolean =
        pm.checkPermission(POST_NOTIFICATIONS, packageName) == PackageManager.PERMISSION_GRANTED

    /**
     * Shizuku(shell 권한)로 알림 권한 변경. 블로킹 — IO 스레드에서 호출.
     * 실패하면 예외를 던진다 (메시지는 사용자에게 보여줄 요약).
     */
    fun setNotificationAllowed(packageName: String, allow: Boolean) {
        val user = userId.toString()
        val commands = if (allow) {
            listOf(
                // user-fixed가 남아 있으면 먼저 해제
                listOf(PM, "clear-permission-flags", "--user", user, packageName, POST_NOTIFICATIONS, "user-fixed"),
                listOf(PM, "grant", "--user", user, packageName, POST_NOTIFICATIONS),
                listOf(PM, "set-permission-flags", "--user", user, packageName, POST_NOTIFICATIONS, "user-set"),
            )
        } else {
            listOf(
                listOf(PM, "revoke", "--user", user, packageName, POST_NOTIFICATIONS),
                // 앱이 다시 권한을 요청하지 못하게
                listOf(PM, "set-permission-flags", "--user", user, packageName, POST_NOTIFICATIONS, "user-set", "user-fixed"),
            )
        }
        LogStore.info("${if (allow) "허용" else "차단"} 시작: $packageName")
        for (cmd in commands) {
            val shown = cmd.drop(1).joinToString(" ")
            val result = try {
                shizuku.execute(cmd)
            } catch (t: Throwable) {
                LogStore.error("pm $shown", t.stackTraceToString())
                throw IllegalStateException(t.message ?: t.javaClass.simpleName, t)
            }
            val output = listOf(result.stdout, result.stderr).filter { it.isNotBlank() }.joinToString("\n")
            if (result.isSuccess) {
                LogStore.command("pm $shown → 성공", output)
            } else {
                LogStore.error("pm $shown → 종료코드 ${result.exitCode}", output)
                val summary = result.stderr.lineSequence().firstOrNull { it.isNotBlank() }
                    ?: "종료코드 ${result.exitCode}"
                throw IllegalStateException(summary)
            }
        }
    }

    /**
     * 진단용: 시스템이 실제로 기록한 권한·플래그·앱옵스·알림 상태를 로그에 남긴다.
     * 블로킹 — IO 스레드에서 호출. Shizuku가 연결되지 않았으면 checkPermission 결과만 기록.
     */
    fun logDiagnostics(packageName: String) {
        val sb = StringBuilder()
        sb.append("checkPermission(앱 화면 기준): ")
            .append(if (isAllowed(packageName)) "GRANTED" else "DENIED")
        // 패키지명은 [A-Za-z0-9._]만 허용되므로 셸 인자로 안전하지만 한 번 더 확인
        if (shizuku.status.value == kr.lonelydev.notificationmanager.shizuku.ShizukuStatus.CONNECTED &&
            packageName.matches(Regex("[A-Za-z0-9._]+"))
        ) {
            val probes = listOf(
                "dumpsys package" to "dumpsys package $packageName | grep -A1 -E 'POST_NOTIFICATIONS|User 0:'",
                "appops" to "cmd appops get $packageName POST_NOTIFICATION",
                "notification" to "dumpsys notification | grep -E 'AppSettings: $packageName|$packageName \\(' | head -5",
            )
            for ((title, script) in probes) {
                val text = try {
                    val r = shizuku.execute(listOf("/system/bin/sh", "-c", script))
                    listOf(r.stdout, r.stderr).filter { it.isNotBlank() }.joinToString("\n").ifBlank { "(출력 없음)" }
                } catch (t: Throwable) {
                    "실패: $t"
                }
                sb.append("\n[").append(title).append("]\n").append(text.trim())
            }
        }
        LogStore.info("진단: $packageName", sb.toString())
    }

    companion object {
        const val POST_NOTIFICATIONS = Manifest.permission.POST_NOTIFICATIONS
        private const val PM = "/system/bin/pm"
    }
}
