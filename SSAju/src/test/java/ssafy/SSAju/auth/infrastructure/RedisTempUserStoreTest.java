package ssafy.SSAju.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ssafy.SSAju.auth.application.required.TempUserStore;
import ssafy.SSAju.auth.domain.SocialProvider;
import ssafy.SSAju.auth.domain.TempUser;

@Testcontainers
@SpringBootTest
class RedisTempUserStoreTest {

    private static final TempUser TEMP_USER = new TempUser(SocialProvider.KAKAO, "12345", "춘식이");

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Autowired
    private TempUserStore tempUserStore;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void 저장한_임시_유저는_한_번만_꺼낼_수_있다() {
        String token = tempUserStore.save(TEMP_USER);

        assertThat(tempUserStore.take(token)).contains(TEMP_USER);
        assertThat(tempUserStore.take(token)).isEmpty();
    }

    @Test
    void 모르는_토큰으로는_꺼낼_수_없다() {
        assertThat(tempUserStore.take("unknown")).isEmpty();
    }

    @Test
    void 임시_유저는_10분_뒤에_만료된다() {
        String token = tempUserStore.save(TEMP_USER);

        assertThat(redisTemplate.getExpire("temp-user:" + token))
                .isBetween(
                        Duration.ofMinutes(10).minusSeconds(30).toSeconds(),
                        Duration.ofMinutes(10).toSeconds());
    }
}
