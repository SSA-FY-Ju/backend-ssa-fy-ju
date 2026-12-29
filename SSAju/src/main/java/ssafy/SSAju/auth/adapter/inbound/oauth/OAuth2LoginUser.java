package ssafy.SSAju.auth.adapter.inbound.oauth;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;
import ssafy.SSAju.auth.application.provided.AuthLoginUseCase.AuthLoginCommand;
import ssafy.SSAju.auth.application.provided.TempUserCreateUseCase.TempUserCreateCommand;
import ssafy.SSAju.auth.domain.SocialProvider;

public record OAuth2LoginUser(
        SocialProvider provider, String providerId, String nickname, Map<String, Object> attributes)
        implements OAuth2User {

    AuthLoginCommand toLoginCommand() {
        return new AuthLoginCommand(provider, providerId);
    }

    TempUserCreateCommand toTempUserCreateCommand() {
        return new TempUserCreateCommand(provider, providerId, nickname);
    }

    @Override
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public String getName() {
        return providerId;
    }
}
