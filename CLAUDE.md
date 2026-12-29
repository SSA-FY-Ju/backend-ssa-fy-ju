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

## 테스트

기능을 추가하면 성공, 실패, 경계 조건의 테스트를 함께 작성한다. 해당하는 것만 만든다.

| 대상 | 확인할 것 | 방법 |
|---|---|---|
| `domain` | 도메인 규칙 | Spring 없이 |
| Service, Facade | 상태 변경, 실패했을 때 되돌리기 | Client와 Gateway는 가짜로 바꾼다 |
| 컨트롤러 | 로그인, 권한, 입력값 | `@WebMvcTest` |
| 직접 쓴 쿼리, 동시 요청 | 실제 DB 동작 | H2 대신 Testcontainers의 MySQL |

아래 상황은 해당 기능을 만들 때 반드시 테스트한다.

- AI 분석이나 외부 API가 실패하면 티켓이 되돌아오고 결과가 저장되지 않는다.
- 동시에 여러 번 요청해도 가진 티켓 수만큼만 분석된다.
- 다른 회원의 분석 결과는 조회하거나 평가할 수 없다.

테스트에서 실제 외부 API를 부르지 않는다.

## 구조

도메인마다 아래 패키지로 나눈다. 필요한 것만 만든다. 하위 패키지는 `adapter/inbound` 아래에만 `web`처럼 들어오는 방식별로 만든다. 나머지는 클래스 이름으로 구분한다.

| 패키지 | 두는 것 | 참조할 수 있는 패키지 |
|---|---|---|
| `config` | 이 도메인의 코드를 엮는 Spring 설정(`SecurityConfig`). 다른 패키지는 `config`를 참조하지 않는다 | 자기 도메인의 모든 패키지 |
| `adapter/inbound` | 바깥에서 들어오는 요청을 받는 코드. 컨트롤러와 요청·응답 record는 `adapter/inbound/web` | `provided`, `domain` |
| `adapter/outbound` | Client 구현체(외부 API), Gateway 구현체(다른 도메인) | `required`, `domain`, 다른 도메인의 `provided` |
| `infrastructure` | 토큰, Redis처럼 외부 API가 아닌 기술 구현 | `required`, `domain` |
| `application` | Facade, Service만 | `provided`, `required`, `domain` |
| `application/provided` | 이 도메인이 제공하는 기능: UseCase 인터페이스 | `domain` |
| `application/required` | 이 도메인이 필요로 하는 기능: Reader, Repository, Client, Gateway 등의 인터페이스 | `domain` |
| `domain` | JPA 엔티티, enum, 오류 코드, 도메인 규칙 | 없음 |

- UseCase는 컨트롤러와 다른 도메인의 Gateway가 부르는 인터페이스다. 동작마다 하나씩 만든다.
- Service는 자기 도메인의 DB 작업을 하고 트랜잭션을 건다.
- Facade는 다른 도메인이나 외부 API까지 순서대로 엮어야 할 때만 만든다. 트랜잭션은 여러 Gateway나 Service의 DB 작업이 함께 성공하거나 실패해야 할 때만 건다.
- Facade 중에서는 조회를 맡는 `QueryFacade`만 Reader를 직접 부를 수 있다.
- UseCase는 Facade가 있으면 Facade가, 없으면 Service가 구현한다. Facade와 Service에는 `public`을 붙이지 않는다.
- 엔티티를 JPA용과 도메인용으로 나누지 않는다. 변환만 하는 클래스를 만들지 않는다.
- DB 조회는 Reader, 저장·수정·삭제는 Repository에 둔다. 둘 다 Spring Data의 `Repository<T, ID>`를 상속하고 쓰는 메서드만 선언한다. `JpaRepository`는 조회와 저장이 섞여 있어 상속하지 않는다.
- 다른 도메인의 정보나 기능은 Gateway로 가져온다. `required`에 필요한 것만 담은 Gateway 인터페이스를 두고, `adapter/outbound`의 구현체만 상대 도메인의 UseCase를 부른다. 엔티티는 다른 도메인의 엔티티 대신 id(`Long userId`)를 가진다.
- 참조할 수 있는 도메인은 각 도메인의 `package-info.java`에 적는다. 도메인을 추가하면 이 파일도 만든다. 이 파일은 도메인마다 맨 위에 하나만 둔다. 실제로 부를 때만 `"user :: application.provided"`처럼 허용한다.
- `shared`에는 두 개 이상의 도메인이 실제로 쓰는 코드(공통 예외, 오류 응답, 공통 시각 컬럼)와 모든 요청에 적용되는 코드(요청 로그)만 둔다. 어떤 도메인도 참조하지 않고, 특정 도메인의 규칙과 하위 패키지는 두지 않는다.
- 예외는 `shared`의 `BusinessException` 하나만 쓴다. 오류 종류는 도메인마다 `domain`에 `ErrorCode`를 구현한 enum 하나로 관리하고, 예외 클래스를 따로 만들지 않는다.
- 로그인, 토큰, `SecurityConfig`는 `auth`에, 회원 정보와 탈퇴는 `user`에 둔다. `auth`만 `user`를 참조하고 반대로는 참조하지 않는다.
- `docs/adr/`에는 원래 구현을 크게 뒤바꾼 결정만 적는다. 구조를 바꾸기 전에 확인하고, 어긋나는 변경은 먼저 사용자에게 묻는다.

## 이름

| 대상 | 규칙 | 예 |
|---|---|---|
| 엔티티, enum | 접미사 없이 단수 | `Saju`, `SajuType` |
| 컨트롤러, UseCase, Facade, Service | 도메인 + 역할 | `SajuController`, `SajuUseCase`, `SajuFacade`, `SajuService` |
| DB 조회 / 저장 | 도메인 + `Reader` / `Repository` | `SajuReader`, `SajuRepository` |
| 요청, 응답 | 도메인 + 동작 + `Request` / `Response` | `SajuCreateRequest`, `SajuDetailResponse` |
| 외부 API 인터페이스 | 하는 일 + `Client` | `SajuAnalysisClient` |
| 그 구현체 | 상대 이름 + 인터페이스 이름 | `OpenAiSajuAnalysisClient` |
| 다른 도메인 인터페이스 | 상대 도메인 + `Gateway` | `TicketGateway` |
| 그 구현체 | 자기 도메인 + 인터페이스 이름 | `SajuTicketGateway` |
| 오류 코드 enum | 도메인 + `ErrorCode` | `TicketErrorCode.NOT_ENOUGH` |
| 조회 메서드 | 없으면 예외는 `get`, 없을 수 있으면 `find` | `getSaju`, `findByProvider` |
| 테스트 메서드 | 한글 문장 | `티켓이_없으면_분석할_수_없다` |
| DB 컬럼 | snake_case, 시각은 `_at`, JSON은 `_json` | `created_at`, `result_json` |

`Mapper`, `Util`, `Helper`, `Manager`, `Impl`처럼 하는 일이 드러나지 않는 이름은 쓰지 않는다.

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
