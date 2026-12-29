package ssafy.SSAju.auth.adapter.outbound;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ssafy.SSAju.auth.application.required.UserGateway;
import ssafy.SSAju.auth.domain.TempUser;
import ssafy.SSAju.user.application.provided.UserCreateUseCase;

@Component
@RequiredArgsConstructor
class AuthUserGateway implements UserGateway {

    private final UserCreateUseCase userCreateUseCase;

    @Override
    public UUID createUser(TempUser tempUser, boolean termsAgreed, boolean privacyAgreed) {
        return userCreateUseCase.createUser(tempUser.nickname(), termsAgreed, privacyAgreed);
    }
}
