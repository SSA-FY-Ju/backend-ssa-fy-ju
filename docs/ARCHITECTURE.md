# 구조 규칙

도메인마다 아래 패키지로 나눈다. 필요한 것만 만든다. 하위 패키지는 `adapter/inbound` 아래에만 `web`처럼 들어오는 방식별로 만든다. 나머지는 클래스 이름으로 구분한다.

| 패키지 | 두는 것 | 참조할 수 있는 패키지 |
|---|---|---|
| `config` | 이 도메인의 코드를 엮는 Spring 설정(`SecurityConfig`). 다른 패키지는 `config`를 참조하지 않는다 | 자기 도메인의 모든 패키지 |
| `adapter/inbound` | 바깥에서 들어오는 요청과 다른 도메인의 이벤트를 받는 코드. 컨트롤러와 요청·응답 record는 `adapter/inbound/web` | `provided`, `domain`, 다른 도메인이 공개한 이벤트 |
| `adapter/outbound` | Client 구현체(외부 API), Gateway 구현체(다른 도메인) | `required`, `domain`, 다른 도메인의 `provided` |
| `infrastructure` | 토큰, Redis처럼 외부 API가 아닌 기술 구현 | `required`, `domain` |
| `application` | Facade, Service만 | `provided`, `required`, `domain` |
| `application/provided` | 이 도메인이 제공하는 기능: UseCase 인터페이스 | `domain` |
| `application/required` | 이 도메인이 필요로 하는 기능: Reader, Repository, Client, Gateway 등의 인터페이스 | `domain` |
| `domain` | JPA 엔티티, enum, 오류 코드, 도메인 규칙 | 없음 |

- UseCase는 컨트롤러, 이벤트 리스너, 다른 도메인의 Gateway가 부르는 인터페이스다. 동작마다 하나씩 만든다.
- Service는 자기 도메인의 DB 작업을 하고 트랜잭션을 건다.
- Facade는 다른 도메인이나 외부 API까지 순서대로 엮어야 할 때만 만든다. 트랜잭션은 여러 Gateway나 Service의 DB 작업이 함께 성공하거나 실패해야 할 때만 건다.
- Facade 중에서는 조회를 맡는 `QueryFacade`만 Reader를 직접 부를 수 있다.
- UseCase는 Facade가 있으면 Facade가, 없으면 Service가 구현한다. Facade와 Service에는 `public`을 붙이지 않는다.
- 자기 Repository가 있는 엔티티는 `shared`의 `AggregateRoot`를, 다른 엔티티를 통해서만 저장되는 엔티티는 `BaseEntity`를 상속한다. id는 저장할 때가 아니라 객체를 만들 때 정해지는 UUID다. id를 미리 정하면 INSERT가 커밋할 때까지 미뤄지므로, 저장 오류를 바로 잡아야 하면 `saveAndFlush`를 쓴다.
- 이벤트는 엔티티가 `registerEvent`로 담고, Service가 저장한 뒤 `DomainEventPublisher`로 발행한다.
- 다른 도메인이 받는 이벤트는 `domain`에 두고 `@NamedInterface("event")`를 붙여 그 이벤트만 공개한다. 받는 쪽은 `package-info.java`에 `"user :: event"`처럼 허용하고 `adapter/inbound`의 리스너에서 받는다.
- 엔티티를 JPA용과 도메인용으로 나누지 않는다. 변환만 하는 클래스를 만들지 않는다.
- DB 조회는 Reader, 저장·수정·삭제는 Repository에 둔다. 둘 다 Spring Data의 `Repository<T, ID>`를 상속하고 쓰는 메서드만 선언한다. `JpaRepository`는 조회와 저장이 섞여 있어 상속하지 않는다.
- 다른 도메인의 정보나 기능은 Gateway로 가져온다. `required`에 필요한 것만 담은 Gateway 인터페이스를 두고, `adapter/outbound`의 구현체만 상대 도메인의 UseCase를 부른다. 엔티티는 다른 도메인의 엔티티 대신 id(`UUID userId`)를 가진다.
- 참조할 수 있는 도메인은 각 도메인의 `package-info.java`에 적는다. 도메인을 추가하면 이 파일도 만든다. 이 파일은 도메인마다 맨 위에 하나만 둔다. 실제로 부를 때만 `"user :: application.provided"`처럼 허용한다.
- `shared`에는 두 개 이상의 도메인이 실제로 쓰는 코드(공통 예외, 오류 응답, `AggregateRoot`)와 모든 요청에 적용되는 코드(요청 로그)만 둔다. 어떤 도메인도 참조하지 않고, 특정 도메인의 규칙과 하위 패키지는 두지 않는다.
- 예외는 `shared`의 `BusinessException` 하나만 쓴다. 오류 종류는 도메인마다 `domain`에 `ErrorCode`를 구현한 enum 하나로 관리하고, 예외 클래스를 따로 만들지 않는다.
- 로그인, 토큰, `SecurityConfig`는 `auth`에, 회원 정보와 탈퇴는 `user`에 둔다. 다른 도메인이 `user`를 참조할 수는 있지만, `user`는 다른 도메인을 참조하지 않는다.
- `docs/adr/`에는 원래 구현을 크게 뒤바꾼 결정만 적는다. 구조를 바꾸기 전에 확인하고, 어긋나는 변경은 먼저 사용자에게 묻는다.
