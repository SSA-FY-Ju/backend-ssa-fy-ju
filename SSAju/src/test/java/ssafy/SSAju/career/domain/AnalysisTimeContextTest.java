package ssafy.SSAju.career.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ssafy.SSAju.exception.InvalidSajuDataException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("분석 시간 문맥")
class AnalysisTimeContextTest {

    @Test
    @DisplayName("주입된 Clock의 타임존 기준 날짜로 확정하고 연·월을 그 날짜에서 계산한다")
    void shouldDeriveYearAndMonthFromAnalysisDate() {
        // Given: UTC로는 10월 31일이지만 KST로는 11월 1일
        Clock clock = Clock.fixed(Instant.parse("2026-10-31T15:30:00Z"), ZoneId.of("Asia/Seoul"));

        // When
        AnalysisTimeContext time = AnalysisTimeContext.from(clock);

        // Then
        assertThat(time.analysisDate()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(time.year()).isEqualTo(2026);
        assertThat(time.month()).isEqualTo(11);
        assertThat(time.yearMonth()).isEqualTo(202611);
    }

    @Test
    @DisplayName("대상 월은 분석 월부터 5개월이며 12월을 넘으면 1월로 순환한다")
    void shouldWrapTargetMonthsAcrossYearBoundary() {
        // Given
        AnalysisTimeContext time = new AnalysisTimeContext(LocalDate.of(2026, 11, 2));

        // When / Then
        assertThat(time.targetMonths()).containsExactly(11, 12, 1, 2, 3);
    }

    @Test
    @DisplayName("분석 날짜가 없으면 생성할 수 없다")
    void shouldRejectNullAnalysisDate() {
        assertThatThrownBy(() -> new AnalysisTimeContext(null))
                .isInstanceOf(InvalidSajuDataException.class);
    }
}
