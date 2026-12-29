package ssafy.SSAju.auth.application.provided;

public interface AuthTokenDeleteUseCase {

    void deleteToken(String refreshToken);
}
