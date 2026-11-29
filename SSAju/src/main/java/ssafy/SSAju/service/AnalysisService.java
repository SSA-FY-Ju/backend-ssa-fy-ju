package ssafy.SSAju.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ssafy.SSAju.career.domain.AnalysisTimeContext;
import ssafy.SSAju.career.domain.BirthInfo;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.entity.UserProfile;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.enums.ErrorMessageConstants;
import ssafy.SSAju.career.mapper.AnalysisSnapshotMapper;
import ssafy.SSAju.career.provider.UserProfileProvider;
import ssafy.SSAju.career.strategy.AnalysisOutcome;
import ssafy.SSAju.career.strategy.AnalysisStrategy;
import ssafy.SSAju.career.validator.RequestValidator;
import ssafy.SSAju.career.validator.SajuValidator;
import ssafy.SSAju.dto.request.AnalysisRequest;
import ssafy.SSAju.exception.InvalidSajuDataException;
import ssafy.SSAju.exception.UnauthorizedException;
import ssafy.SSAju.exception.UserNotFoundException;
import ssafy.SSAju.repository.ManseRepository;
import ssafy.SSAju.repository.UserRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * 세 분석 유형의 공통 실행 흐름.
 *
 * <p>순서: 인증 사용자 확인 → 출생정보 검증·전략 선택 → 시간 문맥 확정 → 해당 유형 쿼터 차감 →
 * 프로필·만세력 확보 → 전략 실행 → {@link SajuWriteService} 저장. 유형별 계산은 전략이, 인증·쿼터·
 * 기초 자료 확보·저장은 이 서비스가 맡는다.
 *
 * <p>FastAPI·OpenAI·공공데이터 호출 동안 DB 커넥션을 잡지 않도록 이 클래스에는 트랜잭션을 두지 않는다.
 * 프로필·만세력·결과 저장은 각각 짧은 저장소/저장 서비스 트랜잭션에서 끝난다. 결과 캐시·요청 합치기·
 * 결과 단위 락은 쓰지 않으므로 같은 입력도 요청마다 새 결과가 생긴다.
 *
 * <p>쿼터 보상: 차감 이후 저장 서비스가 정상 반환하기 전까지의 실패만 원래 차감 날짜로 복원한다.
 * 저장이 커밋된 뒤의 응답 생성·전송 실패는 성공한 분석이므로 복원하지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisService {

    private final List<AnalysisStrategy> strategies;
    private final UserRepository userRepository;
    private final RequestValidator requestValidator;
    private final DailyApiUsageService dailyApiUsageService;
    private final UserProfileProvider userProfileProvider;
    private final ManseRepository manseRepository;
    private final SajuDataService sajuDataService;
    private final SajuValidator sajuValidator;
    private final AnalysisSnapshotMapper snapshotMapper;
    private final SajuWriteService sajuWriteService;
    private final Clock clock;

    public Saju analyze(AnalysisType analysisType, AnalysisRequest request, Long userId) {
        if (userId == null) {
            throw new UnauthorizedException(ErrorMessageConstants.UNAUTHORIZED.getMessage());
        }
        userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(ErrorMessageConstants.USER_NOT_FOUND.getMessage()));

        BirthInfo birthInfo = request.birthInfo();
        requestValidator.validateBirthInfo(birthInfo.birthDate(), birthInfo.birthTime());
        AnalysisStrategy strategy = findStrategy(analysisType);
        AnalysisTimeContext time = AnalysisTimeContext.from(clock);

        LocalDate usageDate = analysisType.consumesDailyQuota()
                ? dailyApiUsageService.checkAndIncrementDailyUsage(userId)
                : null;
        try {
            UserProfile profile = userProfileProvider.findOrCreate(birthInfo.birthDate(), birthInfo.birthTime());
            Manse manse = findOrCreateManse(profile);
            AnalysisOutcome outcome = strategy.analyze(request, manse, time);
            Saju saved = sajuWriteService.save(userId, analysisType, manse, outcome);
            log.info("분석 저장 완료: userId={}, analysisType={}, analysisId={}",
                    userId, analysisType, saved.getId());
            return saved;
        } catch (RuntimeException e) {
            if (usageDate != null) {
                dailyApiUsageService.restoreQuietly(userId, usageDate, e);
            }
            throw e;
        }
    }

    private AnalysisStrategy findStrategy(AnalysisType analysisType) {
        return strategies.stream()
                .filter(strategy -> strategy.supports(analysisType))
                .findFirst()
                .orElseThrow(() -> new InvalidSajuDataException(
                        ErrorMessageConstants.ANALYSIS_TYPE_UNSUPPORTED.getMessage()));
    }

    /**
     * 프로필의 만세력을 재사용하고, 없으면 FastAPI 원문을 한 번 파싱·검증한 뒤 원문 그대로 저장한다.
     * 재사용할 때는 다시 검증하지 않는다. 동시 최초 요청이 겹치면 외부 호출은 중복될 수 있고, 저장은
     * 프로필 유일 제약이 하나만 남기며 진 요청의 저장 오류는 그대로 전파한다.
     *
     * <p>최초 저장 시 오행까지 검증한다 — 컨설팅·궁합이 오행을 쓰므로 공유 만세력은 모든 유형이 바로
     * 쓸 수 있는 상태로만 저장한다.
     */
    private Manse findOrCreateManse(UserProfile profile) {
        return manseRepository.findByUserProfile(profile)
                .orElseGet(() -> {
                    String dataJson = sajuDataService.fetchRawSajuFromFastAPI(
                            profile.getBirthDate(), profile.getBirthTime());
                    sajuValidator.validateWithFiveElements(snapshotMapper.readManseData(dataJson));
                    return manseRepository.save(Manse.builder()
                            .userProfile(profile)
                            .dataJson(dataJson)
                            .build());
                });
    }
}
