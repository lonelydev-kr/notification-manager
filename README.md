# notification-manager

설치된 모든 앱의 알림 허용/차단을 한 화면에서 토글하는 개인용 안드로이드 앱 (Shizuku 사용).
자세한 설계는 [CLAUDE.md](CLAUDE.md) 참고.

## 빌드

로컬 Android Studio 없이 GitHub Actions(`.github/workflows/build.yml`)로 빌드한다.

- `main`, `claude/**` 브랜치 푸시 / PR / 수동 실행 → Actions 아티팩트로 APK 업로드
- `v*` 태그 푸시 → GitHub Release에 APK 첨부 (Obtainium으로 업데이트)

## 서명 키 설정 (최초 1회)

빌드마다 같은 키로 서명해야 업데이트 설치가 된다. 본인 PC에서:

```bash
keytool -genkeypair -v -keystore release.jks -alias notimanager \
  -keyalg RSA -keysize 4096 -validity 36500
base64 -w0 release.jks > release.jks.b64   # macOS: base64 -i release.jks -o release.jks.b64
```

저장소 Settings → Secrets and variables → Actions 에 추가:

| 이름 | 값 |
|---|---|
| `KEYSTORE_BASE64` | `release.jks.b64` 파일 내용 |
| `KEYSTORE_PASSWORD` | 키스토어 비밀번호 |
| `KEY_ALIAS` | `notimanager` (위에서 정한 alias) |
| `KEY_PASSWORD` | 키 비밀번호 |

`release.jks`는 안전한 곳에 백업하고 **저장소에 커밋하지 않는다.** Secrets가 없으면 디버그 키로 서명된다
(빌드마다 키가 달라질 수 있어 업데이트 시 기존 앱 삭제가 필요).

## 사용

1. [Shizuku](https://shizuku.rikka.app/) 설치 → 무선 디버깅으로 시작
2. 이 앱 실행 → "권한 요청"으로 Shizuku 사용 허용
3. 앱 목록의 토글로 알림 허용/차단. 오른쪽 위 메뉴 → "로그 보기"에서 실행한 명령과 결과 확인
