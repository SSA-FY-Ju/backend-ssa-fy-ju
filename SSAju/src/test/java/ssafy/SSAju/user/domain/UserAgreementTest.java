package ssafy.SSAju.user.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import ssafy.SSAju.shared.BusinessException;

class UserAgreementTest {

    @Test
    void 약관과_개인정보에_모두_동의하면_동의한_시각이_기록된다() {
        LocalDateTime before = LocalDateTime.now();

        UserAgreement agreement = UserAgreement.of(true, true);

        assertThat(agreement.getTermsAgreedAt()).isBetween(before, LocalDateTime.now());
        assertThat(agreement.getPrivacyAgreedAt()).isEqualTo(agreement.getTermsAgreedAt());
    }

    @Test
    void 이용약관에_동의하지_않으면_만들_수_없다() {
        assertThatThrownBy(() -> UserAgreement.of(false, true))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", UserErrorCode.AGREEMENT_REQUIRED);
    }

    @Test
    void 개인정보_처리방침에_동의하지_않으면_만들_수_없다() {
        assertThatThrownBy(() -> UserAgreement.of(true, false))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", UserErrorCode.AGREEMENT_REQUIRED);
    }
}
