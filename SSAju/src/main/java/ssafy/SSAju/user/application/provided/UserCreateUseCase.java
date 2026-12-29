package ssafy.SSAju.user.application.provided;

public interface UserCreateUseCase {

    Long createUser(String name, boolean termsAgreed, boolean privacyAgreed);
}
