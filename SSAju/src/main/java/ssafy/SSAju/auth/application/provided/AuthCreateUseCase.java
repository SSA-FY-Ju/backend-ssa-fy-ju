package ssafy.SSAju.auth.application.provided;

import java.util.UUID;

public interface AuthCreateUseCase {

    UUID createAuth(AuthCreateCommand command);

    record AuthCreateCommand(String token, boolean termsAgreed, boolean privacyAgreed) {}
}
