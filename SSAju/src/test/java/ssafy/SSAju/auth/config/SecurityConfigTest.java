package ssafy.SSAju.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import ssafy.SSAju.auth.application.required.AccessTokenGenerator;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class SecurityConfigTest {

    private static final UUID USER_ID = UUID.fromString("01980000-0000-7000-8000-000000000001");

    private static final String UNKNOWN_PATH = "/unknown";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessTokenGenerator accessTokenGenerator;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private Environment environment;

    @Test
    void 카카오_로그인을_요청하면_카카오_인증_화면으로_보낸다() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/kakao"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(
                                "Location",
                                allOf(
                                        startsWith("https://kauth.kakao.com/oauth/authorize?"),
                                        containsString("client_id=test-client-id"),
                                        containsString("redirect_uri=http://localhost/login/oauth2/code/kakao"))));
    }

    @Test
    void 로그인하지_않으면_다른_경로에_접근할_수_없다() throws Exception {
        mockMvc.perform(get(UNKNOWN_PATH)).andExpect(status().isUnauthorized());
    }

    @Test
    void 쿠키의_액세스_토큰으로_로그인을_확인한다() throws Exception {
        mockMvc.perform(get(UNKNOWN_PATH).cookie(accessTokenCookie())).andExpect(status().isNotFound());
    }

    @Test
    void 헤더의_액세스_토큰으로_로그인을_확인한다() throws Exception {
        mockMvc.perform(get(UNKNOWN_PATH).header("Authorization", "Bearer " + accessTokenGenerator.generate(USER_ID)))
                .andExpect(status().isNotFound());
    }

    @Test
    void 만료된_액세스_토큰으로는_접근할_수_없다() throws Exception {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("1")
                .issuedAt(now.minusSeconds(7200))
                .expiresAt(now.minusSeconds(3600))
                .build();
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();

        mockMvc.perform(get(UNKNOWN_PATH).cookie(new Cookie("access_token", expired)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 위조한_액세스_토큰으로는_접근할_수_없다() throws Exception {
        String token = accessTokenGenerator.generate(USER_ID);
        String forged = token.substring(0, token.lastIndexOf('.') + 1) + "A".repeat(43);

        mockMvc.perform(get(UNKNOWN_PATH).cookie(new Cookie("access_token", forged)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 쿠키로_로그인한_요청은_CSRF_토큰이_있어야_한다() throws Exception {
        mockMvc.perform(post(UNKNOWN_PATH).cookie(accessTokenCookie())).andExpect(status().isForbidden());
        mockMvc.perform(post(UNKNOWN_PATH)
                        .cookie(accessTokenCookie(), new Cookie("XSRF-TOKEN", "csrf-token"))
                        .header("X-XSRF-TOKEN", "csrf-token"))
                .andExpect(status().isNotFound());
    }

    @Test
    void 헤더로_로그인한_요청은_CSRF_토큰이_없어도_된다() throws Exception {
        mockMvc.perform(post(UNKNOWN_PATH).header("Authorization", "Bearer " + accessTokenGenerator.generate(USER_ID)))
                .andExpect(status().isNotFound());
    }

    @Test
    void 프론트가_읽을_수_있는_CSRF_토큰_쿠키를_준다() throws Exception {
        mockMvc.perform(get("/auth/login/kakao"))
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false));
    }

    @Test
    void 프론트_주소에서만_쿠키를_담아_부를_수_있다() throws Exception {
        mockMvc.perform(options("/auth/token")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "X-XSRF-TOKEN"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mockMvc.perform(options("/auth/token")
                        .header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void 로그인하지_않은_요청의_오류_상태가_401로_바뀌지_않는다() throws Exception {
        URI uri = URI.create("http://localhost:" + environment.getProperty("local.server.port") + "/auth");
        HttpRequest request = HttpRequest.newBuilder(uri)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            assertThat(client.send(request, HttpResponse.BodyHandlers.ofString())
                            .statusCode())
                    .isEqualTo(400);
        }
    }

    private Cookie accessTokenCookie() {
        return new Cookie("access_token", accessTokenGenerator.generate(USER_ID));
    }
}
