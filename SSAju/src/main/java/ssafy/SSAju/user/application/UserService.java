package ssafy.SSAju.user.application;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ssafy.SSAju.user.application.provided.UserCreateUseCase;
import ssafy.SSAju.user.application.required.UserRepository;
import ssafy.SSAju.user.domain.User;
import ssafy.SSAju.user.domain.UserAgreement;

@Service
@RequiredArgsConstructor
class UserService implements UserCreateUseCase {

    private final UserRepository userRepository;

    @Override
    @Transactional
    public UUID createUser(String name, boolean termsAgreed, boolean privacyAgreed) {
        User user = User.of(name, UserAgreement.of(termsAgreed, privacyAgreed));
        return userRepository.save(user).getId();
    }
}
