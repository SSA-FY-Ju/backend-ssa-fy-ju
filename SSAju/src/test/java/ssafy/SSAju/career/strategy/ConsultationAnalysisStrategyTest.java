package ssafy.SSAju.career.strategy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ssafy.SSAju.career.caller.ConsultationOpenAICaller;
import ssafy.SSAju.career.converter.CareerJsonObjectMapperSupport;
import ssafy.SSAju.career.domain.AnalysisTimeContext;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.career.mapper.ConsultationMapper;
import ssafy.SSAju.career.provider.SajuAnalysisFacade;
import ssafy.SSAju.career.util.CareerFortuneAnalyzer;
import ssafy.SSAju.career.util.HiddenStemCalculator;
import ssafy.SSAju.career.util.TenGodCalculator;
import ssafy.SSAju.dto.external.CareerAdviceResponse;
import ssafy.SSAju.dto.request.CareerTimingRequest;
import ssafy.SSAju.dto.request.ConsultationRequest;
import ssafy.SSAju.exception.InvalidSajuDataException;
import ssafy.SSAju.exception.OpenAIApiException;
import ssafy.SSAju.integration.UnifiedAnalysisTestSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
@DisplayName("ConsultationAnalysisStrategy 단위 테스트")
class ConsultationAnalysisStrategyTest {

    private static final ObjectMapper MAPPER = CareerJsonObjectMapperSupport.mapper();
    private static final String MODEL_VERSION = "gpt-4o-mini";
    private static final ConsultationRequest REQUEST =
            new ConsultationRequest(LocalDate.of(1995, 3, 20), LocalTime.of(9, 15));
    /** 요청 시작 시점 문맥: 2026-12-31. ConsultationMapper의 Clock(2027년)과 다른 연도로 둔다. */
    private static final AnalysisTimeContext TIME = new AnalysisTimeContext(LocalDate.of(2026, 12, 31));
    private static final Clock NEXT_YEAR_CLOCK = Clock.fixed(
            java.time.Instant.parse("2027-01-01T03:00:00Z"), UnifiedAnalysisTestSupport.SERVICE_ZONE);

    @Mock private ConsultationOpenAICaller openAICaller;

    private ConsultationAnalysisStrategy strategy;
    private Manse manse;
    private CareerAdviceResponse advice;

    @BeforeEach
    void setUp() {
        TenGodCalculator tenGodCalculator = new TenGodCalculator();
        SajuAnalysisFacade facade = new SajuAnalysisFacade(
                tenGodCalculator, new HiddenStemCalculator(), new CareerFortuneAnalyzer(tenGodCalculator));
        strategy = new ConsultationAnalysisStrategy(facade, openAICaller,
                new ConsultationMapper(NEXT_YEAR_CLOCK), new AnalysisSnapshotMapper(), MODEL_VERSION);
        manse = Manse.builder()
                .userProfile(UnifiedAnalysisTestSupport.newProfile(REQUEST.birthDate(), REQUEST.birthTime()))
                .dataJson(UnifiedAnalysisTestSupport.manseDataJson())
                .build();
        advice = MAPPER.readValue(
                UnifiedAnalysisTestSupport.readFixture(UnifiedAnalysisTestSupport.CONSULTATION_RESULT_FIXTURE),
                CareerAdviceResponse.class);
    }

    @Test
    @DisplayName("CAREER_CONSULTATION 유형만 지원한다")
    void shouldSupportOnlyConsultation() {
        assertThat(strategy.supports(AnalysisType.CAREER_CONSULTATION)).isTrue();
        assertThat(strategy.supports(AnalysisType.SAJU)).isFalse();
        assertThat(strategy.supports(AnalysisType.COMPANY_COMPATIBILITY)).isFalse();
    }

    @Test
    @DisplayName("결과 JSON은 ID 없이 AI 조언·관운 tuple·사주 프로필·모델·요약을 모두 담는다")
    void shouldBuildCompleteResultWithoutId() {
        // Given
        given(openAICaller.call(any(), any(), any(), anyString())).willReturn(advice);

        // When
        AnalysisOutcome outcome = strategy.analyze(REQUEST, manse, TIME);

        // Then
        JsonNode result = MAPPER.readTree(outcome.resultJson());
        assertThat(result.has("consultationId")).isFalse();
        assertThat(result.get("industries")).hasSize(1);
        assertThat(result.get("wealthStyle").get("incomeSource").asString()).isEqualTo("전문성 기반 근로소득");
        assertThat(result.get("openaiModelVersion").asString()).isEqualTo(MODEL_VERSION);
        assertThat(result.get("favoredPeriod").asString()).isIn("H1", "H2");
        assertThat(result.get("sajuProfile").get("dayMaster").asString()).isEqualTo("己");
        assertThat(result.get("sajuProfile").get("fiveElements").get("火").asInt()).isEqualTo(3);
    }

    @Test
    @DisplayName("analysisSummary 연도와 입력의 컨설팅 월은 Clock이 아니라 시간 문맥을 따른다")
    void shouldUseTimeContextForSummaryYearAndConsultationMonth() {
        // Given
        given(openAICaller.call(any(), any(), any(), anyString())).willReturn(advice);

        // When
        AnalysisOutcome outcome = strategy.analyze(REQUEST, manse, TIME);

        // Then
        assertThat(MAPPER.readTree(outcome.resultJson()).get("analysisSummary").asString())
                .contains("2026년").doesNotContain("2027년");
        JsonNode input = MAPPER.readTree(outcome.inputJson());
        assertThat(input.get("birthDate").asString()).isEqualTo("1995-03-20");
        assertThat(input.get("consultationMonth").asInt()).isEqualTo(202612);
        assertThat(input.get("year").asInt()).isEqualTo(2026);
    }

    @Test
    @DisplayName("OpenAI 호출 실패는 결과를 만들지 않고 그대로 전파한다")
    void shouldPropagate_WhenOpenAiFails() {
        // Given
        given(openAICaller.call(any(), any(), any(), anyString()))
                .willThrow(new OpenAIApiException("검증 실패"));

        // When & Then
        assertThatThrownBy(() -> strategy.analyze(REQUEST, manse, TIME))
                .isInstanceOf(OpenAIApiException.class);
    }

    @Test
    @DisplayName("다른 유형의 요청 DTO가 들어오면 InvalidSajuDataException")
    void shouldReject_WhenRequestTypeMismatch() {
        CareerTimingRequest other = new CareerTimingRequest(REQUEST.birthDate(), REQUEST.birthTime());

        assertThatThrownBy(() -> strategy.analyze(other, manse, TIME))
                .isInstanceOf(InvalidSajuDataException.class);
    }
}
