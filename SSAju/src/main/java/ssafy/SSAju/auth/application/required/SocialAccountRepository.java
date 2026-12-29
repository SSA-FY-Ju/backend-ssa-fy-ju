package ssafy.SSAju.auth.application.required;

import org.springframework.data.repository.Repository;
import ssafy.SSAju.auth.domain.SocialAccount;

public interface SocialAccountRepository extends Repository<SocialAccount, Long> {

    SocialAccount save(SocialAccount socialAccount);
}
