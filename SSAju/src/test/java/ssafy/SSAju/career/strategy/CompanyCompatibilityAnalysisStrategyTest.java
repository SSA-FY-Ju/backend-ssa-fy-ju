package ssafy.SSAju.career.strategy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ssafy.SSAju.career.caller.CompanyMatchingOpenAICaller;
import ssafy.SSAju.career.converter.CareerJsonObjectMapperSupport;
import ssafy.SSAju.career.domain.AnalysisTimeContext;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.career.util.AnalysisResponseBuilder;
import ssafy.SSAju.career.util.CompatibilityScoreCalculator;
import ssafy.SSAju.career.util.ForecastMonthCalculator;
import ssafy.SSAju.career.util.ForecastScoreCalculator;
import ssafy.SSAju.career.util.HiddenStemCalculator;
import ssafy.SSAju.career.util.JobCategoryEnum;
import ssafy.SSAju.career.util.JobRoleAnalyzer;
import ssafy.SSAju.career.util.RoleCompatibilityCalculator;
import ssafy.SSAju.career.util.TenGodCalculator;
import ssafy.SSAju.career.validator.CompatibilityValidator;
import ssafy.SSAju.career.validator.SajuValidator;
import ssafy.SSAju.dto.external.CompatibilityNarrativeResponse;
import ssafy.SSAju.dto.external.FastAPIResponse;
import ssafy.SSAju.dto.request.CareerTimingRequest;
import ssafy.SSAju.dto.request.CompatibilityRequest;
import ssafy.SSAju.exception.InvalidSajuDataException;
import ssafy.SSAju.exception.PublicDataApiException;
import ssafy.SSAju.integration.UnifiedAnalysisTestSupport;
import ssafy.SSAju.service.CompanyInfoService;
import ssafy.SSAju.service.SajuDataService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("CompanyCompatibilityAnalysisStrategy 단위 테스트")
class CompanyCompatibilityAnalysisStrategyTest {

    private static final ObjectMapper MAPPER = CareerJsonObjectMapperSupport.mapper();
    private static final Clock CLOCK = UnifiedAnalysisTestSupport.fixedClock();
    private static final AnalysisTimeContext TIME = AnalysisTimeContext.from(CLOCK);
    private static final LocalDate USER_BIRTH_DATE = LocalDate.of(1995, 3, 20);
    private static final String COMPANY_NAME = "합성테스트기업";
    private static final LocalDate LOOKED_UP_DATE = LocalDate.of(1988, 5, 1);

    @Mock private SajuDataService sajuDataService;
    @Mock private CompanyInfoService companyInfoService;
    @Mock private CompanyMatchingOpenAICaller openAICaller;

    private CompanyCompatibilityAnalysisStrategy strategy;
    private AnalysisSnapshotMapper snapshotMapper;
    private Manse manse;

    @BeforeEach
    void setUp() {
        snapshotMapper = new AnalysisSnapshotMapper();
        ForecastMonthCalculator forecastMonthCalculator = new ForecastMonthCalculator(CLOCK);
        strategy = new CompanyCompatibilityAnalysisStrategy(
                sajuDataService, companyInfoService, new SajuValidator(), new HiddenStemCalculator(),
                new CompatibilityScoreCalculator(new TenGodCalculator(), new CompatibilityValidator()),
                new JobRoleAnalyzer(), new RoleCompatibilityCalculator(),
                new AnalysisResponseBuilder(new ForecastScoreCalculator(), forecastMonthCalculator, CLOCK),
                openAICaller, snapshotMapper);
        manse = Manse.builder()
                .userProfile(UnifiedAnalysisTestSupport.newProfile(USER_BIRTH_DATE, LocalTime.NOON))
                .dataJson(UnifiedAnalysisTestSupport.manseDataJson())
                .build();

    }

    /** 회사 사주 계산과 AI 해설까지 진행되는 경우의 외부 응답 stub. */
    private void stubCompanySaju() {
        List<CompatibilityNarrativeResponse.MonthlyAdvice> advices = TIME.targetMonths().stream()
                .map(month -> new CompatibilityNarrativeResponse.MonthlyAdvice(month, month + "월 조언"))
                .toList();
        CompatibilityNarrativeResponse narrative = new CompatibilityNarrativeResponse(
                "합성 요약", "시너지", "주의점", "오행 상생 설명", "약점 방어",
                List.of(new CompatibilityNarrativeResponse.InterviewQuestion("질문", "의도")),
                "주 직무 사유", "보조 직무 사유", advices, List.of("주의 사항"));
        given(openAICaller.call(any())).willReturn(narrative);

        FastAPIResponse companySaju = snapshotMapper.readManseData(UnifiedAnalysisTestSupport.manseDataJson());
        given(sajuDataService.fetchSajuFromFastAPI(any(), any())).willReturn(companySaju);
    }

    private static CompatibilityRequest request(LocalDate foundingDate, LocalTime foundingTime) {
        return new CompatibilityRequest(USER_BIRTH_DATE, null,
                new CompatibilityRequest.TargetRoleRequest(JobCategoryEnum.TECH_BACKEND, "백엔드"),
                COMPANY_NAME, foundingDate, foundingTime);
    }

