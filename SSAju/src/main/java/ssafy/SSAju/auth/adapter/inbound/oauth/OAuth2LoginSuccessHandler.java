package ssafy.SSAju.auth.adapter.inbound.oauth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import ssafy.SSAju.auth.adapter.inbound.web.AuthTokenCookie;
import ssafy.SSAju.auth.application.provided.AuthLoginUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenCreateUseCase;
import ssafy.SSAju.auth.application.provided.TempUserCreateUseCase;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    public static final String TEMP_USER_COOKIE = "temp_user_token";

    private final AuthLoginUseCase authLoginUseCase;
    private final AuthTokenCreateUseCase authTokenCreateUseCase;
    private final TempUserCreateUseCase tempUserCreateUseCase;
    private final AuthTokenCookie authTokenCookie;
    private final String frontendUrl;

    OAuth2LoginSuccessHandler(
            AuthLoginUseCase authLoginUseCase,
            AuthTokenCreateUseCase authTokenCreateUseCase,
            TempUserCreateUseCase tempUserCreateUseCase,
            AuthTokenCookie authTokenCookie,
            @Value("${auth.frontend-url}") String frontendUrl) {
        this.authLoginUseCase = authLoginUseCase;
        this.authTokenCreateUseCase = authTokenCreateUseCase;
        this.tempUserCreateUseCase = tempUserCreateUseCase;
        this.authTokenCookie = authTokenCookie;
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        OAuth2LoginUser user = (OAuth2LoginUser) authentication.getPrincipal();

        Optional<UUID> userId = authLoginUseCase.login(user.toLoginCommand());
        if (userId.isPresent()) {
            authTokenCookie.add(request, response, authTokenCreateUseCase.createToken(userId.get()));
            response.sendRedirect(frontendUrl);
            return;
        }

        String token = tempUserCreateUseCase.createTempUser(user.toTempUserCreateCommand());
        response.addHeader(HttpHeaders.SET_COOKIE, tempUserCookie(token, request.isSecure()));
        response.sendRedirect(frontendUrl + "/signup");
    }

    private static String tempUserCookie(String token, boolean secure) {
        return ResponseCookie.from(TEMP_USER_COOKIE, token)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/auth")
                .build()
                .toString();
    }
}
