package ssafy.SSAju.auth.adapter.inbound.oauth;

import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import ssafy.SSAju.auth.domain.SocialProvider;

@Component
@RequiredArgsConstructor
public class OAuth2LoginUserService extends DefaultOAuth2UserService {

    private final List<OAuth2Strategy> strategies;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) {
        String registrationId = request.getClientRegistration().getRegistrationId();
        SocialProvider provider = SocialProvider.valueOf(registrationId.toUpperCase(Locale.ROOT));
        OAuth2Strategy strategy = strategies.stream()
                .filter(candidate -> candidate.supports(provider))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("지원하지 않는 로그인입니다: " + provider));
        return strategy.toUser(super.loadUser(request).getAttributes());
    }
}
