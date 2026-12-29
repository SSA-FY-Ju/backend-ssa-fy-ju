package ssafy.SSAju.shared;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DomainEventPublisher {

    private final ApplicationEventPublisher applicationEventPublisher;

    public void publish(AggregateRoot aggregateRoot) {
        aggregateRoot.pullEvents().forEach(applicationEventPublisher::publishEvent);
    }
}
