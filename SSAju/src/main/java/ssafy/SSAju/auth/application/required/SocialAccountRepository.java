package ssafy.SSAju.auth.application.required;

import java.util.UUID;
import org.springframework.data.repository.Repository;
import ssafy.SSAju.auth.domain.SocialAccount;

public interface SocialAccountRepository extends Repository<SocialAccount, UUID> {

    SocialAccount saveAndFlush(SocialAccount socialAccount);
}
