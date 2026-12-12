# 검증 기록

갱신일: 2026-12-13. 구조는 [README](../README.md), 목표는 [GOALS](GOALS.md)에 둔다. 새 결과는 이 파일에 갱신하고 일회성 보고서 MD를 늘리지 않는다.

## 확인된 결과와 한계

| 항목 | 결과 | 한계 |
|---|---|---|
| 이 세션의 초기 구조 분석에서 `:media:testDebugUnitTest` | ThermalPolicy 6개, RollingTelemetry 4개, 총 10개 통과 | DSP 음질·기기 재생 검증 아님. 문서 정리 후 재실행한 것으로 표기하지 않음 |
| 과거 SM-N981N / SDK33 스레드 벤치마크 | 기기는 연결됐으나 Vocal Removal UI 탐색에서 실패 | 추론 성능 비교 미완료. ‘기기 없음’이라는 더 오래된 보고보다 이 기록이 최신 |
| 이후 벤치마크 harness 수정 | 전경 확인·한영 라벨·런타임 로그 gate 보강, 과거 기록상 media/benchmark 빌드 통과 | 수정 후 connected 벤치마크 성공 근거 없음 |
| 현재 모델 신원 | 배포 bin과 로컬 3_9662_dynT 해시 일치 | 모델 간 Android 품질 순위를 뜻하지 않음 |
| 문서 통합 | 현재 구조·목표·검증·작업 규칙으로 통합 | 제품 코드 및 모델 최적화는 아직 수행하지 않음 |

## 2026-09-17: 동일 모델 첫 개선

변경: full-band dry에서 제거 성분 차감, 정상 경로 float 혼합 후 PCM16 변환, iSTFT normalization 재사용, ONNX 입출력 텐서/출력 버퍼 재사용, Activity 백그라운드 자동 해제 제거. 기존 confidence 곡선·스레드 설정·모델·FFT/hop/T는 유지했다. Severe thermal 중단은 유지한다.

- 변경 전 production JNI를 호스트 테스트로 호출하여 문제를 재현했다. 보컬 추정 0, mono, wet=0.5에서 기대 입력 대비 최대 PCM 차이 3000이었다.
- 수정 후 신호 테스트: mono/stereo × filter on/off × vocalOnly on/off × wet 0/0.5/1 × 추정 보컬 비율 0/0.5/1/8의 96개 조합. 저음역과 약 18.4 kHz의 합성 입력을 사용했다. 정상 비율의 analytic 기준 대비 최대 PCM 차이는 1, 과대 추정 스트레스 입력은 7이었다. 과대 추정 오차 한계는 원본 PCM 양자화가 추정 배율만큼 증폭되는 점을 반영한다.
- 고정 window 정규화는 기존 누적식과 정확히 일치했다. 반복 호출과 frame 수 32→16→32 변경을 검증했다.
- 실제 배포 모델로 ORT 기존 동적 출력 할당과 새 출력 버퍼 경로를 비교했다. T=32/64/32, 반복·출력 버퍼 주소 변경의 9회 비교에서 최대 float 차이 0. 세션 해제·재로드 후 추론도 통과했다. T=64는 테스트에만 사용하며 앱 설정은 T=32다.
- 호스트: macOS ARM64, ONNX Runtime 1.21.0 CPU. 이 호스트 ORT에는 XNNPACK이 없어 CPU provider로 실행했다. Android XNNPACK 출력·속도를 검증한 것으로 해석하지 않는다.
- `./gradlew :app:assembleDebug :media:testDebugUnitTest --console=plain` 성공. JVM 정책 테스트 10개 통과. Android ARM64 native 빌드를 포함한다.
- 배포 모델 SHA-256은 변경 전과 동일: `ac929e92c3515ee2a1d484816d892d209314b67ac375691bf11ca05015781f06`.
- `adb devices -l`: 연결 기기 없음. 화면 꺼짐·다른 앱 사용, seek/복귀, 30분 연속 재생, 발열 및 A/V sync, 실제 곡 청취와 Android 성능 수치는 미검증이다.

원본 호스트 로그: `build/reports/vocal-native/host-tests.log`. 빌드 로그: `/tmp/transpose-build-20260917.log`. 두 경로는 로컬 생성 결과이며 영구 소스가 아니다. 재실행 가능한 테스트는 `audio-effect/src/test/native/`에 둔다.

호스트 실행 예시(로컬 JDK와 ORT shared library 경로를 지정):

```bash
python3 audio-effect/src/test/native/run_tests.py \
  --ort-library /path/to/libonnxruntime.dylib \
  --java-home /path/to/jdk \
  --cxx /Library/Developer/CommandLineTools/usr/bin/clang++ \
  --sysroot /Library/Developer/CommandLineTools/SDKs/MacOSX.sdk
```

