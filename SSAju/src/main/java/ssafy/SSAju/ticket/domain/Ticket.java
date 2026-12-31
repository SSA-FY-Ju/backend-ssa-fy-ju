package ssafy.SSAju.ticket.domain;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import ssafy.SSAju.shared.AggregateRoot;
import ssafy.SSAju.shared.BusinessException;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ticket extends AggregateRoot {

    private static final int INITIAL_QUANTITY = 1;

    private UUID userId;

    @Embedded
    private TicketQuantity quantity;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public static Ticket from(UUID userId) {
        if (userId == null) {
            throw new BusinessException(TicketErrorCode.REQUIRED_VALUE_MISSING);
        }
        Ticket ticket = new Ticket();
        ticket.userId = userId;
        ticket.quantity = TicketQuantity.from(INITIAL_QUANTITY);
        return ticket;
    }
}
