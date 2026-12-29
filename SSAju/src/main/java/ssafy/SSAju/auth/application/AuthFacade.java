package ssafy.SSAju.auth.application;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ssafy.SSAju.auth.application.provided.AuthCreateUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenCreateUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenDeleteUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenRefreshUseCase;
import ssafy.SSAju.auth.application.provided.TempUserCreateUseCase;
import ssafy.SSAju.auth.application.required.AccessTokenGenerator;
import ssafy.SSAju.auth.application.required.RefreshTokenStore;
import ssafy.SSAju.auth.application.required.TempUserStore;
import ssafy.SSAju.auth.application.required.UserGateway;
import ssafy.SSAju.auth.domain.AuthErrorCode;
import ssafy.SSAju.auth.domain.AuthToken;
import ssafy.SSAju.auth.domain.TempUser;
import ssafy.SSAju.shared.BusinessException;

@Component
@RequiredArgsConstructor
class AuthFacade
        implements TempUserCreateUseCase,
                AuthCreateUseCase,
                AuthTokenCreateUseCase,
                AuthTokenRefreshUseCase,
                AuthTokenDeleteUseCase {

    private final TempUserStore tempUserStore;
    private final UserGateway userGateway;
    private final AuthService authService;
    private final AccessTokenGenerator accessTokenGenerator;
    private final RefreshTokenStore refreshTokenStore;

    @Override
    public String createTempUser(TempUserCreateCommand command) {
        return tempUserStore.save(command.toDomain());
    }

    @Override
    @Transactional
    public UUID createAuth(AuthCreateCommand command) {
        TempUser tempUser = tempUserStore
                .take(command.token())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.TEMP_USER_NOT_FOUND));
        UUID userId = userGateway.createUser(tempUser, command.termsAgreed(), command.privacyAgreed());
        authService.createSocialAccount(userId, tempUser);
        return userId;
    }

    @Override
    public AuthToken createToken(UUID userId) {
        return new AuthToken(accessTokenGenerator.generate(userId), refreshTokenStore.save(userId));
    }

    @Override
    public AuthToken refreshToken(String refreshToken) {
        UUID userId = refreshTokenStore
                .take(refreshToken)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.REFRESH_TOKEN_NOT_FOUND));
        return createToken(userId);
    }

    @Override
    public void deleteToken(String refreshToken) {
        refreshTokenStore.delete(refreshToken);
    }
}
