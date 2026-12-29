package ssafy.SSAju.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BaseEntityTest {

    @Test
    void 저장하기_전에_시간_순서로_커지는_id를_가진다() {
        TestEntity first = new TestEntity();
        TestEntity second = new TestEntity();

        assertThat(first.getId().version()).isEqualTo(7);
        assertThat(first.getId().toString()).isLessThan(second.getId().toString());
        assertThat(first.isNew()).isTrue();
    }

    private static class TestEntity extends BaseEntity {}
}
