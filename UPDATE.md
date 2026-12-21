# TVZOA 앱 업데이트

MTV와 독립된 TVZOA 전용 키를 사용합니다. 설치 후 설정 → 앱 업데이트 → 최신 버전 확인 → 앱 업데이트로 진행합니다.
홈의 설정 버튼(휴대폰), 태블릿 설정의 기타 설정 또는 TV 왼쪽 메뉴의 설정에서 접근할 수 있습니다.
백그라운드에서 자동 확인이나 다운로드를 하지 않습니다. 최초 설치 권한을 허용한 후 Android 시스템 설치 창에서 확인합니다.

## 최초 1회 서명 등록 (Termux)

기존 Termux와 기존 GitHub CLI 로그인을 재사용할 수 있습니다.
아직 필요한 도구가 없다면 `pkg install gh openjdk-17 python`을 실행하고, 로그인되어 있지 않으면 `gh auth login --hostname github.com`을 실행합니다.

```sh
curl -fLo "$HOME/tvzoa-setup-signing.sh" https://raw.githubusercontent.com/hhyk-627/tvzoa-browser/main/tools/setup-signing.sh
bash "$HOME/tvzoa-setup-signing.sh"
```

- 이 스크립트는 TVZOA 전용 키를 기기에 생성하고 GitHub 암호화 Actions Secret `TVZOA_SIGNING_BUNDLE`에 등록합니다. 키와 비밀번호를 채팅, Git 소스, 일반 파일 공유에 올리지 마세요.
- 기존 키 파일 또는 등록된 Secret을 덮어쓰지 않습니다. 키가 이미 등록된 경우 Actions에서 직접 빌드하세요.
- `$HOME/.tvzoa-signing/tvzoa-release.p12`와 비밀번호는 안전하게 별도 백업하세요. 키를 잃거나 바꾸면 기존 설치에 업데이트할 수 없습니다.
- 최초 정식 서명 APK는 기존 임시 디버그 서명 APK와 다릅니다. 기존 앱이 다른 서명이면 Android에서 덮어쓰기를 거부합니다. 기존 앱을 삭제하면 앱 내부 시청기록·설정이 삭제될 수 있으므로 먼저 기록을 보관하고 최초 정식 APK를 설치하세요. 이후 동일 키로 서명된 업데이트는 기존 데이터를 유지합니다.
- 빌드는 GitHub [Actions](https://github.com/hhyk-627/tvzoa-browser/actions), 정식 APK는 [Releases](https://github.com/hhyk-627/tvzoa-browser/releases/latest)에서 확인합니다. Secret이 없는 경우 디버그 테스트 APK만 생성합니다.
- 배포 APK는 패키지명, 증가하는 버전, 크기, SHA-256 및 현재 설치된 앱과 일치하는 서명을 검증한 뒤 Android 설치 프로그램으로 전달합니다.
