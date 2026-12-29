package ssafy.SSAju.auth.application.provided;

import java.util.Optional;
import ssafy.SSAju.auth.domain.SocialProvider;

public interface AuthLoginUseCase {

    Optional<Long> login(AuthLoginCommand command);

    record AuthLoginCommand(SocialProvider provider, String providerId) {}
}
