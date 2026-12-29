package ssafy.SSAju.auth.application;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ssafy.SSAju.auth.application.provided.AuthLoginUseCase;
import ssafy.SSAju.auth.application.required.SocialAccountReader;
import ssafy.SSAju.auth.domain.SocialAccount;

@Component
@RequiredArgsConstructor
class AuthQueryFacade implements AuthLoginUseCase {

    private final SocialAccountReader socialAccountReader;

    @Override
    public Optional<Long> login(AuthLoginCommand command) {
        return socialAccountReader
                .findByProviderAndProviderId(command.provider(), command.providerId())
                .map(SocialAccount::getUserId);
    }
}
