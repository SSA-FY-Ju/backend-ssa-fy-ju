package ssafy.SSAju.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ssafy.SSAju.career.enums.ForecastStatus;
import ssafy.SSAju.career.util.JobCategoryEnum;
import ssafy.SSAju.dto.response.CompatibilityResponse;
import ssafy.SSAju.exception.FastAPITimeoutException;
import ssafy.SSAju.handler.SajuGlobalExceptionHandler;
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.exception.UnauthorizedException;
import ssafy.SSAju.service.AnalysisService;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("CompatibilityController HTTP 레이어 테스트")
class CompatibilityControllerTest {

    private static final Long SAVED_ID = 7L;

    @Mock
    private AnalysisService analysisService;

    private final AnalysisSnapshotMapper snapshotMapper = new AnalysisSnapshotMapper();

    private MockMvc mockMvc;

    private static final CompatibilityResponse MOCK_RESPONSE = new CompatibilityResponse(
            null,
            new CompatibilityResponse.RequestContext(
                    "현대오토에버",
                    new CompatibilityResponse.TargetRoleInfo(JobCategoryEnum.TECH_BACKEND, "백엔드 개발자")
            ),
            78, "상생의 궁합입니다.",
            new CompatibilityResponse.TargetRoleAnalysis(85, "시너지", "경고"),
            new CompatibilityResponse.FiveElements(
                    Map.of("金", 2, "水", 1),
                    Map.of("土", 2, "金", 1),
                    "균형 잡힌 오행 분포"
            ),
            new CompatibilityResponse.AnalysisBreakdown(83, 73, 78),
            new CompatibilityResponse.ActionableStrategy(
                    List.of("체계적 설계", "논리적 사고"),
                    "약점 방어 전략입니다.",
                    new CompatibilityResponse.ActionableStrategy.BestTiming(
                            List.of("2026-05-12"), "오전 09:00 ~ 11:00")
            ),
            List.of(new CompatibilityResponse.InterviewQuestion("예상 질문", "의도")),
            List.of(new CompatibilityResponse.RoleCompatibility("백엔드 전문가", 88, "이유", "강력 추천")),
            List.of(new CompatibilityResponse.MonthlyForecast(5, 75, ForecastStatus.LUCKY, "조언")),
            List.of("주의사항 1")
    );

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new CompatibilityController(analysisService, snapshotMapper))
                .setControllerAdvice(new SajuGlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("인증된 사용자 + 유효한 요청 → 200 OK + 궁합 점수 반환")
    void shouldReturn200_WhenAuthenticatedAndValidRequest() throws Exception {
        Long userId = 1L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));

        given(analysisService.analyze(eq(AnalysisType.COMPANY_COMPATIBILITY), any(), eq(userId)))
                .willReturn(saved(SAVED_ID, userId));

        mockMvc.perform(post("/api/company/compatibility")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userBirthDate": "1998-05-07",
                                  "userBirthTime": "14:30",
                                  "targetRole": {
                                    "category": "TECH_BACKEND",
                                    "detailName": "백엔드 개발자"
                                  },
                                  "companyName": "현대오토에버",
                                  "companyFoundingDate": "2000-04-10",
                                  "companyFoundingTime": "12:00"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.compatibilityId").value(SAVED_ID))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.compatibilityScore").value(78))
                .andExpect(jsonPath("$.data.requestContext.companyName").value("현대오토에버"));
    }

    @Test
    @DisplayName("userBirthDate 누락 → 400 Bad Request")
    void shouldReturn400_WhenUserBirthDateMissing() throws Exception {
        mockMvc.perform(post("/api/company/compatibility")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userBirthTime": "14:30",
                                  "targetRole": { "category": "TECH_BACKEND" },
                                  "companyName": "현대오토에버",
                                  "companyFoundingDate": "2000-04-10"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("targetRole.category 누락 → 400 Bad Request")
    void shouldReturn400_WhenTargetRoleCategoryMissing() throws Exception {
        mockMvc.perform(post("/api/company/compatibility")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userBirthDate": "1998-05-07",
                                  "targetRole": { "detailName": "백엔드 개발자" },
                                  "companyName": "현대오토에버",
                                  "companyFoundingDate": "2000-04-10"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("companyName 누락 → 400 Bad Request")
    void shouldReturn400_WhenCompanyNameMissing() throws Exception {
        mockMvc.perform(post("/api/company/compatibility")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userBirthDate": "1998-05-07",
                                  "targetRole": { "category": "TECH_BACKEND" },
                                  "companyFoundingDate": "2000-04-10"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("FastAPI 타임아웃 → 503 Service Unavailable")
    void shouldReturn503_WhenFastAPITimeout() throws Exception {
        Long userId = 1L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));

        given(analysisService.analyze(eq(AnalysisType.COMPANY_COMPATIBILITY), any(), eq(userId)))
                .willThrow(new FastAPITimeoutException("FastAPI 응답 타임아웃"));

        mockMvc.perform(post("/api/company/compatibility")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userBirthDate": "1998-05-07",
                                  "userBirthTime": "14:30",
                                  "targetRole": { "category": "TECH_BACKEND" },
                                  "companyName": "현대오토에버",
                                  "companyFoundingDate": "2000-04-10"
                                }
                                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false));
    }

    // ─────────────────────────────────────────
    // 공통 분석 실행 경로 계약 (US1)
    // ─────────────────────────────────────────

    private static final Long USER_ID = 1L;
    private static final String NEW_TEST_BODY = """
            {
              "userBirthDate": "1998-05-07",
              "userBirthTime": "14:30",
              "targetRole": {"category": "TECH_BACKEND", "detailName": "백엔드 개발자"},
              "companyName": "현대오토에버",
              "companyFoundingDate": "2000-04-10",
              "companyFoundingTime": "12:00"
            }
            """;

    private static Saju saved(Long id, Long userId) {
        return AnalysisControllerTestSupport.savedAnalysis(AnalysisType.COMPANY_COMPATIBILITY, id, userId, MOCK_RESPONSE);
    }

    private static void authenticate(Long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    @Test
    @DisplayName("같은 입력을 두 번 보내면 매번 새 분석의 서로 다른 숫자 ID를 받는다")
    void shouldReturnNewNumericIdEachTime_WhenSameInputRepeated() throws Exception {
        // Given
        authenticate(USER_ID);
        given(analysisService.analyze(eq(AnalysisType.COMPANY_COMPATIBILITY), any(), eq(USER_ID)))
                .willReturn(saved(SAVED_ID, USER_ID), saved(SAVED_ID + 1, USER_ID));

        // When & Then
        mockMvc.perform(post("/api/company/compatibility").contentType(MediaType.APPLICATION_JSON).content(NEW_TEST_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.compatibilityId").isNumber())
                .andExpect(jsonPath("$.data.compatibilityId").value(SAVED_ID));
        mockMvc.perform(post("/api/company/compatibility").contentType(MediaType.APPLICATION_JSON).content(NEW_TEST_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.compatibilityId").value(SAVED_ID + 1));
        verify(analysisService, times(2)).analyze(eq(AnalysisType.COMPANY_COMPATIBILITY), any(), eq(USER_ID));
    }

    @Test
    @DisplayName("인증 사용자 없이 컨트롤러에 도달하면 분석을 거부한다 (기존 UnauthorizedException → 403 정책, 보안 필터의 401은 CareerApiControllerTest)")
    void shouldReject_WhenNoAuthenticatedUser() throws Exception {
        // Given
        given(analysisService.analyze(eq(AnalysisType.COMPANY_COMPATIBILITY), any(), isNull()))
                .willThrow(new UnauthorizedException("인증이 필요합니다."));

        // When & Then
        mockMvc.perform(post("/api/company/compatibility").contentType(MediaType.APPLICATION_JSON).content(NEW_TEST_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }
}
