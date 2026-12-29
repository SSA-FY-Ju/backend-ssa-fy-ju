# SSAju Backend

SSAFY 사주 기반 커리어 상담 서비스의 백엔드

## 명령어 (`SSAju/`에서 실행)

- 로컬 MySQL·Redis: `deploy/`에서 `docker compose -f docker-compose.local.yml up -d` (처음에는 `.env.example`을 `.env`로 복사해 값을 채운다)
- 로컬 설정: 처음에는 `deploy/application-local.yaml.example`을 `SSAju/src/main/resources/application-local.yaml`로 복사해 값을 채운다
- 빌드: `./gradlew build`
- 실행: `./gradlew bootRun`
- 전체 검사: `./gradlew check` (형식, 구조, 테스트)
- 형식 자동 정리: `./gradlew spotlessApply`

## 커밋 전

커밋과 PR은 `docs/COMMIT.md`를 따른다.

코드를 바꿨으면 `./gradlew check`가 통과해야 커밋할 수 있다. 실패한 검사를 끄거나 규칙을 느슨하게 바꿔서 통과시키지 않는다.

- 형식: Spotless
- 구조: `ArchitectureTest`
- 동작: 나머지 테스트

## 개발 규칙

코드를 쓰거나 고칠 때 아래 문서를 따른다.

- 구조: @docs/ARCHITECTURE.md
- 이름: @docs/NAMING.md
- 테스트: @docs/TEST.md

## 배포

- `main`에 푸시하면 운영에 배포된다.

## 주석

주석은 쓰지 않는 것이 기본이다. 설명이 필요하면 먼저 이름과 구조를 고친다. 아래 두 경우에만 한두 줄로 쓴다.

- Java 인터페이스: 이름만 봐서는 알 수 없는, 쓰는 쪽이 지켜야 할 약속. 구현체에는 쓰지 않는다.
- SQL과 설정 파일: 문자열 컬럼이나 설정에 들어갈 수 있는 값(`-- USER, ADMIN`), 값만 봐서는 알 수 없는 제약

코드가 하는 일의 설명, 실행 방법, 구역 제목, 작업 번호와 변경 이력, 주석 처리한 코드, 이름을 되풀이하는 Javadoc은 쓰지 않는다.

## 보안

- API Key, 토큰, 비밀번호, 개인정보를 코드에 넣지 않는다. 환경변수를 사용한다.
- `application-local.yaml`과 `.env`는 커밋하지 않는다.
