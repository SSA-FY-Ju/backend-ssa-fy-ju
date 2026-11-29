package ssafy.SSAju.controller;

import org.springframework.test.util.ReflectionTestUtils;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.integration.UnifiedAnalysisTestSupport;

import java.time.LocalDate;
import java.time.LocalTime;

/** 생성 API 컨트롤러 테스트용: AnalysisService가 돌려줄 "커밋된 분석"을 만든다. */
final class AnalysisControllerTestSupport {

    private static final AnalysisSnapshotMapper SNAPSHOT_MAPPER = new AnalysisSnapshotMapper();
    private static final String INPUT_JSON = "{}";

    private AnalysisControllerTestSupport() {
    }

    /** 응답 DTO에서 ID를 뺀 결과 JSON으로 저장되고 숫자 ID가 발급된 분석. */
    static Saju savedAnalysis(AnalysisType type, Long id, Long userId, Object response) {
        return savedAnalysisWithResultJson(type, id, userId, SNAPSHOT_MAPPER.writeResult(type, response));
    }

    static Saju savedAnalysisWithResultJson(AnalysisType type, Long id, Long userId, String resultJson) {
        Manse manse = Manse.builder()
                .userProfile(UnifiedAnalysisTestSupport.newProfile(LocalDate.of(1990, 10, 10), LocalTime.of(14, 30)))
                .dataJson(UnifiedAnalysisTestSupport.manseDataJson())
                .build();
        Saju saju = Saju.builder()
                .userId(userId)
                .analysisType(type)
                .manse(manse)
                .inputJson(INPUT_JSON)
                .resultJson(resultJson)
                .build();
        ReflectionTestUtils.setField(saju, "id", id);
        return saju;
    }
}
