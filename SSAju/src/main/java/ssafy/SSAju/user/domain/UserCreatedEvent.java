package ssafy.SSAju.user.domain;

import java.util.UUID;
import org.springframework.modulith.NamedInterface;
import ssafy.SSAju.shared.DomainEvent;

@NamedInterface("event")
public record UserCreatedEvent(UUID userId) implements DomainEvent {}
