package ssafy.SSAju.user.domain;

import jakarta.persistence.Embeddable;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ssafy.SSAju.shared.BusinessException;

@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class UserAgreement {

    private LocalDateTime termsAgreedAt;

    private LocalDateTime privacyAgreedAt;

    public static UserAgreement of(boolean termsAgreed, boolean privacyAgreed) {
        if (!termsAgreed || !privacyAgreed) {
            throw new BusinessException(UserErrorCode.AGREEMENT_REQUIRED);
        }
        LocalDateTime agreedAt = LocalDateTime.now();
        return new UserAgreement(agreedAt, agreedAt);
    }
}