이 환경에서는 기존 `experiments/tflite_gpu/.venv`의 ORT 1.21.0 dylib를 사용했다. 실행기는 production과 같은 `-O3 -ffast-math`로 컴파일한다. 테스트의 JNI 대역은 메모리 접근만 제공하며 Android lifecycle 검증을 대체하지 않는다.

남은 항목: 실제 기기 측정 후 STFT 중복 프레임 캐싱의 비용 대비 효과 판단, 비상 PCM16 fallback 경로의 float화, 실제 곡 품질 A/B. 이번 결과만으로 ‘백그라운드 성능 문제 해결’이나 속도 향상률을 주장하지 않는다.

## 2026-09-18: 사용자 제공 Android 로그

관측 구간: 00:08:57~00:09:14, chunk 1~26 완료 및 27 일부. 기기 모델·템포·전경/화면 꺼짐 여부·APK 식별은 로그만으로 확인되지 않는다. 변경 전 동일 조건 비교 자료는 없다.

- XNNPACK attach 성공, 요청/활성 스레드 4. PerformanceHint 세션 생성은 null로 실패했지만 추론은 계속됐다.
- chunk 24 집계: 평균 ONNX 326 ms, 전체 337 ms, STFT 6 ms, iSTFT 5 ms. 새 출력 예산 557 ms. 전체 처리 비율 약 0.605, ONNX 단계 비중 약 96.7%. ONNX 수치는 pack/unpack도 포함하지만 native 세부 시간은 대부분과 일치한다.
- warmup 제외 집계의 전체 p95/p99는 356 ms. 짧은 표본으로 장시간 부하를 대표하지 않는다.
- `starvedTransitions=0`은 STARVED 상태 전환이 없었다는 뜻이다. ACTIVE의 일시적 shortfall 보정까지 없었다는 증거는 아니다.
- `rtf`는 현재 전체가 아닌 ONNX 단계 / 예산이다. 첫 8 chunks의 percentile=0은 warmup 표본 제외 결과이며 처리시간 0이 아니다.
- `outputAvailMs=0~46`은 새 출력 enqueue 전 관측이다. `inputAvailMs=1160~1207`도 현재 처리 입력 discard 전 값이며 그 전체를 밀린 시간으로 볼 수 없다. 이 구간에서는 입력 큐가 지속 증가하는 모습은 없다.
- 설정 `preBufferMs=1003→1114`와 실제 시작 조건은 다르다. `warmupActivationPreBufferBytes()`는 한 출력 구간인 557 ms로 시작 조건을 제한한다. ACTIVE에서는 목표 prebuffer까지 다시 채울 때까지 기다리는 경로가 없다.

판정: 제공 구간의 처리량은 명목상 1배속 예산 안에 있다. 체감 개선·백그라운드 안정성·변경 전후 속도 향상은 이 로그로 확정할 수 없다. 다음 우선순위는 실제 끊김 구간의 total/큐/shortfall 관측과 시작·복구 버퍼 정책 검증이다. STFT 잔여 비용만 줄여 큰 전체 속도 향상을 기대하기 어렵다. 이번 로그 분석에서 런타임 코드는 변경하지 않았다.

## 2026-09-18: SM-N981N 전경 재생 실측

사용자가 설치·재생 테스트를 허용한 연결 기기에서 debug APK를 설치했다. 모델 hash와 T=32/FFT6144/hop1024, 기본 4스레드를 유지했다. 입력은 기존 벤치마크의 YouTube 영상 `dQw4w9WgXcQ`, 44.1 kHz stereo, 피치·템포 +0.0이다. 네트워크 영상의 서로 다른 재생 구간을 순서대로 측정했으므로 엄밀한 동일 구간 무작위 A/B나 장시간 인증은 아니다.

| 측정 | 시작 reserve 1구간 | 시작 reserve 2구간 |
|---|---|---|
| ACTIVE 진입 시 준비된 출력 | 98,304 bytes / 557 ms | 196,608 bytes / 1,114 ms |
| chunk 88까지 평균 전체 처리 | 338 ms | 336 ms |
| chunk 88까지 전체 p95 / p99 | 351 / 418 ms | 348 / 419 ms |
| 관측 종료 시 ACTIVE shortfall | 2회 / 46 ms | 0회 / 0 ms |
| STARVED 전환 / ring drop | 0 / 0 | 0 / 0 |
| 관측 마지막 상세 chunk | 88 (약 49초 출력분) | 112 (약 62초 출력분) |

해석: 처리시간 개선 증거가 아니라 시작 reserve의 일시적 출력 부족 흡수 효과를 관찰했다. 2구간은 추가 지연을 요구하므로 기본은 1구간으로 유지했다. 청취·A/V sync·EOS 말단 손실은 미검증이다. 백그라운드 전환 시 `enabled=false` 및 flush, 전경 복귀 시 UI switch=false를 확인했다. 화면 꺼짐 자체는 별도 테스트하지 않았다.

