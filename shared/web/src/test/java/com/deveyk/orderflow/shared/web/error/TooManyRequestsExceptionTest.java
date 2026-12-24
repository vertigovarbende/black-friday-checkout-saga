package com.deveyk.orderflow.shared.web.error;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class TooManyRequestsExceptionTest {

    @ParameterizedTest(name = "{0} ms → {1} sn")
    @CsvSource({
            "0,    1",
            "1,    1",
            "1000, 1",
            "1001, 2",
            "5200, 6"
    })
    @DisplayName("Bekleme süresi saniyeye yukarı yuvarlanır, en az 1 sn")
    void givenRetryAfter_whenRetryAfterSeconds_thenRoundedUpAtLeastOne(final long millis, final long expectedSeconds) {
        // Given
        final TooManyRequestsException exception = new TooManyRequestsException(Duration.ofMillis(millis));

        // When
        final long seconds = exception.retryAfterSeconds();

        // Then
        assertThat(seconds).isEqualTo(expectedSeconds);
    }
}
