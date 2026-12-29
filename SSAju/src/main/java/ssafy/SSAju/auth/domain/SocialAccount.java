package ssafy.SSAju.auth.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import ssafy.SSAju.shared.AggregateRoot;
import ssafy.SSAju.shared.BusinessException;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SocialAccount extends AggregateRoot {

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private SocialProvider provider;

    private String providerId;

    @CreationTimestamp
    private LocalDateTime createdAt;

    public static SocialAccount of(UUID userId, SocialProvider provider, String providerId) {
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
