package ssafy.SSAju.auth.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ssafy.SSAju.auth.application.required.SocialAccountReader;
import ssafy.SSAju.auth.application.required.SocialAccountRepository;
import ssafy.SSAju.auth.domain.AuthErrorCode;
import ssafy.SSAju.auth.domain.SocialAccount;
import ssafy.SSAju.auth.domain.TempUser;
import ssafy.SSAju.shared.BusinessException;

@Service
@RequiredArgsConstructor
class AuthService {

    private final SocialAccountReader socialAccountReader;
    private final SocialAccountRepository socialAccountRepository;

    @Transactional
    public void createSocialAccount(Long userId, TempUser tempUser) {
        if (socialAccountReader
                .findByProviderAndProviderId(tempUser.provider(), tempUser.providerId())
                .isPresent()) {
            throw new BusinessException(AuthErrorCode.ALREADY_REGISTERED);
        }
        socialAccountRepository.save(SocialAccount.of(userId, tempUser.provider(), tempUser.providerId()));
    }
}
