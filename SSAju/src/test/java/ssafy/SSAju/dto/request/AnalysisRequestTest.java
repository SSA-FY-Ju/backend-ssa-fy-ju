package ssafy.SSAju.dto.request;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ssafy.SSAju.career.converter.CareerJsonObjectMapperSupport;
import ssafy.SSAju.career.domain.BirthInfo;
import ssafy.SSAju.career.util.AnalysisConstants;
import ssafy.SSAju.career.util.JobCategoryEnum;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("분석 요청 공통 출생정보 계약")
class AnalysisRequestTest {

    private static final LocalDate BIRTH_DATE = LocalDate.of(1995, 3, 20);
    private static final LocalTime BIRTH_TIME = LocalTime.of(9, 15);

    @Test
    @DisplayName("관운 요청은 입력한 생년월일·시각을 출생정보로 돌려준다")
    void shouldReturnBirthInfoFromCareerTimingRequest() {
        // Given
        AnalysisRequest request = new CareerTimingRequest(BIRTH_DATE, BIRTH_TIME);

        // When
        BirthInfo birthInfo = request.birthInfo();

        // Then
        assertThat(birthInfo).isEqualTo(new BirthInfo(BIRTH_DATE, BIRTH_TIME));
    }

    @Test
    @DisplayName("컨설팅 요청은 입력한 생년월일·시각을 출생정보로 돌려준다")
    void shouldReturnBirthInfoFromConsultationRequest() {
        // Given
        AnalysisRequest request = new ConsultationRequest(BIRTH_DATE, BIRTH_TIME);

        // When
        BirthInfo birthInfo = request.birthInfo();

        // Then
        assertThat(birthInfo).isEqualTo(new BirthInfo(BIRTH_DATE, BIRTH_TIME));
    }

    @Test
    @DisplayName("궁합 요청은 사용자 생년월일·시각만 출생정보로 돌려준다")
    void shouldReturnUserBirthInfoFromCompatibilityRequest() {
        // Given
        AnalysisRequest request = compatibilityRequest(BIRTH_TIME);

        // When
        BirthInfo birthInfo = request.birthInfo();

        // Then
        assertThat(birthInfo).isEqualTo(new BirthInfo(BIRTH_DATE, BIRTH_TIME));
    }

    @Test
    @DisplayName("궁합 요청에 사용자 출생 시각이 없으면 기본 시각을 출생정보로 쓴다")
    void shouldUseDefaultBirthTimeWhenCompatibilityBirthTimeMissing() {
        // Given
        AnalysisRequest request = compatibilityRequest(null);

        // When
        BirthInfo birthInfo = request.birthInfo();

        // Then
        assertThat(birthInfo).isEqualTo(new BirthInfo(BIRTH_DATE, AnalysisConstants.DEFAULT_BIRTH_TIME));
    }

    @Test
    @DisplayName("요청을 입력 JSON으로 직렬화해도 출생정보가 별도 필드로 추가되지 않는다")
    void shouldNotSerializeBirthInfoAsInputField() {
        // Given
        AnalysisRequest request = compatibilityRequest(null);

        // When
        JsonNode json = CareerJsonObjectMapperSupport.mapper().valueToTree(request);

        // Then
        assertThat(json.has("birthInfo")).isFalse();
        assertThat(json.get("userBirthTime").isNull()).isTrue();
        assertThat(json.get("companyName").asString()).isEqualTo("테스트기업");
    }

    private static CompatibilityRequest compatibilityRequest(LocalTime userBirthTime) {
        return new CompatibilityRequest(
                BIRTH_DATE,
                userBirthTime,
                new CompatibilityRequest.TargetRoleRequest(JobCategoryEnum.TECH_BACKEND, "Spring 서버 개발"),
                "테스트기업",
                LocalDate.of(2000, 1, 1),
                null);
    }
}
