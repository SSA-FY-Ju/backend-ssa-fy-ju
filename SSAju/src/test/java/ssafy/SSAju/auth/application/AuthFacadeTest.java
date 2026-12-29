package ssafy.SSAju.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.assertArg;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ssafy.SSAju.auth.application.provided.AuthCreateUseCase.AuthCreateCommand;
import ssafy.SSAju.auth.application.provided.TempUserCreateUseCase.TempUserCreateCommand;
import ssafy.SSAju.auth.application.required.AccessTokenGenerator;
import ssafy.SSAju.auth.application.required.RefreshTokenStore;
import ssafy.SSAju.auth.application.required.SocialAccountRepository;
import ssafy.SSAju.auth.application.required.TempUserStore;
import ssafy.SSAju.auth.application.required.UserGateway;
import ssafy.SSAju.auth.domain.AuthErrorCode;
import ssafy.SSAju.auth.domain.AuthToken;
import ssafy.SSAju.auth.domain.SocialProvider;
import ssafy.SSAju.auth.domain.TempUser;
import ssafy.SSAju.shared.BusinessException;

class AuthFacadeTest {

    private static final UUID USER_ID = UUID.fromString("01980000-0000-7000-8000-000000000001");

    private static final TempUser TEMP_USER = new TempUser(SocialProvider.KAKAO, "3141592", "춘식이");

    private final TempUserStore tempUserStore = mock(TempUserStore.class);
    private final UserGateway userGateway = mock(UserGateway.class);
    private final SocialAccountRepository socialAccountRepository = mock(SocialAccountRepository.class);
    private final AccessTokenGenerator accessTokenGenerator = mock(AccessTokenGenerator.class);
    private final RefreshTokenStore refreshTokenStore = mock(RefreshTokenStore.class);
    private final AuthFacade authFacade = new AuthFacade(
            tempUserStore,
            userGateway,
            new AuthService(socialAccountRepository),
            accessTokenGenerator,
            refreshTokenStore);

    @Test
    void 임시_유저를_저장하고_토큰을_돌려준다() {
        given(tempUserStore.save(TEMP_USER)).willReturn("temp-token");

        String token = authFacade.createTempUser(new TempUserCreateCommand(SocialProvider.KAKAO, "3141592", "춘식이"));

        assertThat(token).isEqualTo("temp-token");
    }

    @Test
    void 임시_유저로_회원을_만들고_소셜_계정을_연결한다() {
        given(tempUserStore.take("temp-token")).willReturn(Optional.of(TEMP_USER));
        given(userGateway.createUser(TEMP_USER, true, true)).willReturn(USER_ID);

        UUID userId = authFacade.createAuth(new AuthCreateCommand("temp-token", true, true));

        assertThat(userId).isEqualTo(USER_ID);
        then(socialAccountRepository).should().saveAndFlush(assertArg(account -> {
            assertThat(account.getUserId()).isEqualTo(USER_ID);
            assertThat(account.getProvider()).isEqualTo(SocialProvider.KAKAO);
            assertThat(account.getProviderId()).isEqualTo("3141592");
        }));
    }

    @Test
    void 임시_유저가_없으면_가입하지_않는다() {
        given(tempUserStore.take("expired-token")).willReturn(Optional.empty());

        assertThatThrownBy(() -> authFacade.createAuth(new AuthCreateCommand("expired-token", true, true)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.TEMP_USER_NOT_FOUND);

        then(userGateway).shouldHaveNoInteractions();
        then(socialAccountRepository).shouldHaveNoInteractions();
    }

    @Test
    void 리프레시_토큰을_꺼내_두_토큰을_새로_만든다() {
        given(refreshTokenStore.take("refresh")).willReturn(Optional.of(USER_ID));
        given(accessTokenGenerator.generate(USER_ID)).willReturn("new-access");
        given(refreshTokenStore.save(USER_ID)).willReturn("new-refresh");

        assertThat(authFacade.refreshToken("refresh")).isEqualTo(new AuthToken("new-access", "new-refresh"));
    }

    @Test
    void 리프레시_토큰이_없으면_재발급하지_않는다() {
        given(refreshTokenStore.take("expired")).willReturn(Optional.empty());

        assertThatThrownBy(() -> authFacade.refreshToken("expired"))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.REFRESH_TOKEN_NOT_FOUND);

        then(accessTokenGenerator).shouldHaveNoInteractions();
    }
}
