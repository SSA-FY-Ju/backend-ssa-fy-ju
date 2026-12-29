package ssafy.SSAju.auth.adapter.inbound.oauth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class OAuth2LoginFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    OAuth2LoginFailureHandler(@Value("${auth.frontend-url}") String frontendUrl) {
        super(frontendUrl + "/login?error");
    }
}
