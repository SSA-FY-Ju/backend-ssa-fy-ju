package ssafy.SSAju.auth.adapter.inbound.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ssafy.SSAju.auth.adapter.inbound.oauth.OAuth2LoginSuccessHandler;
import ssafy.SSAju.auth.application.provided.AuthCreateUseCase;
import ssafy.SSAju.auth.application.provided.AuthCreateUseCase.AuthCreateCommand;
import ssafy.SSAju.auth.application.provided.AuthTokenCreateUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenDeleteUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenRefreshUseCase;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
class AuthController implements AuthApi {

    private final AuthCreateUseCase authCreateUseCase;
    private final AuthTokenCreateUseCase authTokenCreateUseCase;
    private final AuthTokenRefreshUseCase authTokenRefreshUseCase;
    private final AuthTokenDeleteUseCase authTokenDeleteUseCase;
    private final AuthTokenCookie authTokenCookie;

    @Override
    @GetMapping("/login/kakao")
    public ResponseEntity<Void> loginWithKakao() {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create("/oauth2/authorization/kakao"))
                .build();
    }

    @Override
    @PostMapping
    public ResponseEntity<Void> createAuth(
            @CookieValue(name = OAuth2LoginSuccessHandler.TEMP_USER_COOKIE, defaultValue = "") String token,
            @Valid @RequestBody AuthCreateRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        UUID userId = authCreateUseCase.createAuth(
                new AuthCreateCommand(token, request.termsAgreed(), request.privacyAgreed()));
        authTokenCookie.add(httpRequest, httpResponse, authTokenCreateUseCase.createToken(userId));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Override
    @PostMapping("/token")
    public ResponseEntity<Void> refreshToken(
            @CookieValue(name = AuthTokenCookie.REFRESH_TOKEN, defaultValue = "") String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        authTokenCookie.add(httpRequest, httpResponse, authTokenRefreshUseCase.refreshToken(refreshToken));
        return ResponseEntity.noContent().build();
    }

    @Override
    @DeleteMapping("/token")
    public ResponseEntity<Void> deleteToken(
            @CookieValue(name = AuthTokenCookie.REFRESH_TOKEN, required = false) String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        if (refreshToken != null) {
            authTokenDeleteUseCase.deleteToken(refreshToken);
        }
        authTokenCookie.delete(httpRequest, httpResponse);
        return ResponseEntity.noContent().build();
    }
}
