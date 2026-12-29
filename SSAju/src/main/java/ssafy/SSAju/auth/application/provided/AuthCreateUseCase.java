package ssafy.SSAju.auth.application.provided;

public interface AuthCreateUseCase {

    Long createAuth(AuthCreateCommand command);

    record AuthCreateCommand(String token, boolean termsAgreed, boolean privacyAgreed) {}
}
