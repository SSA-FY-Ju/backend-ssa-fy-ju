# 이름 규칙

이 프로젝트에서 따로 정한 규칙만 적는다. 널리 쓰이는 관례나 클래스 하나에만 해당하는 이름은 적지 않는다.

| 대상 | 규칙 | 예 |
|---|---|---|
| 엔티티, enum | 접미사 없이 단수 | `Saju`, `SajuType` |
| 컨트롤러, Service | 도메인 + 역할 | `SajuController`, `SajuService` |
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
| UseCase | 도메인 + 동작 + `UseCase` | `AuthCreateUseCase` |
| UseCase에 넘기는 값 | 여러 개면 도메인 + 동작 + `Command` record로 묶어 UseCase 안에 둔다 | `AuthCreateCommand` |
| 객체를 만드는 정적 메서드 | 값 여러 개로 만들면 `of`, 다른 값 하나를 바꿔 만들면 `from` | `User.of(name, agreement)` |
| Swagger 설명 | 도메인 + `Api` 인터페이스에 달고 컨트롤러가 구현한다 | `AuthApi` |
| Facade | 저장·수정·삭제는 도메인 + `Facade`, 조회는 도메인 + `QueryFacade`로 나눈다 | `AuthFacade`, `AuthQueryFacade` |

`Mapper`, `Util`, `Helper`, `Manager`, `Impl`처럼 하는 일이 드러나지 않는 이름은 쓰지 않는다.
