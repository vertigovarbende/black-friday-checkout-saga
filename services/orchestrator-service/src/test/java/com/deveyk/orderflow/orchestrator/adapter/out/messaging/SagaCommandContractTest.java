package com.deveyk.orderflow.orchestrator.adapter.out.messaging;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancellationReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutLine;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.ProductId;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.tryAmount;

// Üretici tarafı: saga'nın yedi komutu golden JSON sözleşmeleriyle birebir aynı (STRICT). Tanım da mapper'dan gelir:
// komutun topic'i, tipi ve aggregate tipi de sözleşmeyle kontrol edilir. Tüketici tarafı komutu alan serviste
// (product, payment; order adım 6'da).
class SagaCommandContractTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0198a1b2-0000-7000-8000-00000000a001"));
    private static final CustomerId CUSTOMER_ID = new CustomerId(UUID.fromString("0198a1b2-0000-7000-8000-000000000001"));
    private static final Instant OCCURRED_AT = Instant.parse("2026-11-27T10:00:00Z");
    private static final Instant LATER_AT = Instant.parse("2026-11-27T10:05:00Z");

    @Test
    @DisplayName("stock.reserve.requested zarfı golden JSON sözleşmesiyle (contracts/stock.reserve.requested.v1.json) birebir aynıdır")
    void givenReserveStock_whenSerialize_thenMatchesGoldenContract() {
        // Given
        final SagaCommand command = new SagaCommand.ReserveStock(ORDER_ID, List.of(
                line("0198a1b2-0000-7000-8000-000000000101", 2, "249.90"),
                line("0198a1b2-0000-7000-8000-000000000102", 1, "15.00")));

        // When
        final String json = serialize(command, "0198a1b2-0000-7000-8000-00000000e204", OCCURRED_AT);

        // Then
        GoldenJson.assertMatches("stock.reserve.requested.v1", json);
    }

    @Test
    @DisplayName("payment.authorize.requested zarfı golden JSON sözleşmesiyle (contracts/payment.authorize.requested.v1.json) birebir aynıdır")
    void givenAuthorizePayment_whenSerialize_thenMatchesGoldenContract() {
        // Given
        final SagaCommand command = new SagaCommand.AuthorizePayment(ORDER_ID, CUSTOMER_ID, tryAmount("514.80"));

        // When
        final String json = serialize(command, "0198a1b2-0000-7000-8000-00000000e305", OCCURRED_AT);

        // Then
        GoldenJson.assertMatches("payment.authorize.requested.v1", json);
    }

    @Test
    @DisplayName("payment.capture.requested zarfı golden JSON sözleşmesiyle (contracts/payment.capture.requested.v1.json) birebir aynıdır")
    void givenCapturePayment_whenSerialize_thenMatchesGoldenContract() {
        // When
        final String json = serialize(new SagaCommand.CapturePayment(ORDER_ID), "0198a1b2-0000-7000-8000-00000000e306", LATER_AT);

        // Then
        GoldenJson.assertMatches("payment.capture.requested.v1", json);
    }

    @Test
    @DisplayName("order.complete.requested zarfı golden JSON sözleşmesiyle (contracts/order.complete.requested.v1.json) birebir aynıdır")
    void givenCompleteOrder_whenSerialize_thenMatchesGoldenContract() {
        // When
        final String json = serialize(new SagaCommand.CompleteOrder(ORDER_ID), "0198a1b2-0000-7000-8000-00000000e003", LATER_AT);

        // Then
        GoldenJson.assertMatches("order.complete.requested.v1", json);
    }

    @Test
    @DisplayName("order.cancel.requested zarfı golden JSON sözleşmesiyle (contracts/order.cancel.requested.v1.json) birebir aynıdır")
    void givenCancelOrder_whenSerialize_thenMatchesGoldenContract() {
        // Given
        final SagaCommand command = new SagaCommand.CancelOrder(ORDER_ID, CancellationReason.INSUFFICIENT_STOCK);

        // When
        final String json = serialize(command, "0198a1b2-0000-7000-8000-00000000e004", LATER_AT);

        // Then
        GoldenJson.assertMatches("order.cancel.requested.v1", json);
    }

    @Test
    @DisplayName("stock.release.requested zarfı golden JSON sözleşmesiyle (contracts/stock.release.requested.v1.json) birebir aynıdır")
    void givenReleaseStock_whenSerialize_thenMatchesGoldenContract() {
        // When
        final String json = serialize(new SagaCommand.ReleaseStock(ORDER_ID), "0198a1b2-0000-7000-8000-00000000e205", LATER_AT);

        // Then
        GoldenJson.assertMatches("stock.release.requested.v1", json);
    }

    @Test
    @DisplayName("payment.void.requested zarfı golden JSON sözleşmesiyle (contracts/payment.void.requested.v1.json) birebir aynıdır")
    void givenVoidPayment_whenSerialize_thenMatchesGoldenContract() {
        // When
        final String json = serialize(new SagaCommand.VoidPayment(ORDER_ID), "0198a1b2-0000-7000-8000-00000000e307", LATER_AT);

        // Then
        GoldenJson.assertMatches("payment.void.requested.v1", json);
    }

    private static CheckoutLine line(final String productId, final int quantity, final String unitPrice) {
        return new CheckoutLine(new ProductId(UUID.fromString(productId)), quantity, tryAmount(unitPrice));
    }

    // Zarf adapter'daki gibi kurulur; eventId, zaman ve korelasyon golden'dakiler.
    private static String serialize(final SagaCommand command, final String eventId, final Instant occurredAt) {
        final SagaCommandMessage message = SagaCommandToMessageMapper.toMessage(command);

        final EventMetadata metadata = EventMetadata.builder()
                .eventId(UUID.fromString(eventId))
                .eventType(message.definition().eventType())
                .aggregateType(message.definition().aggregateType())
                .aggregateId(command.orderId().value().toString())
                .source(EventSourceNames.ORCHESTRATOR_SERVICE)
                .version("1")
                .occurredAt(occurredAt)
                .traceId("4bf92f3577b34da6a3ce929d0e0e4736")
                .correlationId("black-friday-checkout-1")
                .build();

        return JsonMapper.builder()
                .build()
                .writeValueAsString(new OrderflowEvent<>(metadata, message.payload()));
    }
}
