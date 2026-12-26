# 작업 규칙

갱신일: 2026-12-26.

## 읽기 순서와 문서 갱신

1. [docs/README.md](docs/README.md): 현재 코드 구조의 단일 기준.
2. [docs/GOALS.md](docs/GOALS.md): 사용자 결정과 진행할 목표.
3. [docs/VALIDATION.md](docs/VALIDATION.md): 실제 검증 결과와 미검증 범위.

루트의 [영문 README](README.md)와 [한국어 README](README_KO.md)는 서비스 소개용이다. 개발 정보는 [개발 가이드](docs/README.md)에 정리한다.

구현·정책·목표 변경 시 해당 문서를 같은 작업에서 갱신한다. 새 구조/분석/일회성 보고서 MD를 중복 생성하지 않는다. 외부 라이브러리의 문서·라이선스와 생성물은 이 문서 정책의 정리 대상이 아니다. 목표를 현재 구현인 것처럼 기록하지 않는다.

## 현재 사용자 결정

현재 모델과 AudioProcessor 처리 방식을 유지한다. 모델 교체, 재학습, 별도 선행 처리 구조를 임의로 도입하지 않는다. 2026-09-18 사용자 확인에 따라 백그라운드 자동 해제를 유지하고 전경 재생의 품질·안정성을 개선한다. 이전 백그라운드 유지 목표보다 이 결정이 우선한다.

## 코드 작업 규칙

- 기존 미커밋 작업을 덮어쓰거나 되돌리지 않는다.
- Kotlin도 `src/main/java`를 사용한다. 모듈별 기존 package를 따른다.
- 버전·SDK는 `gradle/libs.versions.toml`, 공통 빌드 정책은 `build-logic/convention`에서 관리한다. 앱 release override도 함께 확인한다.
- UI 구성은 feature/main, 재생 처리는 media, native DSP는 audio-effect, 저장소 구현은 core/data에 둔다. 새 계약은 core/domain에 두고 기존 NewPipe 타입 노출을 확장하지 않는다.
- 데이터 저장소 추가 시 Hilt 바인딩을 확인한다. Room schema 변경은 migration과 함께 검증한다.
- UI는 기존 AppColors/MaterialTheme를 재사용하고 화면 크기·inset·접근성을 확인한다.
- tempo는 현재 Signalsmith native 경로다. Media3 시간 매핑과 A/V sync를 함께 확인한다.
- 모델 assets에는 배포 파일만 둔다. 실험 모델·대용량 결과를 패키징하지 않는다.
- vendor Signalsmith/ONNX 헤더, build/.gradle/.kotlin/.cxx, 가상환경, APK 및 traces를 앱 소스로 취급하지 않는다.
- legacy 코드 제거는 실제 Gradle/CMake 참조와 검증을 확인한 후 별도 작업으로 한다.
- local.properties를 이식 가능한 설정의 기준으로 삼지 않는다.

## 검증과 기록

변경에 맞는 빌드·테스트 명령은 [개발 가이드](docs/README.md)를 따른다. JNI/보컬 제거/템포 변경은 출력 수치 비교와 ARM64 기기 재생 검증을 포함한다. seek, pause/resume, 효과 전환, 화면 꺼짐, 다른 앱 사용, 복귀, 장시간 발열을 확인한다. placeholder 테스트 통과를 재생 품질 보장으로 해석하지 않는다. 실행하지 않은 검증과 측정하지 않은 성능 개선을 완료로 기록하지 않는다.
