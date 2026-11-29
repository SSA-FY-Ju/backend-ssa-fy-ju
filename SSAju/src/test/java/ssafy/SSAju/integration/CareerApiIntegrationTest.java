package ssafy.SSAju.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ssafy.SSAju.career.caller.ConsultationOpenAICaller;
import ssafy.SSAju.dto.external.FastAPIResponse;
import ssafy.SSAju.entity.User;
import ssafy.SSAju.entity.enums.UserRole;
import ssafy.SSAju.entity.enums.UserStatus;
import ssafy.SSAju.repository.ManseRepository;
import ssafy.SSAju.repository.SajuRepository;
import ssafy.SSAju.repository.SajuResultRepository;
import ssafy.SSAju.repository.UserProfileRepository;
import ssafy.SSAju.repository.UserRepository;
import ssafy.SSAju.repository.UserSajuAccessRepository;
import ssafy.SSAju.repository.UserSatisfactionFeedbackRepository;
import ssafy.SSAju.service.DailyApiUsageService;
import ssafy.SSAju.service.SajuDataService;
import ssafy.SSAju.util.JwtUtil;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 진정한 통합 테스트: 외부 API(FastAPI, OpenAI) 경계만 mock하고
 * 서비스·리포지토리는 실제 빈으로 두어 DB 저장·연쇄 호출을 검증합니다.
 *
 * <p>새 저장 구조의 JSON 컬럼(manse.data_json 등)은 H2에서 문자열이 JSON 문자열 값으로 감싸져
 * 저장·재조회 왕복이 깨지므로 실제 MySQL에서 실행한다.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@DisplayName("Career API 통합 테스트 (T090) - 영속화·서비스 연쇄 검증")
class CareerApiIntegrationTest {

    @Container
    static MySQLContainer<?> mysql = UnifiedAnalysisTestSupport.newMySqlContainer();

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        UnifiedAnalysisTestSupport.registerMySqlProperties(registry, mysql);
    }

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    // ─── 외부 API 경계만 mock ───────────────────────────────────────
    @MockitoBean
    private SajuDataService sajuDataService;       // FastAPI 호출 차단

    @MockitoBean
    private ConsultationOpenAICaller openAICaller; // OpenAI 호출 차단

    @MockitoBean
    private DailyApiUsageService dailyApiUsageService; // 쿼터 경계는 AnalysisServiceTest·DailyQuota 테스트에서 검증

    // ─── 실제 빈: 서비스·리포지토리 (MySQL) ─────────────────────────
    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private SajuResultRepository sajuResultRepository;

    @Autowired
    private SajuRepository sajuRepository;

    @Autowired
    private ManseRepository manseRepository;

    @Autowired
    private UserSajuAccessRepository userSajuAccessRepository;

    @Autowired
    private UserSatisfactionFeedbackRepository feedbackRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtUtil jwtUtil;

    private String authHeader;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // 테스트 격리: 각 테스트 전 DB 초기화
        feedbackRepository.deleteAll();
        userSajuAccessRepository.deleteAll();
        sajuResultRepository.deleteAll();
        sajuRepository.deleteAll();
        manseRepository.deleteAll();
        userProfileRepository.deleteAll();
        userRepository.deleteAll();

        // 실제 JWT 인증을 위한 테스트 사용자 생성
        User testUser = userRepository.save(User.builder()
                .email("integration-test@test.com")
                .passwordHash("hash")
                .name("통합테스트")
                .role(UserRole.USER)
                .status(UserStatus.ACTIVE)
                .termsAgreedAt(Instant.now())
                .privacyAgreedAt(Instant.now())
                .build());
        String token = jwtUtil.generateAccessToken(testUser.getId(), testUser.getEmail(), testUser.getRole().name());
        authHeader = "Bearer " + token;

        // FastAPI stub: 만세력 최초 저장은 응답 원문을 그대로 사용한다
        given(sajuDataService.fetchRawSajuFromFastAPI(any(), any()))
                .willReturn(UnifiedAnalysisTestSupport.manseDataJson());

        // FastAPI stub: 실제 사주 데이터 형태로 구성
        given(sajuDataService.fetchSajuFromFastAPI(any(), any()))
                .willReturn(new FastAPIResponse(
                        List.of("庚", "丙", "己", "辛"),
                        List.of("午", "戌", "未", "寅"),
                        Map.of("木", 1, "火", 2, "土", 1, "金", 2, "水", 2),
                        "庚午", "丙戌", "己未", "辛寅",
                        "14:30", "1990-10-10", null
                ));
    }

    // ─────────────────────────────────────────────────────────────────
    // 관운 분석 영속화 검증
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("T090-1: 관운 분석 요청 → UserProfile·Manse·Saju가 DB에 저장되고 숫자 ID를 반환")
    void careerTiming_persistsUserProfileAndSajuResult() throws Exception {
        // When
        mockMvc.perform(post("/api/career/timing")
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"birthDate": "1990-10-10", "birthTime": "14:30"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.favoredPeriod").isNotEmpty())
                .andExpect(jsonPath("$.data.confidenceScore").isNumber())
                .andExpect(jsonPath("$.data.sajuResultId").isNumber());

        // Then: 실제 DB 저장 검증 (새 저장 구조)
        assertThat(userProfileRepository.count()).isEqualTo(1);
        assertThat(manseRepository.count()).isEqualTo(1);
        assertThat(sajuRepository.count()).isEqualTo(1);
        assertThat(sajuResultRepository.count()).isZero();
    }

    @Test
    @DisplayName("T090-2: 동일 생년월일시 2회 요청 → 분석은 2건, 프로필·만세력은 1건 공유")
    void careerTiming_duplicateRequest_createsNewAnalysisEachTime() throws Exception {
        String body = """
                {"birthDate": "1990-10-10", "birthTime": "14:30"}
                """;

        // When: 동일 입력으로 2회 요청
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/career/timing")
                            .header("Authorization", authHeader)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk());
        }

        // Then: 요청마다 새 분석, 기초 자료만 재사용
        assertThat(userProfileRepository.count()).isEqualTo(1);
        assertThat(manseRepository.count()).isEqualTo(1);
        assertThat(sajuRepository.count()).isEqualTo(2);
    }

    // ─────────────────────────────────────────────────────────────────
    // 피드백 저장 영속화 검증
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("T090-3: SAJU 피드백 시도 → 400 FeedbackNotAllowedException")
    void saveFeedback_withCareerTimingType_returns400() throws Exception {
        mockMvc.perform(post("/api/feedback/satisfaction")
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "analysisId": 1,
                                  "feedbackType": "SAJU",
                                  "satisfactionStatus": "SATISFIED",
                                  "feedbackContent": "테스트"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Then: 피드백이 저장되지 않음
        assertThat(feedbackRepository.count()).isZero();
    }

    @Test
    @DisplayName("T090-4: 존재하지 않는 analysisId로 피드백 저장 → 404 Not Found")
    void saveFeedback_withNonExistentAnalysisId_returns404() throws Exception {
        mockMvc.perform(post("/api/feedback/satisfaction")
                        .header("Authorization", authHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "analysisId": 999999,
                                  "feedbackType": "COMPANY_COMPATIBILITY",
                                  "satisfactionStatus": "SATISFIED"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));

        // Then: DB에 아무것도 저장되지 않음
        assertThat(feedbackRepository.count()).isZero();
    }
}
