# Transpose - YouTube Pitch Changer & Vocal Remover for Android

A real-time mobile YouTube pitch changer, vocal remover, reverb, EQ, and audio effects app for Android.

Transpose is an open-source Android mobile app that lets you change the key of YouTube videos, remove vocals, isolate vocals, add reverb, apply filters, and adjust equalizer settings directly during playback.

Use it as a YouTube pitch shifter, karaoke practice app, vocal remover, MR/backing track helper, or real-time audio effects player.

No export. No conversion. No separate audio editor.

[한국어 소개](#한국어-소개) · [개발 가이드](#개발-가이드)

## Download

[![Latest release](https://img.shields.io/github/v/release/joh9911/Transpose?include_prereleases)](https://github.com/joh9911/Transpose/releases/latest)
![Total downloads](https://img.shields.io/github/downloads/joh9911/Transpose/total)

Download the latest APK from [GitHub Releases](https://github.com/joh9911/Transpose/releases).

Want the same real-time audio effects on desktop? Install [Transpose Live from the Chrome Web Store](https://chromewebstore.google.com/detail/transpose-live-real-time/kieeaonfgnemfoimiiighmmajeihggcj).

## Screenshots

| Playing | Audio Effects | Channel |
|:-------:|:-------------:|:-------:|
| <img src="assets/playing.jpeg" alt="YouTube playback in Transpose" width="100%"> | <img src="assets/audio-effect.jpeg" alt="Real-time audio effects panel" width="100%"> | <img src="assets/channel.jpeg" alt="Channel and video browsing" width="100%"> |

## Main Feature

### Real-Time Audio Effects for YouTube

Apply audio effects while playing YouTube videos:

- Pitch control
- Real-time vocal removal
- Vocal-only listening mode
- Reverb
- Reverb+
- Filter
- Chorus
- Equalizer

Real-time vocal removal is available on supported 64-bit devices. It works while the app is visible on screen and automatically turns off in the background to keep playback stable.

## Use Cases

Transpose can be used for:

- Changing the key of YouTube songs for singing practice
- Lowering or raising pitch for karaoke and cover practice
- Removing vocals from YouTube videos
- Listening to vocal-only tracks with vocal isolation
- Creating an MR-like backing track during playback
- Adding reverb and EQ to YouTube music
- Practicing songs without exporting or converting audio
- Real-time audio effects for musicians, singers, and language learners

## Supported Devices

- Android 7.1 or later
- ARM64 Android device recommended
- Real-time vocal removal is available on supported 64-bit devices
- Recent mid-range or flagship devices are recommended for stable real-time vocal processing

Basic playback and general audio effects are lighter than vocal removal. Vocal removal is the most CPU-intensive feature and may vary depending on CPU performance, thermal state, and current system load.

## License

This project is licensed under the GPL-3.0 license. See the `LICENSE` file for details.

## Disclaimer

This project is not affiliated with, endorsed by, or sponsored by YouTube or any of its affiliates or subsidiaries. All trademarks and intellectual property rights belong to their respective owners.

## Contact

Sungmin Joh - joh99111@gmail.com

## 한국어 소개

### Transpose - 유튜브 음정(키, 피치) 변경 & 보컬 제거 모바일 어플리케이션

YouTube 영상을 보면서 피치, 보컬, 리버브, EQ를 실시간으로 조절해보세요.

Transpose는 유튜브 영상을 재생하면서 실시간으로 피치 변경, 키 조절, 보컬 제거, 보컬 분리, 리버브, EQ, 필터를 적용할 수 있는 오픈소스 안드로이드 앱입니다.

노래 연습, 커버 연습, MR 만들기, 반주 만들기, 보컬만 듣기, 유튜브 음정 변경, 유튜브 키 낮추기/올리기 용도로 사용할 수 있습니다.

내보내기나 변환 없이, 별도의 오디오 편집기 없이, 재생 중 바로 오디오 효과를 조절할 수 있습니다.

[최신 APK 다운로드](https://github.com/joh9911/Transpose/releases/latest)

### 사용 예시

Transpose는 이런 용도로 사용할 수 있습니다.

- 유튜브 노래의 키를 낮추거나 올리기
- 노래 연습, 커버 연습, 보컬 연습
- 유튜브 영상에서 보컬 제거
- 보컬만 분리해서 듣기
- MR처럼 반주 중심으로 듣기
- 유튜브 음악에 리버브, EQ, 필터 적용
- 오디오 파일 변환 없이 실시간으로 효과 적용
- 가수, 보컬 트레이너, 악기 연주자, 노래 연습용 앱

### 지원 기기

- Android 7.1 이상
- ARM64 Android 기기 권장
- 실시간 보컬 제거는 지원되는 64비트 기기에서 사용 가능
- 안정적인 실시간 보컬 처리를 위해 최근 중급기 이상 또는 플래그십 기기 권장

일반 재생과 기본 음향 효과는 보컬 제거보다 가볍습니다. 보컬 제거는 가장 CPU 사용량이 높은 기능이며, CPU 성능, 발열 상태, 현재 시스템 부하에 따라 품질과 안정성이 달라질 수 있습니다.

---

## 개발 가이드

갱신일: 2026-12-13. 기준 버전은 `v1.3.1`이다.

이 문서는 앞으로의 작업을 위한 구조·실행 경로 지도다. 모든 파일의 모든 분기를 검증한 감사 보고서는 아니다. 전체 모듈과 소스 목록을 확인하고 주요 진입점, 의존성, 상태 전달, 데이터 접근, 재생 및 DSP 경로를 추적했다. 벤더 구현 전체, 모델 정확도, 실제 기기 음질·동기화는 검증 범위 밖이다.

## 1. 문서 기준

이 파일이 현재 구조의 단일 기준 문서다. 목표는 [GOALS.md](docs/GOALS.md), 검증 결과는 [VALIDATION.md](docs/VALIDATION.md), 작업 규칙은 [AGENTS.md](AGENTS.md)에 기록한다. 구현 변경 시 관련 문서를 같은 작업에서 갱신한다. 목표와 현재 구현은 구분한다.

2026-09-18 사용자는 **현재 모델과 AudioProcessor 방식을 유지하고, 백그라운드 자동 해제를 유지하면서 전경 품질·안정성을 개선**하기로 결정했다. 이전 백그라운드 유지 방향은 대체됐다.

## 2. 모듈 구성

`settings.gradle.kts`에 Android 모듈 13개가 있고, `build-logic`은 별도 included build다. 초기 분석 시 앱 소유 Kotlin/Java/C++/헤더 목록은 테스트·빌드 로직을 포함하여 248개, 약 26,896줄이었다. 이후 추가된 테스트는 이 초기 집계에 포함되지 않는다. 이 집계는 `src` 아래를 대상으로 하며 Signalsmith/third_party 벤더와 리소스는 제외한다.

| 모듈 | 책임 | 주요 연결 |
|---|---|---|
| `app` | Application, MainActivity, Firebase/배포 설정 | main, data, domain, media, audio-effect, ui, utils |
| `feature/main` | 탭·검색창·플레이어 시트·전체화면·업데이트 안내 | home, library, convert, domain, ui, utils, media |
| `feature/home` | 국가별/추천/분류별 YouTube 재생목록 | domain, ui, utils, media |
| `feature/library` | 개인 재생목록, 로컬 오디오·영상 | domain, ui, utils, media |
| `feature/convert` | 실시간 효과 조절 화면 | ui, utils, media |
| `core/ui` | 검색·채널·재생목록 상세·설정 및 공용 UI | domain, utils, media |
| `core/domain` | 모델, 저장소 인터페이스, 스트림 선택 | utils, 외부 라이브러리 |
| `core/data` | NewPipe, Room, DataStore, MediaStore, Firebase 구현 | domain, utils |
| `core/utils` | 로그·CrashReporter 계약·권한·공용 상수 | 공통 기반 |
| `media` | 서비스·세션·컨트롤러·재생 상태·오디오 프로세서 | domain, utils, audio-effect |
| `audio-effect` | CMake/JNI, Signalsmith, ONNX Runtime | utils, 네이티브 벤더 |
| `benchmark` | 시작·시트·보컬 제거 기기 시나리오 | app 대상 |
| `baselineprofile` | 시작/사용 흐름 프로파일 생성 | app 대상 |

`core/ui`는 단순 디자인 컴포넌트 모음이 아니라 재생 매니저를 호출하는 화면과 ViewModel도 포함한다. `core/domain`도 순수 Kotlin 모듈이 아니다. Android/Compose/Room/network convention을 적용하고, `VideoDetail`과 `SelectStreamUseCase`에서 NewPipe의 `VideoStream`/`AudioStream`을 직접 사용한다. NewPipe 타입 노출 최소화는 작업 규칙이며 현재 구현 전체에 달성된 상태는 아니다.

## 3. 실행과 화면 상태

- [Application.kt](app/src/main/java/com/example/transpose/Application.kt): Hilt 진입점 및 Coil 메모리/디스크 캐시. 마지막 Activity가 멈추면(구성 변경 제외) 보컬 제거를 해제한다.
- [MainActivity.kt](app/src/main/java/com/example/transpose/MainActivity.kt): `TransposeTheme → MainScreen`만 구성하는 얇은 launcher.
- [MainScreen.kt](feature/main/src/main/java/com/example/main/MainScreen.kt): Home/Library/Convert 각각의 NavController, 상단 검색·권한·업데이트·플레이어 시트·시스템 바·가로 전체화면 상태를 조합한다.
- [MainViewModel.kt](feature/main/src/main/java/com/example/main/MainViewModel.kt): 현재 미디어 관찰, 영상 상세 추출, 화질 선택/manifest 생성, 검색 제안, 설정 반영, 효과 명령, 업데이트 확인을 묶는다.
- [PlayerBottomSheet.kt](feature/main/src/main/java/com/example/main/components/bottomsheet/PlayerBottomSheet.kt): Media3 `PlayerView`와 Compose 컨트롤, 더블 탭 seek, 재생 진행률, 시트 상세 화면. 현재 1,000줄 이상의 주요 변경 지점이다.
- [NowPlayingStateHolder.kt](media/src/main/java/com/example/media/state_holder/NowPlayingStateHolder.kt): singleton StateFlow로 현재 항목·재생목록·모드·위치·재생 여부를 공유하고 Channel로 오류를 전달한다.

화면별 상태는 ViewModel의 StateFlow, 일회성 메시지는 Channel, 저장 설정은 DataStore로 나뉜다. 재생의 실제 상태는 MediaController/ExoPlayer가 갖고, 상태 holder와 화면이 이를 반영한다. 진행률 UI에는 컨트롤러를 주기적으로 읽는 경로도 있다.

Home은 국가별 목록을 배치로 조회하고 추천/분류별 목록을 가져온다. 국가별 차트 8개는 홈과 상세에서 같은 ID로 요청을 직렬화한다. `NationalPlaylistCache`는 비어 있지 않고 다음 페이지가 없는 차트만 프로세스 메모리에 보관한다. 15분 이내에는 재사용하고 15분 이상 1시간 미만인 항목은 상세 진입 시 기존 목록을 표시하면서 갱신한다. 갱신 실패 시 기존 목록을 유지하며, 1시간이 지난 뒤 새로 열면 다시 조회한다. 일반 목록의 페이지 상태는 저장소 인스턴스마다 분리한다.

Library는 Room 개인 목록과 MediaStore 파일을 다루며 파일 삭제 권한 복구 흐름도 갖는다. Convert는 파일 내보내기 화면이 아니라 singleton `AudioEffectsManager`를 조절하는 실시간 효과 화면이다. 검색·채널·목록 상세·설정은 `core/ui`에서 여러 탭에 재사용된다.

`PlayerMode` enum은 AUDIO/VIDEO를 유지하지만 `defaultPlayerMode()`와 `supportedPlayerModes()`는 VIDEO만 반환하고, 플레이어 시트도 VIDEO를 직접 사용한다. 따라서 AUDIO 전환이 실제 제공되는 상태라고 가정하면 안 된다.

전체화면 버튼은 MainScreen의 회전 요청 상태를 변경한다. 플레이어의 전체화면 레이아웃은 요청값이 아니라 LocalConfiguration의 실제 가로 방향을 기준으로 적용한다. MainActivity는 orientation/screenSize 변경을 직접 처리해 회전 중 Activity와 PlayerView 재생성을 피한다. 시스템 회전 애니메이션 자체는 Android가 담당한다. 전체화면 하단 탐색 영역과 나가기 버튼은 겹치지 않도록 분리한다. 일반 화면과 전체화면 모두 시스템의 더블 탭 판정 시간 안에 두 번째 탭이 없을 때만 단일 탭으로 컨트롤을 표시하거나 숨긴다. 좌우 더블 탭은 컨트롤을 숨기고 ±5초 탐색 표시만 마지막 탐색부터 650ms 동안 유지한다. 탐색 표시 위의 연속 탭도 영상의 제스처 영역에서 처리한다. 진행 바를 드래그하는 동안에는 자동 숨김을 멈추고, 손을 놓으면 접근성 설정을 반영한 표시 시간을 새로 센다. 숨은 컨트롤 표시와 재생 위치 조절은 접근성 동작으로도 제공한다. 상세 목록의 위치는 같은 항목의 전체화면 왕복 시 복원하며, 재생목록 버튼은 상세 목록 아래에 별도 공간을 사용한다. 화질 메뉴는 영상 상세 정보가 준비된 원격 항목에 표시한다.

## 4. 재생 요청과 URL 해결

```mermaid
flowchart TD
    UI[화면 / ViewModel] --> PM[MediaPlaybackManager]
    PM --> CTRL[MediaController]
    CTRL --> SERVICE[MediaService / MediaSession]
    SERVICE --> EXO[ExoPlayer]
    PM --> STATE[NowPlayingStateHolder]
    STATE --> VM[MainViewModel]
    VM --> REPO[VideoRepository / NewPipe]
    REPO --> DETAIL[VideoDetail]
    DETAIL --> SELECT[스트림 선택 / DASH manifest 생성]
    SELECT --> PM
    PM --> RESOLVE[PendingMediaItemResolver]
    EXO --> SOURCE[CustomMediaSourceFactory]
    SOURCE --> RESOLVE
```

1. 검색 결과·목록·로컬 파일 화면에서 `MediaPlaybackManager`를 호출한다.
2. 로컬 파일은 content URI를 바로 사용한다. 원격 영상은 `transpose-pending://media/...` URI로 먼저 등록한다.
3. 현재 영상 StateFlow를 MainViewModel이 관찰하고 `VideoRepository.fetchVideoDetail()`로 실제 스트림을 구한다.
4. `SelectStreamUseCase`는 AUTO에서 합본 URL을 우선하고, 합본이 없으면 360p에 가장 가까운 영상 전용 스트림과 설정에 맞는 오디오를 고른다. 지정 화질은 분리 스트림을 우선하고, 한쪽이 없으면 가장 가까운 합본을 사용한다. 재생할 수 있는 조합이 없으면 전용 오류를 표시한다.
5. 매니저는 현재 항목의 ID를 확인해 MediaItem을 교체한다. 합본만 pending 로더에 URL을 전달한다. 분리 재생은 교체로 기존 대기를 취소한다. 소스 팩토리는 별도 오디오 URL이 있으면 두 DASH 소스를 병합한다. manifest 생성 실패 시 합본이 있으면 합본을 쓰고, 합본이 없거나 manifest 파싱이 실패하면 두 URL을 직접 병합한다.
6. 컨트롤러 listener가 재생·전환·오류 상태를 갱신한다. 재생목록 오류는 다음 항목으로 넘기는 처리가 있다.

`PendingMediaItemResolver`는 ConcurrentHashMap과 CountDownLatch를 사용하며 URL 대기는 30초 제한이다. 서비스의 URL 해결 책임이 완전히 독립된 구조는 아니다. 화면 ViewModel의 생명주기와 영상 상세 조회가 백그라운드 연속 재생에도 영향을 줄 수 있으므로 관련 수정 시 함께 추적해야 한다.

`MediaService.onTaskRemoved()`는 플레이어를 중지하고 목록을 지운다. 일반적인 화면 백그라운드 전환과 최근 앱 목록에서 제거하는 동작을 구분해서 테스트해야 한다.

## 5. 실제 오디오 파이프라인

```mermaid
flowchart LR
    DEC[ExoPlayer Decoder] --> VR[VocalRemovalProcessor]
    VR --> SS[SignalsmithAudioProcessor]
    SS --> JNI[JNI / SignalsmithProcessor.cpp]
    JNI --> OUT[DefaultAudioSink / AudioTrack]
    VR -. 추론 작업 .-> ONNX[STFT / ONNX Runtime / ISTFT]
```

[MediaModule.kt](media/src/main/java/com/example/media/di/MediaModule.kt)에서 singleton ExoPlayer와 프로세서를 제공한다. `ProcessorRenderersFactory`는 `SignalsmithAudioProcessorChain`을 DefaultAudioSink에 주입하고 PCM 16bit 출력 및 AudioTrack playback parameter 비활성화를 명시한다. 처리 순서는 **보컬 분리 → 피치·템포·기타 효과**다.

현재 템포 경로는 `AudioEffectsManager.setTempoSemitones()` → `SignalsmithAudioProcessor.setTempoSemitones()` → native `setTempoRate()`다. native가 입출력 프레임 수를 바꾸며 0.5~2.0배 범위로 동작한다. 피치는 UI 매니저 기준 ±24 semitone 범위다.

`SignalsmithAudioProcessorChain.applyPlaybackParameters()`는 DEFAULT를 반환한다. `getMediaDuration()`은 프로세서의 템포 구간별 프레임 매핑에 위임한다. `MediaPlaybackManager.setPlaybackSpeed()` 메서드는 남아 있지만 현재 효과 UI의 템포 전달 경로는 아니다. 속도·영상 싱크 수정 시 native 처리와 이 시간 매핑을 함께 확인해야 한다.

`MediaModule`의 LoadControl은 5MiB 목표보다 최소 5초의 전방 버퍼를 우선한다. 탐색 직후 영상·오디오 중 한쪽의 데이터만 남아 로딩이 멈추는 상황을 방지한다.

native 효과 체인에는 Signalsmith stretch, Chorus, Reverb+, Reverb, Tone filter, EQ 및 출력 limiter가 있다. 파라미터 공유에 atomic을 사용하고 효과 전환에는 wet 혼합과 fade 처리가 있다. Kotlin 프로세서는 direct buffer/JNI, format 설정, flush/reset, EOS 및 출력 전환을 관리한다. 탐색 시 stretch와 함께 코러스·리버브 두 종류·필터·리미터의 이전 신호를 지운다. 코러스·두 리버브·필터·EQ는 비활성화 페이드가 끝나면 오디오 처리 스레드에서 이전 신호를 지운다. 필터의 초기값과 초기화 버튼은 같은 Vocal Focus 프리셋(650~11000Hz)을 사용한다. Signalsmith 리버브는 reset에서 빠지는 마지막 지연 버퍼를 비우기 위해 사용했던 설정으로 configure를 다시 호출한다.

현재 CMake의 기본 DSP 타깃은 `SignalsmithProcessor.cpp`와 `effects/ReverbPlusEffect.cpp`다. 과거 문서의 HybridAudioSink/SignalsmithBridge를 현재 실행 경로로 재도입하면 안 된다.

## 6. 보컬 제거

- 기본 자산은 `media/src/main/assets/vocal_separation_core.bin` 하나이며 약 29.7 MB다. 로컬 `UVR_MDXNET_3_9662_dynT.onnx`와 SHA-256이 일치한다: `ac929e92c3515ee2a1d484816d892d209314b67ac375691bf11ca05015781f06`. ARM64용 `libonnxruntime.so`는 약 19.2 MB다.
- CMake는 `vocal_removal_native`를 **arm64-v8a에서만** 생성한다. 앱과 기본 DSP는 armeabi-v7a도 빌드 대상으로 가진다.
- 기본 MDX 계열 스펙트럼 입력은 `[1,4,2048,32]`이며 FFT 6144, hop 1024, 출력 구간 24 프레임 설정이다. 모델 출력은 보컬이고, 반주는 원본에서 추정 보컬을 빼서 만든다.
- 44.1 kHz에서 입력 37,888 samples(약 859 ms)마다 새 출력 24,576 samples(약 557 ms)를 만든다. 추출 offset은 6,656 samples다. 모델 입출력에 recurrent state는 없다.
- assets에는 배포 모델만 두며 실험 파일은 포함하지 않는다. 현재 모델과 shape를 기준으로 JNI를 유지한다.
- 모델 로드와 추론은 별도 single-thread executor에서 수행한다. 입출력 ring buffer, generation 번호, 처리 종료 대기, 유휴 세션 해제 경로가 있다.
- 상태는 `BYPASS → WARMUP → ACTIVE`, 출력 부족 시 `STARVED`다. 활성화 준비·버퍼 고갈 중에는 원음 노출 대신 fade 후 무음을 출력한다. 따라서 활성화 직후 무음과 모델 실패 후 무음을 구분해야 한다.
- JNI 기본 경로는 NNAPI를 끄고 XNNPACK 연결을 시도한다. 현재 native는 XNNPACK 연결 실패 후에도 세션 생성을 계속한다. Kotlin 로그의 `cpuFallback=disabled`만으로 CPU fallback 금지를 단정할 수 없다.
- 보컬 제거 처리에는 XNNPACK 스레드 수 설정, PerformanceHint, 처리 단계별 p50/p95/p99 통계, 발열 정책이 포함된다.
- 발열 정책은 Normal/Warm/Hot/Severe와 히스테리시스를 사용한다. Hot에서는 confidence filter를 줄이고 다음 세션 스레드 수를 낮추며, Severe에서는 manager callback으로 보컬 제거를 끈다.
- Activity 백그라운드 전환으로 보컬 제거를 자동 해제한다. Severe 발열에 의한 중단은 유지한다. 최근 앱 목록에서 제거 시 MediaService가 재생을 중지하는 정책은 별개다.
- confidence filter는 반주가 아니라 원음에서 차감할 성분을 반환한다. 모델 범위 밖 고음역은 원음에서 유지되며, native 정상 경로는 float 차감·wet 혼합 후 마지막에 PCM16으로 변환한다. Kotlin 비상 fallback은 기존 PCM16 중간 경로다.
- native는 고정 window의 iSTFT 정규화 값을 재사용하고, ONNX 입출력 텐서를 버퍼 주소·shape가 같은 동안 재사용한다. 출력은 caller buffer에 직접 기록한다. 모델 가중치·T·FFT·hop은 변경하지 않았다.

모델 실험 자료는 `experiments/`에 있고 Gradle 앱 모듈은 아니다. 실험 모델을 assets에 넣으면 배포 용량·런타임이 달라지므로 현재 배포 자산과 구분해야 한다.

보컬 제거는 기본 1개 출력 구간이 준비된 후 다음 입력을 최대 4096프레임(44.1kHz에서 약 93ms) 더 모은다. 이 구간은 WARMUP 무음으로 처리하고, 2개 출력 구간이 이미 준비되면 즉시 시작한다. 처리 스레드를 재우지 않는다. 진단 property로 1~3을 명시하면 추가 대기 없이 해당 구간 수를 비교한다. ACTIVE 중 빈 구간은 직전 PCM 프레임의 좌우 채널별로 최대 64프레임에 걸쳐 페이드아웃하고, 처리된 신호가 다시 들어오면 64프레임 동안 페이드인한다. 복구 reserve는 total 처리시간 EMA와 STARVED 이력을 사용한다. ACTIVE 출력 부족 횟수·누락 프레임 및 ring drop을 별도로 계측한다. ORT 연산 프로파일은 명시적 진단 property가 켜진 다음 모델 세션에서만 수집한다. session-only 고정 shape도 진단 옵션이며 기본 off다. SM-N981N 실측에서는 기본 동적 모델의 kernel이 CPU provider에서 실행됐고, 고정 shape로 XNNPACK에 배정하면 layout 변환이 늘고 느려져 기본 채택하지 않았다.

## 7. 저장소와 빌드

Room DB는 버전 3, `playlists`/`videos` 두 테이블이며 1→2, 2→3 migration이 있다. v3는 로컬 URI·경로·artist·album 등을 추가한다. domain의 `PlayableItem.Remote/Local`이 원격 영상과 로컬 파일을 공통으로 표현한다.

DataStore에는 repeat/shuffle/video quality/audio quality가 저장된다. 오디오 효과 파라미터는 현재 AudioEffectsManager의 메모리 StateFlow 중심이다. NewPipe는 downloader/manager/pager/mapper/repository로 분리되고, 검색·채널·재생목록 페이지를 상태 있는 pager로 처리한다. 검색 제안은 Retrofit, 업데이트 정보는 Firebase Remote Config, 오류 보고는 `CrashReporter` 인터페이스를 거친 Firebase Crashlytics다.

버전 카탈로그 기준 Kotlin 2.0.21, AGP 8.5.2, Media3 1.4.1, NewPipe v0.26.3, Room 2.6.1, 앱 1.3.1/code 7, minSdk 25/compile·target 34다. 이는 로컬 설정값이며 외부 최신 버전을 조사한 결과는 아니다.

convention은 Java/JVM 1.8, kapt/Hilt/Room, Compose 및 의존성 묶음을 중앙 관리한다. native는 NDK 27.0.12077973, CMake 3.22.1, C++17, android-26 플랫폼 인자를 사용한다. minSdk 25와 native android-26의 실제 패키지 호환성은 별도 확인 대상이다. release는 현재 debug signing과 minify/resource shrink를 사용한다.

## 8. 후속 작업 시 우선 확인할 지점

아래는 코드 검토 및 후속 검증 대상이다.

1. **분리 스트림 예외**: 합본이 없고 DASH manifest를 생성할 수 없을 때 두 URL을 직접 병합하는 경로는 실제 영상으로 추가 확인해야 한다.
2. **영상 상세 응답 경쟁**: 상세 조회 후 현재 영상 ID를 확인한다. 별도 `viewModelScope.launch`에서 실행되는 이전 요청은 자동 취소되지 않으므로 같은 영상을 빠르게 다시 선택할 때의 응답 순서는 추가 확인 대상이다.
3. **개인 목록의 동일 영상 중복 소속**: VideoEntity 기본키가 영상 id 하나이고 insert는 REPLACE다. mapper도 원격 영상 id를 유지한다. 동일 영상을 다른 목록에 추가하면 기존 행의 playlistId가 교체되는 구조이므로 여러 목록에 같은 영상을 담는 요구와 충돌할 수 있다.
4. **singleton 플레이어의 생명주기**: service 종료 시 singleton ExoPlayer를 release하며 controller provider는 생성 시 한 번 연결한다. 서비스 재생성과 Activity 재생성 시 복구 흐름을 확인해야 한다.
5. **캐시·네트워크 경로 구분**: CustomHttpDataSource를 DI로 전달하지만 현재 source factory의 주요 생성 경로는 DefaultHttpDataSource를 사용한다. DASH에는 64 MiB 캐시가 연결되며 progressive 경로는 동일 캐시를 사용하지 않는다.
6. **보컬 모델 로드 실패와 UI 지원 상태**: isSupported는 native 라이브러리 로드 가능 여부 중심이고 모델 로드 실패가 곧바로 UI 비활성으로 이어지지는 않는다. WARMUP 무음, 재시도, 실패 표시를 함께 확인해야 한다.
7. **동기화·flush·추론 버퍼**: native 템포와 보컬 분리 지연, seek 및 백그라운드 전환은 실제 ARM64 기기 검증이 필요하다. JVM 정책 테스트만으로 음질·A/V sync·native 메모리 안전성을 입증할 수 없다.

## 9. UI와 작업 진입점

색상은 `core/ui`의 `AppColors`와 `MaterialTheme`, 타이포그래피는 Compose theme를 기준으로 한다. UI 변경 시 기존 토큰을 재사용하고 임의의 화면 크기를 전제하지 않는다. 플레이어는 인라인/전체화면과 시트 상태를 함께 관리하므로 inset, 제스처 소유권, 접근성, 탐색 동작을 함께 확인한다.

| 다음 작업 | 함께 읽을 시작점 |
|---|---|
| 시트·전체화면·제스처 | MainScreen, PlayerBottomSheet, PlayerBottomSheetScaffold |
| 재생·큐·오류·화질 | MainViewModel, MediaPlaybackManager, NowPlayingStateHolder, PendingMediaItemResolver, CustomMediaSourceFactory |
| 피치·템포·이펙트 | ConvertAudioEditViewModel, AudioEffectsManager, SignalsmithAudioProcessor/Chain, SignalsmithProcessor.cpp |
| 보컬 제거 | VocalRemovalProcessor, VocalRemovalNative.cpp, ThermalPolicy, RollingTelemetry, PerformanceHint |
| 목록 저장·로컬 파일 | MyPlaylistDBRepositoryImpl, VideoEntity/DAO, MyPlaylistMapper, LocalFileRepositoryImpl |
| 검색·YouTube 추출 | core/ui의 ViewModel, core/data/newpipe의 repository/pager/mapper |
| 의존성·배포 | gradle/libs.versions.toml, build-logic/convention, app/build.gradle.kts, audio-effect CMake |

## 10. 빌드와 검증 명령

```bash
./gradlew :app:assembleDebug
./gradlew :media:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :benchmark:connectedBenchmarkAndroidTest
./gradlew :baselineprofile:connectedNonMinifiedReleaseAndroidTest
```

실행 결과와 한계는 [검증 기록](docs/VALIDATION.md)에 남긴다. 단위 테스트 통과를 실제 기기 음질·백그라운드 안정성 검증으로 대체하지 않는다.

모듈 그래프 생성 플러그인은 루트 `build.gradle.kts`에 남아 있으며 명시적으로 생성 작업을 실행하면 `module-graph.md`가 다시 생긴다. 이 파일은 필요할 때 사용하는 생성물이며 유지할 구조 문서는 이 README 하나다.
