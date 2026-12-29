package ssafy.SSAju.auth.domain;

public record TempUser(SocialProvider provider, String providerId, String nickname) {}
