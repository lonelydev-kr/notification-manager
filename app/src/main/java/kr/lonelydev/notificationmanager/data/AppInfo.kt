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
    /** 삼성 배터리 '백그라운드 사용 제한' 상태 */
    val sleepState: SleepState = SleepState.NONE,
)

enum class SleepState {
    NONE,
    /** 절전 앱: 백그라운드 실행 제한 (RUN_ANY_IN_BACKGROUND = ignore). Shizuku 연결 시에만 판별 */
    SLEEPING,
    /** 초절전 앱: 패키지 enabled 설정이 DISABLED_UNTIL_USED(4) 등 비활성화 상태. 앱이 실행되지 않아 알림도 오지 않음 */
    DEEP_SLEEPING,
}
