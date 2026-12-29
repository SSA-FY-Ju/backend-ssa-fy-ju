package ssafy.SSAju.auth.adapter.inbound.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import ssafy.SSAju.auth.domain.AuthToken;

@Component
public class AuthTokenCookie {

    static final String ACCESS_TOKEN = "access_token";
    static final String REFRESH_TOKEN = "refresh_token";

    private static final String ACCESS_TOKEN_PATH = "/";
    private static final String REFRESH_TOKEN_PATH = "/auth/token";

    private final Duration accessTokenExpiration;
    private final Duration refreshTokenExpiration;

    AuthTokenCookie(
            @Value("${jwt.access-token-expiration}") Duration accessTokenExpiration,
            @Value("${jwt.refresh-token-expiration}") Duration refreshTokenExpiration) {
        this.accessTokenExpiration = accessTokenExpiration;
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    public void add(HttpServletRequest request, HttpServletResponse response, AuthToken token) {
        add(request, response, ACCESS_TOKEN, token.accessToken(), ACCESS_TOKEN_PATH, accessTokenExpiration);
        add(request, response, REFRESH_TOKEN, token.refreshToken(), REFRESH_TOKEN_PATH, refreshTokenExpiration);
    }

    void delete(HttpServletRequest request, HttpServletResponse response) {
        add(request, response, ACCESS_TOKEN, "", ACCESS_TOKEN_PATH, Duration.ZERO);
        add(request, response, REFRESH_TOKEN, "", REFRESH_TOKEN_PATH, Duration.ZERO);
    }

    private static void add(
            HttpServletRequest request,
            HttpServletResponse response,
            String name,
            String value,
            String path,
            Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .path(path)
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
