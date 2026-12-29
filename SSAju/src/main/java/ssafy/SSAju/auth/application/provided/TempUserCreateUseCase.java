package ssafy.SSAju.auth.application.provided;

import ssafy.SSAju.auth.domain.SocialProvider;
import ssafy.SSAju.auth.domain.TempUser;

public interface TempUserCreateUseCase {

    String createTempUser(TempUserCreateCommand command);

    record TempUserCreateCommand(SocialProvider provider, String providerId, String nickname) {

        public TempUser toDomain() {
            return new TempUser(provider, providerId, nickname);
        }
    }
}
