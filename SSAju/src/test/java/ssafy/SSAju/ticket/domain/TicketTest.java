package ssafy.SSAju.ticket.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import ssafy.SSAju.shared.BusinessException;

class TicketTest {

    @Test
    void 처음_만든_티켓은_한_장이다() {
        UUID userId = UUID.randomUUID();

        Ticket ticket = Ticket.from(userId);

        assertThat(ticket.getUserId()).isEqualTo(userId);
        assertThat(ticket.getQuantity()).isEqualTo(TicketQuantity.from(1));
    }

    @Test
    void 회원이_없으면_티켓을_만들_수_없다() {
        assertThatThrownBy(() -> Ticket.from(null))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", TicketErrorCode.REQUIRED_VALUE_MISSING);
    }
}
