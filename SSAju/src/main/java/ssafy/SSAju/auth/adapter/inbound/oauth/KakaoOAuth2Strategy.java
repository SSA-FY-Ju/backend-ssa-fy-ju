package ssafy.SSAju.auth.adapter.inbound.oauth;

import java.util.Map;
import org.springframework.stereotype.Component;
import ssafy.SSAju.auth.domain.SocialProvider;

@Component
class KakaoOAuth2Strategy implements OAuth2Strategy {

    @Override
    public boolean supports(SocialProvider provider) {
        return provider == SocialProvider.KAKAO;
    }

    @Override
    public OAuth2LoginUser toUser(Map<String, Object> attributes) {
        Map<?, ?> account = (Map<?, ?>) attributes.get("kakao_account");
        Map<?, ?> profile = (Map<?, ?>) account.get("profile");
        return new OAuth2LoginUser(
                SocialProvider.KAKAO, attributes.get("id").toString(), (String) profile.get("nickname"), attributes);
    }
}
