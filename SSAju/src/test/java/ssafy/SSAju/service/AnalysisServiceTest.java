package ssafy.SSAju.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ssafy.SSAju.career.caller.CompanyMatchingOpenAICaller;
import ssafy.SSAju.career.caller.ConsultationOpenAICaller;
import ssafy.SSAju.career.converter.CareerJsonObjectMapperSupport;
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.util.ForecastMonthCalculator;
import ssafy.SSAju.career.util.JobCategoryEnum;
import ssafy.SSAju.dto.external.CareerAdviceResponse;
import ssafy.SSAju.dto.external.CompatibilityNarrativeResponse;
import ssafy.SSAju.dto.request.CareerTimingRequest;
import ssafy.SSAju.dto.request.CompatibilityRequest;
import ssafy.SSAju.dto.request.ConsultationRequest;
import ssafy.SSAju.entity.DailyApiUsage;
import ssafy.SSAju.entity.User;
import ssafy.SSAju.exception.OpenAIApiException;
import ssafy.SSAju.exception.UnauthorizedException;
import ssafy.SSAju.integration.UnifiedAnalysisTestSupport;
import ssafy.SSAju.repository.DailyApiUsageRepository;
import ssafy.SSAju.repository.ManseRepository;
import ssafy.SSAju.repository.SajuRepository;
import ssafy.SSAju.repository.UserProfileRepository;
import ssafy.SSAju.repository.UserRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * 공통 분석 실행 흐름을 실제 MySQL과 실제 서비스·전략 빈으로 검증한다. 외부 API(FastAPI·OpenAI)만
 * stub한다.
 */
@Testcontainers
@SpringBootTest
@DisplayName("AnalysisService 공통 실행 흐름 테스트 (MySQL)")
class AnalysisServiceTest {

