package ssafy.SSAju.auth.adapter.inbound.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ssafy.SSAju.auth.application.provided.AuthCreateUseCase;
import ssafy.SSAju.auth.application.provided.AuthCreateUseCase.AuthCreateCommand;
import ssafy.SSAju.auth.application.provided.AuthLoginUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenCreateUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenDeleteUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenRefreshUseCase;
import ssafy.SSAju.auth.application.provided.TempUserCreateUseCase;
import ssafy.SSAju.auth.domain.AuthErrorCode;
import ssafy.SSAju.auth.domain.AuthToken;
import ssafy.SSAju.shared.BusinessException;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

    private static final UUID USER_ID = UUID.fromString("01980000-0000-7000-8000-000000000001");

    private static final Cookie CSRF_COOKIE = new Cookie("XSRF-TOKEN", "csrf-token");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthCreateUseCase authCreateUseCase;

    @MockitoBean
    private AuthLoginUseCase authLoginUseCase;

    @MockitoBean
    private TempUserCreateUseCase tempUserCreateUseCase;

    @MockitoBean
    private AuthTokenCreateUseCase authTokenCreateUseCase;

    @MockitoBean
    private AuthTokenRefreshUseCase authTokenRefreshUseCase;

    @MockitoBean
    private AuthTokenDeleteUseCase authTokenDeleteUseCase;

    @Test
    void 약관에_모두_동의하면_쿠키의_토큰으로_가입하고_로그인된다() throws Exception {
        given(authCreateUseCase.createAuth(new AuthCreateCommand("temp-token", true, true)))
                .willReturn(USER_ID);
        given(authTokenCreateUseCase.createToken(USER_ID)).willReturn(new AuthToken("access", "refresh"));

        mockMvc.perform(post("/auth")
                        .cookie(new Cookie("temp_user_token", "temp-token"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(agreement(true, true)))
                .andExpect(status().isCreated())
                .andExpect(cookie().value("access_token", "access"))
                .andExpect(cookie().httpOnly("access_token", true))
                .andExpect(cookie().maxAge("access_token", 3600))
                .andExpect(cookie().value("refresh_token", "refresh"))
                .andExpect(cookie().maxAge("refresh_token", 604800))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().path("refresh_token", "/auth/token"));
    }

    @Test
    void 리프레시_토큰으로_두_토큰을_새로_받는다() throws Exception {
        given(authTokenRefreshUseCase.refreshToken("refresh")).willReturn(new AuthToken("new-access", "new-refresh"));

        mockMvc.perform(post("/auth/token")
                        .cookie(new Cookie("refresh_token", "refresh"), CSRF_COOKIE)
                        .header("X-XSRF-TOKEN", CSRF_COOKIE.getValue()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().value("access_token", "new-access"))
                .andExpect(cookie().value("refresh_token", "new-refresh"));
    }

    @Test
    void 가입할_수_있는_시간이_지나면_401과_이유를_준다() throws Exception {
        given(authCreateUseCase.createAuth(any())).willThrow(new BusinessException(AuthErrorCode.TEMP_USER_NOT_FOUND));

        mockMvc.perform(post("/auth")
                        .cookie(new Cookie("temp_user_token", "expired"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(agreement(true, true)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TEMP_USER_NOT_FOUND"))
                .andExpect(cookie().doesNotExist("access_token"));
    }

    @Test
    void 리프레시_토큰이_만료되면_401과_이유를_준다() throws Exception {
        given(authTokenRefreshUseCase.refreshToken("expired"))
                .willThrow(new BusinessException(AuthErrorCode.REFRESH_TOKEN_NOT_FOUND));

        mockMvc.perform(post("/auth/token")
                        .cookie(new Cookie("refresh_token", "expired"), CSRF_COOKIE)
                        .header("X-XSRF-TOKEN", CSRF_COOKIE.getValue()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("로그인이 만료됐습니다. 다시 로그인해 주세요."));
    }

    @Test
    void 리프레시_토큰_쿠키가_없어도_401과_이유를_준다() throws Exception {
        given(authTokenRefreshUseCase.refreshToken(""))
                .willThrow(new BusinessException(AuthErrorCode.REFRESH_TOKEN_NOT_FOUND));

        mockMvc.perform(post("/auth/token").cookie(CSRF_COOKIE).header("X-XSRF-TOKEN", CSRF_COOKIE.getValue()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_NOT_FOUND"));
    }

    @Test
    void 로그아웃하면_리프레시_토큰과_쿠키를_지운다() throws Exception {
        mockMvc.perform(delete("/auth/token")
                        .cookie(new Cookie("refresh_token", "refresh"), CSRF_COOKIE)
                        .header("X-XSRF-TOKEN", CSRF_COOKIE.getValue()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("access_token", 0))
                .andExpect(cookie().maxAge("refresh_token", 0));

        then(authTokenDeleteUseCase).should().deleteToken("refresh");
    }

    @Test
    void 액세스_토큰_쿠키가_잘못돼도_로그인과_가입과_재발급과_로그아웃을_할_수_있다() throws Exception {
        Cookie invalid = new Cookie("access_token", "invalid");
        Cookie refresh = new Cookie("refresh_token", "refresh");
        given(authCreateUseCase.createAuth(any())).willReturn(USER_ID);
        given(authTokenCreateUseCase.createToken(USER_ID)).willReturn(new AuthToken("access", "refresh"));
        given(authTokenRefreshUseCase.refreshToken("refresh")).willReturn(new AuthToken("new-access", "new-refresh"));

        mockMvc.perform(get("/auth/login/kakao").cookie(invalid)).andExpect(status().isFound());
        mockMvc.perform(post("/auth")
                        .cookie(invalid, new Cookie("temp_user_token", "temp-token"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(agreement(true, true)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/auth/token")
                        .cookie(invalid, refresh, CSRF_COOKIE)
                        .header("X-XSRF-TOKEN", CSRF_COOKIE.getValue()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/auth/token")
                        .cookie(invalid, refresh, CSRF_COOKIE)
                        .header("X-XSRF-TOKEN", CSRF_COOKIE.getValue()))
                .andExpect(status().isNoContent());
    }

    @Test
    void 이미_로그아웃했어도_다시_로그아웃할_수_있다() throws Exception {
        mockMvc.perform(delete("/auth/token").cookie(CSRF_COOKIE).header("X-XSRF-TOKEN", CSRF_COOKIE.getValue()))
                .andExpect(status().isNoContent());

        then(authTokenDeleteUseCase).shouldHaveNoInteractions();
    }

    @ParameterizedTest
    @CsvSource({"false, true", "true, false"})
    void 약관에_하나라도_동의하지_않으면_가입할_수_없다(boolean termsAgreed, boolean privacyAgreed) throws Exception {
        mockMvc.perform(post("/auth")
                        .cookie(new Cookie("temp_user_token", "temp-token"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(agreement(termsAgreed, privacyAgreed)))
                .andExpect(status().isBadRequest());

        then(authCreateUseCase).should(never()).createAuth(any());
    }

    @Test
    void 쿠키가_없으면_가입할_수_없고_401과_이유를_준다() throws Exception {
        given(authCreateUseCase.createAuth(new AuthCreateCommand("", true, true)))
                .willThrow(new BusinessException(AuthErrorCode.TEMP_USER_NOT_FOUND));

        mockMvc.perform(post("/auth").contentType(MediaType.APPLICATION_JSON).content(agreement(true, true)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TEMP_USER_NOT_FOUND"));
    }

    private static String agreement(boolean termsAgreed, boolean privacyAgreed) {
        return """
                {"termsAgreed": %s, "privacyAgreed": %s}""".formatted(termsAgreed, privacyAgreed);
    }

    @Test
    void 로그인하지_않아도_카카오_로그인을_시작할_수_있다() throws Exception {
        mockMvc.perform(get("/auth/login/kakao"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/oauth2/authorization/kakao"));
    }

    @Test
    void 카카오_로그인_설명이_API_문서에_나온다() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/auth/login/kakao'].get.summary").value("카카오 로그인"))
                .andExpect(jsonPath("$.paths['/auth/login/kakao'].get.tags[0]").value("인증"));
    }
}
