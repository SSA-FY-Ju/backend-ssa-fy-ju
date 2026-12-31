package ssafy.SSAju.ticket.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import ssafy.SSAju.shared.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum TicketErrorCode implements ErrorCode {
    REQUIRED_VALUE_MISSING(HttpStatus.BAD_REQUEST, "티켓 지급에 필요한 정보가 없습니다."),
    INVALID_QUANTITY(HttpStatus.BAD_REQUEST, "티켓은 0장보다 적을 수 없습니다.");

    private final HttpStatus status;
    private final String message;
}
