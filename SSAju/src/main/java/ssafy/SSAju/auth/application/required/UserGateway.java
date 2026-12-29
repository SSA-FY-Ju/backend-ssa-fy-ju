package ssafy.SSAju.auth.application.required;

import ssafy.SSAju.auth.domain.TempUser;

public interface UserGateway {

    Long createUser(TempUser tempUser, boolean termsAgreed, boolean privacyAgreed);
}
