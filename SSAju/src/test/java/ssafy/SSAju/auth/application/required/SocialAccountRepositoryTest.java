package ssafy.SSAju.auth.application.required;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import ssafy.SSAju.auth.domain.SocialAccount;
import ssafy.SSAju.auth.domain.SocialProvider;
import ssafy.SSAju.user.domain.User;
import ssafy.SSAju.user.domain.UserAgreement;

@Testcontainers
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class SocialAccountRepositoryTest {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    @Autowired
    private SocialAccountReader socialAccountReader;

    @Autowired
    private SocialAccountRepository socialAccountRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 카카오_회원_번호로_연결된_회원을_찾는다() {
        UUID userId = saveUser();
        socialAccountRepository.saveAndFlush(SocialAccount.of(userId, SocialProvider.KAKAO, "12345"));
        entityManager.clear();

        SocialAccount found = socialAccountReader
                .findByProviderAndProviderId(SocialProvider.KAKAO, "12345")
                .orElseThrow();

        assertThat(found.getUserId()).isEqualTo(userId);
        assertThat(found.isNew()).isFalse();
    }

    @Test
    void 연결되지_않은_회원_번호로는_찾을_수_없다() {
        assertThat(socialAccountReader.findByProviderAndProviderId(SocialProvider.KAKAO, "99999"))
                .isEmpty();
    }

    @Test
    void 같은_카카오_계정을_두_회원에_연결할_수_없다() {
        socialAccountRepository.saveAndFlush(SocialAccount.of(saveUser(), SocialProvider.KAKAO, "12345"));
        SocialAccount duplicated = SocialAccount.of(saveUser(), SocialProvider.KAKAO, "12345");

        assertThatThrownBy(() -> socialAccountRepository.saveAndFlush(duplicated))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID saveUser() {
        User user = User.of("춘식이", UserAgreement.of(true, true));
        entityManager.persist(user);
        return user.getId();
    }
}
