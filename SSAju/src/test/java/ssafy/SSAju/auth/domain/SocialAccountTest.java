package ssafy.SSAju.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ssafy.SSAju.shared.BusinessException;

class SocialAccountTest {

    private static final UUID USER_ID = UUID.fromString("01980000-0000-7000-8000-000000000001");

    @Test
    void 회원에_소셜_계정을_연결한다() {
        SocialAccount account = SocialAccount.of(USER_ID, SocialProvider.KAKAO, "12345");

        assertThat(account.getUserId()).isEqualTo(USER_ID);
        assertThat(account.getProvider()).isEqualTo(SocialProvider.KAKAO);
        assertThat(account.getProviderId()).isEqualTo("12345");
    }

    @ParameterizedTest
    @MethodSource("필수_정보가_하나씩_빠진_경우")
    void 필수_정보가_없으면_연결할_수_없다(UUID userId, SocialProvider provider, String providerId) {
        assertThatThrownBy(() -> SocialAccount.of(userId, provider, providerId))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.REQUIRED_VALUE_MISSING);
    }

    private static Stream<Arguments> 필수_정보가_하나씩_빠진_경우() {
        return Stream.of(
                arguments(null, SocialProvider.KAKAO, "12345"),
                arguments(USER_ID, null, "12345"),
                arguments(USER_ID, SocialProvider.KAKAO, null));
    }
}
