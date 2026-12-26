package com.deveyk.orderflow.e2e.redis;

import com.deveyk.orderflow.e2e.OrderflowEndToEndTest;
import com.deveyk.orderflow.e2e.support.E2eContract.ErrorCode;
import com.deveyk.orderflow.e2e.support.E2eTestData;
import com.deveyk.orderflow.e2e.support.PlaceOrderOutcome;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class OrderRateLimitIT extends OrderflowEndToEndTest {

    private static final int CAPACITY = 10;
    private static final int SECONDS_PER_TOKEN = 6;

    private static final String PASSED_LIMIT = ErrorCode.PRODUCT_NOT_AVAILABLE;

    @Test
    @DisplayName("Aynı müşteri art arda 11 sipariş verir: ilk 10'u limitten geçer, 11.'si 429 GEN_012 ve Retry-After alır; başka müşteri etkilenmez")
    void givenBurstOfOrders_whenCapacityExceeded_thenTooManyRequests() {
        // Given
        final UUID customerId = E2eTestData.NewCustomer.next();
        final String correlationId = correlationId("rate-limit");

        // When
        final List<PlaceOrderOutcome> passed = IntStream.range(0, CAPACITY)
                .mapToObj(ignored -> API.tryPlaceOrder(customerId, correlationId, E2eTestData.UnknownProduct.ID, 1))
                .toList();

        final PlaceOrderOutcome limited = API.tryPlaceOrder(customerId, correlationId, E2eTestData.UnknownProduct.ID, 1);

        // Then
        assertThat(passed).allSatisfy(outcome -> assertThat(outcome.errorCode()).isEqualTo(PASSED_LIMIT));

        assertThat(limited.status()).isEqualTo(429);
        assertThat(limited.errorCode()).isEqualTo(ErrorCode.TOO_MANY_REQUESTS);
        assertThat(Integer.parseInt(limited.retryAfter())).isBetween(1, SECONDS_PER_TOKEN);

        // Kova müşteri başına.
        final PlaceOrderOutcome otherCustomer = API.tryPlaceOrder(E2eTestData.NewCustomer.next(), correlationId, E2eTestData.UnknownProduct.ID, 1);
        assertThat(otherCustomer.errorCode()).isEqualTo(PASSED_LIMIT);
    }
}
