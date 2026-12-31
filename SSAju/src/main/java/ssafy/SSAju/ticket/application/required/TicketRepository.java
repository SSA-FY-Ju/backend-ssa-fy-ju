package ssafy.SSAju.ticket.application.required;

import java.util.UUID;
import org.springframework.data.repository.Repository;
import ssafy.SSAju.ticket.domain.Ticket;

public interface TicketRepository extends Repository<Ticket, UUID> {

    Ticket save(Ticket ticket);
}
