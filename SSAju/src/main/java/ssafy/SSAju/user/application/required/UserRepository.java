package ssafy.SSAju.user.application.required;

import org.springframework.data.repository.Repository;
import ssafy.SSAju.user.domain.User;

public interface UserRepository extends Repository<User, Long> {

    User save(User user);
}
