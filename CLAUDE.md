# SSAju Backend

SSAFY 사주 기반 커리어 상담 서비스의 백엔드 (Java 21 / Spring Boot 4.0.5)

## 현재 상태

`develop`은 새 구조로 처음부터 다시 만드는 중이다. 이전 코드는 `main`에 있으며 운영 중이다.

- 필요한 코드는 `main`에서 검토한 뒤 하나씩 가져온다. 통째로 복사하지 않는다.
- 새 구조가 완성되기 전에는 `develop`을 `main`에 합치지 않는다. `main`에 푸시하면 운영에 배포된다.

## 명령어 (`SSAju/`에서 실행)

- 빌드: `./gradlew build`
- 실행: `./gradlew bootRun`
- 테스트: `./gradlew test` (커밋 전 통과 필수)

## 보안

- API Key, 토큰, 비밀번호, 개인정보를 코드에 넣지 않는다. 환경변수를 사용한다.
- `application-local.yaml`과 `.env`는 커밋하지 않는다.
