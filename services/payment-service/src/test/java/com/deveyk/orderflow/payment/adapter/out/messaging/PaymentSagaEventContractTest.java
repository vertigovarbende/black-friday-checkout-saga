package com.deveyk.orderflow.payment.adapter.out.messaging;

import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinition;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

// Üretici tarafı: ödeme cevapları golden JSON sözleşmeleriyle birebir aynı (STRICT). Tüketici tarafı orchestrator'da (adım 5).
class PaymentSagaEventContractTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0198a1b2-0000-7000-8000-00000000a001"));
    private static final Instant OCCURRED_AT = Instant.parse("2026-11-27T10:00:00Z");
    private static final Instant CHANGED_AT = Instant.parse("2026-11-27T10:05:00Z");

    @Test
    @DisplayName("payment.authorized zarfı golden JSON sözleşmesiyle (contracts/payment.authorized.v1.json) birebir aynıdır")
    void givenAuthorizedPayment_whenSerializePaymentAuthorized_thenMatchesGoldenContract() {
        // Given
        final Payment payment = payment(PaymentStatus.AUTHORIZED, OCCURRED_AT);

        // When
        final String json = serialize(EventDefinitions.PAYMENT_AUTHORIZED, "0198a1b2-0000-7000-8000-00000000e301", PaymentToPayloadMapper.toAuthorizedPayload(payment));

        // Then
        GoldenJson.assertMatches("payment.authorized.v1", json);
    }

    @Test
    @DisplayName("payment.authorize.failed zarfı golden JSON sözleşmesiyle (contracts/payment.authorize.failed.v1.json) birebir aynıdır")
    void givenDecline_whenSerializePaymentAuthorizeFailed_thenMatchesGoldenContract() {
        // When
        final String json = serialize(EventDefinitions.PAYMENT_AUTHORIZE_FAILED, "0198a1b2-0000-7000-8000-00000000e302",
                PaymentToPayloadMapper.toAuthorizeFailedPayload(ORDER_ID, DeclineReason.INSUFFICIENT_FUNDS));

        // Then
        GoldenJson.assertMatches("payment.authorize.failed.v1", json);
    }

    @Test
    @DisplayName("payment.captured zarfı golden JSON sözleşmesiyle (contracts/payment.captured.v1.json) birebir aynıdır")
    void givenCapturedPayment_whenSerializePaymentCaptured_thenMatchesGoldenContract() {
        // Given
        final Payment payment = payment(PaymentStatus.CAPTURED, CHANGED_AT);

        // When
        final String json = serialize(EventDefinitions.PAYMENT_CAPTURED, "0198a1b2-0000-7000-8000-00000000e303", PaymentToPayloadMapper.toCapturedPayload(payment));

        // Then
        GoldenJson.assertMatches("payment.captured.v1", json);
    }

    @Test
    @DisplayName("payment.voided zarfı golden JSON sözleşmesiyle (contracts/payment.voided.v1.json) birebir aynıdır")
    void givenVoidedPayment_whenSerializePaymentVoided_thenMatchesGoldenContract() {
        // Given
        final Payment payment = payment(PaymentStatus.VOIDED, CHANGED_AT);

        // When
        final String json = serialize(EventDefinitions.PAYMENT_VOIDED, "0198a1b2-0000-7000-8000-00000000e304", PaymentToPayloadMapper.toVoidedPayload(payment));

        // Then
        GoldenJson.assertMatches("payment.voided.v1", json);
    }

    private static Payment payment(final PaymentStatus status, final Instant lastModifiedAt) {
        return new PaymentBuilder()
                .withValidValues()
                .withId(ORDER_ID)
                .withStatus(status)
                .withCreatedAt(OCCURRED_AT)
                .withLastModifiedAt(lastModifiedAt)
                .build();
    }

    private static String serialize(final EventDefinition definition, final String eventId, final Object payload) {

        final EventMetadata metadata = EventMetadata.builder()
                .eventId(UUID.fromString(eventId))
                .eventType(definition.eventType())
                .aggregateType(definition.aggregateType())
                .aggregateId(ORDER_ID.value().toString())
                .source(EventSourceNames.PAYMENT_SERVICE)
                .version("1")
                .occurredAt(OCCURRED_AT)
                .traceId("4bf92f3577b34da6a3ce929d0e0e4736")
                .correlationId("black-friday-checkout-1")
                .build();

        return JsonMapper.builder()
                .build()
                .writeValueAsString(new OrderflowEvent<>(metadata, payload));

    }
}
