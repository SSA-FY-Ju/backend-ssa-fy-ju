package ssafy.SSAju.auth.application.required;

import java.util.UUID;

public interface AccessTokenGenerator {

    String generate(UUID userId);
}
