package ssafy.SSAju.user.application.provided;

import java.util.UUID;

public interface UserCreateUseCase {

    UUID createUser(String name, boolean termsAgreed, boolean privacyAgreed);
}
