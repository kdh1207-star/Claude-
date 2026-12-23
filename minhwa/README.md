# 민화교실

민화 수업 수강생 관리 안드로이드 앱 (안드로이드 9 이상).

- 수강생 목록: 실명, 수강 시작일, 수강신청서 버튼
- 수강생 상세: 작품을 최신순으로 표시. 사진 여러 장, 시작한 날/끝낸 날, 비고
- 수강신청서: 종이 신청서를 사진으로 등록 (여러 장, 최근 것이 위)

## 구조
- `ui/`: 화면
- `data/Db.kt`: 저장 구조 (Room). 바꿀 때는 버전을 올리고 Migration을 추가해야 기존 데이터가 남는다.

## 데이터
모든 기록은 폰 안에만 저장된다. 앱에 인터넷 권한이 없다.
구글 자동 백업에는 글 기록만 포함되고 사진은 포함되지 않는다(25MB 제한).

## 빌드
`./gradlew testDebugUnitTest assembleRelease` → `app/build/outputs/apk/release/app-release.apk`

업데이트를 기존 앱 위에 설치하려면 항상 같은 키로 서명해야 한다. 키(`minhwa.keystore`, `signing.properties`)는
저장소에 없으므로 따로 보관하고, 빌드할 때 `minhwa/signing/`에 넣는다. 없으면 디버그 키로 서명된다.
