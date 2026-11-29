package ssafy.SSAju.career.strategy;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ssafy.SSAju.career.caller.ConsultationOpenAICaller;
import ssafy.SSAju.career.domain.AnalysisTimeContext;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.enums.ErrorMessageConstants;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.career.mapper.ConsultationMapper;
import ssafy.SSAju.career.provider.SajuAnalysisFacade;
import ssafy.SSAju.dto.external.CareerAdviceResponse;
import ssafy.SSAju.dto.external.FastAPIResponse;
import ssafy.SSAju.dto.request.AnalysisRequest;
import ssafy.SSAju.dto.request.ConsultationRequest;
import ssafy.SSAju.dto.response.ConsultationResponse;
import ssafy.SSAju.exception.InvalidSajuDataException;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 커리어 컨설팅(CAREER_CONSULTATION). 요청마다 OpenAI 컨설팅을 새로 수행하고, 사주 프로필 전체·관운
 * tuple·모델·analysisSummary까지 담은 완성 결과를 만든다.
 *
 * <p>관운 tuple은 같은 공통 계산으로 이 요청 안에서 만들며 별도 SAJU 행을 생성하지 않는다.
 */
@Component
public class ConsultationAnalysisStrategy implements AnalysisStrategy {

    private final SajuAnalysisFacade sajuAnalysisFacade;
    private final ConsultationOpenAICaller openAICaller;
    private final ConsultationMapper consultationMapper;
    private final AnalysisSnapshotMapper snapshotMapper;
    private final String modelVersion;

    public ConsultationAnalysisStrategy(SajuAnalysisFacade sajuAnalysisFacade,
                                        ConsultationOpenAICaller openAICaller,
                                        ConsultationMapper consultationMapper,
                                        AnalysisSnapshotMapper snapshotMapper,
                                        @Value("${spring.ai.openai.chat.options.model}") String modelVersion) {
        this.sajuAnalysisFacade = sajuAnalysisFacade;
        this.openAICaller = openAICaller;
        this.consultationMapper = consultationMapper;
        this.snapshotMapper = snapshotMapper;
        this.modelVersion = modelVersion;
    }

    @Override
    public boolean supports(AnalysisType type) {
        return type == AnalysisType.CAREER_CONSULTATION;
    }

    @Override
    public AnalysisOutcome analyze(AnalysisRequest request, Manse manse, AnalysisTimeContext time) {
        if (!(request instanceof ConsultationRequest consultationRequest)) {
            throw new InvalidSajuDataException(ErrorMessageConstants.ANALYSIS_TYPE_UNSUPPORTED.getMessage());
        }

        FastAPIResponse sajuData = snapshotMapper.readManseData(manse);
        SajuAnalysisFacade.SajuAnalysisContext ctx = sajuAnalysisFacade.analyze(sajuData);
        CareerAdviceResponse advice = openAICaller.call(
                sajuData, ctx.tenGodDistribution(), ctx.hiddenStems(), ctx.dayMaster());
        ConsultationResponse result =
                consultationMapper.toSnapshot(sajuData, ctx, advice, modelVersion, time.year());

        ConsultationInput input = new ConsultationInput(
                consultationRequest.birthDate(), consultationRequest.birthTime(),
                time.yearMonth(), time.year());
        return new AnalysisOutcome(
                snapshotMapper.writeInput(input),
                snapshotMapper.writeResult(AnalysisType.CAREER_CONSULTATION, result));
    }

    /** 저장 계약의 CAREER_CONSULTATION 입력: 출생정보, 컨설팅 월(yyyyMM), 분석 기준 연도. */
    private record ConsultationInput(LocalDate birthDate, LocalTime birthTime,
                                     int consultationMonth, int year) {
    }
}