    @Container
    static MySQLContainer<?> mysql = UnifiedAnalysisTestSupport.newMySqlContainer();

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        UnifiedAnalysisTestSupport.registerMySqlProperties(registry, mysql);
    }

    private static final LocalDate BIRTH_DATE = LocalDate.of(1995, 3, 20);
    private static final LocalTime BIRTH_TIME = LocalTime.of(9, 15);
    private static final int REPEAT_COUNT = 3;

    @MockitoBean private SajuDataService sajuDataService;
    @MockitoBean private ConsultationOpenAICaller consultationOpenAICaller;
    @MockitoBean private CompanyMatchingOpenAICaller companyMatchingOpenAICaller;
    @MockitoSpyBean private SajuWriteService sajuWriteService;

    @Autowired private AnalysisService analysisService;
    @Autowired private SajuRepository sajuRepository;
    @Autowired private ManseRepository manseRepository;
    @Autowired private UserProfileRepository userProfileRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private DailyApiUsageRepository dailyApiUsageRepository;
    @Autowired private ForecastMonthCalculator forecastMonthCalculator;
    @Autowired private Clock clock;

    private User owner;

    @BeforeEach
    void setUp() {
        sajuRepository.deleteAllInBatch();
        manseRepository.deleteAllInBatch();
        dailyApiUsageRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        userProfileRepository.deleteAllInBatch();

        owner = userRepository.save(UnifiedAnalysisTestSupport.newUser("analysis-service@test.com"));

        given(sajuDataService.fetchRawSajuFromFastAPI(any(), any()))
                .willReturn(UnifiedAnalysisTestSupport.manseDataJson());
        given(sajuDataService.fetchSajuFromFastAPI(any(), any()))
                .willReturn(CareerJsonObjectMapperSupport.mapper().readValue(
                        UnifiedAnalysisTestSupport.manseDataJson(),
                        ssafy.SSAju.dto.external.FastAPIResponse.class));
        given(consultationOpenAICaller.call(any(), any(), any(), anyString())).willReturn(advice());
        given(companyMatchingOpenAICaller.call(any())).willReturn(narrative());
    }

    private static CareerAdviceResponse advice() {
        return CareerJsonObjectMapperSupport.mapper().readValue(
                UnifiedAnalysisTestSupport.readFixture(UnifiedAnalysisTestSupport.CONSULTATION_RESULT_FIXTURE),
                CareerAdviceResponse.class);
    }

    private CompatibilityNarrativeResponse narrative() {
        return new CompatibilityNarrativeResponse(
                "요약", "시너지", "경고", "오행 시너지", "약점 방어",
                List.of(new CompatibilityNarrativeResponse.InterviewQuestion("질문", "의도")),
                "전문가 사유", "리드 사유",
                forecastMonthCalculator.currentTargetMonths().stream()
                        .map(month -> new CompatibilityNarrativeResponse.MonthlyAdvice(month, month + "월 조언"))
                        .toList(),
                List.of("주의사항"));
    }

    private static CompatibilityRequest compatibilityRequest() {
        return new CompatibilityRequest(BIRTH_DATE, BIRTH_TIME,
                new CompatibilityRequest.TargetRoleRequest(JobCategoryEnum.TECH_BACKEND, null),
                "합성테스트기업", LocalDate.of(2000, 1, 1), null);
    }

    private int usedQuota() {
        return dailyApiUsageRepository.findByUserIdAndUsageDate(owner.getId(), LocalDate.now(clock))
                .map(DailyApiUsage::getRequestCount)
                .orElse(0);
    }

    @Test
    @DisplayName("관운: 같은 입력 3회 → 서로 다른 숫자 ID 3건, 프로필·만세력은 1건, 쿼터 미차감")
    void sajuRepeatedThreeTimes_createsThreeResultsAndSharesBase() {
        // When
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < REPEAT_COUNT; i++) {
            ids.add(analysisService.analyze(AnalysisType.SAJU,
                    new CareerTimingRequest(BIRTH_DATE, BIRTH_TIME), owner.getId()).getId());
        }

        // Then
        assertThat(ids).doesNotHaveDuplicates().hasSize(REPEAT_COUNT);
        assertThat(sajuRepository.count()).isEqualTo(REPEAT_COUNT);
        assertThat(userProfileRepository.count()).isEqualTo(1);
        assertThat(manseRepository.count()).isEqualTo(1);
        verify(sajuDataService, times(1)).fetchRawSajuFromFastAPI(BIRTH_DATE, BIRTH_TIME);
        assertThat(usedQuota()).isZero();
    }

    @Test
    @DisplayName("컨설팅: 같은 입력 3회 → 매번 OpenAI를 새로 호출해 결과 3건, 쿼터 3회 차감")
    void consultationRepeatedThreeTimes_callsOpenAiEveryTime() {
        // When
        for (int i = 0; i < REPEAT_COUNT; i++) {
            analysisService.analyze(AnalysisType.CAREER_CONSULTATION,
                    new ConsultationRequest(BIRTH_DATE, BIRTH_TIME), owner.getId());
        }

        // Then
        assertThat(sajuRepository.count()).isEqualTo(REPEAT_COUNT);
        verify(consultationOpenAICaller, times(REPEAT_COUNT)).call(any(), any(), any(), anyString());
        assertThat(usedQuota()).isEqualTo(REPEAT_COUNT);
    }

    @Test
    @DisplayName("궁합: 같은 입력 2회 → 결과 2건, 컨설팅과 같은 쿼터를 차감")
    void compatibilityRepeated_createsSeparateResults() {
        // When
        Saju first = analysisService.analyze(
                AnalysisType.COMPANY_COMPATIBILITY, compatibilityRequest(), owner.getId());
        Saju second = analysisService.analyze(
                AnalysisType.COMPANY_COMPATIBILITY, compatibilityRequest(), owner.getId());

        // Then
        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(sajuRepository.count()).isEqualTo(2);
        assertThat(usedQuota()).isEqualTo(2);
    }

    @Test
    @DisplayName("유형별 전략을 골라 저장하고 결과의 직접 소유자는 요청 사용자다")
    void storesTypeAndDirectOwner() {
        // Given
        User other = userRepository.save(UnifiedAnalysisTestSupport.newUser("analysis-other@test.com"));

        // When
        Saju mine = analysisService.analyze(AnalysisType.CAREER_CONSULTATION,
                new ConsultationRequest(BIRTH_DATE, BIRTH_TIME), owner.getId());
        Saju theirs = analysisService.analyze(AnalysisType.SAJU,
                new CareerTimingRequest(BIRTH_DATE, BIRTH_TIME), other.getId());

        // Then: 같은 출생정보라 만세력은 공유하지만 결과 소유자는 각자다
        assertThat(sajuRepository.findByIdAndUserIdAndAnalysisType(
                mine.getId(), owner.getId(), AnalysisType.CAREER_CONSULTATION)).isPresent();
        assertThat(sajuRepository.findByIdAndUserIdAndAnalysisType(
                theirs.getId(), other.getId(), AnalysisType.SAJU)).isPresent();
        assertThat(sajuRepository.findByIdAndUserId(mine.getId(), other.getId())).isEmpty();
        assertThat(manseRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("외부 호출(FastAPI·OpenAI) 동안 트랜잭션이 열려 있지 않다")
    void externalCallsRunOutsideTransaction() {
        // Given
        AtomicBoolean txActiveDuringFastApi = new AtomicBoolean(true);
        AtomicBoolean txActiveDuringOpenAi = new AtomicBoolean(true);
        given(sajuDataService.fetchRawSajuFromFastAPI(any(), any())).willAnswer(invocation -> {
            txActiveDuringFastApi.set(TransactionSynchronizationManager.isActualTransactionActive());
            return UnifiedAnalysisTestSupport.manseDataJson();
        });
        given(consultationOpenAICaller.call(any(), any(), any(), anyString())).willAnswer(invocation -> {
            txActiveDuringOpenAi.set(TransactionSynchronizationManager.isActualTransactionActive());
            return advice();
        });

        // When
        analysisService.analyze(AnalysisType.CAREER_CONSULTATION,
                new ConsultationRequest(BIRTH_DATE, BIRTH_TIME), owner.getId());

        // Then
        assertThat(txActiveDuringFastApi).isFalse();
        assertThat(txActiveDuringOpenAi).isFalse();
    }

    @Test
    @DisplayName("전략 실행 실패(OpenAI) → 결과를 남기지 않고 쿼터를 원래대로 복원, 만세력은 유지")
    void strategyFailure_leavesNoResultAndRestoresQuota() {
        // Given
        given(consultationOpenAICaller.call(any(), any(), any(), anyString()))
                .willThrow(new OpenAIApiException("검증 실패"));

        // When & Then
        assertThatThrownBy(() -> analysisService.analyze(AnalysisType.CAREER_CONSULTATION,
                new ConsultationRequest(BIRTH_DATE, BIRTH_TIME), owner.getId()))
                .isInstanceOf(OpenAIApiException.class);
        assertThat(sajuRepository.count()).isZero();
        assertThat(usedQuota()).isZero();
        assertThat(manseRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("결과 저장(커밋 전) 실패 → 결과 없음, 쿼터 복원, 원본 예외 전파")
    void saveFailureBeforeCommit_restoresQuota() {
        // Given
        willThrow(new QueryTimeoutException("저장 실패"))
                .given(sajuWriteService).save(any(), any(), any(), any());

        // When & Then
        assertThatThrownBy(() -> analysisService.analyze(AnalysisType.COMPANY_COMPATIBILITY,
                compatibilityRequest(), owner.getId()))
                .isInstanceOf(QueryTimeoutException.class);
        assertThat(sajuRepository.count()).isZero();
        assertThat(usedQuota()).isZero();
    }

    @Test
    @DisplayName("저장이 정상 반환된 분석은 성공으로 보고 쿼터를 유지한다")
    void successfulSave_keepsQuota() {
        // When
        analysisService.analyze(AnalysisType.CAREER_CONSULTATION,
                new ConsultationRequest(BIRTH_DATE, BIRTH_TIME), owner.getId());

        // Then
        assertThat(usedQuota()).isEqualTo(1);
    }

    @Test
    @DisplayName("인증 사용자 없음 → UnauthorizedException, 쿼터·외부 호출 없음")
    void unauthenticated_rejectedBeforeQuota() {
        assertThatThrownBy(() -> analysisService.analyze(AnalysisType.CAREER_CONSULTATION,
                new ConsultationRequest(BIRTH_DATE, BIRTH_TIME), null))
                .isInstanceOf(UnauthorizedException.class);
        assertThat(dailyApiUsageRepository.count()).isZero();
        verify(sajuDataService, times(0)).fetchRawSajuFromFastAPI(any(), any());
    }

    @Test
    @DisplayName("회원 탈퇴 후에도 이미 저장된 분석은 남는다")
    void withdrawnUser_keepsSavedAnalyses() {
        // Given
        Saju saved = analysisService.analyze(AnalysisType.SAJU,
                new CareerTimingRequest(BIRTH_DATE, BIRTH_TIME), owner.getId());

        // When
        owner.softDelete();
        userRepository.save(owner);

        // Then
        assertThat(userRepository.findById(owner.getId())).isEmpty();
        assertThat(sajuRepository.findByIdAndUserId(saved.getId(), owner.getId())).isPresent();
    }
}
