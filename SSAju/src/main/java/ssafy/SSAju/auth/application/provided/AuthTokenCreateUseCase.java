package ssafy.SSAju.auth.application.provided;

import java.util.UUID;
import ssafy.SSAju.auth.domain.AuthToken;

public interface AuthTokenCreateUseCase {

    AuthToken createToken(UUID userId);
}
