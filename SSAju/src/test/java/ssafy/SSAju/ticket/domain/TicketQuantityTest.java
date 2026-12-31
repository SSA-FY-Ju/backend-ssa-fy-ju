package ssafy.SSAju.ticket.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import ssafy.SSAju.shared.BusinessException;

class TicketQuantityTest {

    @Test
    void 티켓은_0장일_수_있다() {
        assertThat(TicketQuantity.from(0).getValue()).isZero();
    }

    @Test
    void 티켓은_0장보다_적을_수_없다() {
        assertThatThrownBy(() -> TicketQuantity.from(-1))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", TicketErrorCode.INVALID_QUANTITY);
    }
}
