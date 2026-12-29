package ssafy.SSAju.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtAccessTokenGeneratorTest {

    private static final SecretKey SECRET_KEY = new SecretKeySpec(new byte[32], "HmacSHA256");

    @Test
    void 회원_번호와_설정한_만료_시간을_담는다() {
        JwtAccessTokenGenerator generator = new JwtAccessTokenGenerator(
                NimbusJwtEncoder.withSecretKey(SECRET_KEY).build(), Duration.ofMinutes(5));

        Jwt jwt = NimbusJwtDecoder.withSecretKey(SECRET_KEY).build().decode(generator.generate(1L));

        assertThat(jwt.getSubject()).isEqualTo("1");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(5));
    }
}
