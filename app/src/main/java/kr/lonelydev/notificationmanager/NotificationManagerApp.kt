package kr.lonelydev.notificationmanager

import android.app.Application
import kr.lonelydev.notificationmanager.data.AppRepository
import kr.lonelydev.notificationmanager.shizuku.ShizukuManager

class NotificationManagerApp : Application() {

    lateinit var shizukuManager: ShizukuManager
        private set
    lateinit var repository: AppRepository
        private set

    override fun onCreate() {
        super.onCreate()
        shizukuManager = ShizukuManager(this).also { it.start() }
        repository = AppRepository(this, shizukuManager)
    }
}
