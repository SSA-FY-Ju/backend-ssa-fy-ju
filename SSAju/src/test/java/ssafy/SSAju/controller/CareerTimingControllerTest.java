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
import ssafy.SSAju.dto.response.CareerTimingResponse;
import ssafy.SSAju.handler.SajuGlobalExceptionHandler;
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.exception.UnauthorizedException;
import ssafy.SSAju.service.AnalysisService;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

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
@DisplayName("CareerTimingController HTTP 레이어 테스트")
class CareerTimingControllerTest {

    private static final Long SAVED_ID = 7L;

    @Mock
    private AnalysisService analysisService;

    private final AnalysisSnapshotMapper snapshotMapper = new AnalysisSnapshotMapper();

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new CareerTimingController(analysisService, snapshotMapper))
                .setControllerAdvice(new SajuGlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("인증된 사용자 + 유효한 요청 → 200 OK")
    void shouldReturn200_WhenAuthenticatedAndValidRequest() throws Exception {
        Long userId = 1L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));

        given(analysisService.analyze(eq(AnalysisType.SAJU), any(), eq(userId)))
                .willReturn(saved(SAVED_ID, userId));

        mockMvc.perform(post("/api/career/timing")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"birthDate": "1990-10-10", "birthTime": "14:30"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sajuResultId").value(SAVED_ID))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.favoredPeriod").value("H1"))
                .andExpect(jsonPath("$.data.confidenceScore").value(75))
                .andExpect(jsonPath("$.data.reasoning").isNotEmpty());

        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("birthDate 누락 → 400 Bad Request")
    void shouldReturn400_WhenBirthDateMissing() throws Exception {
        mockMvc.perform(post("/api/career/timing")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"birthTime": "14:30"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("birthTime 누락 → 400 Bad Request")
    void shouldReturn400_WhenBirthTimeMissing() throws Exception {
        mockMvc.perform(post("/api/career/timing")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"birthDate": "1990-10-10"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("빈 바디 → 400 Bad Request")
    void shouldReturn400_WhenEmptyBody() throws Exception {
        mockMvc.perform(post("/api/career/timing")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ─────────────────────────────────────────
    // 공통 분석 실행 경로 계약 (US1)
    // ─────────────────────────────────────────

    private static final Long USER_ID = 1L;
    private static final String NEW_TEST_BODY = """
            {"birthDate": "1990-10-10", "birthTime": "14:30"}
            """;

    private static Saju saved(Long id, Long userId) {
        return AnalysisControllerTestSupport.savedAnalysis(AnalysisType.SAJU, id, userId, new CareerTimingResponse(null, "H1", 75, "상반기가 취업에 유리합니다."));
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
        given(analysisService.analyze(eq(AnalysisType.SAJU), any(), eq(USER_ID)))
                .willReturn(saved(SAVED_ID, USER_ID), saved(SAVED_ID + 1, USER_ID));

        // When & Then
        mockMvc.perform(post("/api/career/timing").contentType(MediaType.APPLICATION_JSON).content(NEW_TEST_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sajuResultId").isNumber())
                .andExpect(jsonPath("$.data.sajuResultId").value(SAVED_ID));
        mockMvc.perform(post("/api/career/timing").contentType(MediaType.APPLICATION_JSON).content(NEW_TEST_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sajuResultId").value(SAVED_ID + 1));
        verify(analysisService, times(2)).analyze(eq(AnalysisType.SAJU), any(), eq(USER_ID));
    }

    @Test
    @DisplayName("인증 사용자 없이 컨트롤러에 도달하면 분석을 거부한다 (기존 UnauthorizedException → 403 정책, 보안 필터의 401은 CareerApiControllerTest)")
    void shouldReject_WhenNoAuthenticatedUser() throws Exception {
        // Given
        given(analysisService.analyze(eq(AnalysisType.SAJU), any(), isNull()))
                .willThrow(new UnauthorizedException("인증이 필요합니다."));

        // When & Then
        mockMvc.perform(post("/api/career/timing").contentType(MediaType.APPLICATION_JSON).content(NEW_TEST_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("커밋된 결과 JSON을 응답으로 읽지 못하면 500을 반환하고 분석을 다시 실행하지 않는다")
    void shouldReturn500WithoutReanalysis_WhenStoredResultUnreadable() throws Exception {
        // Given
        authenticate(USER_ID);
        given(analysisService.analyze(eq(AnalysisType.SAJU), any(), eq(USER_ID)))
                .willReturn(AnalysisControllerTestSupport.savedAnalysisWithResultJson(
                        AnalysisType.SAJU, SAVED_ID, USER_ID, "[]"));

        // When & Then
        mockMvc.perform(post("/api/career/timing").contentType(MediaType.APPLICATION_JSON).content(NEW_TEST_BODY))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false));
        verify(analysisService, times(1)).analyze(any(), any(), any());
    }
}
