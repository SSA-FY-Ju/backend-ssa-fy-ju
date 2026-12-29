package ssafy.SSAju.auth.adapter.inbound.oauth;

import java.util.Map;
import ssafy.SSAju.auth.domain.SocialProvider;

interface OAuth2Strategy {

    boolean supports(SocialProvider provider);

    OAuth2LoginUser toUser(Map<String, Object> attributes);
}
