package ssafy.SSAju.auth.application;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ssafy.SSAju.auth.application.required.SocialAccountRepository;
import ssafy.SSAju.auth.domain.AuthErrorCode;
import ssafy.SSAju.auth.domain.SocialAccount;
import ssafy.SSAju.auth.domain.TempUser;
import ssafy.SSAju.shared.BusinessException;

@Service
@RequiredArgsConstructor
class AuthService {

    private final SocialAccountRepository socialAccountRepository;

    @Transactional
    public void createSocialAccount(UUID userId, TempUser tempUser) {
        try {
            socialAccountRepository.saveAndFlush(SocialAccount.of(userId, tempUser.provider(), tempUser.providerId()));
        } catch (DataIntegrityViolationException exception) {
            throw new BusinessException(AuthErrorCode.ALREADY_REGISTERED);
        }
    }
}
