package com.deveyk.orderflow.order.adapter.in.web.interceptor;

import com.deveyk.orderflow.order.adapter.in.web.facade.OrderFacade;
import com.deveyk.orderflow.order.adapter.in.web.request.PlaceOrderRequest;
import com.deveyk.orderflow.order.adapter.in.web.response.PlaceOrderResponse;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitDecision;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitPort;
import com.deveyk.orderflow.order.config.RateLimitConfiguration;
import com.deveyk.orderflow.order.domain.order.model.CustomerId;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
import com.deveyk.orderflow.order.testsupport.builder.PlaceOrderRequestBuilder;
import com.deveyk.orderflow.shared.observability.OrderflowHeaders;
import com.deveyk.orderflow.shared.testsupport.OrderflowRestControllerTest;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvcRequestBuilders;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockResultMatchersBuilders;
import com.deveyk.orderflow.shared.web.error.CommonErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.time.Duration;
import java.util.UUID;

// OrderController package-private: controller adıyla seçilemez; servisin tek controller'ı dilime kendiliğinden girer.
@WebMvcTest
@Import(RateLimitConfiguration.class)
class OrderRateLimitInterceptorTest extends OrderflowRestControllerTest {

    private static final String BASE_PATH = OrderRateLimitInterceptor.PATH;
    private static final UUID USER_ID = OrderValidTestData.Customer.ID;

    @MockitoBean
    private OrderFacade orderFacade;

    @MockitoBean
    private RateLimitPort rateLimitPort;

    @Test
    @DisplayName("Jeton varsa sipariş isteği controller'a geçer; jeton müşterinin X-User-Id'siyle istenir")
    void givenTokenAvailable_whenPlaceOrder_thenPassesToController() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withValidValues()
                .build();
        Mockito.when(rateLimitPort.tryAcquire(new CustomerId(USER_ID)))
                .thenReturn(RateLimitDecision.allow());

        Mockito.when(orderFacade.placeOrder(USER_ID, request))
                .thenReturn(PlaceOrderResponse.builder()
                        .orderId(OrderId.newId().value())
                        .status("PENDING")
                        .build());

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted());

        // Verify
        Mockito.verify(orderFacade, Mockito.times(1)).placeOrder(USER_ID, request);
    }

    @Test
    @DisplayName("Jeton yoksa 429 GEN_012 döner; Retry-After saniyeye yukarı yuvarlanır, controller çağrılmaz")
    void givenNoToken_whenPlaceOrder_thenTooManyRequestsWithRetryAfter() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withValidValues()
                .build();
        Mockito.when(rateLimitPort.tryAcquire(new CustomerId(USER_ID)))
                .thenReturn(RateLimitDecision.deny(Duration.ofMillis(5_200)));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request), CommonErrorCode.TOO_MANY_REQUESTS)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isTooManyRequests())
                .andExpect(MockMvcResultMatchers.header().string(HttpHeaders.RETRY_AFTER, "6"))
                .andExpect(OrderflowMockResultMatchersBuilders.path().value(BASE_PATH));

        // Verify
        Mockito.verifyNoInteractions(orderFacade);
    }

    @Test
    @DisplayName("X-User-Id UUID değilse jeton istenmez; controller'ın 400 GEN_004'ü döner")
    void givenInvalidUserIdHeader_whenPlaceOrder_thenNoTokenAndBadRequest() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withValidValues()
                .build();

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, request)
                        .header(OrderflowHeaders.USER_ID, "not-a-uuid"), CommonErrorCode.TYPE_MISMATCH)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isBadRequest());

        // Verify
        Mockito.verify(rateLimitPort, Mockito.never()).tryAcquire(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("X-User-Id yoksa jeton istenmez; controller'ın 400 GEN_009'u döner")
    void givenMissingUserIdHeader_whenPlaceOrder_thenNoTokenAndBadRequest() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withValidValues()
                .build();

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, request), CommonErrorCode.MISSING_REQUEST_HEADER)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isBadRequest());

        // Verify
        Mockito.verify(rateLimitPort, Mockito.never()).tryAcquire(ArgumentMatchers.any());
    }
}
