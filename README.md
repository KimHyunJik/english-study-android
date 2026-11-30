# 영어 스터디 · Android

첨부 교재의 흰 바탕, 초록 UNIT 리본, 연두색 STEP 띠와 문장 구분선을 반영한 개인 영어회화 학습 앱입니다.

## 설치

[최신 릴리즈](https://github.com/KimHyunJik/english-study-android/releases/latest)에서 `english-study.apk`를 내려받아 안드로이드 기기에 설치합니다. Android 8.0 이상을 지원합니다. 처음 설치할 때 브라우저 또는 파일 앱에 APK 설치를 허용해야 할 수 있습니다.

## 학습

- 1강: 기본 6문장, 확장 8문장, 응용 16문장
- UNIT 설명과 기본 패턴은 STEP 1에서만 표시
- 영어 힌트 아래 한글 뜻 표시
- 문장 오른쪽 체크 칸 없음
- 영어 문장 입력과 예시 보기/가리기
- 학습 단계와 작성한 문장은 기기에 자동 저장
- 강의 목록에서 강의를 선택해 이어서 학습
- 강의와 화면은 앱에 포함되어 인터넷 없이 사용 가능

완성 문장은 사용자가 제공한 힌트로 구성한 예시입니다. 원문 정답 페이지와 MP3 음원은 포함하지 않았습니다. 데이터를 지우거나 앱을 삭제하면 기기 내 학습 기록도 삭제됩니다. 정상적인 앱 업데이트는 기록을 유지합니다.

## 업데이트

앱을 열면 GitHub의 최신 정식 릴리즈를 확인합니다. 상단 `업데이트` 버튼으로 직접 확인할 수도 있습니다.

1. 새 버전 안내에서 다운로드를 선택합니다.
2. 앱이 APK의 SHA-256, 패키지 이름, versionCode, 현재 앱과 동일한 서명 인증서를 검증합니다.
3. 필요한 경우 이 앱의 `알 수 없는 앱 설치`를 허용합니다.
4. 안드로이드 시스템 설치 화면에서 업데이트를 확인합니다.

일반 안드로이드 앱은 사용자 확인 없이 APK를 조용히 설치할 수 없습니다. 이 앱의 자동 업데이트는 새 버전 확인과 다운로드·검증 및 시스템 설치 연결을 뜻합니다. GitHub 토큰이나 개인 인증정보는 앱에 포함하지 않습니다.

## 구현 구조

Android Java 셸 안에서 로컬 HTML/CSS/JavaScript로 교재 화면을 표시합니다. WebView는 앱에 포함된 `https://study.local/` 리소스만 열고 외부 페이지 이동을 차단합니다. 학습 데이터는 WebView의 로컬 저장소에 저장합니다. 업데이트 네트워크 및 설치 처리는 네이티브 코드가 담당합니다.

```text
app/src/main/java/   Android 셸 및 APK 업데이트 검증
web/                교재형 학습 화면
content/            강의 데이터
scripts/            강의 검증, APK 릴리즈 정보 생성
.github/workflows/  빌드 검증 및 서명된 APK 자동 릴리즈
version.properties  앱 버전
```

## 강의 추가

`content/lesson-001.json`을 참고해 `content/lesson-002.json`처럼 새 파일을 추가합니다. 파일명과 `id`는 일치해야 합니다. 각 항목에는 `id`, `ko`, `en`, `hints: [{en, ko}]`가 필요합니다. `promptParts`는 한국어 문장을 두 덩어리로 표시할 때 사용합니다. `unit`, `title`, `pattern`, `introduction`, `patternExample`, `stages`도 각 강의에 맞게 수정합니다.

```sh
node scripts/prepare-assets.mjs
```

강의 목록은 데이터에서 자동 생성됩니다. 기존 항목의 ID를 유지하면 이미 작성한 문장이 보존됩니다. 새 강의를 배포하려면 아래 릴리즈 과정을 진행합니다.

## 빌드

JDK 17, Node.js 22 이상, Android SDK 36 / Build Tools 36.0.0이 필요합니다. Android Studio에서 프로젝트 루트를 열거나 Gradle wrapper로 빌드합니다.

```sh
./gradlew assembleDebug
```

릴리즈 빌드는 `signing.properties` 또는 환경변수에 `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`를 설정한 뒤 실행합니다. 서명 키와 비밀번호 파일은 Git에 포함하지 않습니다.

```sh
./gradlew lintRelease assembleRelease
node scripts/release-manifest.mjs
```

## 자동 릴리즈

이 저장소의 GitHub Actions Secrets에는 `SIGNING_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`가 설정되어 있어야 합니다. 업데이트 호환성을 유지하려면 항상 같은 서명 키를 사용해야 합니다.

1. 변경 사항과 `RELEASE_NOTES.md`를 준비합니다.
2. `version.properties`에서 versionCode를 증가시키고 versionName을 변경합니다.
3. 커밋을 push하고 `v1.0.1`처럼 versionName과 같은 태그를 push합니다.
4. Actions가 강의를 검증하고 APK를 빌드·서명한 뒤 `english-study.apk`, `update.json`, `SHA256SUMS.txt`를 릴리즈에 게시합니다.
5. 설치된 앱이 다음 실행 또는 수동 확인 시 새 릴리즈를 감지합니다.

`main` push 및 pull request에서도 빌드와 Android lint를 실행합니다. `workflow_dispatch`로 수동 릴리즈 실행도 가능합니다.
