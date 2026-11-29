package ssafy.SSAju.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import ssafy.SSAju.career.enums.ErrorMessageConstants;
import ssafy.SSAju.career.validator.RequestValidator;
import ssafy.SSAju.dto.external.FastApiRequest;
import ssafy.SSAju.dto.external.FastAPIResponse;
import ssafy.SSAju.exception.ExternalApiException;
import ssafy.SSAju.exception.FastAPITimeoutException;
import ssafy.SSAju.exception.InvalidSajuDataException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
public class SajuDataService {

    @Qualifier("fastApiRestClient")
    private final RestClient fastApiRestClient;
    private final RequestValidator requestValidator;

    private static final String CALCULATE_URI = "/api/saju/calculate";

    /**
     * FastAPI에서 사주 데이터를 조회합니다.
     *
     * 재시도 정책 (Spring Retry):
     * - ResourceAccessException: 네트워크 오류/타임아웃 → 재시도
     * - HttpServerErrorException: 5xx 서버 오류 → 재시도
     * - 4xx 클라이언트 오류: InvalidSajuDataException으로 변환 → 재시도 안 함
     */
    @Retryable(
            retryFor = {ResourceAccessException.class, HttpServerErrorException.class},
            maxAttempts = 3,
            backoff = @Backoff(delay = 1000, multiplier = 2.0)
    )
    public FastAPIResponse fetchSajuFromFastAPI(LocalDate birthDate, LocalTime birthTime) {
        return callFastApi(birthDate, birthTime,
                response -> response.toEntity(FastAPIResponse.class).getBody());
    }

    /**
     * FastAPI 응답 본문을 해석하지 않고 원문 문자열 그대로 돌려줍니다. 만세력 최초 저장에 사용하며
     * 호출자가 한 번 파싱·검증한 뒤 이 원문을 그대로 저장합니다. 재시도 정책은
     * {@link #fetchSajuFromFastAPI}와 같습니다.
     */
    @Retryable(
            retryFor = {ResourceAccessException.class, HttpServerErrorException.class},
            maxAttempts = 3,
            backoff = @Backoff(delay = 1000, multiplier = 2.0)
    )
    public String fetchRawSajuFromFastAPI(LocalDate birthDate, LocalTime birthTime) {
        return callFastApi(birthDate, birthTime, response -> response.body(String.class));
    }

    private <T> T callFastApi(LocalDate birthDate, LocalTime birthTime,
                              Function<RestClient.ResponseSpec, T> bodyReader) {
        requestValidator.validateBirthInfo(birthDate, birthTime);
        try {
            return bodyReader.apply(fastApiRestClient
                    .post()
                    .uri(CALCULATE_URI)
                    .body(new FastApiRequest(birthDate, birthTime))
                    .retrieve());
        } catch (ResourceAccessException e) {
            // 네트워크/타임아웃 → @Retryable 재시도 대상
            log.warn("FastAPI 네트워크 오류 발생, 재시도 예정");
            throw e;
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                // 4xx: 입력 오류 → 재시도 안 함
                throw new InvalidSajuDataException(
                        ErrorMessageConstants.FASTAPI_CALL_FAILED.getMessage(), e);
            }
            // 5xx: 서버 오류 → @Retryable 재시도 대상 (원본 예외 유지)
            log.warn("FastAPI 서버 오류 발생, 재시도 예정");
            throw e;
        }
    }

    // @Recover는 반환 타입이 같은 메서드에만 연결되므로 두 조회 메서드에 각각 둔다.

    @Recover
    public FastAPIResponse recoverFromTimeout(ResourceAccessException ex,
                                              LocalDate birthDate, LocalTime birthTime) {
        throw timeoutFailure(ex);
    }

    @Recover
    public FastAPIResponse recoverFromServerError(HttpServerErrorException ex,
                                                   LocalDate birthDate, LocalTime birthTime) {
        throw serverFailure(ex);
    }

    @Recover
    public FastAPIResponse recoverFromOtherError(RuntimeException ex,
                                                  LocalDate birthDate, LocalTime birthTime) {
        throw otherFailure(ex);
    }

    @Recover
    public String recoverRawFromTimeout(ResourceAccessException ex,
                                        LocalDate birthDate, LocalTime birthTime) {
        throw timeoutFailure(ex);
    }

    @Recover
    public String recoverRawFromServerError(HttpServerErrorException ex,
                                            LocalDate birthDate, LocalTime birthTime) {
        throw serverFailure(ex);
    }

    @Recover
    public String recoverRawFromOtherError(RuntimeException ex,
                                           LocalDate birthDate, LocalTime birthTime) {
        throw otherFailure(ex);
    }

    private static RuntimeException timeoutFailure(ResourceAccessException ex) {
        log.error("FastAPI 타임아웃: 재시도 후 최종 실패", ex);
        return new FastAPITimeoutException("FastAPI 응답 시간 초과", ex);
    }

    private static RuntimeException serverFailure(HttpServerErrorException ex) {
        log.error("FastAPI 서버 오류: 재시도 후 최종 실패 statusCode={}", ex.getStatusCode(), ex);
        return new ExternalApiException("FastAPI 서버 오류", ex);
    }

    private static RuntimeException otherFailure(RuntimeException ex) {
        log.error("FastAPI 호출 실패 (재시도 불가)", ex);
        return new InvalidSajuDataException(ErrorMessageConstants.FASTAPI_CALL_FAILED.getMessage(), ex);
    }
}
