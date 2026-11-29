package ssafy.SSAju.career.strategy;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ssafy.SSAju.career.caller.CompanyMatchingOpenAICaller;
import ssafy.SSAju.career.domain.AnalysisTimeContext;
import ssafy.SSAju.career.domain.CompatibilityAnalysisData;
import ssafy.SSAju.career.domain.CompatibilityNarrativeRequest;
import ssafy.SSAju.career.domain.FiveElements;
import ssafy.SSAju.career.domain.HiddenStems;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.enums.ErrorMessageConstants;
import ssafy.SSAju.career.enums.SajuPillarIndex;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.career.util.AnalysisConstants;
import ssafy.SSAju.career.util.AnalysisResponseBuilder;
import ssafy.SSAju.career.util.CompatibilityScoreCalculator;
import ssafy.SSAju.career.util.HiddenStemCalculator;
import ssafy.SSAju.career.util.JobCategoryEnum;
import ssafy.SSAju.career.util.JobRoleAnalyzer;
import ssafy.SSAju.career.util.RoleCompatibilityCalculator;
import ssafy.SSAju.career.validator.SajuValidator;
import ssafy.SSAju.dto.external.CompatibilityNarrativeResponse;
import ssafy.SSAju.dto.external.FastAPIResponse;
import ssafy.SSAju.dto.request.AnalysisRequest;
import ssafy.SSAju.dto.request.CompatibilityRequest;
import ssafy.SSAju.dto.response.CompatibilityResponse;
import ssafy.SSAju.exception.InvalidSajuDataException;
import ssafy.SSAju.exception.PublicDataApiException;
import ssafy.SSAju.service.CompanyInfoService;
import ssafy.SSAju.service.SajuDataService;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 기업 궁합(COMPANY_COMPATIBILITY). 사용자 만세력과 회사 설립일 사주로 결정론적 점수를 계산하고
 * 해설 문구는 OpenAI로 만든다.
 *
 * <p>사용자 사주는 공유 만세력에서 읽고, 회사 사주는 요청마다 FastAPI로 계산한다(회사는 프로필이
 * 아니므로 만세력으로 저장하지 않는다). 회사 설립일 조회·1900년 보정·12:00 기본 시각처럼 계산 중
 * 확정되는 실제 사용값은 요청값과 구분해 입력 JSON에 함께 남긴다. 별도 SAJU 행은 만들지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompanyCompatibilityAnalysisStrategy implements AnalysisStrategy {

    private final SajuDataService sajuDataService;
    private final CompanyInfoService companyInfoService;
    private final SajuValidator sajuValidator;
    private final HiddenStemCalculator hiddenStemCalculator;
    private final CompatibilityScoreCalculator compatibilityScoreCalculator;
    private final JobRoleAnalyzer jobRoleAnalyzer;
    private final RoleCompatibilityCalculator roleCompatibilityCalculator;
    private final AnalysisResponseBuilder responseBuilder;
    private final CompanyMatchingOpenAICaller companyMatchingOpenAICaller;
    private final AnalysisSnapshotMapper snapshotMapper;

    @Override
    public boolean supports(AnalysisType type) {
        return type == AnalysisType.COMPANY_COMPATIBILITY;
    }

    @Override
    public AnalysisOutcome analyze(AnalysisRequest request, Manse manse, AnalysisTimeContext time) {
        if (!(request instanceof CompatibilityRequest compatibilityRequest)) {
            throw new InvalidSajuDataException(ErrorMessageConstants.ANALYSIS_TYPE_UNSUPPORTED.getMessage());
        }

        FastAPIResponse userSaju = snapshotMapper.readManseData(manse);
        CompanyFounding founding = resolveCompanyFounding(compatibilityRequest);
        FastAPIResponse companySaju = sajuDataService.fetchSajuFromFastAPI(founding.date(), founding.time());
        sajuValidator.validate(companySaju);

        CompatibilityResponse result = analyzeCompatibility(compatibilityRequest, userSaju, companySaju);

        LocalTime userBirthTime = compatibilityRequest.birthInfo().birthTime();
        CompatibilityInput input = new CompatibilityInput(
                compatibilityRequest,
                new ActualValues(compatibilityRequest.userBirthDate(), userBirthTime,
                        founding.date(), founding.time(), founding.source(), founding.adjustedToMinimum()),
                time.yearMonth());
        return new AnalysisOutcome(
                snapshotMapper.writeInput(input),
                snapshotMapper.writeResult(AnalysisType.COMPANY_COMPATIBILITY, result));
    }

    private CompatibilityResponse analyzeCompatibility(CompatibilityRequest request,
                                                       FastAPIResponse userSaju,
                                                       FastAPIResponse companySaju) {
        HiddenStems userHiddenStems = hiddenStemCalculator.calculate(userSaju.earthlyBranches());
        String userDayMaster = userSaju.heavenlyStems().get(SajuPillarIndex.DAY_INDEX);
        FiveElements userFiveElements = new FiveElements(userSaju.fiveElements());
        HiddenStems companyHiddenStems = hiddenStemCalculator.calculate(companySaju.earthlyBranches());
        String companyDayMaster = companySaju.heavenlyStems().get(SajuPillarIndex.DAY_INDEX);
        FiveElements companyFiveElements = new FiveElements(companySaju.fiveElements());

        // 점수는 규칙 기반, 해설은 AI 생성
        JobCategoryEnum category = request.targetRole().category();
        int compatibilityScore = compatibilityScoreCalculator.calculate(
                userHiddenStems, userDayMaster, companyHiddenStems, companyDayMaster);
        int matchScore = jobRoleAnalyzer.analyze(userFiveElements, category);
        int secondaryScore = roleCompatibilityCalculator.calculateSecondary(matchScore);

        CompatibilityNarrativeResponse narrative = companyMatchingOpenAICaller.call(
                new CompatibilityNarrativeRequest(
                        new CompatibilityNarrativeRequest.SajuInfo(userFiveElements, userHiddenStems, userDayMaster),
                        new CompatibilityNarrativeRequest.SajuInfo(
                                companyFiveElements, companyHiddenStems, companyDayMaster),
                        new CompatibilityNarrativeRequest.ScoreSet(
                                compatibilityScore, matchScore, matchScore, secondaryScore),
                        category, request.targetRole().detailName()));

        CompatibilityAnalysisData data = new CompatibilityAnalysisData(
                new CompatibilityAnalysisData.RoleAnalysis(matchScore, narrative.roleSynergy(), narrative.roleWarning()),
                responseBuilder.buildFiveElementsData(
                        userFiveElements, companyFiveElements, narrative.fiveElementsSynergyDescription()),
                responseBuilder.buildAnalysisBreakdown(compatibilityScore),
                responseBuilder.buildActionableStrategy(category, narrative.weaknessDefense()),
                responseBuilder.buildInterviewQuestions(narrative.interviewQuestions()),
                responseBuilder.buildRoleCompatibilities(
                        category, matchScore, secondaryScore,
                        narrative.primaryRoleReason(), narrative.secondaryRoleReason()),
                responseBuilder.buildMonthlyForecasts(userFiveElements, narrative.monthlyAdvices()),
                narrative.cautions());

        CompatibilityResponse.RequestContext requestContext = new CompatibilityResponse.RequestContext(
                request.companyName(),
                new CompatibilityResponse.TargetRoleInfo(category, request.targetRole().detailName()));
        return toResponse(requestContext, compatibilityScore, narrative.summary(), data);
    }

    /** 회사 설립일·시각의 실제 사용값. 요청에 없으면 공공데이터로 조회하고 지원 범위 밖이면 보정한다. */
    private CompanyFounding resolveCompanyFounding(CompatibilityRequest request) {
        FoundingDateSource source;
        LocalDate date;
        if (request.companyFoundingDate() != null) {
            source = FoundingDateSource.REQUEST;
            date = request.companyFoundingDate();
        } else {
            log.info("기업 설립일 미제공 → 공공데이터 API 자동 조회");
            source = FoundingDateSource.PUBLIC_DATA;
            date = companyInfoService.lookupCompanyFoundingDate(request.companyName())
                    .orElseThrow(() -> new PublicDataApiException(
                            "기업 설립일을 공공데이터에서 조회할 수 없습니다. companyFoundingDate를 직접 입력해주세요."));
        }

        boolean adjustedToMinimum = date.isBefore(AnalysisConstants.MIN_SUPPORTED_DATE);
        if (adjustedToMinimum) {
            log.warn("기업 설립일이 사주 라이브러리 지원 범위 이전이라 {}로 보정합니다.",
                    AnalysisConstants.MIN_SUPPORTED_DATE);
            date = AnalysisConstants.MIN_SUPPORTED_DATE;
        }
        LocalTime time = request.companyFoundingTime() != null
                ? request.companyFoundingTime() : AnalysisConstants.DEFAULT_BIRTH_TIME;
        return new CompanyFounding(date, time, source, adjustedToMinimum);
    }

    private static CompatibilityResponse toResponse(CompatibilityResponse.RequestContext requestContext,
                                                    int compatibilityScore,
                                                    String summary,
                                                    CompatibilityAnalysisData data) {
        CompatibilityAnalysisData.StrategyInfo strategy = data.strategy();
        return new CompatibilityResponse(
                null,
                requestContext,
                compatibilityScore,
                summary,
                new CompatibilityResponse.TargetRoleAnalysis(
                        data.roleAnalysis().matchScore(), data.roleAnalysis().synergy(), data.roleAnalysis().warning()),
                new CompatibilityResponse.FiveElements(
                        data.fiveElements().userDistribution(),
                        data.fiveElements().companyDistribution(),
                        data.fiveElements().synergyDescription()),
                new CompatibilityResponse.AnalysisBreakdown(
                        data.breakdown().characterMatch(),
                        data.breakdown().potentialSynergy(),
                        data.breakdown().longTermStability()),
                new CompatibilityResponse.ActionableStrategy(
                        strategy.keywords(), strategy.weaknessDefense(),
                        new CompatibilityResponse.ActionableStrategy.BestTiming(
                                strategy.luckyDays(), strategy.preferredTime())),
                data.questions().stream()
                        .map(q -> new CompatibilityResponse.InterviewQuestion(q.question(), q.intent()))
                        .toList(),
                data.roles().stream()
                        .map(r -> new CompatibilityResponse.RoleCompatibility(r.roleName(), r.score(), r.reason(), r.tag()))
                        .toList(),
                data.forecasts().stream()
                        .map(f -> new CompatibilityResponse.MonthlyForecast(f.month(), f.score(), f.status(), f.advice()))
                        .toList(),
                data.cautions());
    }

    /** 회사 설립일을 어디서 얻었는지. */
    enum FoundingDateSource {
        REQUEST, PUBLIC_DATA
    }

    private record CompanyFounding(LocalDate date, LocalTime time,
                                   FoundingDateSource source, boolean adjustedToMinimum) {
    }

    /** 저장 계약의 COMPANY_COMPATIBILITY 입력: 요청 원본, 실제 계산에 쓴 값, 궁합 월(yyyyMM). */
    private record CompatibilityInput(CompatibilityRequest request, ActualValues actual, int compatibilityMonth) {
    }

    private record ActualValues(LocalDate userBirthDate, LocalTime userBirthTime,
                                LocalDate companyFoundingDate, LocalTime companyFoundingTime,
                                FoundingDateSource companyFoundingDateSource,
                                boolean companyFoundingDateAdjusted) {
    }
}
