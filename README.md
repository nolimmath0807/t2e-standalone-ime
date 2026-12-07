# T2E 한글 키보드 (`kr.t2e.koreanime`)

Unihertz Titan 2 Elite(Android 16) 물리 키보드 전용으로 설계된 루팅 불필요·Kika 버전 비의존 완전 독립 한글 두벌식 입력기(IME)다.

- **버전** — `v1.2.4` (`versionCode 7`, `dist/t2e-korean-ime.apk`, 145,259 bytes, SHA-256 `fed85ac9e3c93f5a68d1f65f1dba1862874b11b930633580703e9c2c07de69bb`)
- **저장소·배포** — [GitHub 저장소](https://github.com/nolimmath0807/t2e-standalone-ime) ([Releases](https://github.com/nolimmath0807/t2e-standalone-ime/releases)에서 미리 빌드된 APK 바로 내려받기 가능)
- **패키지명** — `kr.t2e.koreanime` (`kr.t2e.koreanime/.T2eImeService`)
- **앱 이름** — `T2E 한글 키보드` (설정 화면 `T2E 한글 키보드 설정`)
- **지원 환경** — Android 8.0 이상(`minSdkVersion 26`, `targetSdkVersion 34`), Unihertz Titan 2 Elite(Android 16) 최적화
- **UI 스타일** — 기본 Graphite 모노크롬 UI(보라·인디고 계열 제거, 4dp 스케일, 1px hairline border, 7종 테마 프리셋 및 커스텀 3색 실시간 반영)
- **빌드 구조** — Gradle 없이 순수 Java + Android `build-tools r34`(`aapt2`, `d8`, `zipalign`, `apksigner`) 로컬 빌드

---

## 개요

Unihertz Titan 2 Elite는 물리 QWERTY 키보드를 탑재했지만 기본 Kika IME에는 한국어 두벌식 물리 입력이 빠져 있다. 기존 개조 방식은 기본 Kika APK를 추출해 smali를 패치해야 하므로 펌웨어의 Kika 버전(`v167`)에 종속되고, 한국어 추천단어·단축어·클립보드·기호 편집 같은 확장 기능을 넣기 어려웠다.

`T2E 한글 키보드`는 Kika에 전혀 의존하지 않는 독립 `InputMethodService` 앱으로 처음부터 구현했다.

- 루팅 없이 별도 패키지로 설치되며 기본 Kika 키보드를 수정하지 않는다.
- 두벌식 한글 조합, 모디파이어, 추천단어 사전, 단축어, 클립보드 히스토리, 설정·테마 색상 엔진 코어(`hangul`, `dict`, `input`, `ClipboardHistory`, `ImeConfig`, `UiTheme`)를 `android.*` 의존성 없는 순수 Java 계층으로 분리해 호스트 JVM에서 바로 검증한다.
- `T2eImeService`가 `onCreateCandidatesView()` 대신 `onCreateInputView()`에서 `CandidateBarView`를 호스팅하는 `InputView` 구조(`onEvaluateFullscreenMode() = false`)를 적용하고, `onShowInputRequested` 오버라이드와 `FieldContext.shouldWakeBarOnKey`·`isPassiveFilterField`, 600ms `recentWake` 창, 90ms 지연 재시도(`requestShowSelf(InputMethod.SHOW_EXPLICIT)`)로 화면 터치 없이 물리 키 입력만으로도 하단 바를 안정적으로 활성화한다(Niagara Launcher 홈 화면 등 비편집 화면에서는 무-재팝업 유지).
- Android 16 환경의 `Session id mismatch` 스테일 세션 방어, `InputType.TYPE_NULL` 더미 연결 비삼킴, IPC·윈도우 테마 예외 보호, 그리고 런처 홈 숨겨진 입력창에서 검색창으로 포커스가 전환될 때의 첫 자소 조합 이어받기(`ComposingHandoff`)를 내장해 실사용 먹통과 첫 글자 분리를 방지한다.
- 보라·인디고 계열을 제거한 기본 Graphite 모노크롬 UI(4dp 스케일, 1px hairline border, 7종 테마 프리셋·커스텀 3색 실시간 적용, 하얀 선 자물쇠 벡터 아이콘) 기반 3층 컴팩트 하단 바(추천단어 줄 + 상시 `1~0` 숫자 줄 + 맥락별 빠른 기호·툴바 메인 바, 3칸 크기 세그먼트), 입력란별 자동 전환(이메일·URL란 자동 영문 및 `@`·`/` 빠른 기호, 비밀번호란 강제 영문·`1~0` 자동, 숫자·전화란 자동 숫자패드), 인라인 클립보드·기호·`123/편집`·이모지 패널, 그리고 7섹션 `T2E 한글 키보드 설정` 앱을 함께 제공한다.

---

## 기존 Kika 개조판(`TitanElite2KOkeyboard`)과의 차이

| 비교 항목 | 기존 Kika 개조판 (`TitanElite2KOkeyboard`) | T2E 한글 키보드 (`t2e-standalone-ime`) |
|---|---|---|
| 아키텍처 및 버전 의존성 | 기본 Kika(`com.iqqijni.bbkeyboard`) `v167` APK 추출·smali 패치 복제판으로 `v167` 버전에 강하게 의존 | Kika와 무관한 `InputView` 호스팅 기반 완전 독립 IME(`kr.t2e.koreanime`)로 Kika `v167` 버전에 비의존 |
| 한국어 추천단어·학습 사전 | Kika 엔진을 EN 상태로 유지해 한국어 추천단어·학습 미지원 | 내장 한/영 사전(`dict_ko.txt`·`dict_en.txt`), 사용자 학습 사전(최대 2,000단어), 후보가 있을 때만 표시되는 상단 추천단어 줄 지원 |
| 3층 하단 바·물리 키 자동 깨우기 | 기본 Kika UI 의존(상시 숫자 줄·맥락별 빠른 기호·자동 숫자패드·크기 조절·테마 변경 미지원) | Graphite 모노크롬 기본 UI·7종 테마 프리셋·커스텀 3색 지원 3층 하단 바(3칸 크기 세그먼트·터치 햅틱), 화면 터치 없이 물리 키 입력만으로 하단 바 활성화, 입력란별 자동 전환(이메일·URL·비밀번호·숫자·전화) |
| 사용자 단축어 | 미지원 | 설정에서 추가·수정·삭제 통합 폼으로 트리거(최대 32자)·확장 문구(최대 500자) 관리, 자모 접두사 매칭·우선 추천 지원 |
| 클립보드 히스토리 | Kika 기본 동작 의존 | 최근 20개(항목당 최대 2,000자) 인라인 클립보드 패널, 탭 붙여넣기, 개별·전체 삭제, 민감 항목 자동 제외 |
| `123/편집` 패널 | 미지원 | `Sym` 패널 내 `123/편집` 탭에서 편집 5종(`전체`·`복사`·`잘라`·`붙여`·`취소`), 방향키 4종, 숫자·기호 키패드 제공 |
| `Sym` 길게 눌러 음성 입력 | 미지원 | `Sym` 키 길게 누름(옵션, 기본 켜짐)과 하단 툴바 `음성` 버튼으로 시스템 음성 입력 호출 |
| 사용자 기호 직접 등록 | 미지원 | `내 기호·이모지 편집`에서 공백 구분으로 기호·이모지 직접 등록 후 `내 기호` 탭에 즉시 반영 |
| 물리 키 단축키 확장 | 두벌식, `Shift`/길게 누름, `Alt+Space` 전환 중심 | 한/영 전환 키 4종(`Alt+Space`·`Fn`·`Shift+Space`·`Ctrl+Space`), `Alt`/`Shift` sticky·락(하얀 선 자물쇠 아이콘) 및 배지 탭 해제, `ESC` 조합·패널 닫기, `Ctrl`/`Fn` 홀드 편집·`I/J/K/L` 커서 이동, 물리 키 후보 선택 지원 |
| 설정 앱·테마·즉석 테스트 | 별도 설정 앱 없음 | 4dp 스케일 7섹션 설정 앱(외부 muted 섹션 라벨, 6dp 원형 상태 닷, 7종 테마 프리셋·실시간 커스텀 3색 다이얼로그, 3칸 바 크기 세그먼트, 네이티브 리스트 행, 키캡+설명 단축키 안내, 6종 즉석 입력 테스트 칩) 제공 |
| 로컬 빌드 및 배포 | 기기 연결 후 `decode-patch.sh`로 원본 APK 추출 필요 | 기기 없이 로컬에서 테스트(`test.sh`, 12개 스위트 3,063건)와 APK 빌드(`build.sh`) 완결, GitHub Releases 미리 빌드된 APK 제공 |

---

## 주요 기능

### 1. 한/영 전환 및 두벌식 한글 조합

- **한/영 전환 키 4종** — 기본은 `Alt+Space`이며, 설정 앱의 `한/영 전환 키` 항목에서 `Fn 키 단독 탭`, `Shift+Space`, `Ctrl+Space`로 바꿀 수 있다. 하단 메인 바 좌측의 `한`/`EN` 배지를 탭해도 전환된다. `Ctrl+Space` 선택 시 하드웨어 `Ctrl+Space`는 언제나 한/영을 전환하며, `Fn 홀드를 Ctrl 편집 단축키로 사용`이 켜진 상태에서 `Fn+Space`는 후보가 없을 때 한/영 전환으로, 후보가 표시 중일 때는 1순위 후보 선택이 우선 동작한다.
- **한/영 전환 토스트 표시 토글 (`showLangToast`)** — 전환 시 조합 중이던 한글은 자동 확정되고 `"한글"` 또는 `"EN"` 토스트가 표시된다. 설정의 `한/영 전환 시 토스트 알림 표시`(기본 켜짐)를 끄면 토스트 없이 모드와 하단 배지만 조용히 전환한다.
- **이메일·URL 입력란 자동 영문 입력 (`autoEnglishOnEmailUrl`)** — 설정의 `이메일·주소창 자동 영문 입력`(기본 켜짐)이 켜져 있으면 이메일(`EMAIL`)·URL(`URI`) 입력란에 진입할 때 자동으로 영문 모드로 시작한다. 브라우저 주소창에서 한글을 검색해야 할 때는 해당 입력란에서 수동으로 한/영 전환하면 그 입력란 동안 한글 입력으로 오버라이드할 수 있으며, 다른 입력란으로 이동하거나 재진입하면 다시 자동 영문 상태로 초기화된다.
- **표준 두벌식 오토마타 (`HangulAutomata`)** — 초·중·종성 조합, 겹모음 7종(`ㅘ ㅙ ㅚ ㅝ ㅞ ㅟ ㅢ`), 겹받침 11종(`ㄳ ㄵ ㄶ ㄺ ㄻ ㄼ ㄽ ㄾ ㄿ ㅀ ㅄ`), 받침 이동, `ㄸ·ㅃ·ㅉ` 종성 불가 규칙을 처리한다.
- **쌍자음 및 `ㅒ·ㅖ` 입력** — 세 가지 방식을 지원한다.
  - `Shift` + `Q W E R T O P` (`Shift` 원탭 sticky `⇧`, 400ms 내 더블탭 락 `⇧` + 하얀 선 자물쇠 아이콘 지원)
  - `Q W E R T O P` 길게 누름(기본 켜짐) — 직전 비시프트 자모를 `ㅃ ㅉ ㄸ ㄲ ㅆ ㅒ ㅖ`로 승격하며, `왜`·`웨` 같은 겹모음 입력 중에는 겹모음을 깨뜨리지 않고 보호한다.
  - 자음 빠르게 두 번 누름(옵션, 기본 꺼짐) — `Q W E R T`를 300ms 이내 연속 탭해 쌍자음으로 승격한다.
- **백스페이스 (`DEL`)** — 한글 조합 중에는 획 단위로 한 단계씩 분해 삭제하고, 조합 중이 아닐 때는 기본 삭제 동작을 전달한다.
- **`ESC` 조합·패널 닫기** — 모디파이어 없는 `ESC` 키를 누르면 조합 중이던 한글을 종료·확정하고 추천 후보와 열려 있는 인라인 패널(기호·클립보드·숫자패드)을 닫는다. 한글 조합 중이 아니고 열린 패널도 없으면 키 이벤트를 소비하지 않고 현재 앱으로 통과시킨다.
- **조합 영역 자동 복구 (`reassertComposingRegion`)** — 일부 Android 앱이 빈 입력창의 첫 글자나 조합 중인 글자를 임의로 확정하더라도 커서 앞 조합 영역을 자동 복구해 `"ㅇ우리가"` 같은 글자 깨짐과 `DEL`·길게 누름 실패를 방지한다.
- **포커스 전환 첫 자소 조합 이어받기 (`ComposingHandoff`)** — Niagara Launcher 홈 화면의 숨겨진 입력창(`0x800b1`)에서 검색창(`0x4001`)으로 포커스가 전환될 때 600ms 내 1글자 조합 상태와 조합 스팬을 끊김 없이 이어받아 `ㅇ→ㅏ→ㄴ→ㄴ` 입력 시 `ㅇㅏㄴㄴ` 분리 없이 `안ㄴ`으로 조합한다.

### 2. 모디파이어 상태 필 배지·하얀 선 자물쇠 아이콘 및 `TitanKey.kcm` 26키 숫자·특수문자

`Alt` 키는 한 번 탭하면 다음 1회 입력에만 적용되는 sticky(`Alt` 배지), 400ms 이내 두 번 탭하면 다시 누를 때까지 유지되는 락(`Alt` + 하얀 선 자물쇠 아이콘 배지)으로 동작한다. `Alt`를 누른 채 다른 키를 조합하면 키를 떼는 즉시 해제되며, `Shift`와 `Alt`의 sticky/락 상태는 상호 배타적으로 관리된다.

- **하얀 선 자물쇠 벡터 아이콘 (`res/drawable/ic_lock_line.xml`)** — 모디파이어 락(`Alt`, `⇧`) 배지에서 노란 이모지(`🔒`)를 제거하고 1.6dp 순수 하얀 선 벡터 아이콘(`12×12dp`)을 `ThemeStyler.applyModifierBadge`로 부착한다.
- **WCAG 2.1 대비율 4.5+ 보장** — 원탭(sticky)·홀드 상태(`Alt`·`⇧`·`Fn`)는 현재 테마 팔레트의 `accentText` 테두리·전경으로 표시하고, 락 상태는 `UiTheme.Palette`가 모든 프리셋과 커스텀 색상에서 순수 하얀 텍스트·아이콘과의 WCAG 2.1 대비율 4.5 이상을 보장하도록 락 배경색(`modLockedBg`)을 자동 산출해 가독성을 유지한다.
- **배지 탭 즉시 해제** — 모디파이어 필 배지를 한 번 탭하면 활성화된 `Alt`/`Shift`의 sticky 또는 락 상태가 즉시 해제된다.

`T2eKeyMap`에 내장된 `TitanKey.kcm` 기준 26키 `Alt` 문자 매핑은 다음과 같다.

| 키보드 열 | 물리 키 → `Alt` 출력 문자 |
|---|---|
| 1열 (`Q`~`P`) | `Q`=`0`, `W`=`1`, `E`=`2`, `R`=`3`, `T`=`(`, `Y`=`)`, `U`=`_`, `I`=`-`, `O`=`+`, `P`=`@` |
| 2열 (`A`~`L`) | `A`=`*`, `S`=`4`, `D`=`5`, `F`=`6`, `G`=`/`, `H`=`:`, `J`=`#`, `K`=`'`, `L`=`"` |
| 3열 (`Z`~`M`) | `Z`=`7`, `X`=`8`, `C`=`9`, `V`=`?`, `B`=`!`, `N`=`,`, `M`=`.` |

### 3. 편집·커서 이동 단축키

`ShortcutHandler`가 하드웨어 `Ctrl` 또는 `Fn` 홀드(`Fn 홀드를 Ctrl 편집 단축키로 사용`, 기본 켜짐) 조합으로 PC 스타일 편집과 역T자 커서 이동을 처리한다.

- **편집 액션** — `C`(복사), `V`(붙여넣기), `X`(잘라내기), `A`(전체 선택), `Z`(실행 취소)
- **커서 이동** — `I`(위), `J`(왼쪽), `K`(아래), `L`(오른쪽)
- **선택 영역 확장** — 위 커서 이동 조합에 `Shift`(홀드·sticky·락 포함)를 병행하면 텍스트를 선택하며 이동한다.
- 한/영 전환 키를 `Fn 키 단독 탭`으로 설정한 경우에도 `Fn`을 누른 채 다른 키를 조합하면 편집·커서·후보 선택으로 동작하고, 다른 키 없이 단독으로 눌렀다 뗄 때만 한/영이 전환된다.

### 4. 하단 추천단어 바·상시 숫자 줄·빠른 기호 줄·물리 키 자동 깨우기

`CandidateBarView`는 기본 Graphite 모노크롬 팔레트와 선택된 `UiTheme.Palette`를 `ThemeStyler`로 실시간 반영하며 `T2eImeService`의 `InputView`에서 호스팅된다. 상단 추천단어 줄, 중단 `1~0` 숫자 줄, 하단 메인 바(좌측 언어·모디파이어 필 배지 `한`/`EN`·`⇧`·`Alt`·`Fn` 및 락 자물쇠 아이콘, 중앙 맥락별 빠른 기호 5칸, 우측 툴바 버튼 `클립`·`기호`·`음성`·`설정`)로 이루어진 3층 컴팩트 구조로 동작한다.

- **물리 키보드 전용 하단 바 자동 깨우기** — `T2eImeService.onShowInputRequested`를 오버라이드하고, 물리 키 입력 시 `FieldContext.shouldWakeBarOnKey`로 입력 키 여부를 판별한 뒤 `FieldContext.isPassiveFilterField` 판별·600ms `recentWake` 창·90ms 지연 재시도(`requestShowSelf(InputMethod.SHOW_EXPLICIT)`)를 결합해 홈 화면 첫 글자 입력부터 하단 바를 안정적으로 깨운다. Niagara Launcher 홈 화면처럼 활성 텍스트 편집기가 없는 화면(`EditorInfo.inputType == TYPE_NULL`)이나 홈·뒤로·볼륨·방향키 등 비입력 제어키에서는 무-재팝업을 유지한다.
- **하단 바 크기 3칸 세그먼트 (`BarSize`)** — 설정의 `하단 바 크기` 3칸 세그먼트(`컴팩트 | 표준 | 크게`, 기본값 `표준`)를 선택하면 추천단어 줄·상시 숫자 줄·메인 바·빠른 기호·자동 숫자패드의 버튼 높이와 글자 크기를 일괄 조절한다.
- **하단 버튼 터치 햅틱 피드백 (`hapticFeedback`)** — 설정의 `하단 버튼 터치 햅틱 피드백`(기본 켜짐)이 켜져 있으면 `UiFeedback`이 표준 키보드 탭 햅틱(`HapticFeedbackConstants.KEYBOARD_TAP`)으로 하단 바와 인라인 패널의 버튼 터치에 진동 피드백을 제공한다. 시스템 뷰 햅틱을 직접 사용하므로 별도의 `VIBRATE` 권한이 필요 없다.
- **후보 줄 (자동 표시)** — 추천단어가 있을 때만 상단에 3칸이 표시되어 문장 끝에서도 하단 기호·숫자 줄을 가리지 않는다. 설정의 `하단 1줄 추천단어 바 표시` 옵션(기본 켜짐)으로 켜고 끌 수 있다.
- **상시 `1~0` 숫자 줄** — 설정의 `상시 숫자 줄 표시 (1~0)`(기본 켜짐)로 일반 입력란에 `1 2 3 4 5 6 7 8 9 0` 1줄을 항상 표시한다. 설정을 꺼도 비밀번호 입력란에서는 자동으로 표시되며, 숫자·전화번호 입력란에서 자동 숫자패드가 열릴 때는 중복을 피해 자동으로 숨긴다.
- **하단 빠른 기호 줄** — 설정의 `하단 빠른 기호 줄 표시 (, ' ! ? .)`(기본 켜짐)로 메인 바 중앙에 맥락별 5개 기호를 표시한다. 일반 입력란은 `, ' ! ? .`, 이메일란은 `, - @ # .`, URL란은 `, : / ? .`로 자동 전환되며, 각 기호를 길게 누르면 보조 기호(일반 `'`→`"`, `!`→`~`, `?`→`…`, `,`→`;`, `.`→`:`, 이메일 `-`→`_`, `@`→`&`, `#`→`$`, URL `:`→`=`, `/`→`\`, `?`→`&`, `.`→`-` 등)를 바로 입력한다.
- **입력란별 자동 숫자패드 (`NumberPadView`)** — 숫자 입력란(`TYPE_CLASS_NUMBER`)과 전화번호 입력란(`TYPE_CLASS_PHONE`)에 진입하면 `⌫`·`↵`·`␣`와 숫자·연산/전화 기호가 배치된 4행 컴팩트 숫자패드가 자동으로 열린다.
- **추천 우선순위 (`SuggestionEngine`)** — 사용자 단축어(`ShortcutDictionary`) → 사용자 학습 사전(`UserDictionary`) → 내장 사전(`BuiltInDictionary`, `assets/dict_ko.txt` 963단어 / `assets/dict_en.txt` 969단어) 순으로 중복 없이 최대 3개를 표시한다.
- **조사 결합 보존** — 후보를 확정할 때 뒤에 공백을 자동으로 붙이지 않아 한국어 조사를 바로 이어서 입력할 수 있다.
- **단어 자동 학습** — 스페이스·엔터 입력 시 직전 단어(2~32자)를 사용자 사전에 빈도와 함께 기록하고(최대 2,000개, `user_dict.tsv`), 설정의 `학습 사전 초기화`로 비울 수 있다.
- **물리 키 선택** — 후보가 표시 중일 때 `Tab`, `Fn+Space`, `Fn+W/E/R`, `Alt+1/2/3`으로 즉시 확정한다. 설정에서 `후보 표시 중 Alt+W/E/R로 1~3번 선택` 옵션(기본 꺼짐)을 켜면 `Alt+W/E/R`도 1~3번 후보 선택에 사용할 수 있다.

### 5. `Sym` 4탭 패널·음성 입력·클립보드

- **`Sym` 짧게 누름** — 하단에 4개 탭을 갖춘 `SymbolPanelView`를 열고 닫는다. 열려 있는 기호·클립보드·자동 숫자패드 패널은 물리 `ESC` 키나 패널 상단 `닫기` 버튼으로도 즉시 닫을 수 있다.
  - `내 기호` — 자주 쓰는 기호·이모지(기본 34개)를 7열 그리드로 표시한다. 설정의 `내 기호·이모지 편집`에서 공백으로 구분해 자유롭게 수정하거나 기본값으로 복원할 수 있다.
  - `123/편집` — 상단에 편집 버튼 5종(`전체`, `복사`, `잘라`, `붙여`, `취소`), 중단 방향키 4종(`◀`, `▲`, `▼`, `▶`), 하단 숫자·기호 키패드(`1`~`0`, `. , - + =`, `( ) / * @`)를 배치한다.
  - `기호` — 괄호, 낫표, 수학 기호, 화살표, 원문자 등 42개 확장 기호를 제공한다.
  - `이모지` — 자주 쓰는 이모지 42개를 제공한다.
- **`Sym` 길게 누름** — `Sym 길게 눌러 음성 입력 호출`(기본 켜짐)이 활성화된 상태에서 열려 있는 패널을 닫고 활성화된 시스템 음성 입력기(`voice` 서브타입)로 전환한다. 사용 가능한 음성 입력기가 없으면 안내 토스트와 함께 입력기 선택기를 연다.
- **클립보드 패널 (`ClipboardPanelView`)** — 하단 툴바 `클립` 버튼으로 열고 닫으며, 최근 복사한 텍스트 최대 20개를 최신순으로 표시해 탭으로 바로 붙여넣거나 개별(`×`)·전체 삭제할 수 있다.

### 6. 스페이스 더블탭 마침표 및 보안 보호

- **스페이스 더블탭 마침표** — 설정의 `스페이스바 두 번 눌러 마침표 입력`(옵션, 기본 꺼짐)을 켜면 450ms 이내 스페이스를 연속 입력했을 때 직전 공백을 `". "`로 치환한다. 문장부호(`. ? !`)나 공백 뒤에서는 동작하지 않는다.
- **비밀번호 입력란 보호** — `EditorInfo.inputType` 비밀번호 계열(text·visible·web·number password)에서는 수동 한/영 전환과 무관하게 항상 강제 영문 모드를 유지하고 조합을 확정하며, 추천단어 표시와 사용자 사전 학습을 모두 차단한다.
- **민감 클립보드 보호** — Android 13(API 33) 이상에서 비밀번호 관리자·OTP 앱 등이 `ClipDescription.EXTRA_IS_SENSITIVE`로 표시한 항목은 `ClipboardMonitor`가 클립보드 히스토리에 기록하지 않는다.

### 7. UI 테마 및 커스텀 색상 지정 (`UiTheme` · `ThemeColorDialog`)

보라·인디고 계열을 완전히 제거한 기본 Graphite 모노크롬을 중심으로 7종 프리셋과 사용자 지정 3색 테마 엔진을 제공한다.

| 프리셋 (`UiTheme.Preset`) | 표시 이름 | 배경색 | 키 표면 | 강조색 |
|---|---|---|---|---|
| `MONOCHROME` (기본) | 모노크롬 | `#0E0E10` | `#1C1C1F` | `#EDEDED` |
| `OLED_BLACK` | 퓨어 블랙 | `#000000` | `#141416` | `#E4E4E7` |
| `LIGHT` | 라이트 | `#F4F4F5` | `#FFFFFF` | `#18181B` |
| `FOREST` | 포레스트 | `#0E1411` | `#19231E` | `#3FA672` |
| `AMBER` | 앰버 | `#13110E` | `#211D18` | `#E09F3E` |
| `SLATE` | 슬레이트 | `#0F131A` | `#1B222E` | `#5B9BD5` |
| `CUSTOM` | 직접 지정 | 사용자 지정 | 사용자 지정 | 사용자 지정 |

- **커스텀 색상 지정 다이얼로그 (`ThemeColorDialog`)** — 상단 실시간 미니 IME 바 프리뷰(숫자 줄·언어 배지·락 모디파이어 배지·빠른 기호·툴바)를 보며 `배경색`·`키 표면`·`강조색` 3탭 각각에서 추천 스와치 12종(2×6), RGB 슬라이더, `#RRGGBB` 직접 입력으로 색상을 조합하고 `기본값` 버튼으로 즉시 초기화할 수 있다.
- **WCAG 2.1 자동 파생 팔레트 (`UiTheme.Palette`)** — 3원색에서 설정 배경, 카드, 입력란, 테두리, 구분선, 스위치 트랙·썸, 강조 텍스트, 모디파이어 락 배경까지 자동 파생하며, 라이트/다크 명도를 판별해 모든 프리셋·커스텀 색상에서 모디파이어 락 흰색 아이콘·텍스트의 WCAG 2.1 대비율 4.5 이상을 보장한다.
- **설정 앱 및 IME 바·패널 실시간 반영** — 색상을 바꾸면 `SettingsThemeApplier`가 설정 화면의 카드·위젯과 상태바·내비게이션바(라이트/다크 시스템 바 아이콘 포함)를 즉시 갱신하고, `T2eImeService`·`ImeServiceHelper`·`ThemeStyler`가 하단 IME 바·4개 하위 패널 및 IME 윈도우 내비게이션 바까지 재시작 없이 실시간 반영한다.

### 8. Graphite 모노크롬 설정 앱 (`T2E 한글 키보드 설정`)

- **4dp 스케일 7섹션 레이아웃 및 6dp 원형 상태 닷** — 외부 muted 섹션 라벨과 1px hairline border 카드 7장(`상태 · 준비`, `UI 테마 · 색상`, `입력 동작`, `하단 바 · 키패드`, `사전 · 데이터`, `즉석 입력 테스트`, `단축키 안내`)으로 재구성했다. 상단 네이티브 헤더에 앱 이름과 6dp 원형 상태 닷(`활성`·`대기`·`미활성`)을, 하단에 버전 푸터를 표시한다.
- **3칸 바 크기 세그먼트 및 네이티브 리스트 행** — `하단 바 · 키패드` 카드의 바 크기 선택을 3칸 세그먼트(`컴팩트 | 표준 | 크게`)로 교체하고, `사전 · 데이터` 카드는 단축어 개수(`N개`), 내 기호 개수(`N개`), 학습 사전 단어 수(`N단어`)와 이동 셰브론(`›`)이 정렬된 네이티브 리스트 행으로 정리했다.
- **키캡+설명 단축키 안내 (`renderCheatsheet`)** — 하단 `단축키 안내` 카드에 주요 단축키 9종을 고정폭 키캡 배지와 설명 2열 행으로 렌더링한다.
- **알림 권한 원탭 허용** — Android 13 이상에서 알림 권한(`POST_NOTIFICATIONS`)이 미허용 상태이면 `상태 · 준비` 카드에 `알림 권한 허용 (한/영 토스트 표시)` 버튼이 자동으로 나타나 한 번의 탭으로 권한을 허용할 수 있다.
- **단축어 통합 폼 및 설정 기본값 복원** — `ShortcutManageDialog`에서 트리거·확장 문구 추가·수정·삭제를 한 폼에서 처리하며, `설정 기본값 복원`으로 테마 설정 4개 키를 포함한 19개 IME 설정 항목(`ImePrefs.resetAll()`)을 한 번에 기본값으로 되돌린다(학습 사전과 사용자 단축어 파일은 유지).
- **6종 즉석 입력 테스트 칩** — `즉석 입력 테스트` 카드에 `일반`·`이메일`·`URL`·`비번`·`숫자`·`전화` 6종 칩을 제공해 앱 밖으로 나가지 않고 자동 영문, 숫자 줄, 맥락별 빠른 기호, 자동 숫자패드, 적용한 테마 색상을 즉시 검증할 수 있다.

### 9. Android 16 세션 복구 및 입력 안정성 (`v1.2.1`~`v1.2.4`)

- **Android 16 `Session id mismatch` 먹통 방어 (`v1.2.4`)** — 패시브 필터 입력란(`isPassiveFilterEditor`)이거나 하단 바가 표시되지 않은 상태에서는 블로킹 후보 조회를 생략하고, `onStartInput`에서는 `EditorInfo.getInitialTextBeforeCursor` 무-IPC 조회를 사용해 `startInput(0)`과 `invalidateInput(1)` 사이의 레이스 원인을 제거한다. 스테일 세션(`getTextBeforeCursor() == null`)이 감지되면 키 이벤트를 삼키지 않고 앱으로 통과(`return false`)시켜 먹통을 막으며, 세션이 복구되면 자동으로 조합을 재개한다.
- **포커스 전환 첫 자소 조합 이어받기 (`ComposingHandoff`, `v1.2.3`)** — Niagara Launcher 홈 화면의 숨겨진 입력창(`0x800b1`)에서 검색창(`0x4001`)으로 포커스가 전환될 때 600ms 이내 1글자 조합 상태와 조합 스팬을 이어받아 첫 글자 분리를 방지한다.
- **더미 연결 비삼킴·IPC 예외 방어·키 고착 해제 (`v1.2.1`~`v1.2.2`)** — `InputType.TYPE_NULL` 더미 연결(`mFallbackInputConnection`)에서 키를 삼키지 않고 차단·통과시키며, `AndroidInputBridge`의 모든 `InputConnection` IPC 호출과 `ImeServiceHelper`의 IME 윈도우 테마 적용에서 발생하는 `RuntimeException`을 방어한다. 쓰기 실패 시 키 이벤트를 삼키지 않고 오토마타 상태를 복원하며, `onFinishInput`·`onKeyCanceled`에서 모디파이어와 홀드 상태를 정리해 키 고착을 방지한다.

---

## T2E 물리 키보드 단축키 표

| 분류 | 키 조합 | 동작 | 비고 |
|---|---|---|---|
| 한/영 전환 | `Alt+Space` | 한글 ⇄ 영문 전환 | 기본값. 설정에서 `Fn` 단독 탭·`Shift+Space`·`Ctrl+Space`로 변경 가능 |
| 한/영 전환 | `Ctrl+Space` | 한글 ⇄ 영문 전환 | `Ctrl+Space` 설정 시 동작. `Fn` 홀드 사용 시 후보 없으면 `Fn+Space` 전환, 후보 표시 중이면 `Fn+Space` 후보 선택 우선 |
| 쌍자음·이중모음 | `Shift` + `Q W E R T O P` | `ㅃ ㅉ ㄸ ㄲ ㅆ ㅒ ㅖ` 입력 | `Shift` 원탭 sticky(`⇧`) / 400ms 더블탭 락(`⇧` + 하얀 선 자물쇠 아이콘) 지원 |
| 쌍자음·이중모음 | `Q W E R T O P` 길게 누름 | 직전 자모를 쌍자음·`ㅒ`·`ㅖ`로 승격 | 기본 켜짐. `왜`·`웨` 등 겹모음 보호 |
| 쌍자음 | `Q W E R T` 빠르게 두 번 누름 | 300ms 이내 연속 탭으로 쌍자음 승격 | 옵션(기본 꺼짐) |
| 숫자·특수문자 | `Alt` + `A`~`Z` | `TitanKey.kcm` 26키 숫자·기호 입력 | `Alt` 원탭 sticky(`Alt`) / 400ms 더블탭 락(`Alt` + 하얀 선 자물쇠 아이콘) 지원 |
| 모디파이어 해제 | 하단 `Alt`·`⇧` 모디파이어 배지 탭 | 활성 sticky·락 상태 즉시 해제 | 원탭·홀드는 강조색 테두리, 락은 하얀 선 자물쇠 아이콘(`ic_lock_line.xml`)·WCAG 4.5+ 배경으로 구분 |
| 편집 단축키 | `Ctrl` 또는 `Fn` 홀드 + `C / V / X / A / Z` | 복사·붙여넣기·잘라내기·전체 선택·실행 취소 | `Fn` 홀드 대체는 기본 켜짐 |
| 커서 이동 | `Ctrl` 또는 `Fn` 홀드 + `I / J / K / L` | 커서 위·왼쪽·아래·오른쪽 이동 | 역T자 배열 |
| 텍스트 선택 이동 | `Shift` + (`Ctrl` 또는 `Fn` 홀드) + `I / J / K / L` | 선택 영역을 확장하며 커서 이동 | `Shift` 홀드·sticky·락 모두 적용 |
| 추천단어 선택 | `Tab` 또는 `Fn+Space` | 1번 추천단어 확정 | 후보 표시 중 동작(`Ctrl+Space` 설정 시에도 후보 선택 우선) |
| 추천단어 선택 | `Fn+W / E / R` | 1 / 2 / 3번 추천단어 확정 | 후보 표시 중 동작 |
| 추천단어 선택 | `Alt+1 / 2 / 3` | 1 / 2 / 3번 추천단어 확정 | 후보 표시 중 동작 |
| 추천단어 선택 | `Alt+W / E / R` | 1 / 2 / 3번 추천단어 확정 | 옵션(기본 꺼짐). 켜면 후보 표시 중 `1/2/3` 입력보다 우선 |
| 기호·편집 패널 | `Sym` 짧게 누름 | 4탭 패널(`내 기호`·`123/편집`·`기호`·`이모지`) 열기/닫기 | 물리 스캔코드 `253` / `KEYCODE_SYM` |
| 음성 입력 | `Sym` 길게 누름 | 시스템 음성 입력 호출 | 옵션(기본 켜짐) |
| 조합·패널 닫기 | `ESC` | 한글 조합 종료·후보 초기화 및 열린 패널(기호·클립보드·숫자패드) 닫기 | 조합 중이 아니고 열린 패널도 없으면 앱으로 통과 |
| 빠른 기호 보조 | 하단 빠른 기호 5칸 길게 누르기 | 맥락별 보조 기호 입력(일반 `'`→`"`, `!`→`~`, `?`→`…`, `,`→`;`, `.`→`:` 등) | 이메일(`_`·`&`·`$`)·URL(`=`·`\`·`&`·`-`) 맥락별 자동 전환 |
| 문장부호 | `Space` 두 번 누름 | 직전 공백을 `". "`로 변환(450ms 이내) | 옵션(기본 꺼짐) |
| 삭제 | `DEL` | 한글 조합 중 획 단위 삭제, 그 외 일반 삭제 | — |

---

## 프로젝트 구조

| 경로 | 주요 클래스·파일 | 역할 |
|---|---|---|
| `src/kr/t2e/koreanime/` | `T2eImeService`, `ImeServiceHelper`, `AndroidInputBridge` | `InputView` 호스팅·물리 키 하단 바 깨우기 `InputMethodService`, 사전 I/O·윈도우 테마·무-IPC 초기 텍스트 헬퍼, 예외·세션 방어 `InputBridge` 구현체 |
| `src/kr/t2e/koreanime/hangul/` | `HangulAutomata`, `HangulTables`, `HangulState` | 순수 Java 표준 두벌식 오토마타 및 자모 분해 |
| `src/kr/t2e/koreanime/dict/` | `BuiltInDictionary`, `UserDictionary`, `ShortcutDictionary`, `SuggestionEngine`, `Candidate` | 내장·학습·단축어 사전 통합 추천 엔진 |
| `src/kr/t2e/koreanime/input/` | `KeyRouter`, `ComposingHandoff`, `T2eKeyMap`, `ModifierState`, `ShortcutHandler`, `CandidateSession`, `FieldContext`, `InputBridge`, `KeyInput` | 물리 키 라우팅, 포커스 전환 첫 자소 조합 이어받기, 모디파이어, 단축키, 후보 세션, 입력란 맥락·패시브 필터 분류 및 하단 바 깨우기 판정 |
| `src/kr/t2e/koreanime/clipboard/` | `ClipboardHistory`, `ClipboardMonitor` | 최근 20개 클립보드 저장소 및 민감 항목 필터링 |
| `src/kr/t2e/koreanime/ui/` | `CandidateBarView`, `ThemeStyler`, `QuickStripHelper`, `NumberPadView`, `SymbolPanelView`, `ClipboardPanelView`, `UiFeedback` | 동적 테마 3층 하단 바(추천단어·숫자 줄·빠른 기호), 런타임 드로어블·자물쇠 배지·미니 프리뷰 빌더, 인라인·숫자패드 패널 UI, 햅틱·치수 유틸리티 |
| `src/kr/t2e/koreanime/settings/` | `SettingsActivity`, `SettingsThemeApplier`, `SettingsViewHelper`, `ThemeColorDialog`, `UiTheme`, `ImeConfig`, `ImePrefs`, `ShortcutManageDialog`, `CustomSymbolDialog` | Graphite 7섹션 설정 화면, 7종 프리셋·WCAG 2.1 테마 엔진(`UiTheme`), 실시간 테마 적용기, 커스텀 3색 다이얼로그, 옵션 영속화(19키), 단축어·내 기호 편집 |
| `res/drawable/` | `ic_lock_line.xml`, `bg_status_dot.xml`, `bg_settings_card.xml` 등 | 1.6dp 하얀 선 자물쇠 벡터 아이콘, 6dp 원형 상태 닷, 기본 UI 드로어블 리소스 |
| `assets/` | `dict_ko.txt`, `dict_en.txt` | 내장 한국어(963)·영문(969) 추천단어 사전 |
| `tests/kr/t2e/koreanime/` | `HangulAutomataTest`, `ModifierAndMapTest`, `KeyRouterTest`, `SuggestionEngineTest`, `ClipboardHistoryTest`, `ComposingRegressionTest`, `FieldContextTest`, `KeyRouterV11Test`, `UiThemeTest`, `FieldWakeTest`, `KeyRouterSafetyTest`, `SessionResilienceTest` | `android.jar` 비의존 순수 Java 단위 테스트 12개 스위트(총 3,063건) |
| `scripts/` | `common.sh`, `test.sh`, `build.sh`, `install.sh` | 공용 도구 준비, 단위 테스트·정적 규칙 검증, 로컬 APK 빌드·서명, ADB 설치 |

---

## 로컬 테스트·빌드·설치 방법

### 빠른 설치 (GitHub Releases 미리 빌드된 APK)

로컬에서 직접 빌드하지 않아도 [GitHub Releases](https://github.com/nolimmath0807/t2e-standalone-ime/releases)에서 미리 빌드된 최신 `t2e-korean-ime.apk`(`v1.2.4`, `versionCode 7`, 145,259 bytes, SHA-256 `fed85ac9e3c93f5a68d1f65f1dba1862874b11b930633580703e9c2c07de69bb`)를 바로 내려받아 설치할 수 있다. 기기에서 APK 파일을 직접 실행해 설치하거나 ADB로 설치한 뒤 `T2E 한글 키보드 설정` 앱에서 입력기를 활성화한다.

```bash
adb install -r t2e-korean-ime.apk
```

### 준비물 (로컬 테스트·빌드 시)

Gradle이나 Android Studio 없이 Linux/WSL 로컬 환경에서 바로 실행한다.

- **JDK 17** (`java`, `javac`, `keytool`) — `mise`가 설치되어 있으면 `scripts/common.sh`가 자동으로 `eval "$(mise env -s bash)"`를 적용한다.
- **`python3`, `curl`** (키스토어 무작위 비밀번호 생성 시 `openssl` 우선 사용, 미설치 시 `python3` 폴백)
- **기기 설치 시 `adb`** 및 USB 디버깅이 활성화된 Unihertz Titan 2 Elite

Android `build-tools r34`와 `platforms/android-34/android.jar`는 첫 빌드 시 `build/tools/` 아래에 자동으로 내려받아 캐시한다. `ANDROID_HOME` 또는 `ANDROID_SDK_ROOT`에 `android-34`가 이미 있으면 해당 `android.jar`를 바로 재사용한다.

### 1. 단위 테스트 및 정적 규칙 검증 (`scripts/test.sh`)

기기와 `android.jar` 없이 순수 Java 코어의 `android.*` 격리 검사 및 컴파일, 12개 단위 테스트 스위트(총 3,063건) 실행, 정적 규칙(파일당 300줄 상한·한국어 헤더 주석, 대상 56개 파일) 검사, `scripts/*.sh` 문법 검사를 일괄 수행한다.

```bash
./scripts/test.sh
```

모든 검사를 통과하면 마지막 줄에 `ALL-TESTS-OK`를 출력한다. v1.2.4 기준 단위 테스트 스위트별 검증 건수는 다음과 같다.

| 테스트 스위트 | 검증 건수 | 검증 범위 |
|---|---:|---|
| `HangulAutomataTest` | 421 | 두벌식 초·중·종성 조합, 겹모음·겹받침, 백스페이스 분해 |
| `ModifierAndMapTest` | 202 | `Shift`/`Alt`/`Fn` sticky·락 상태 전이, `TitanKey.kcm` 26키 매핑 |
| `KeyRouterTest` | 177 | 한/영 전환, 쌍자음, 단축키, 후보 확정 물리 키 라우팅 |
| `SuggestionEngineTest` | 116 | 단축어·사용자 학습 사전·내장 사전 우선순위 및 중복 제거 |
| `ClipboardHistoryTest` | 102 | 최대 20개 클립보드 저장·중복 정리·개별/전체 삭제 |
| `ComposingRegressionTest` | 101 | 앱별 조합 강제 확정 회귀 및 조합 영역 자동 복구 |
| `FieldContextTest` | 274 | 입력란 분류, 맥락별 빠른 기호·보조 기호, 자동 숫자패드·자동 영문 |
| `KeyRouterV11Test` | 112 | `Ctrl+Space`, `ESC` 조합·패널 닫기, 이메일·URL 수동 한글 오버라이드 |
| `UiThemeTest` | 1,105 | 7종 프리셋, HEX 파싱, WCAG 2.1 대비율 4.5+ 락 배지·팔레트 파생 |
| `FieldWakeTest` | 256 | 물리 키 전용 하단 바 깨우기·패시브 필터 판정 및 비입력 제어키 제외 |
| `KeyRouterSafetyTest` | 133 | `onFinishInput`·`onKeyCanceled`·쓰기 실패 비삼킴·미연결 통과·포커스 전환 첫 자소 이어받기 |
| `SessionResilienceTest` | 64 | Android 16 스테일 세션 비삼킴·중간 단절 복구·패시브 필터/초기 문맥 무-IPC 전환 |
| **합계** | **3,063** | **12개 스위트 + 정적 규칙 대상 56개 파일 전수 통과** |

### 2. APK 빌드 및 서명 (`scripts/build.sh`)

리소스 컴파일·링크(`aapt2`), Java 8 엄격 컴파일(`javac --release 8 -Xlint:all -Werror`), DEX 변환(`d8`), `zipalign` 정렬, 자체 서명 및 서명 검증(`apksigner`)까지 수행해 `dist/t2e-korean-ime.apk`(`v1.2.4`, `versionCode 7`, 145,259 bytes)를 생성한다.

```bash
./scripts/build.sh
```

- 첫 실행 시 자체 서명 키스토어(`build/t2e-ime.keystore`)와 비밀번호 파일(`build/t2e-ime.pass`, alias `t2eime`)을 쌍으로 자동 생성한다.
- 두 파일을 분실하면 서명 불일치로 덮어쓰기 업데이트가 불가능하므로 안전한 위치에 함께 백업해 둔다.

### 3. 기기 설치 및 입력기 활성화 (`scripts/install.sh`)

연결·인증된 ADB 기기를 확인한 뒤 `adb install -r` 덮어쓰기 설치를 우선 시도해 기존 설정·학습 사전·단축어를 보존한다. 서명이 충돌할 때만 데이터 삭제 경고와 대화형 확인(`y/N`)을 거쳐 제거 후 재설치하며, 설치가 끝나면 Android 13 이상 한/영 전환 토스트 표시를 위해 `pm grant`로 알림 권한(`android.permission.POST_NOTIFICATIONS`)을 자동 부여한 뒤(미지원 구버전에서는 경고만 출력하고 계속 진행) `kr.t2e.koreanime/.T2eImeService`를 활성화하고 기본 입력기로 선택한다.

```bash
./scripts/install.sh
```

연결된 기기가 2대 이상이면 `ANDROID_SERIAL` 환경변수로 대상 기기를 지정한다.

```bash
ANDROID_SERIAL=<기기_시리얼> ./scripts/install.sh
```

### WSL 환경에서 Windows `adb.exe` 사용 예시

WSL에서 호스트 Windows의 `adb.exe`를 써야 하면 `ADB` 환경변수를 지정한다. `scripts/common.sh`가 `.exe` 확장자를 감지해 APK 경로를 `wslpath -w`로 자동 변환한다.

```bash
./scripts/test.sh
./scripts/build.sh
ADB=/mnt/c/platform-tools/adb.exe ./scripts/install.sh
```

`adb.exe`가 `PATH`에 등록되어 있다면 다음처럼 짧게 실행할 수도 있다.

```bash
ADB=adb.exe ./scripts/install.sh
```

---

## T2E 실기기 초기 설정 팁

1. **시스템 바로가기에서 `Fn`·`Sym` 기본 할당 해제** — T2E 기기의 `설정 > 바로가기`에서 `Fn` 및 `Sym` 키의 기본 할당을 반드시 해제한다. 시스템 바로가기가 켜져 있으면 안드로이드 프레임워크가 키 이벤트를 먼저 가로채 `Fn` 홀드 편집·커서·후보 선택, `Fn` 단독 한/영 전환, `Sym` 기호 패널·음성 입력 기능이 정상 동작하지 않을 수 있다.
2. **입력기 활성화 및 선택 확인** — `install.sh`가 자동으로 `ime enable`과 `ime set`을 실행하지만, 수동 확인이 필요하면 런처에서 `T2E 한글 키보드 설정` 앱을 열어 상단 헤더의 6dp 원형 상태 닷(`활성`·`대기`·`미활성`)과 `입력기 활성화`·`키보드 선택` 버튼을 사용한다.
3. **알림 권한 허용 (한/영 전환 토스트 표시)** — Android 13~16(T2E Android 16 포함)에서는 한/영 전환 토스트(`"한글"`/`"EN"`)를 표시하려면 알림 권한(`POST_NOTIFICATIONS`)이 필요하다. `install.sh`로 설치하면 자동으로 부여되며, APK를 수동 설치했거나 권한이 꺼져 있다면 `T2E 한글 키보드 설정` 앱 `상태 · 준비` 카드에 표시되는 `알림 권한 허용 (한/영 토스트 표시)` 버튼을 한 번 탭해 바로 허용할 수 있다. 토스트 자체를 끄고 싶으면 `한/영 전환 시 토스트 알림 표시` 스위치를 끈다.
4. **테마 색상 및 6종 즉석 입력 테스트로 즉시 검증** — `T2E 한글 키보드 설정` 화면의 `UI 테마 · 색상` 카드에서 7종 프리셋이나 커스텀 3색을 적용한 뒤, 하단 `즉석 입력 테스트` 카드에서 `일반`·`이메일`·`URL`·`비번`·`숫자`·`전화` 6종 칩을 전환하며 물리 키 입력 하단 바 깨우기, 한/영 전환(`Alt+Space`·`Ctrl+Space`), 이메일·URL 자동 영문 및 수동 한글 전환, 길게 누름 쌍자음, `Alt`/`Shift` 락 하얀 선 자물쇠 아이콘, `Fn+I/J/K/L` 커서 이동, `Sym` 패널·음성 입력, `ESC` 닫기, 자동 숫자패드, 사용자 단축어를 바로 확인한다.

---

## 알려진 한계

- **Flick typing(물리 키 터치패드 스와이프 제스처) 제한** — 물리 키 표면 스와이프 제스처는 T2E 펌웨어 오버레이의 허용 목록(`config_touchpadImeCandidateBarOffsets`)에 기본 Kika 패키지(`com.iqqijni.bbkeyboard`)만 하드코딩되어 있어 독립 IME(`kr.t2e.koreanime`)에서는 동작하지 않는다.
- **재부팅 시 기본 입력기 초기화** — T2E 펌웨어 속성(`ro.agui.inputmethod_default`) 때문에 기기를 재부팅하면 기본 입력기가 기본 Kika 키보드로 되돌아간다. 재부팅 후에는 시스템 키보드 전환 메뉴, `T2E 한글 키보드 설정` 앱의 `키보드 선택` 버튼, 또는 아래 명령으로 다시 선택한다.

```bash
adb shell ime set kr.t2e.koreanime/.T2eImeService
```

- **Android 10+ 클립보드 백그라운드 접근 제한** — Android 10 이상 보안 정책상 IME가 포커스를 가지지 않은 백그라운드 상태에서는 시스템 클립보드 읽기가 제한된다. 다른 앱에서 복사한 텍스트는 입력란에 포커스가 들어와 IME가 활성화된 시점에 동기화되며, Android 13 이상에서 민감 항목(`EXTRA_IS_SENSITIVE`)으로 표시된 데이터는 보안상 히스토리에 저장하지 않는다.
