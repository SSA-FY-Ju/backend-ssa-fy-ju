package ssafy.SSAju.user.application.required;

import java.util.UUID;
import org.springframework.data.repository.Repository;
import ssafy.SSAju.user.domain.User;

public interface UserRepository extends Repository<User, UUID> {

    User save(User user);
}
