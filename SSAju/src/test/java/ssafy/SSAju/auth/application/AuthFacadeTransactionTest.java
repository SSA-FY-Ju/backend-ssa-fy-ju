package ssafy.SSAju.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import ssafy.SSAju.auth.application.provided.AuthCreateUseCase.AuthCreateCommand;
import ssafy.SSAju.auth.application.required.TempUserStore;
import ssafy.SSAju.auth.domain.AuthErrorCode;
import ssafy.SSAju.auth.domain.SocialProvider;
import ssafy.SSAju.auth.domain.TempUser;
import ssafy.SSAju.shared.BusinessException;

@Testcontainers
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class AuthFacadeTransactionTest {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    @Autowired
    private AuthFacade authFacade;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private TempUserStore tempUserStore;

    @Test
    void 이미_가입한_카카오_계정이면_새_회원도_남지_않는다() {
        given(tempUserStore.take("temp-token"))
                .willReturn(Optional.of(new TempUser(SocialProvider.KAKAO, "3141592", "춘식이")));
        AuthCreateCommand command = new AuthCreateCommand("temp-token", true, true);
        authFacade.createAuth(command);

        assertThatThrownBy(() -> authFacade.createAuth(command))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.ALREADY_REGISTERED);

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Long.class))
                .isEqualTo(1L);
    }
}
