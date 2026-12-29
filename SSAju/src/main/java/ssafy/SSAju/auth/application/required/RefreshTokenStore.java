package ssafy.SSAju.auth.application.required;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenStore {

    String save(UUID userId);

    Optional<UUID> take(String token);

    void delete(String token);
}
