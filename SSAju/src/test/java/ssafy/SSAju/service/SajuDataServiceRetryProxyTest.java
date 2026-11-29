package ssafy.SSAju.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import ssafy.SSAju.exception.ExternalApiException;
import ssafy.SSAju.exception.FastAPITimeoutException;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * 원문 조회 {@link SajuDataService#fetchRawSajuFromFastAPI}의 {@code @Retryable}/{@code @Recover}가
 * 실제 Spring AOP 프록시를 통해 동작하는지 검증한다.
 *
 * <p>{@code @Recover}는 반환 타입이 같은 메서드에만 연결되므로, String을 돌려주는 원문 조회에
 * 별도 복구 메서드가 실제로 선택되는지 확인한다.
 */
@SpringBootTest
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("SajuDataService 원문 조회 재시도 프록시 테스트")
class SajuDataServiceRetryProxyTest {

    private static final LocalDate BIRTH_DATE = LocalDate.of(1990, 10, 10);
    private static final LocalTime BIRTH_TIME = LocalTime.of(14, 30);
    private static final int MAX_ATTEMPTS = 3;

    @MockitoBean(name = "fastApiRestClient")
    private RestClient fastApiRestClient;

    @Mock private RestClient.RequestBodyUriSpec requestBodyUriSpec;
    @Mock(answer = Answers.RETURNS_SELF) private RestClient.RequestBodySpec requestBodySpec;
    @Mock private RestClient.ResponseSpec responseSpec;

    @Autowired
    private SajuDataService sajuDataService;

    @BeforeEach
    void setUp() {
        given(fastApiRestClient.post()).willReturn(requestBodyUriSpec);
        given(requestBodyUriSpec.uri(anyString())).willReturn(requestBodySpec);
        given(requestBodySpec.retrieve()).willReturn(responseSpec);
    }

    @Test
    @DisplayName("5xx 1회 후 성공 → 2회 호출하고 원문을 반환")
    void retriesOnceThenReturnsRaw_WhenFirstAttemptIsServerError() {
        // Given
        given(responseSpec.body(String.class))
                .willThrow(serverError())
                .willReturn("{\"ok\":true}");

        // When
        String raw = sajuDataService.fetchRawSajuFromFastAPI(BIRTH_DATE, BIRTH_TIME);

        // Then
        assertThat(raw).isEqualTo("{\"ok\":true}");
        verify(responseSpec, times(2)).body(String.class);
    }

    @Test
    @DisplayName("5xx 재시도 소진 → ExternalApiException으로 복구")
    void recoversAsExternalApiException_WhenServerErrorPersists() {
        // Given
        given(responseSpec.body(String.class)).willThrow(serverError());

        // When & Then
        assertThatThrownBy(() -> sajuDataService.fetchRawSajuFromFastAPI(BIRTH_DATE, BIRTH_TIME))
                .isInstanceOf(ExternalApiException.class);
        verify(responseSpec, times(MAX_ATTEMPTS)).body(String.class);
    }

    @Test
    @DisplayName("네트워크 오류 재시도 소진 → FastAPITimeoutException으로 복구")
    void recoversAsTimeout_WhenNetworkErrorPersists() {
        // Given
        given(responseSpec.body(String.class)).willThrow(new ResourceAccessException("timeout"));

        // When & Then
        assertThatThrownBy(() -> sajuDataService.fetchRawSajuFromFastAPI(BIRTH_DATE, BIRTH_TIME))
                .isInstanceOf(FastAPITimeoutException.class);
        verify(responseSpec, times(MAX_ATTEMPTS)).body(String.class);
    }

    private static HttpServerErrorException serverError() {
        return HttpServerErrorException.create(
                "Internal Server Error", HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error",
                null, null, null);
    }
}
