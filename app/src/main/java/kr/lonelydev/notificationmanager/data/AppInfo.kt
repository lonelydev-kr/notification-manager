package kr.lonelydev.notificationmanager.data

data class AppInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    /** POST_NOTIFICATIONS를 요청(또는 시스템이 암묵적으로 추가)하는 앱인지 */
    val requestsNotificationPermission: Boolean,
    /** 알림 허용 여부 (= POST_NOTIFICATIONS 부여 상태) */
    val notificationAllowed: Boolean,
    val targetSdk: Int,
)
