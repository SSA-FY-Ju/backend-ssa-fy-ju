package ssafy.SSAju.career.strategy;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ssafy.SSAju.career.domain.AnalysisTimeContext;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.enums.ErrorMessageConstants;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.career.provider.SajuAnalysisFacade;
import ssafy.SSAju.dto.request.AnalysisRequest;
import ssafy.SSAju.dto.request.CareerTimingRequest;
import ssafy.SSAju.dto.response.CareerTimingResponse;
import ssafy.SSAju.exception.InvalidSajuDataException;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 관운 분석(SAJU). 저장된 만세력으로 요청마다 favoredPeriod/confidenceScore/reasoning을 계산한다.
 *
 * <p>계산 결과는 이 요청의 {@code saju} 행에만 남고 만세력에는 저장하지 않는다 — 만세력은 여러
 * 사용자·유형이 공유하는 기초 자료다.
 */
@Component
@RequiredArgsConstructor
public class SajuAnalysisStrategy implements AnalysisStrategy {

    private final SajuAnalysisFacade sajuAnalysisFacade;
    private final AnalysisSnapshotMapper snapshotMapper;

    @Override
    public boolean supports(AnalysisType type) {
        return type == AnalysisType.SAJU;
    }

    @Override
    public AnalysisOutcome analyze(AnalysisRequest request, Manse manse, AnalysisTimeContext time) {
        if (!(request instanceof CareerTimingRequest timingRequest)) {
            throw new InvalidSajuDataException(ErrorMessageConstants.ANALYSIS_TYPE_UNSUPPORTED.getMessage());
        }

        SajuAnalysisFacade.SajuAnalysisContext ctx =
                sajuAnalysisFacade.analyze(snapshotMapper.readManseData(manse));
        CareerTimingResponse result = new CareerTimingResponse(
                null, ctx.favoredPeriod(), ctx.confidenceScore(), ctx.reasoning());

        SajuInput input = new SajuInput(
                timingRequest.birthDate(), timingRequest.birthTime(), time.year(), time.month());
        return new AnalysisOutcome(
                snapshotMapper.writeInput(input),
                snapshotMapper.writeResult(AnalysisType.SAJU, result));
    }

    /** 저장 계약의 SAJU 입력: 출생정보와 분석 기준 연·월. */
    private record SajuInput(LocalDate birthDate, LocalTime birthTime, int year, int month) {
    }
}
