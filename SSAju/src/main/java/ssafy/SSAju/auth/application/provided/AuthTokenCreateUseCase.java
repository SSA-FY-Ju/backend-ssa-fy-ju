package ssafy.SSAju.auth.application.provided;

import ssafy.SSAju.auth.domain.AuthToken;

public interface AuthTokenCreateUseCase {

    AuthToken createToken(Long userId);
}
