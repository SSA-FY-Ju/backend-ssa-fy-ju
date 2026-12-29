package ssafy.SSAju.auth.application.required;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import ssafy.SSAju.auth.domain.SocialAccount;
import ssafy.SSAju.auth.domain.SocialProvider;

public interface SocialAccountReader extends Repository<SocialAccount, UUID> {

    Optional<SocialAccount> findByProviderAndProviderId(SocialProvider provider, String providerId);
}
