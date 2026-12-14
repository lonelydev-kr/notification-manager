# 알림 관리 앱 (notification-manager)

안드로이드 기기에 설치된 모든 앱의 알림 허용/차단 상태를 한눈에 보고, 토글로 바로 바꾸는 개인용 앱.

## 대상 환경

- 기기: 갤럭시 Z 폴드7 (Android 16 / One UI 8 이상)
- 용도: 본인 폰 전용 (플레이스토어 배포 계획 없음)
- 빌드: 로컬 Android Studio 없이 **GitHub Actions**로 APK 빌드 (비공개 저장소)

## 핵심 원리

- Android 13(API 33)부터 앱의 알림 허용 = `android.permission.POST_NOTIFICATIONS` 런타임 권한 부여 상태.
  설정 앱의 "알림 허용" 스위치도 이 권한을 바꾼다.
- 일반 앱은 다른 앱의 권한을 바꿀 수 없으므로 **Shizuku**로 shell(ADB) 권한을 얻어 처리한다. 루팅 불필요.
- **상태 읽기**: `PackageManager.checkPermission(POST_NOTIFICATIONS, packageName)` (공개 API, Shizuku 불필요).
  모든 앱을 보려면 `QUERY_ALL_PACKAGES` 권한 필요.
- **상태 쓰기**: Shizuku `UserService`(shell uid로 실행되는 별도 프로세스) 안에서 아래 명령 실행.
  - 차단: `pm revoke <pkg> android.permission.POST_NOTIFICATIONS`
    + `pm set-permission-flags <pkg> android.permission.POST_NOTIFICATIONS user-set user-fixed` (앱이 다시 권한 요청 못 하게)
  - 허용: `pm grant <pkg> android.permission.POST_NOTIFICATIONS`
    + `pm set-permission-flags <pkg> android.permission.POST_NOTIFICATIONS user-set`
    + `pm clear-permission-flags <pkg> android.permission.POST_NOTIFICATIONS user-fixed`
  - 숨은 API 리플렉션보다 이 방식을 우선한다 (버전 변화에 강함).

## 기능 범위 (v1)

1. **전체 앱 목록**: 각 앱의 알림 상태 표시, 행 오른쪽 토글로 허용/차단
2. **허용 / 차단 화면**: 상단 탭 `전체 | 허용 | 차단`으로 구분해서 보기
3. **검색**: 앱 이름 / 패키지명
4. **시스템 앱**: 기본 숨김, 설정(또는 메뉴)에서 표시 켜기
5. **Shizuku 상태 표시**: 미설치 / 미실행 / 권한 미허용 / 연결됨. 연결 안 되면 토글 비활성화 + 안내 문구,
   행을 누르면 해당 앱의 시스템 알림 설정 화면으로 이동(`Settings.ACTION_APP_NOTIFICATION_SETTINGS`)

### v1에서 제외

- 알림 채널(카테고리) 단위 제어
- 보안 폴더(사용자 150), 듀얼 메신저(사용자 95) 앱. 기본 사용자(0)만 대상
- NotificationListenerService 기반 "가로채기" 모드 (추후 보조 모드로 검토)
- 프리셋, 백업

## UI

- 행: [앱 아이콘] [앱 이름 / 패키지명(작게)] ……… [토글]
- 토글 변경 즉시 반영, 실패 시 원래 상태로 되돌리고 스낵바로 오류 표시
- `POST_NOTIFICATIONS`를 요청하지 않는 앱은 토글 대신 "알림 권한 없음" 표시 (필터 대상에서 별도 처리)
- 폴드 대응: 커버 화면(좁음)과 메인 화면(넓음) 모두 자연스럽게. `WindowSizeClass` 기반 반응형
- Material 3, 다크 모드 지원, UI 문자열은 한국어 (`strings.xml`)
- 앱 화면이 다시 보일 때(onResume) 상태 새로고침 — 사용자가 설정 앱에서 직접 바꾼 경우 대비

## 기술 스택

- Kotlin, Jetpack Compose, Material 3
- MVVM: `ViewModel` + `StateFlow`, 코루틴 (권한 변경은 `Dispatchers.IO`)
- Shizuku: `dev.rikka.shizuku:api`, `dev.rikka.shizuku:provider` (최신 안정 버전 확인 후 사용)
- AIDL로 UserService 인터페이스 정의 (`buildFeatures { aidl = true }`)
- `minSdk 33`, `targetSdk`/`compileSdk`는 최신 안정 API
- 의존성은 `gradle/libs.versions.toml`(버전 카탈로그)로 관리

## 패키지 구조 (예정)

```
app/src/main/java/<package>/
  data/        AppInfo 모델, AppRepository (앱 목록·권한 상태 조회)
  shizuku/     ShizukuManager (상태·권한 요청·UserService 바인딩), PermissionUserService
  ui/          MainActivity, AppListScreen, 컴포넌트, 테마
  ui/viewmodel AppListViewModel
app/src/main/aidl/<package>/IPermissionService.aidl
```

## GitHub Actions 빌드

- 워크플로: `.github/workflows/build.yml`
- 트리거: `main` 푸시, PR, 수동 실행(`workflow_dispatch`), `v*` 태그
- JDK 17, Gradle 캐시 사용, `./gradlew assembleRelease`
- 산출물: Actions 아티팩트로 APK 업로드. `v*` 태그면 GitHub Release에 APK 첨부 (폰에서 Obtainium으로 업데이트)
- **서명 키 고정 필수** (빌드마다 키가 바뀌면 업데이트 설치 실패). Secrets:
  - `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`
  - 워크플로에서 base64 디코딩 → 임시 파일 → `signingConfigs.release`에서 환경변수로 읽기
  - Secrets가 없으면 디버그 서명으로 빌드되게 해서 워크플로가 실패하지 않게 할 것

## 작업 규칙

- 사용자와의 대화·설명은 **한국어**로.
- 키스토어(`*.jks`, `*.keystore`), `local.properties`, 비밀번호는 절대 커밋하지 않는다. `.gitignore`에 포함.
- 로컬에 Android SDK가 없으면 빌드 검증은 GitHub Actions 결과로 한다. 푸시 후 실패 로그를 확인하고 수정.
- 실기기 디버깅이 어려우므로 앱 안에 **로그 화면**(최근 Shizuku 명령, 결과, 오류)을 둔다.
- 권한 변경 시 대상 앱 프로세스가 종료될 수 있음을 염두에 둔다 (정상 동작).
- 큰 변경 전에는 계획을 먼저 설명하고 확인을 받는다.

## 실기기 확인 항목 (첫 빌드 후)

- [ ] Shizuku 연결 (삼성 "자동 차단기"가 켜져 있으면 무선 디버깅이 막힐 수 있음)
- [ ] 차단 토글 후 설정 앱의 해당 앱 알림 스위치가 꺼지는지
- [ ] 허용 토글 후 다시 켜지는지, 앱이 권한을 재요청하지 않는지
- [ ] targetSdk 32 이하 구형 앱도 동일하게 동작하는지
- [ ] 커버 화면 / 메인 화면 레이아웃
- [ ] 재부팅 후 Shizuku 꺼진 상태에서 앱이 죽지 않고 안내를 띄우는지
