# mobile-app-usim (eSIM 도우미)

물리 USIM을 사용하는 Android 사용자가 선물받은 eSIM을 안전하게 설정하고 문제를 해결하도록 돕는 **모바일 반응형 네이티브 Android 앱**(Kotlin + Jetpack Compose, 단일 `:app` 모듈)입니다.

## 주요 특징

- **모바일 환경 전면 대응**
  - Edge-to-edge(`enableEdgeToEdge()`) + `WindowInsets.safeDrawing` (상태바, 제스처/내비게이션 바, 노치/펀치홀 대응)
  - 소형 폰(`< 360dp`), 일반 폰(`360–599dp`), 가로 모드, 분할 화면, 폴더블/태블릿(`maxWidth = 640dp` 중앙 정렬) 대응
  - `imePadding()` + `adjustResize`로 소프트 키보드 대응
  - 화면 높이가 낮거나(`< 560dp`) 글꼴 크기가 큰 경우(`>= 1.5x`) 하단 CTA 바를 스크롤 영역으로 자동 이동
  - 200% 큰 글꼴, 한국어 친화 줄 간격(`~1.45×`), 줄바꿈 허용, 최소 `56dp` 터치 영역, 고대비 라이트/다크 Material 3 테마
  - TalkBack heading / liveRegion / 색상 비의존 상태 배지(아이콘+테두리+텍스트)
- **엄격한 로컬 개인정보 경계**
  - `INTERNET`, `CAMERA`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_PHONE_STATE` 권한 미사용 (`INTERNET`은 `tools:node="remove"`로 제거)
  - `android:allowBackup="false"`, QR/코드 입력 화면 `FLAG_SECURE` 적용
  - SGP.22 v2.5 `LPA:` 봉투/본문 분리 파싱, 1회용 `OneUseActivationSubmission`, 10 MiB / 4096px / 5초 논리 타임아웃 오프라인 ML Kit 디코딩
  - `switchAfterDownload = false` 고정으로 활성 물리 USIM 보호
- **실기기 사전 검증 프로브 보존**
  - `activation-feasibility-probe/`: 기존 서명 프로브 프로젝트 유지
  - 플레이스토어 출시 전 실기기 2종(API 29+ 및 최신 OS) 검증 매트릭스는 `docs/activation-feasibility-matrix.md`, `docs/oem-capability-matrix.md` 참조

## 빌드 및 검증

Android SDK 35 환경에서 다음 명령을 실행합니다.

```bash
# 루트 제품 앱 단위 테스트, Lint, Debug APK, Instrumented 테스트 컴파일
./gradlew testDebugUnitTest lintDebug assembleDebug compileDebugAndroidTestKotlin --no-daemon

# 기존 사전 검증 프로브 단위 테스트
bash activation-feasibility-probe/gradlew -p activation-feasibility-probe testDebugUnitTest --no-daemon
```
