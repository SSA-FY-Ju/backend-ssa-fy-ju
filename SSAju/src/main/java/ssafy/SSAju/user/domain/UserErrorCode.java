package ssafy.SSAju.user.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import ssafy.SSAju.shared.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum UserErrorCode implements ErrorCode {
    REQUIRED_VALUE_MISSING(HttpStatus.BAD_REQUEST, "회원 가입에 필요한 정보가 없습니다."),
    AGREEMENT_REQUIRED(HttpStatus.BAD_REQUEST, "이용약관과 개인정보 처리방침에 모두 동의해야 합니다.");

    private final HttpStatus status;
    private final String message;
}
