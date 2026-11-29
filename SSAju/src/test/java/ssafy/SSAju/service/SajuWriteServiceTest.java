package ssafy.SSAju.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.entity.UserProfile;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.strategy.AnalysisOutcome;
import ssafy.SSAju.entity.User;
import ssafy.SSAju.exception.InvalidSajuDataException;
import ssafy.SSAju.integration.UnifiedAnalysisTestSupport;
import ssafy.SSAju.repository.ManseRepository;
import ssafy.SSAju.repository.SajuRepository;
import ssafy.SSAju.repository.UserProfileRepository;
import ssafy.SSAju.repository.UserRepository;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest
@DisplayName("SajuWriteService 결과 저장 테스트 (MySQL)")
class SajuWriteServiceTest {

    @Container
    static MySQLContainer<?> mysql = UnifiedAnalysisTestSupport.newMySqlContainer();

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        UnifiedAnalysisTestSupport.registerMySqlProperties(registry, mysql);
    }

    private static final AnalysisOutcome OUTCOME = new AnalysisOutcome(
            "{\"birthDate\": \"1995-03-20\", \"birthTime\": \"09:15\", \"year\": 2026, \"month\": 11}",
            UnifiedAnalysisTestSupport.readFixture(UnifiedAnalysisTestSupport.SAJU_RESULT_FIXTURE));

    @Autowired private SajuWriteService sajuWriteService;
    @Autowired private SajuRepository sajuRepository;
    @Autowired private ManseRepository manseRepository;
    @Autowired private UserProfileRepository userProfileRepository;
    @Autowired private UserRepository userRepository;

    private User owner;
    private UserProfile profile;
    private Manse manse;

    @BeforeEach
    void setUp() {
        sajuRepository.deleteAllInBatch();
        manseRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        userProfileRepository.deleteAllInBatch();

        owner = userRepository.save(UnifiedAnalysisTestSupport.newUser("saju-write@test.com"));
        profile = userProfileRepository.save(
                UnifiedAnalysisTestSupport.newProfile(LocalDate.of(1995, 3, 20), LocalTime.of(9, 15)));
        manse = manseRepository.save(Manse.builder()
                .userProfile(profile)
                .dataJson(UnifiedAnalysisTestSupport.manseDataJson())
                .build());
    }

    @Test
    @DisplayName("같은 입력을 두 번 저장하면 서로 다른 숫자 ID 행 두 개가 남는다")
    void shouldInsertNewRowEveryTime_WhenSameInputSaved() {
        // When
        Saju first = sajuWriteService.save(owner.getId(), AnalysisType.SAJU, manse, OUTCOME);
        Saju second = sajuWriteService.save(owner.getId(), AnalysisType.SAJU, manse, OUTCOME);

        // Then
        assertThat(first.getId()).isNotNull();
        assertThat(second.getId()).isNotNull().isNotEqualTo(first.getId());
        assertThat(sajuRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("저장된 결과는 직접 소유자·유형·실제 사용한 만세력을 가리키고 프로필은 만세력을 경유한다")
    void shouldStoreOwnerTypeAndManse() {
        // When
        Long id = sajuWriteService.save(
                owner.getId(), AnalysisType.CAREER_CONSULTATION, manse, OUTCOME).getId();

        // Then
        Saju saved = sajuRepository.findByIdAndUserId(id, owner.getId()).orElseThrow();
        assertThat(saved.getAnalysisType()).isEqualTo(AnalysisType.CAREER_CONSULTATION);
        assertThat(saved.getManse().getId()).isEqualTo(manse.getId());
        assertThat(manseRepository.findByUserProfile(profile)).map(Manse::getId).contains(manse.getId());
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("결과 JSON이 비어 있으면 저장하지 않고 InvalidSajuDataException을 던진다")
    void shouldRejectAndLeaveNoRow_WhenResultMissing() {
        // Given
        AnalysisOutcome incomplete = new AnalysisOutcome(OUTCOME.inputJson(), " ");

        // When & Then
        assertThatThrownBy(() -> sajuWriteService.save(owner.getId(), AnalysisType.SAJU, manse, incomplete))
                .isInstanceOf(InvalidSajuDataException.class);
        assertThat(sajuRepository.count()).isZero();
    }
}
