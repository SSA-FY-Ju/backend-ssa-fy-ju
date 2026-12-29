package ssafy.SSAju.auth.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import ssafy.SSAju.shared.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements ErrorCode {
    REQUIRED_VALUE_MISSING(HttpStatus.BAD_REQUEST, "소셜 계정 연결에 필요한 정보가 없습니다."),
    TEMP_USER_NOT_FOUND(HttpStatus.UNAUTHORIZED, "가입할 수 있는 시간이 지났습니다. 다시 로그인해 주세요."),
    ALREADY_REGISTERED(HttpStatus.CONFLICT, "이미 가입한 계정입니다. 다시 로그인해 주세요."),
    REFRESH_TOKEN_NOT_FOUND(HttpStatus.UNAUTHORIZED, "로그인이 만료됐습니다. 다시 로그인해 주세요.");

    private final HttpStatus status;
    private final String message;
}