원본: `build/reports/vocal-device/session.log` 및 `session-final.log`. 초기 부분 캡처보다 이 세션 로그를 우선한다. 기존 `STARVED=0` 로그로는 놓치던 ACTIVE 부족을 새 counter로 확인했다.

### ONNX 연산 프로파일

별도 profiling 세션 45회 추론에서 평균 model_run은 333.22 ms였다. profiling overhead를 포함하므로 일반 실행 속도와 혼합하지 않는다. **수집된 kernel event의 provider는 모두 CPUExecutionProvider**였고 XNNPACK attach 성공이 실제 연산 배정을 의미하지 않았다. 합산 kernel 시간 기준 FusedConv 74.42%, MatMul 14.05%, ConvTranspose 3.70%, Transpose 1.99%였다. kernel 시간 합계는 전체 wall time과 구분한다.

원본: `build/reports/vocal-device/ort-profile.json`, 집계: `ort-summary.json`. 재현 도구: `audio-effect/src/test/native/summarize_ort_profile.py`.

현재 Android runtime은 1.21.0이다. [해당 버전의 XNNPACK Conv 지원 검사](https://github.com/microsoft/onnxruntime/blob/v1.21.0/onnxruntime/core/providers/xnnpack/nn/conv_base.cc)는 입력 C/H/W의 정적 크기를 요구한다. 모델의 동적 T가 배정을 막는 원인 후보여서 session-only `batch_size=1, T=32` override를 진단 옵션으로 추가했다. 모델 바이너리·가중치를 수정하지 않는다. 고정 shape 옵션은 기본 off이고 host CPU 출력 비교에서 maxError=0이었다. Android XNNPACK과 기존 CPU 사이 수치 동등성은 이 호스트 테스트로 입증되지 않는다.

### 고정 shape 기기 비교 결과

별도 실행의 42회 profile에서 session-only T=32 지정 시 XNNPACK이 Conv 40개와 ConvTranspose 5개를 실제 수행했다. 하지만 평균 profiled model_run은 395.70 ms로 dynamic 기준 333.22 ms보다 느렸다. Transpose는 추론당 2개에서 36개로 증가했고 합산 kernel 시간 비중이 1.99%→11.46%였다. Conv 배정은 가능해졌지만 EP 사이 layout 변환 비용 등이 늘어 전체 개선으로 연결되지 않았다. 순차 측정이고 입력 구간·기기 상태가 완전히 같지 않으므로 차이 전체를 layout 하나로 단정하지 않는다.

기본값에는 채택하지 않았다. 원본은 `ort-profile-fixed.json`, 집계는 `ort-summary-fixed.json`, 런타임은 `fixed-shape-final.log`(모두 `build/reports/vocal-device/`). 진단 property 4개를 원래의 미설정 상태로 복구했고 profiling 세션 유휴 해제와 결과 저장을 확인했다. 테스트 재생은 일시정지했다. 설치된 APK의 기본은 startup 1구간, dynamic shape, profiling off다.

### 빌드·테스트

`./gradlew :app:assembleDebug :media:testDebugUnitTest --console=plain` 통과. 기존 10개와 새 buffer policy/shortfall test 4개로 JVM 테스트 14개 통과. native 호스트 신호·모델 비교 테스트, fixed shape CPU 비교, ORT profile JSON에 Node event가 생성되는 테스트도 통과했다. Android CPU 장시간 부하, 30분 thermal/seek 회귀는 아직 남아 있다.

## 2026-09-18 플레이어 UI 코드 검토 — 기기 미사용

대상: 현재 미커밋 변경 중 전체화면 전환, 재생 컨트롤/더블 탭, 상세 카드/시머. 앱 동작 코드는 수정하지 않았다. 아래는 코드 경로와 레이아웃 계산에 따른 판단이며 기기에서 재현한 결과가 아니다.

### 수정이 필요한 사항

- **P1 / 전체화면 나가기와 탐색 영역 충돌**: `PlayerBottomSheet.kt`의 진행 바는 컨트롤 뒤에 배치되며 하단 48dp 전체 폭에서 입력을 소비한다. 나가기 버튼은 하단 여백 18dp + 높이 48dp이므로 두 영역이 30dp 겹친다(같은 safeDrawing 하단 기준). 버튼 중앙도 겹쳐 나가기 대신 영상 끝 부근으로 seek할 수 있다. 두 터치 영역을 분리해야 한다.
- **P2 / 탐색 중 자동 숨김으로 seek 취소**: 컨트롤 표시 후 3초 타이머는 스크럽 여부를 보지 않는다. 전체화면에서는 숨김과 함께 진행 바의 `enabled`가 false가 되어 pointerInput이 제거되고, 진행 중 제스처의 finally에서 `onScrubCancel`로 끝난다. 드래그를 마치기 전에 3초가 지나면 선택 위치가 반영되지 않는다. 조작 중 자동 숨김을 보류하고 종료 후 타이머를 다시 시작해야 한다.
- **P2 / 전체화면 왕복 후 탭 초기화**: `MainScreen.kt`는 방향을 landscape/portrait로 변경하지만 `selectedTab`은 `remember`만 사용한다. MainActivity에 회전 configChanges 처리가 없으므로 Activity 재생성 시 Home으로 초기화된다. 선택 탭을 저장/복원해야 한다.
- **P2 / fullscreen padding에 이전 값 사용**: `PlayerBottomSheetScaffold.kt`의 `scaffoldBottomPadding`은 키 없는 remember 안에서 일반 Boolean 인자 `isFullscreen`, `isLocalSearchActive`를 캡처한다. 같은 composition에서 인자가 바뀌어도 분기는 갱신되지 않는다. 회전 재생성으로 가려질 수 있지만 재생성 전 전환 구간이나 방향 변경이 적용되지 않는 환경에서는 불필요한 하단 공간이 남을 수 있다. 키 또는 rememberUpdatedState로 최신 인자를 반영해야 한다.
- **P2 / 전체화면 왕복 후 상세 목록 위치 초기화**: `if (!isFullscreen)`에서 상세 패널 자체를 제거한다. 내부 `rememberLazyListState`를 보관할 외부 state holder가 없으므로 재삽입 시 목록 처음으로 돌아간다. 패널 밖에 목록 상태를 두거나 해당 분기의 saveable state를 보존해야 한다.

### 성능·스타일 및 검증 범위

- 컨트롤과 진행 바가 각각 300ms마다 재생 위치를 조회한다. 숨겨진 전체화면 컨트롤에서도 두 루프가 유지된다. 기존 구조의 최적화 후보이며 실제 CPU 사용량이나 프레임 저하를 측정한 것은 아니다.
- 카드/시머 변경은 주로 tonal/shadow elevation과 배경색이다. 관련 영상은 LazyColumn과 contentType/key를 유지한다. 이 변경만으로 큰 성능 저하가 생긴다는 근거는 찾지 못했다. 그림자 GPU 비용, 실제 터치 처리와 회전 중 영상 표면 재연결은 실측하지 않았다.
- `./gradlew :feature:main:compileDebugKotlin :feature:main:lintDebug --offline` 성공. Lint 0 errors / 7 warnings(방향 고정, Material/Material3 혼용 등). 원본: `/tmp/transpose-ui-review-build.log`, `feature/main/build/reports/lint-results-debug.txt`.
- `git diff --check` 통과. feature/main 테스트는 덧셈/패키지명 예제뿐이며 위 UI 시나리오를 검증하지 않는다. 이번에는 단위 테스트나 기기/에뮬레이터 UI 테스트를 실행하지 않았다. 빌드·Lint 통과를 UI 동작 또는 성능 보장으로 해석하지 않는다.

## 2026-09-18 전체화면 전환 순서·터치 영역·탭 응답 수정

앞선 다섯 항목 일괄 수정은 사용자 요청으로 되돌렸다. 이후 사용자가 보고한 전환 단계 노출, 전체화면 버튼 클릭 시 seek, 컨트롤 표시 지연에 한정해 다시 수정했다.

- 회전 요청 상태와 실제 전체화면 레이아웃을 분리했다. 진입 시 세로 레이아웃을 유지한 채 가로를 요청하고, 해제 시 가로 전체화면을 유지한 채 세로를 요청한다. LocalConfiguration 방향 변경에 따라 레이아웃이 바뀐다.
- MainActivity의 `configChanges="orientation|screenSize"`로 해당 회전에서 Activity 재생성을 방지한다. Compose의 configuration 갱신에 따라 화면을 다시 배치한다. 탭을 saveable로 바꾸거나 상세 목록 상태를 이동하는 이전 수정은 재적용하지 않았다.
- 전체화면 진행 바 높이 48dp를 공통 값으로 두고 컨트롤 행을 그 위 8dp 간격에 배치해 나가기 버튼과 입력 영역을 분리했다.
- 첫 탭 해제 시 바로 컨트롤을 표시/숨김 처리한다. 더블 탭 timeout 동안 표시를 미루던 분기와 더블 탭 후 720ms 단일 탭 차단을 제거했다. 더블 탭 ±5초 동작은 유지한다.
- 회전 시 Activity를 재사용하므로 scaffold의 fullscreen/offset 및 navigation bar/peek height 계산에 최신 인자가 반영되도록 remember 키를 보완했다.

실기기/에뮬레이터 UI 테스트는 실행하지 않았다. 실제 회전 애니메이션의 매끄러움, 탐색 버튼 클릭 및 연속 탭, 내비게이션 방식별 inset은 기기 확인이 필요하다. Android 회전 애니메이션 자체를 제거한 변경은 아니다.

최종 `./gradlew :app:assembleDebug :feature:main:lintDebug --offline` 성공. Lint 0 errors / 6 warnings, `git diff --check` 통과. 빌드 로그: `/tmp/transpose-fullscreen-transition-final.log`. 새 자동 UI 테스트를 추가하거나 실행하지 않았으며, 빌드 성공을 위 동작의 실기기 검증으로 해석하지 않는다.

## 2026-11-20 플레이어 UX 수정 검증

Pixel 8 Pro ARM64 에뮬레이터(API 36), debug APK, 90초 로컬 영상. 전체화면에서 3.75초간 진행 바를 드래그해 20.559초에서 64.910초로 이동했다. 더블 탭으로 5초 이동한 뒤 나가기 버튼으로 세로 화면에 복귀해 위치를 유지했다. 로컬 영상에서는 화질 버튼이 사라졌다. 접근성 클릭으로 숨은 컨트롤을 열고 진행 바의 위치 설정 동작으로 31초 이동을 확인했다.

320dp 폭·글자 크기 150%·3버튼 내비게이션에서 상세 목록을 스크롤한 뒤 전체화면 진입과 뒤로가기를 거쳐 동일한 위치로 복귀했다. 피치·템포 조작부와 재생목록 버튼은 별도 영역에 표시됐다. 앱 debug 빌드와 feature/main Lint 통과(오류 0, 경고 6). Android 11 실물 기기의 회전 프레임, 원격 스트림 재생, TalkBack 음성 안내는 미검증이다.

## 2026-12-12 원격 영상 재생 실패 진단

ARM64 에뮬레이터(API 36), 현재 작업 트리의 debug APK. 홈에서 추천 재생목록을 열고 첫 영상을 선택했다. 목록 조회는 성공했으나 연속 두 항목(`sklf8hODGXA`, `ZOv82bBgeT8`)에서 각각 progressive 0 / videoOnly 12 / audioOnly 5 직후 `videoStreamContent is null`이 기록됐다. 첫 항목은 pending 소스 실패 뒤 Media3 오류 2000과 연결 확인 문구가 기록됐다. MainViewModel이 화질 선택 전에 합본 URL을 필수 검사해 분리 스트림을 사용하지 못한다.

같은 앱의 추출기로 전경에서 별도 표본 확인. 위 두 영상과 `jNQXAC9IVRw`는 합본이 없었고 `dQw4w9WgXcQ`는 합본 1개였다. 네 영상 모두 첫 영상 전용·오디오 전용 주소의 부분 요청에서 HTTP 206과 실제 바이트를 확인했다. 분리 스트림 동시 재생·탐색 및 사용자 기기 재현은 미검증이다. 이번 작업은 진단이며 재생 로직 변경은 없다.

## 2026-12-12 합본 없는 원격 영상 재생 수정 검증

HEAD `7aab494` 작업 트리의 debug APK, Pixel 8 Pro ARM64 에뮬레이터(API 36). 홈 추천 목록에서 이전 실패 영상 `sklf8hODGXA`를 선택했다. 합본 0개에서 AUTO로 DASH 360p를 사용했고 H.264·AAC 디코더 생성과 PLAYING, 재생 위치 증가를 확인했다. 30.793초 일시정지 상태에서 720p로 변경해 위치와 일시정지를 유지했다. 재생 재개 후 다음 항목 `ZOv82bBgeT8`도 합본 없이 DASH 720p로 재생하고 AUTO로 전환했다.

검색으로 연 `dQw4w9WgXcQ`는 합본 1개가 있어 AUTO에서 합본으로 재생했다. 720p DASH로 변경하고 116.827초에서 69.745초로 탐색한 뒤 재생을 재개했다. 71.888초에서 일시정지한 채 AUTO 합본으로 복귀했을 때 위치를 유지했다.

`:app:assembleDebug`, `:core:domain:testDebugUnitTest`(스트림 선택 5개), `:media:testDebugUnitTest`(기존 14개), `:feature:main:lintDebug`(오류 0, 경고 6), `git diff --check` 통과. 실물 Android 11, 장시간 A/V 동기화와 청취, manifest 실패 시 직접 병합 재생은 미검증이다.

## 2026-12-12 전체화면 연속 탐색과 오디오 점검

Pixel 8 Pro ARM64 에뮬레이터(API 36), 작업 트리의 debug APK. `:app:assembleDebug :feature:main:lintDebug` 통과. 앞서 적용한 첫 탭 즉시 전환은 일반 화면에만 유지했다. 전체화면에서 일시정지한 `uEnIsBKkbh4`를 오른쪽 3회, 왼쪽 2회 연속 더블 탭해 76.847초에서 81.847초로 이동했다. 접근성 트리 64회 표본에서 재생·일시정지·전체화면 종료 버튼은 0회 검출됐고, 이후 단일 탭으로 표시됐다.

같은 곡을 피치 −2, 템포 기본, Reverb Balanced 켬, 보컬 제거 끔으로 약 8초간 재생했다. AudioFlinger 앱 트랙의 underrun은 0회였다. 별도 합성 신호(44.1kHz 스테레오, 440Hz와 160Hz, 1024프레임 × 512회)를 기본·피치·리버브·두 효과 동시 설정으로 처리했다. 네 조건 모두 출력 크기 이상이 없었고 초기 21블록 이후 왼쪽 채널에서 무음 블록과 클리핑이 없었다. 두 효과 동시 처리 최대 시간은 이번 측정에서 0.651ms였다.

기존 재생 로그 중 보컬 제거가 켜진 약 5초 동안 해당 처리기의 출력 부족이 2회(합계 46ms) 기록됐다. 피치와 리버브만 사용한 구간의 잡음 원인은 미확정이다. 최종 스피커 출력과 실기기 음질은 미검증이며 오디오 코드는 변경하지 않았다. 임시 검증용 APK와 스크립트는 정리했다.

## 2026-12-12 배포 전 점검과 Top 100 지연 진단

- 현재 작업 트리에서 `:app:assembleRelease`(Crashlytics 매핑 업로드 제외), `:media:testDebugUnitTest` 14개, `:core:domain:testDebugUnitTest` 5개 통과. `:app:lintDebug`는 오류 0개, 경고 173개, 기존 baseline 제외 1개. 별도 API 36 ARM64 에뮬레이터에서 로컬 `release/transpose-v1.3.0.apk` 위에 새 release APK를 설치해 한국 Top 100을 열고 첫 곡 재생 위치 증가, 탐색, 일시정지를 확인했다. 둘 다 Android Debug 인증서가 같고 버전도 1.3.0(6)으로 같아 현재 앱의 버전 비교로는 새 버전을 구분할 수 없다. 구 Play 스토어판, Android 11, 실기기 출력은 미검증이다.
- 한국 Top 100 상세 화면을 debug 앱에서 두 번 열었다. 초기화부터 100곡 결과까지 2.922초, 2.183초였고 첫 항목 매핑 시작까지 각각 2.893초, 1.975초였다. 빌드와 동시에 측정한 표본이며 화면 렌더링 시간은 제외했다. 홈과 상세는 각각 새 추출기로 fetchPage를 수행한다. 같은 APK의 NewPipe v0.26.3과 앱 다운로더를 사용한 별도 측정에서 첫 초기화 이후 두 번의 fetchPage는 각각 browse POST 2회로 1.101초와 0.962초가 걸렸다. 상세에서 개수 확인과 변환에 initialPage를 두 번 읽어 두 번째 파싱에 각각 208ms, 192ms가 더 들었다.
- 디버그 APK의 SignalsmithAudioProcessor에 44.1kHz 스테레오 440Hz와 160Hz 합성음을 1024프레임씩 100회 입력하고 무음으로 바꿨다. 탐색 시 호출되는 flush 직후 이전 신호가 −40dBFS를 넘은 마지막 시점은 효과 없음·피치 −2 단독 약 10ms, Reverb Balanced 단독 760ms, 두 효과 동시 809ms였다. 별도 실험에서 리버브를 끄고 2.32초간 무음을 입력한 뒤 다시 켜면 두 효과 동시 조건에서 693ms까지 이전 신호가 해당 기준을 넘었다. 리버브를 처음 켠 대조군은 출력이 0이었다. 전환 시 잔여 신호를 확인했으며 연속 재생 중 잡음과의 인과관계는 미확정이다. 앱 코드 변경이나 배포는 하지 않았다.

## 2026-12-12 1.3.1(code 7) 수정 및 전체화면 검증

HEAD `7aab494` 작업 트리, Pixel 8 Pro ARM64 에뮬레이터(API 36). Debug 및 Release 빌드 성공. Release 빌드에서 Crashlytics 매핑 업로드 제외. 로컬 v1.3.0 위에 동일 Android Debug 인증서의 v1.3.1 설치 성공. APK SHA-256 `897c340efe95c47d2e181ad575f6628568e352628d224719abe23236e2a8d918`. 공개 배포는 하지 않았다.

- 국가별 차트는 홈 로딩 후 한국·미국 각 100곡이 캐시에서 나왔고 상세용 추가 요청이 없었다. 한국 차트 두 번의 탭부터 접근성 트리 첫 곡 검출까지 초기 수정 빌드에서 339ms와 302ms, 최종 빌드에서 debug 707ms, release 673ms였다. 기기 부하가 달랐고 이전 측정은 초기화부터 데이터 수신까지여서 직접적인 속도 배율로 환산하지 않는다. 일반 추천 목록 29곡은 별도로 조회됐다. 캐시 동시 접근·만료·실패·목록 격리 등 4개, media 14개, domain 5개 단위 테스트 통과.
- Debug APK의 실제 JNI 경로에서 앞선 합성음 실험을 반복했다. 44.1kHz 기본·피치 −2·Reverb Balanced·둘 동시·피치 −2와 Reverb+ 및 48kHz 피치 −2와 Reverb Balanced의 6조건에서 각각 flush 뒤 무음과 효과를 끄고 무음 100블록 후 다시 켜기를 측정했다. 두 채널 모두 12조건에서 검사 구간 잔여 신호 절댓값 최댓값 0. 기존 동시 설정의 809ms·693ms 잔여 신호가 검출되지 않았다. Reverb+에서 단순 reset 후 29ms가 남아 기존 설정으로 재구성한 뒤 재검사했다. 비무음 입력 안정 구간에서 무음 블록·클리핑·출력 크기 오류 없음.
- 한국 첫 곡 `GxChUrrY4bc`, debug DASH 1080p, 피치 −2, Reverb Balanced, 템포 기본. 재생 중 연속 탐색 시 5MiB 목표 도달과 전방 버퍼 500ms 미만 경고가 이어진 뒤 `Playback stuck buffering and not loading`으로 다음 곡 전환을 재현했다. 최소 5초 확보를 우선한 뒤 같은 곡에서 68.386초 일시정지 중 오른쪽 3회·왼쪽 2회 더블 탭으로 73.386초 이동, 재생 중 같은 순서로 탐색 후 90.199초까지 같은 곡 재생을 확인했다. 홈·화면 꺼짐·복귀 후에도 위치가 증가했다.
- Release에서도 시스템 전체화면 안내를 닫은 뒤 동일 곡과 효과로 확인했다. 일시정지 중 91.791초에서 96.791초로 이동하고, 재생 중 반복 후 동일 곡 113.496초까지 재생됐다. 연속 더블 탭 중 컨트롤 검출 0회(debug 114표본, release 167표본). 이후 단일 탭으로 다시 표시됐다. 전체화면 진행 바 3.65초 드래그 후 세로 복귀 시 release 59.959초와 일시정지가 유지됐다. debug에서 뒤로가기로 복귀할 때도 53.129초를 유지했다.
- ARM64 실물 기기와 Android 11은 연결되지 않았다. 실제 스피커 청취, 연속 재생 잡음의 완전 해소, 장시간 발열, 정밀 A/V 동기화, 구 Play 스토어판 위 설치는 미확인이다.

## 2026-12-12 1.3.1 추가 효과 점검

API 36 ARM64 에뮬레이터의 1.3.1 debug APK에서 SignalsmithAudioProcessor와 JNI를 실행했다. 44.1/48kHz × 모노/스테레오 × 38설정이다. 기본, 코러스 5개, EQ 14개, 필터 9개, 피치 −24/−2/+12/+24, 템포 0.5/0.75/1.25/2배, 복합 1개(피치 −2, 1.25배, 코러스 Classic, 두 리버브, EQ Bass Boost, 필터 Vocal Focus)를 검사했다. 보컬 제거는 별도 재생으로 확인했다.

- 1024프레임 단위로 합성음을 입력했다. 152조건에서 초기 20블록 이후 검사한 54블록의 완전 무음·PCM 최댓값 도달은 0회였다. 74블록 출력 길이에 대한 미디어 시간 오차는 최대 1µs였다. 영상과의 실제 동기화 측정은 아니다. flush 직후 무음과 끄는 순간부터 무음인 경우 재활성화 후 잔여 신호는 없었다.
- 효과를 끈 뒤 32블록 더 소리를 넣고 45블록 무음을 거쳐 무음 중 다시 켜면 EQ 50/56, 필터 36/36, 복합 4/4에서 0이 아닌 잔여 신호가 검출됐다. −60dBFS 이상인 첫 표본부터 마지막 표본까지의 최대 구간은 EQ 20.34ms, 필터 47.90ms, 복합 25.42ms였다. 피치·템포·코러스 단독은 0건. 별도 임시 빌드에서 비활성화 페이드 종료 시 EQ와 필터 상태를 초기화하자 152조건 모두 잔여 신호가 0이었다. 이 비교 변경은 앱에 반영하지 않았다. 코드상 필터 Vocal Focus의 초기 주파수(700/12000Hz)와 초기화 후 값(650/11000Hz)도 다르다.
- 같은 원격 곡 `uEnIsBKkbh4`의 75.974초부터 각각 약 18초 전경 재생, 약 2초 후 보컬 제거 활성화. 28번째 처리 로그 기준 보컬 제거 단독은 출력 부족 2회(46ms), 피치 −2·Reverb Balanced와 함께 사용 시 1회(23ms)였다. 두 경우 모두 입력·출력 드롭은 0바이트였다. 시작 시 모델 준비 여부가 달라 두 설정의 우열을 판단할 수 없다. 실기기 청취와 지속적인 지직거림의 원인은 미확인이다.

## 2026-12-13 1.3.1 효과 수정 후 단기 검증

- EQ·필터 비활성화 처리와 Vocal Focus 초기값을 수정했다. ARM64 API 36 debug에서 앞선 152조건 재검사 결과 재활성화 잔여 신호 90건에서 0건, 탐색 후 0건. 안정 구간 무음 블록·PCM 최댓값 도달 0건. 단위 테스트 30개, debug·release 빌드와 앱 lint 통과(기존 baseline 1건 제외).
- 44.1kHz 로컬 합성 영상, 앱 전경, 출력 음소거. 동시 에뮬레이터에서 처리 지연과 STARVED를 관측해 중단했다. 한 대에서 4096프레임 여유 적용 후 복합 효과 약 2분 27초 동안 23ms 부족 1회. 이후 부족 경계의 스테레오 페이드를 수정했다. 최종 debug에서 보컬 제거 단독 약 132초, 232번째 처리 로그까지 출력 부족·입출력 드롭 0건. 최종 복합 효과 장시간 재생은 사용자 요청으로 수행하지 않았다. 실기기 음질·발열·정밀 동기화는 미확인이다.
- 전체화면 일시정지 중 더블 탭 오른쪽 3회·왼쪽 2회로 137.331초에서 142.331초로 이동했다. 74표본에서 컨트롤 미표시, 단일 탭으로 표시, 뒤로가기로 세로 복귀 확인. 릴리즈 서명 검증 완료. 갱신한 로컬 APK SHA-256 `2289a917a0734ab77566ddf55d1270a24101b8f882131fd4b1b7da086ecab07f`. 공개 배포하지 않았다.

## 2026-12-13 일반 화면과 전체화면 연속 탐색

- Pixel 8 Pro ARM64 에뮬레이터(API 36), debug APK, 원격 영상 `uEnIsBKkbh4`. 첫 탭 처리를 늦춘 후에도 일반 화면에서 ±5초 표시 위를 반복 탭하면 컨트롤 노출과 탐색 누락을 재현했다. 표시 바깥에서는 정상 동작해 표시가 터치 입력을 막지 않도록 수정했다.
- 수정 후 표시 위에서 오른쪽 3회·왼쪽 2회 연속 더블 탭했다. 일반 화면 일시정지 75.974초 → 80.974초, 전체화면 일시정지 89.354초 → 94.354초. 세로 복귀 후 위치와 일시정지를 유지했다. 연속 탐색 중 접근성 트리에서 컨트롤 노출은 일반 화면 일시정지 0/50, 재생 중 0/47, 전체화면 일시정지 0/132였다. 세 경우 모두 이후 단일 탭으로 컨트롤이 표시됐다. 실기기 검증은 수행하지 않았다.
- debug·release 빌드와 `:feature:main:lintDebug` 통과. 기존 인증서와 서명 일치를 확인하고 로컬 `release/transpose-v1.3.1.apk`를 갱신했다. SHA-256 `73bd9837aa7defdf78eb01d5dd3ab154755fc3c4fa7d3f2063361399aba676d3`. 공개 배포하지 않았다.

## 기존 실험에서 보존할 사실

- MDX 후보 파일/변환 흔적: Inst_HQ_5, Inst_3, Kim_Inst, MDXNET 1_9703/2_9682/3_9662/9482/KARA, kuielab a/b vocals. 모두 기기에서 비교 완료했다는 근거는 없다.
- HQ_4 TFLite GPU 시도는 dtype 및 MatMul layout 변환 오류로 실행 가능한 TFLite 생성 전에 막혔다. Android GPU 성능 실패로 해석하지 않는다.
- 현재 방향에서는 후보 모델 교체 실험을 재개하지 않는다. 실험 코드와 바이너리는 삭제하지 않았다.
- `.omo/evidence/`의 원본 log/txt/json/xml/png 등은 유지한다. 과거 중복 요약 MD는 정리했으며 이전 계획의 체크리스트를 현재 목표로 사용하지 않는다.

## 변경별 기록 양식

```text
날짜 / 변경 / commit 또는 작업 트리 식별:
기기·OS / 앱 build type / 모델 hash:
음원·sample rate·채널 / 템포 / 효과 설정:
전경·화면 꺼짐·다른 앱 사용 / 재생 시간:
단위·신호 테스트:
STFT / ORT / iSTFT / total의 평균·p95·p99:
입력 대기·큐 증가 / 출력 부족 횟수·지속시간 / 발열:
보컬 누출 / 반주 손상 / 고음역 / stereo / A/V sync:
원본 결과 파일:
판정 / 아직 검증하지 못한 범위:
```
