package ssafy.SSAju.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import ssafy.SSAju.auth.application.provided.AuthLoginUseCase.AuthLoginCommand;
import ssafy.SSAju.auth.application.required.SocialAccountReader;
import ssafy.SSAju.auth.domain.SocialAccount;
import ssafy.SSAju.auth.domain.SocialProvider;

class AuthQueryFacadeTest {

    private final SocialAccountReader socialAccountReader = mock(SocialAccountReader.class);
    private final AuthQueryFacade authQueryFacade = new AuthQueryFacade(socialAccountReader);

    @Test
    void 소셜_계정이_연결된_회원의_번호를_돌려준다() {
        given(socialAccountReader.findByProviderAndProviderId(SocialProvider.KAKAO, "3141592"))
                .willReturn(Optional.of(SocialAccount.of(1L, SocialProvider.KAKAO, "3141592")));

        assertThat(authQueryFacade.login(new AuthLoginCommand(SocialProvider.KAKAO, "3141592")))
                .contains(1L);
    }

    @Test
    void 연결된_회원이_없으면_비어_있다() {
        given(socialAccountReader.findByProviderAndProviderId(SocialProvider.KAKAO, "3141592"))
                .willReturn(Optional.empty());

        assertThat(authQueryFacade.login(new AuthLoginCommand(SocialProvider.KAKAO, "3141592")))
                .isEmpty();
    }
}
