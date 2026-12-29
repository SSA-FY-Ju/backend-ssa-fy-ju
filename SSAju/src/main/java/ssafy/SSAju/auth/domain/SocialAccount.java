package ssafy.SSAju.auth.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import ssafy.SSAju.shared.BusinessException;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SocialAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @Enumerated(EnumType.STRING)
    private SocialProvider provider;

    private String providerId;

    @CreationTimestamp
    private LocalDateTime createdAt;

    public static SocialAccount of(Long userId, SocialProvider provider, String providerId) {
        if (userId == null || provider == null || providerId == null) {
            throw new BusinessException(AuthErrorCode.REQUIRED_VALUE_MISSING);
        }
        SocialAccount account = new SocialAccount();
        account.userId = userId;
        account.provider = provider;
        account.providerId = providerId;
        return account;
    }
}
