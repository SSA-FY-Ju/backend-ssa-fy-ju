package ssafy.SSAju.career.strategy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ssafy.SSAju.career.converter.CareerJsonObjectMapperSupport;
import ssafy.SSAju.career.domain.AnalysisTimeContext;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.career.provider.SajuAnalysisFacade;
import ssafy.SSAju.career.util.CareerFortuneAnalyzer;
import ssafy.SSAju.career.util.HiddenStemCalculator;
import ssafy.SSAju.career.util.TenGodCalculator;
import ssafy.SSAju.dto.request.CareerTimingRequest;
import ssafy.SSAju.dto.request.ConsultationRequest;
import ssafy.SSAju.exception.InvalidSajuDataException;
import ssafy.SSAju.integration.UnifiedAnalysisTestSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SajuAnalysisStrategy 단위 테스트")
class SajuAnalysisStrategyTest {

    private static final ObjectMapper MAPPER = CareerJsonObjectMapperSupport.mapper();
    private static final AnalysisTimeContext TIME = new AnalysisTimeContext(LocalDate.of(2026, 11, 2));
    private static final CareerTimingRequest REQUEST =
            new CareerTimingRequest(LocalDate.of(1995, 3, 20), LocalTime.of(9, 15));

    private SajuAnalysisStrategy strategy;
    private Manse manse;

    @BeforeEach
    void setUp() {
        TenGodCalculator tenGodCalculator = new TenGodCalculator();
        SajuAnalysisFacade facade = new SajuAnalysisFacade(
                tenGodCalculator, new HiddenStemCalculator(), new CareerFortuneAnalyzer(tenGodCalculator));
        strategy = new SajuAnalysisStrategy(facade, new AnalysisSnapshotMapper());
        manse = Manse.builder()
                .userProfile(UnifiedAnalysisTestSupport.newProfile(REQUEST.birthDate(), REQUEST.birthTime()))
                .dataJson(UnifiedAnalysisTestSupport.manseDataJson())
                .build();
    }

    @Test
    @DisplayName("SAJU 유형만 지원한다")
    void shouldSupportOnlySaju() {
        assertThat(strategy.supports(AnalysisType.SAJU)).isTrue();
        assertThat(strategy.supports(AnalysisType.CAREER_CONSULTATION)).isFalse();
        assertThat(strategy.supports(AnalysisType.COMPANY_COMPATIBILITY)).isFalse();
    }

    @Test
    @DisplayName("저장된 만세력으로 관운 결과를 만들고 결과 JSON에는 분석 ID를 넣지 않는다")
    void shouldBuildResultWithoutId() {
        // When
        AnalysisOutcome outcome = strategy.analyze(REQUEST, manse, TIME);

        // Then
        JsonNode result = MAPPER.readTree(outcome.resultJson());
        assertThat(result.has("sajuResultId")).isFalse();
        assertThat(result.get("favoredPeriod").asString()).isIn("H1", "H2");
        assertThat(result.get("confidenceScore").asInt()).isBetween(0, 100);
        assertThat(result.get("reasoning").asString()).isNotBlank();
    }

    @Test
    @DisplayName("입력 JSON에는 출생정보와 시간 문맥의 분석 기준 연·월을 저장한다")
    void shouldStoreBirthInfoAndAnalysisYearMonth() {
        // When
        AnalysisOutcome outcome = strategy.analyze(REQUEST, manse, TIME);

        // Then
        JsonNode input = MAPPER.readTree(outcome.inputJson());
        assertThat(input.get("birthDate").asString()).isEqualTo("1995-03-20");
        assertThat(input.get("birthTime").asString()).startsWith("09:15");
        assertThat(input.get("year").asInt()).isEqualTo(2026);
        assertThat(input.get("month").asInt()).isEqualTo(11);
    }

    @Test
    @DisplayName("다른 유형의 요청 DTO가 들어오면 InvalidSajuDataException")
    void shouldReject_WhenRequestTypeMismatch() {
        ConsultationRequest other = new ConsultationRequest(REQUEST.birthDate(), REQUEST.birthTime());

        assertThatThrownBy(() -> strategy.analyze(other, manse, TIME))
                .isInstanceOf(InvalidSajuDataException.class);
    }
}
