package ssafy.SSAju.career.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ssafy.SSAju.career.converter.CareerJsonObjectMapperSupport;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.dto.external.FastAPIResponse;
import ssafy.SSAju.dto.response.CareerTimingResponse;
import ssafy.SSAju.exception.DataAccessException;
import ssafy.SSAju.integration.UnifiedAnalysisTestSupport;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AnalysisSnapshotMapper 단위 테스트")
class AnalysisSnapshotMapperTest {

    private final AnalysisSnapshotMapper mapper = new AnalysisSnapshotMapper();

    @Test
    @DisplayName("만세력 원문을 FastAPIResponse로 읽는다")
    void shouldReadManseData() {
        FastAPIResponse data = mapper.readManseData(UnifiedAnalysisTestSupport.manseDataJson());

        assertThat(data.heavenlyStems()).hasSize(4);
        assertThat(data.fiveElements()).containsKey("木");
    }

    @Test
    @DisplayName("손상된 만세력 원문은 DataAccessException")
    void shouldThrowDataAccess_WhenManseJsonCorrupted() {
        assertThatThrownBy(() -> mapper.readManseData("{not-json"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("결과 JSON은 유형별 ID 필드를 제외한 나머지 필드를 모두 담는다")
    void shouldWriteResultWithoutIdField() {
        // Given
        CareerTimingResponse response = new CareerTimingResponse(99L, "H1", 80, "근거");

        // When
        JsonNode result = CareerJsonObjectMapperSupport.mapper()
                .readTree(mapper.writeResult(AnalysisType.SAJU, response));

        // Then
        assertThat(result.has("sajuResultId")).isFalse();
        assertThat(result.get("favoredPeriod").asString()).isEqualTo("H1");
        assertThat(result.get("confidenceScore").asInt()).isEqualTo(80);
        assertThat(result.get("reasoning").asString()).isEqualTo("근거");
    }
}
