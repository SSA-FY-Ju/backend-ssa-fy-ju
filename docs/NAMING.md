# 이름 규칙

이 프로젝트에서 따로 정한 규칙만 적는다. 널리 쓰이는 관례나 클래스 하나에만 해당하는 이름은 적지 않는다.

| 대상 | 규칙 | 예 |
|---|---|---|
| UseCase | 도메인 + 동작 + `UseCase` | `AuthCreateUseCase` |
| UseCase에 넘기는 값 | 여러 개면 도메인 + 동작 + `Command` record로 묶어 UseCase 안에 둔다 | `AuthCreateCommand` |
| 객체를 만드는 정적 메서드 | 값 여러 개로 만들면 `of`, 다른 값 하나를 바꿔 만들면 `from` | `User.of(name, agreement)` |
| Swagger 설명 | 도메인 + `Api` 인터페이스에 달고 컨트롤러가 구현한다 | `AuthApi` |
| Facade | 저장·수정·삭제는 도메인 + `Facade`, 조회는 도메인 + `QueryFacade`로 나눈다 | `AuthFacade`, `AuthQueryFacade` |
