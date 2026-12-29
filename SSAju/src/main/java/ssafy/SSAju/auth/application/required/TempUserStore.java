package ssafy.SSAju.auth.application.required;

import java.util.Optional;
import ssafy.SSAju.auth.domain.TempUser;

public interface TempUserStore {

    String save(TempUser tempUser);

    Optional<TempUser> take(String token);
}
