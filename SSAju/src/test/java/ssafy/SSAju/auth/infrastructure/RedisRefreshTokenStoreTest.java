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
import ssafy.SSAju.auth.application.required.RefreshTokenStore;

@Testcontainers
@SpringBootTest
class RedisRefreshTokenStoreTest {

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Autowired
    private RefreshTokenStore refreshTokenStore;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void 저장한_리프레시_토큰은_한_번만_꺼낼_수_있다() {
        String token = refreshTokenStore.save(1L);

        assertThat(refreshTokenStore.take(token)).contains(1L);
        assertThat(refreshTokenStore.take(token)).isEmpty();
    }

    @Test
    void 지운_리프레시_토큰은_꺼낼_수_없다() {
        String token = refreshTokenStore.save(1L);

        refreshTokenStore.delete(token);

        assertThat(refreshTokenStore.take(token)).isEmpty();
    }

    @Test
    void 리프레시_토큰은_7일_뒤에_만료된다() {
        String token = refreshTokenStore.save(1L);

        assertThat(redisTemplate.getExpire("refresh-token:" + token))
                .isBetween(
                        Duration.ofDays(7).minusSeconds(30).toSeconds(),
                        Duration.ofDays(7).toSeconds());
    }
}
