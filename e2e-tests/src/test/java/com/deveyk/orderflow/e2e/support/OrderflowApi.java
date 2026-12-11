package com.deveyk.orderflow.e2e.support;

import com.deveyk.orderflow.e2e.support.request.OrderLineRequest;
import com.deveyk.orderflow.e2e.support.request.PlaceOrderRequest;
import com.deveyk.orderflow.e2e.support.response.CheckoutSagaResponse;
import com.deveyk.orderflow.e2e.support.response.NotificationResponse;
import com.deveyk.orderflow.e2e.support.response.OrderResponse;
import com.deveyk.orderflow.e2e.support.response.PlaceOrderResponse;
import com.deveyk.orderflow.e2e.support.response.ProductResponse;
import com.deveyk.orderflow.e2e.support.response.WalletResponse;
import org.awaitility.Awaitility;
import org.awaitility.core.ConditionTimeoutException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Servislerin REST API'leri. DTO'lar servisler arasında paylaşılmaz (01 §3.3 kural 4): request / response
// record'larında sadece testin kullandığı alanlar var, gerisi yok sayılır.
public final class OrderflowApi {

    private final RestClient orderService;
    private final RestClient productService;
    private final RestClient paymentService;
    private final RestClient orchestratorService;
    private final RestClient notificationService;
    private final Map<String, RestClient> services = new LinkedHashMap<>();

    public OrderflowApi(final String orderServiceUrl,
                        final String productServiceUrl,
                        final String paymentServiceUrl,
                        final String orchestratorServiceUrl,
                        final String notificationServiceUrl) {

        this.orderService = RestClient.create(orderServiceUrl);
        this.productService = RestClient.create(productServiceUrl);
        this.paymentService = RestClient.create(paymentServiceUrl);
        this.orchestratorService = RestClient.create(orchestratorServiceUrl);
        this.notificationService = RestClient.create(notificationServiceUrl);

        services.put("order-service", orderService);
        services.put("product-service", productService);
        services.put("payment-service", paymentService);
        services.put("orchestrator-service", orchestratorService);
        services.put("notification-service", notificationService);
    }

    // Servisler yeni açıldıysa readiness'leri gelene kadar bekler; gelmezse hazır olmayanların hepsini yazar.
    public void requireReady(final Duration timeout) {
        try {
            Awaitility.await("services ready")
                    .atMost(timeout)
                    .pollInterval(Duration.ofSeconds(2))
                    .until(() -> notReadyServices().isEmpty());
        } catch (final ConditionTimeoutException e) {
            throw new AssertionError("services are not ready: %s. Start compose with the core and apps profiles (docs/setup/local-development.md §3)"
                    .formatted(String.join(", ", notReadyServices())), e);
        }
    }

    public UUID placeOrder(final UUID customerId, final String correlationId, final UUID productId, final int quantity) {
        final ResponseEntity<PlaceOrderResponse> response = orderService.post()
                .uri("/api/v1/orders")
                .header(E2eHeaders.USER_ID, customerId.toString())
                .header(E2eHeaders.CORRELATION_ID, correlationId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new PlaceOrderRequest(List.of(new OrderLineRequest(productId, quantity))))
                .retrieve()
                .toEntity(PlaceOrderResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        return response.getBody().orderId();
    }

    public OrderResponse getOrder(final UUID customerId, final UUID orderId) {
        return orderService.get()
                .uri("/api/v1/orders/{orderId}", orderId)
                .header(E2eHeaders.USER_ID, customerId.toString())
                .retrieve()
                .body(OrderResponse.class);
    }

    // 202 (kabul) ya da 409 (son durumdaki sipariş): durum kodu testte doğrulanır, hata fırlatılmaz.
    public HttpStatusCode requestCancellation(final UUID customerId, final UUID orderId) {
        return orderService.post()
                .uri("/api/v1/orders/{orderId}/cancel", orderId)
                .header(E2eHeaders.USER_ID, customerId.toString())
                .exchange((request, response) -> response.getStatusCode());
    }

    public ProductResponse getProduct(final UUID productId) {
        final List<ProductResponse> products = productService.get()
                .uri("/api/v1/products")
                .retrieve()
                .body(new ParameterizedTypeReference<List<ProductResponse>>() {
                });

        return products.stream()
                .filter(product -> product.productId().equals(productId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("product %s is not in product-service's seed".formatted(productId)));
    }

    public WalletResponse getWallet(final UUID customerId) {
        return paymentService.get()
                .uri("/api/v1/wallets/{customerId}", customerId)
                .retrieve()
                .body(WalletResponse.class);
    }

    // 404: saga henüz açılmadı (order.created orchestrator'a ulaşmadı).
    public Optional<CheckoutSagaResponse> findCheckoutSaga(final UUID orderId) {
        try {
            final CheckoutSagaResponse saga = orchestratorService.get()
                    .uri("/api/v1/checkout-sagas/{orderId}", orderId)
                    .retrieve()
                    .body(CheckoutSagaResponse.class);
            return Optional.of(saga);
        } catch (final HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    public Optional<NotificationResponse> findNotification(final UUID customerId, final UUID orderId, final String type) {
        final List<NotificationResponse> notifications = notificationService.get()
                .uri("/api/v1/notifications")
                .header(E2eHeaders.USER_ID, customerId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<List<NotificationResponse>>() {
                });

        return notifications.stream()
                .filter(notification -> notification.orderId().equals(orderId) && notification.type().equals(type))
                .findFirst();
    }

    private List<String> notReadyServices() {
        final List<String> notReady = new ArrayList<>();

        services.forEach((name, client) -> {
            try {
                client.get().uri("/actuator/health/readiness").retrieve().toBodilessEntity();
            } catch (final RestClientResponseException e) {
                notReady.add("%s (%d)".formatted(name, e.getStatusCode().value()));
            } catch (final RestClientException e) {
                notReady.add("%s (no response)".formatted(name));
            }
        });

        return notReady;
    }

}
