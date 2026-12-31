package ssafy.SSAju.ticket.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ssafy.SSAju.shared.BusinessException;

@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class TicketQuantity {

    @Column(name = "quantity")
    private int value;

    public static TicketQuantity from(int value) {
        if (value < 0) {
            throw new BusinessException(TicketErrorCode.INVALID_QUANTITY);
        }
        return new TicketQuantity(value);
    }
}
