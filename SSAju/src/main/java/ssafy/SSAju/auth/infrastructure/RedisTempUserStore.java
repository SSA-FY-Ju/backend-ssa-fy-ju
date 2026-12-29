package ssafy.SSAju.auth.infrastructure;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import ssafy.SSAju.auth.application.required.TempUserStore;
import ssafy.SSAju.auth.domain.TempUser;
import tools.jackson.databind.json.JsonMapper;

@Component
class RedisTempUserStore implements TempUserStore {

    private static final String KEY_PREFIX = "temp-user:";

    private final StringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper;
    private final Duration expiration;

    RedisTempUserStore(
            StringRedisTemplate redisTemplate,
            JsonMapper jsonMapper,
            @Value("${auth.temp-user-expiration}") Duration expiration) {
        this.redisTemplate = redisTemplate;
        this.jsonMapper = jsonMapper;
        this.expiration = expiration;
    }

    @Override
    public String save(TempUser tempUser) {
        String token = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(KEY_PREFIX + token, jsonMapper.writeValueAsString(tempUser), expiration);
        return token;
    }

    @Override
    public Optional<TempUser> take(String token) {
        String json = redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + token);
        if (json == null) {
            return Optional.empty();
        }
        TempUser tempUser = jsonMapper.readValue(json, TempUser.class);
        return Optional.of(tempUser);
    }
}
