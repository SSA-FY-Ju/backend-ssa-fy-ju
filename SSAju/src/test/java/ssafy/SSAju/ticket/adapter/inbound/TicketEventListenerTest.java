package ssafy.SSAju.ticket.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;

import java.nio.ByteBuffer;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import ssafy.SSAju.ticket.application.required.TicketRepository;
import ssafy.SSAju.user.application.provided.UserCreateUseCase;

@Testcontainers
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class TicketEventListenerTest {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    @Autowired
    private UserCreateUseCase userCreateUseCase;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private TicketRepository ticketRepository;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM ticket");
        jdbcTemplate.update("DELETE FROM users");
    }

    @Test
    void 회원이_가입하면_티켓을_한_장_받는다() {
        UUID userId = userCreateUseCase.createUser("춘식이", true, true);

        assertThat(jdbcTemplate.queryForList(
                        "SELECT quantity FROM ticket WHERE user_id = ?", Integer.class, toBytes(userId)))
                .containsExactly(1);
    }

    @Test
    void 티켓을_지급하지_못하면_회원도_저장되지_않는다() {
        willThrow(new IllegalStateException("티켓 저장 실패")).given(ticketRepository).save(any());

        assertThatThrownBy(() -> userCreateUseCase.createUser("춘식이", true, true))
                .isInstanceOf(IllegalStateException.class);

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Long.class))
                .isZero();
    }

    private static byte[] toBytes(UUID id) {
        return ByteBuffer.allocate(16)
                .putLong(id.getMostSignificantBits())
                .putLong(id.getLeastSignificantBits())
                .array();
    }
}
