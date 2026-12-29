package ssafy.SSAju.auth.application.required;

import java.util.Optional;

public interface RefreshTokenStore {

    String save(Long userId);

    Optional<Long> take(String token);

    void delete(String token);
}
