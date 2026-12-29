package ssafy.SSAju.auth.application.provided;

import java.util.Optional;
import java.util.UUID;
import ssafy.SSAju.auth.domain.SocialProvider;

public interface AuthLoginUseCase {

    Optional<UUID> login(AuthLoginCommand command);

    record AuthLoginCommand(SocialProvider provider, String providerId) {}
}
