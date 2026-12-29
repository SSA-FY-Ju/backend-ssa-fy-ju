package ssafy.SSAju.auth.application.provided;

import ssafy.SSAju.auth.domain.AuthToken;

public interface AuthTokenRefreshUseCase {

    AuthToken refreshToken(String refreshToken);
}
