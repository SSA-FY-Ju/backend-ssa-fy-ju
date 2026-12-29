package ssafy.SSAju.auth.application.required;

public interface AccessTokenGenerator {

    String generate(Long userId);
}
