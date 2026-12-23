# 폰 커서 (Phone Cursor)

Claude가 안드로이드폰을 직접 조작하고, 그 모습을 화면 위 커서로 보여 주는 앱입니다.

> [!WARNING]
> **개발 중입니다.** 코드는 컴파일되지만 자동 테스트를 끝까지 돌리지 못했고, 실제 휴대폰에서 실행해 보지 않았습니다. 설치용 APK도 아직 없습니다.
> 이 앱은 화면을 읽고 누를 수 있는 강한 권한을 씁니다. 보안 검사를 받지 않았으니 중요한 휴대폰에서는 쓰지 마세요.

## 원본 프로젝트

[Android Remote Control MCP](https://github.com/danielealbano/android-remote-control-mcp) (Daniele Salvatore Albano) v1.14.0을 2026년 12월에 수정한 버전입니다. 화면 읽기, 조작, 서버 기능은 대부분 원본의 것입니다. 원본 프로젝트와 공식적인 관계는 없으며, 원본 설명서는 [README.upstream.md](README.upstream.md)에 있습니다.

## 바꾼 점

- **커서:** "Claude 작업 중" 이름표가 달린 커서가 누를 곳으로 먼저 움직입니다.
- **정지 버튼:** 화면의 빨간 버튼이나 알림에서 바로 멈춥니다.
- **민감한 앱 차단:** 은행, 결제, 투자, 비밀번호 앱이 떠 있으면 읽거나 누르지 않습니다. 앱 이름으로 구분하므로 빠지는 앱이 있을 수 있고, 브라우저로 연 은행 사이트는 막지 못합니다.
- **비밀번호 칸:** 글 입력을 거부합니다.
- **위험한 기능:** 문자 전송, 전화 걸기, 파일 삭제 등은 처음에 꺼져 있습니다.
- **연결:** 원본의 무료 터널은 원본 서명 앱에서만 되므로 Cloudflare 터널을 씁니다. 무료 터널은 켤 때마다 주소가 바뀝니다. ngrok은 뺐습니다.

## 필요한 것

- Android 13 이상, 64비트(arm64) 휴대폰
- 빌드: JDK 17, Android SDK 37, Python 3, `app/src/main/jniLibs/arm64-v8a/libcloudflared.so` ([빌드 안내](docs/guides/build-from-source.md))

```
./gradlew :app:assembleFossDebug
```

## 라이선스

원본과 같은 [GPL v3 이상](LICENSE.md)입니다. 다른 구성 요소는 [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)에 있습니다.
