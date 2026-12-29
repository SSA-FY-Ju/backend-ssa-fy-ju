package ssafy.SSAju.auth.application.required;

import java.util.UUID;
import ssafy.SSAju.auth.domain.TempUser;

public interface UserGateway {

    UUID createUser(TempUser tempUser, boolean termsAgreed, boolean privacyAgreed);
}
