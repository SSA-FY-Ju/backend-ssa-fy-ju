package ssafy.SSAju.user.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import ssafy.SSAju.shared.BusinessException;

class UserTest {

    private static final UserAgreement AGREEMENT = UserAgreement.of(true, true);

    @Test
    void 가입한_회원은_일반_권한을_가진다() {
        User user = User.of("춘식이", AGREEMENT);

        assertThat(user.getRole()).isEqualTo(UserRole.USER);
    }

    @Test
    void 이름이_없으면_가입할_수_없다() {
        assertThatThrownBy(() -> User.of(null, AGREEMENT))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", UserErrorCode.REQUIRED_VALUE_MISSING);
    }

    @Test
    void 약관_동의가_없으면_가입할_수_없다() {
        assertThatThrownBy(() -> User.of("춘식이", null))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", UserErrorCode.REQUIRED_VALUE_MISSING);
    }
}
