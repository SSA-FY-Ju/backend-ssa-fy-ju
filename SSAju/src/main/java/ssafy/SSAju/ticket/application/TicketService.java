package ssafy.SSAju.ticket.application;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ssafy.SSAju.ticket.application.provided.TicketCreateUseCase;
import ssafy.SSAju.ticket.application.required.TicketRepository;
import ssafy.SSAju.ticket.domain.Ticket;

@Service
@RequiredArgsConstructor
class TicketService implements TicketCreateUseCase {

    private final TicketRepository ticketRepository;

    @Override
    @Transactional
    public void createTicket(UUID userId) {
        ticketRepository.save(Ticket.from(userId));
    }
}
