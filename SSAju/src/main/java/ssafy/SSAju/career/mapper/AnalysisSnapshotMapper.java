package ssafy.SSAju.career.mapper;

import org.springframework.stereotype.Component;
import ssafy.SSAju.career.converter.CareerJsonObjectMapperSupport;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.enums.ErrorMessageConstants;
import ssafy.SSAju.dto.external.FastAPIResponse;
import ssafy.SSAju.exception.DataAccessException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Map;

/**
 * 새 저장 구조의 JSON 원문(만세력 data_json, 분석 input_json/result_json)과 Java 객체 사이의 변환.
 *
 * <p>결과 JSON에는 분석 ID를 넣지 않는다 — ID는 저장 후에 정해지는 {@code saju.id}이고, 응답의
 * 유형별 ID 필드(sajuResultId/consultationId/compatibilityId)는 그 값을 그대로 전달할 뿐이다.
 */
@Component
public class AnalysisSnapshotMapper {

    private static final ObjectMapper MAPPER = CareerJsonObjectMapperSupport.mapper();

    /** 유형별 응답 DTO의 분석 ID 필드명. API 계약상 기존 필드명을 유지한다. */
    private static final Map<AnalysisType, String> RESPONSE_ID_FIELDS = Map.of(
            AnalysisType.SAJU, "sajuResultId",
            AnalysisType.CAREER_CONSULTATION, "consultationId",
            AnalysisType.COMPANY_COMPATIBILITY, "compatibilityId");

    /** 만세력 API 원문을 분석 계산 입력으로 읽는다. */
    public FastAPIResponse readManseData(String dataJson) {
        try {
            return MAPPER.readValue(dataJson, FastAPIResponse.class);
        } catch (JacksonException e) {
            throw new DataAccessException(ErrorMessageConstants.ANALYSIS_JSON_READ_FAILED.getMessage(), e);
        }
    }

    public FastAPIResponse readManseData(Manse manse) {
        return readManseData(manse.getDataJson());
    }

    /** 유형별 입력 객체를 input_json 원문으로 만든다. */
    public String writeInput(Object input) {
        try {
            return MAPPER.writeValueAsString(input);
        } catch (JacksonException e) {
            throw new DataAccessException(ErrorMessageConstants.ANALYSIS_JSON_WRITE_FAILED.getMessage(), e);
        }
    }

    /** 유형별 응답 DTO에서 분석 ID 필드를 뺀 나머지 전체를 result_json 원문으로 만든다. */
    public String writeResult(AnalysisType analysisType, Object response) {
        try {
            ObjectNode node = MAPPER.valueToTree(response);
            node.remove(idField(analysisType));
            return MAPPER.writeValueAsString(node);
        } catch (JacksonException e) {
            throw new DataAccessException(ErrorMessageConstants.ANALYSIS_JSON_WRITE_FAILED.getMessage(), e);
        }
    }

    /**
     * 저장된 분석을 유형별 응답 DTO로 읽고 분석 ID 필드에 {@code saju.id}를 넣는다. 저장 시점의 결과를
     * 그대로 돌려주며 현재 연도·모델로 다시 계산하지 않는다.
     */
    public <T> T toResponse(Saju saju, Class<T> responseType) {
        try {
            ObjectNode node = (ObjectNode) MAPPER.readTree(saju.getResultJson());
            node.put(idField(saju.getAnalysisType()), saju.getId());
            return MAPPER.treeToValue(node, responseType);
        } catch (JacksonException | ClassCastException e) {
            throw new DataAccessException(ErrorMessageConstants.ANALYSIS_JSON_READ_FAILED.getMessage(), e);
        }
    }

    private static String idField(AnalysisType analysisType) {
        return RESPONSE_ID_FIELDS.get(analysisType);
    }
}