    @Test
    @DisplayName("COMPANY_COMPATIBILITY 유형만 지원한다")
    void shouldSupportOnlyCompatibility() {
        assertThat(strategy.supports(AnalysisType.COMPANY_COMPATIBILITY)).isTrue();
        assertThat(strategy.supports(AnalysisType.SAJU)).isFalse();
        assertThat(strategy.supports(AnalysisType.CAREER_CONSULTATION)).isFalse();
    }

    @Test
    @DisplayName("결과 JSON은 ID 없이 requestContext·점수·요약·모든 중첩 결과를 담는다")
    void shouldBuildCompleteResultWithoutId() {
        // Given
        stubCompanySaju();

        // When
        AnalysisOutcome outcome = strategy.analyze(request(LocalDate.of(2000, 4, 10), null), manse, TIME);

        // Then
        JsonNode result = MAPPER.readTree(outcome.resultJson());
        assertThat(result.has("compatibilityId")).isFalse();
        assertThat(result.get("requestContext").get("companyName").asString()).isEqualTo(COMPANY_NAME);
        assertThat(result.get("requestContext").get("targetRole").get("category").asString())
                .isEqualTo("TECH_BACKEND");
        assertThat(result.get("compatibilityScore").asInt()).isBetween(0, 100);
        assertThat(result.get("summary").asString()).isEqualTo("합성 요약");
        assertThat(result.get("monthlyForecast")).hasSize(TIME.targetMonths().size());
        assertThat(result.get("roleCompatibility")).hasSize(2);
        assertThat(result.get("cautions").get(0).asString()).isEqualTo("주의 사항");
    }

    @Test
    @DisplayName("설립일·시각이 없으면 공공데이터 조회값과 12:00을 실제 사용값으로 남기고 요청값 null은 유지한다")
    void shouldSeparateRequestedAndActualValues_WhenFoundingDateLookedUp() {
        // Given
        stubCompanySaju();
        given(companyInfoService.lookupCompanyFoundingDate(COMPANY_NAME)).willReturn(Optional.of(LOOKED_UP_DATE));

        // When
        AnalysisOutcome outcome = strategy.analyze(request(null, null), manse, TIME);

        // Then
        verify(sajuDataService).fetchSajuFromFastAPI(eq(LOOKED_UP_DATE), eq(LocalTime.NOON));
        JsonNode input = MAPPER.readTree(outcome.inputJson());
        assertThat(input.get("request").get("companyFoundingDate").isNull()).isTrue();
        assertThat(input.get("request").get("userBirthTime").isNull()).isTrue();
        assertThat(input.get("actual").get("companyFoundingDate").asString()).isEqualTo("1988-05-01");
        assertThat(input.get("actual").get("companyFoundingTime").asString()).startsWith("12:00");
        assertThat(input.get("actual").get("userBirthTime").asString()).startsWith("12:00");
        assertThat(input.get("actual").get("companyFoundingDateSource").asString()).isEqualTo("PUBLIC_DATA");
        assertThat(input.get("actual").get("companyFoundingDateAdjusted").asBoolean()).isFalse();
        assertThat(input.get("compatibilityMonth").asInt()).isEqualTo(202611);
    }

    @Test
    @DisplayName("1900년 이전 설립일은 1900-01-01로 보정해 계산하고 보정 사실을 남긴다")
    void shouldAdjustFoundingDate_WhenBeforeSupportedRange() {
        // Given
        stubCompanySaju();

        // When
        AnalysisOutcome outcome = strategy.analyze(request(LocalDate.of(1850, 1, 1), LocalTime.of(9, 0)), manse, TIME);

        // Then
        verify(sajuDataService).fetchSajuFromFastAPI(eq(LocalDate.of(1900, 1, 1)), eq(LocalTime.of(9, 0)));
        JsonNode input = MAPPER.readTree(outcome.inputJson());
        assertThat(input.get("request").get("companyFoundingDate").asString()).isEqualTo("1850-01-01");
        assertThat(input.get("actual").get("companyFoundingDate").asString()).isEqualTo("1900-01-01");
        assertThat(input.get("actual").get("companyFoundingDateSource").asString()).isEqualTo("REQUEST");
        assertThat(input.get("actual").get("companyFoundingDateAdjusted").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("공공데이터에서 설립일을 찾지 못하면 회사 사주를 계산하지 않고 PublicDataApiException")
    void shouldThrow_WhenFoundingDateNotFound() {
        // Given
        given(companyInfoService.lookupCompanyFoundingDate(COMPANY_NAME)).willReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> strategy.analyze(request(null, null), manse, TIME))
                .isInstanceOf(PublicDataApiException.class);
        verify(sajuDataService, never()).fetchSajuFromFastAPI(any(), any());
    }

    @Test
    @DisplayName("다른 유형의 요청 DTO가 들어오면 InvalidSajuDataException")
    void shouldReject_WhenRequestTypeMismatch() {
        CareerTimingRequest other = new CareerTimingRequest(USER_BIRTH_DATE, LocalTime.NOON);

        assertThatThrownBy(() -> strategy.analyze(other, manse, TIME))
                .isInstanceOf(InvalidSajuDataException.class);
    }
}
