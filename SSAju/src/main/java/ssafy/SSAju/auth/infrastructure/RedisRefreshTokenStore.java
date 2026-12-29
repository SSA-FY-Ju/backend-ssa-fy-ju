package ssafy.SSAju.auth.infrastructure;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import ssafy.SSAju.auth.application.required.RefreshTokenStore;

@Component
class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final String KEY_PREFIX = "refresh-token:";

    private final StringRedisTemplate redisTemplate;
    private final Duration expiration;

    RedisRefreshTokenStore(
            StringRedisTemplate redisTemplate, @Value("${jwt.refresh-token-expiration}") Duration expiration) {
        this.redisTemplate = redisTemplate;
        this.expiration = expiration;
    }

    @Override
    public String save(UUID userId) {
        String token = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(KEY_PREFIX + token, userId.toString(), expiration);
        return token;
    }

    @Override
    public Optional<UUID> take(String token) {
        return Optional.ofNullable(redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + token))
                .map(UUID::fromString);
    }

    @Override
    public void delete(String token) {
        redisTemplate.delete(KEY_PREFIX + token);
    }
}
