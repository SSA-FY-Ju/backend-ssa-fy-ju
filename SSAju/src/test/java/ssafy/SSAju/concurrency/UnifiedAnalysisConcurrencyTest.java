package ssafy.SSAju.concurrency;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ssafy.SSAju.career.caller.ConsultationOpenAICaller;
import ssafy.SSAju.career.converter.CareerJsonObjectMapperSupport;
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.dto.external.CareerAdviceResponse;
import ssafy.SSAju.dto.request.CareerTimingRequest;
import ssafy.SSAju.dto.request.ConsultationRequest;
import ssafy.SSAju.entity.User;
import ssafy.SSAju.integration.UnifiedAnalysisTestSupport;
import ssafy.SSAju.repository.DailyApiUsageRepository;
import ssafy.SSAju.repository.ManseRepository;
import ssafy.SSAju.repository.SajuRepository;
import ssafy.SSAju.repository.UserProfileRepository;
import ssafy.SSAju.repository.UserRepository;
import ssafy.SSAju.service.AnalysisService;
import ssafy.SSAju.service.SajuDataService;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

/**
 * 같은 입력의 동시 분석이 결과 단위 락·승자 반환 없이 각자 별도 결과로 남는지 검증한다.
 * 공유 기초 자료(프로필·만세력)는 DB 유일 제약으로 한 건에 수렴한다.
 */
@Testcontainers
@SpringBootTest
@DisplayName("통합 분석 동시 요청 테스트 (MySQL)")
class UnifiedAnalysisConcurrencyTest {

    @Container
    static MySQLContainer<?> mysql = UnifiedAnalysisTestSupport.newMySqlContainer();

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        UnifiedAnalysisTestSupport.registerMySqlProperties(registry, mysql);
    }

    private static final LocalDate BIRTH_DATE = LocalDate.of(1995, 3, 20);
    private static final LocalTime BIRTH_TIME = LocalTime.of(9, 15);
    private static final int CONCURRENT_SUCCESS_COUNT = 2;
    private static final int COLD_START_THREAD_COUNT = 5;

    @MockitoBean private SajuDataService sajuDataService;
    @MockitoBean private ConsultationOpenAICaller consultationOpenAICaller;

    @Autowired private AnalysisService analysisService;
    @Autowired private SajuRepository sajuRepository;
    @Autowired private ManseRepository manseRepository;
    @Autowired private UserProfileRepository userProfileRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private DailyApiUsageRepository dailyApiUsageRepository;

    private User owner;

    @BeforeEach
    void setUp() {
        sajuRepository.deleteAllInBatch();
        manseRepository.deleteAllInBatch();
        dailyApiUsageRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        userProfileRepository.deleteAllInBatch();

        owner = userRepository.save(UnifiedAnalysisTestSupport.newUser("unified-concurrency@test.com"));
        given(sajuDataService.fetchRawSajuFromFastAPI(any(), any()))
                .willReturn(UnifiedAnalysisTestSupport.manseDataJson());
        given(consultationOpenAICaller.call(any(), any(), any(), anyString()))
                .willReturn(CareerJsonObjectMapperSupport.mapper().readValue(
                        UnifiedAnalysisTestSupport.readFixture(UnifiedAnalysisTestSupport.CONSULTATION_RESULT_FIXTURE),
                        CareerAdviceResponse.class));
    }

    @Test
    @DisplayName("기초 자료가 있을 때 같은 입력 동시 컨설팅 2회 → 둘 다 성공하고 서로 다른 결과 2건")
    void concurrentSameInput_createsSeparateResults() throws InterruptedException {
        // Given: 프로필·만세력을 먼저 만들어 둔다
        analysisService.analyze(AnalysisType.SAJU, new CareerTimingRequest(BIRTH_DATE, BIRTH_TIME), owner.getId());
        long before = sajuRepository.count();

        // When
        ConcurrencyTestSupport.Outcome<Saju> outcome = ConcurrencyTestSupport.runConcurrently(
                CONCURRENT_SUCCESS_COUNT,
                () -> analysisService.analyze(AnalysisType.CAREER_CONSULTATION,
                        new ConsultationRequest(BIRTH_DATE, BIRTH_TIME), owner.getId()));

        // Then
        assertThat(outcome.failures()).isEmpty();
        assertThat(outcome.successes()).extracting(Saju::getId).doesNotHaveDuplicates()
                .hasSize(CONCURRENT_SUCCESS_COUNT);
        assertThat(sajuRepository.count()).isEqualTo(before + CONCURRENT_SUCCESS_COUNT);
        assertThat(userProfileRepository.count()).isEqualTo(1);
        assertThat(manseRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("기초 자료가 없을 때 동시 최초 요청 → 프로필·만세력은 1건, 결과는 성공 수만큼, 실패는 유일 제약 위반뿐")
    void concurrentColdStart_convergesBaseAndKeepsOneResultPerSuccess() throws InterruptedException {
        // When
        ConcurrencyTestSupport.Outcome<Saju> outcome = ConcurrencyTestSupport.runConcurrently(
                COLD_START_THREAD_COUNT,
                () -> analysisService.analyze(AnalysisType.SAJU,
                        new CareerTimingRequest(BIRTH_DATE, BIRTH_TIME), owner.getId()));

        // Then
        assertThat(outcome.successes()).isNotEmpty();
        assertThat(outcome.failures()).allMatch(DataIntegrityViolationException.class::isInstance);
        assertThat(userProfileRepository.count()).isEqualTo(1);
        assertThat(manseRepository.count()).isEqualTo(1);
        assertThat(sajuRepository.count()).isEqualTo(outcome.successes().size());
        assertThat(outcome.successes()).extracting(Saju::getId).doesNotHaveDuplicates();
    }
}
