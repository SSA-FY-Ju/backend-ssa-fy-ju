package ssafy.SSAju.ticket.adapter.inbound;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ssafy.SSAju.ticket.application.provided.TicketCreateUseCase;
import ssafy.SSAju.user.domain.UserCreatedEvent;

@Component
@RequiredArgsConstructor
class TicketEventListener {

    private final TicketCreateUseCase ticketCreateUseCase;

    @EventListener
    void on(UserCreatedEvent event) {
        ticketCreateUseCase.createTicket(event.userId());
    }
}
