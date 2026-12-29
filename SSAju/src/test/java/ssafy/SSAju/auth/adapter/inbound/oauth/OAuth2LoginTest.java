package ssafy.SSAju.auth.adapter.inbound.oauth;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.util.UriComponentsBuilder;
import ssafy.SSAju.auth.application.provided.AuthCreateUseCase;
import ssafy.SSAju.auth.application.provided.AuthLoginUseCase;
import ssafy.SSAju.auth.application.provided.AuthLoginUseCase.AuthLoginCommand;
import ssafy.SSAju.auth.application.provided.AuthTokenCreateUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenDeleteUseCase;
import ssafy.SSAju.auth.application.provided.AuthTokenRefreshUseCase;
import ssafy.SSAju.auth.application.provided.TempUserCreateUseCase;
import ssafy.SSAju.auth.application.provided.TempUserCreateUseCase.TempUserCreateCommand;
import ssafy.SSAju.auth.domain.AuthToken;
import ssafy.SSAju.auth.domain.SocialProvider;

@SpringBootTest
@AutoConfigureMockMvc
class OAuth2LoginTest {

    private static final UUID USER_ID = UUID.fromString("01980000-0000-7000-8000-000000000001");

    private static final HttpServer KAKAO = startFakeKakao();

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

    @DynamicPropertySource
    static void kakaoProperties(DynamicPropertyRegistry registry) {
        String url = "http://localhost:" + KAKAO.getAddress().getPort();
        registry.add("spring.security.oauth2.client.provider.kakao.token-uri", () -> url + "/token");
        registry.add("spring.security.oauth2.client.provider.kakao.user-info-uri", () -> url + "/user");
    }

    @AfterAll
    static void stopFakeKakao() {
        KAKAO.stop(0);
    }

    @Test
    void 이미_가입한_회원이면_토큰을_쿠키로_주고_메인_화면으로_보낸다() throws Exception {
        given(authLoginUseCase.login(new AuthLoginCommand(SocialProvider.KAKAO, "3141592")))
                .willReturn(Optional.of(USER_ID));
        given(authTokenCreateUseCase.createToken(USER_ID)).willReturn(new AuthToken("access", "refresh"));

        loginWithKakao()
                .andExpect(redirectedUrl("http://localhost:3000"))
                .andExpect(cookie().value("access_token", "access"))
                .andExpect(cookie().value("refresh_token", "refresh"))
                .andExpect(cookie().doesNotExist("temp_user_token"));

        then(tempUserCreateUseCase).shouldHaveNoInteractions();
    }

    @Test
    void 처음_온_사람이면_임시_저장한_토큰을_쿠키로_주고_약관_화면으로_보낸다() throws Exception {
        given(authLoginUseCase.login(new AuthLoginCommand(SocialProvider.KAKAO, "3141592")))
                .willReturn(Optional.empty());
        given(tempUserCreateUseCase.createTempUser(new TempUserCreateCommand(SocialProvider.KAKAO, "3141592", "춘식이")))
                .willReturn("temp-token");

        loginWithKakao()
                .andExpect(redirectedUrl("http://localhost:3000/signup"))
                .andExpect(cookie().value("temp_user_token", "temp-token"))
                .andExpect(cookie().httpOnly("temp_user_token", true))
                .andExpect(cookie().doesNotExist("access_token"));
    }

    @Test
    void 카카오_인증만_하고_가입하지_않으면_로그인한_것으로_보지_않는다() throws Exception {
        given(authLoginUseCase.login(new AuthLoginCommand(SocialProvider.KAKAO, "3141592")))
                .willReturn(Optional.empty());
        given(tempUserCreateUseCase.createTempUser(new TempUserCreateCommand(SocialProvider.KAKAO, "3141592", "춘식이")))
                .willReturn("temp-token");
        MvcResult login = loginWithKakao().andReturn();

        mockMvc.perform(get("/").session((MockHttpSession) login.getRequest().getSession()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 카카오_로그인을_취소하면_프론트의_로그인_화면으로_보낸다() throws Exception {
        MvcResult login = mockMvc.perform(get("/oauth2/authorization/kakao")).andReturn();

        mockMvc.perform(get("/login/oauth2/code/kakao")
                        .session((MockHttpSession) login.getRequest().getSession())
                        .param("error", "access_denied")
                        .param("state", stateOf(login)))
                .andExpect(redirectedUrl("http://localhost:3000/login?error"));
    }

    private ResultActions loginWithKakao() throws Exception {
        MvcResult login = mockMvc.perform(get("/oauth2/authorization/kakao")).andReturn();
        return mockMvc.perform(get("/login/oauth2/code/kakao")
                .session((MockHttpSession) login.getRequest().getSession())
                .param("code", "test-code")
                .param("state", stateOf(login)));
    }

    private static String stateOf(MvcResult login) {
        String state = UriComponentsBuilder.fromUriString(login.getResponse().getRedirectedUrl())
                .build()
                .getQueryParams()
                .getFirst("state");
        return URLDecoder.decode(state, StandardCharsets.UTF_8);
    }

    private static HttpServer startFakeKakao() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            respond(server, "/token", """
                    {"access_token": "test-token", "token_type": "bearer", "expires_in": 3600}""");
            respond(server, "/user", """
                    {"id": 3141592, "kakao_account": {"profile": {"nickname": "춘식이"}}}""");
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void respond(HttpServer server, String path, String json) {
        server.createContext(path, exchange -> {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
    }
}
