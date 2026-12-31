package ssafy.SSAju.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DomainEventPublisherTest {

    private final List<Object> published = new ArrayList<>();
    private final DomainEventPublisher domainEventPublisher = new DomainEventPublisher(published::add);

    @Test
    void 모아_둔_이벤트를_담은_순서대로_모두_발행한다() {
        TestRoot root = new TestRoot();
        root.registerEvent(new TestEvent("첫 번째"));
        root.registerEvent(new TestEvent("두 번째"));

        domainEventPublisher.publish(root);

        assertThat(published).containsExactly(new TestEvent("첫 번째"), new TestEvent("두 번째"));
    }

    @Test
    void 이미_발행한_이벤트는_다시_발행하지_않는다() {
        TestRoot root = new TestRoot();
        root.registerEvent(new TestEvent("이벤트"));

        domainEventPublisher.publish(root);
        domainEventPublisher.publish(root);

        assertThat(published).containsExactly(new TestEvent("이벤트"));
    }

    private static class TestRoot extends AggregateRoot {}

    private record TestEvent(String name) implements DomainEvent {}
}
