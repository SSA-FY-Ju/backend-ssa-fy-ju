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
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.entity.UserProfile;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.dto.request.CareerTimingRequest;
import ssafy.SSAju.entity.User;
import ssafy.SSAju.integration.UnifiedAnalysisTestSupport;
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
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

/**
 * 같은 프로필의 만세력을 동시에 처음 만들 때 분산락 없이 DB 유일 제약이 한 건만 남기는지 검증한다.
 * 외부 FastAPI 호출의 중복은 허용한다.
 */
@Testcontainers
@SpringBootTest
@DisplayName("만세력 동시 최초 생성 테스트 (MySQL)")
class ManseConcurrencyTest {

    @Container
    static MySQLContainer<?> mysql = UnifiedAnalysisTestSupport.newMySqlContainer();

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        UnifiedAnalysisTestSupport.registerMySqlProperties(registry, mysql);
    }

    private static final LocalDate BIRTH_DATE = LocalDate.of(1988, 7, 1);
    private static final LocalTime BIRTH_TIME = LocalTime.of(6, 45);
    private static final int THREAD_COUNT = 8;

    @MockitoBean private SajuDataService sajuDataService;

    @Autowired private AnalysisService analysisService;
    @Autowired private SajuRepository sajuRepository;
    @Autowired private ManseRepository manseRepository;
    @Autowired private UserProfileRepository userProfileRepository;
    @Autowired private UserRepository userRepository;

    private User owner;
    private UserProfile profile;

    @BeforeEach
    void setUp() {
        sajuRepository.deleteAllInBatch();
        manseRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        userProfileRepository.deleteAllInBatch();

        owner = userRepository.save(UnifiedAnalysisTestSupport.newUser("manse-concurrency@test.com"));
        // 프로필은 미리 만들어 만세력 생성 경합만 남긴다
        profile = userProfileRepository.save(UnifiedAnalysisTestSupport.newProfile(BIRTH_DATE, BIRTH_TIME));
        given(sajuDataService.fetchRawSajuFromFastAPI(any(), any()))
                .willReturn(UnifiedAnalysisTestSupport.manseDataJson());
    }

    @Test
    @DisplayName("같은 프로필의 동시 최초 분석 → 만세력은 1건, 진 요청은 유일 제약 위반을 그대로 전파")
    void concurrentFirstManse_keepsExactlyOne() throws InterruptedException {
        // When
        ConcurrencyTestSupport.Outcome<Saju> outcome = ConcurrencyTestSupport.runConcurrently(
                THREAD_COUNT,
                () -> analysisService.analyze(AnalysisType.SAJU,
                        new CareerTimingRequest(BIRTH_DATE, BIRTH_TIME), owner.getId()));

        // Then
        assertThat(manseRepository.count()).isEqualTo(1);
        assertThat(manseRepository.findByUserProfile(profile)).isPresent();
        assertThat(outcome.successes()).isNotEmpty();
        assertThat(outcome.failures()).allMatch(DataIntegrityViolationException.class::isInstance);
        assertThat(sajuRepository.count()).isEqualTo(outcome.successes().size());
        assertThat(outcome.successes())
                .allMatch(saju -> saju.getManse().getId().equals(
                        manseRepository.findByUserProfile(profile).orElseThrow().getId()));
        verify(sajuDataService, atLeastOnce()).fetchRawSajuFromFastAPI(BIRTH_DATE, BIRTH_TIME);
    }
}
