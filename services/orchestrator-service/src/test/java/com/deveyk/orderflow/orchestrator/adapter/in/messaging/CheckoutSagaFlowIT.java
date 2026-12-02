package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancellationReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorTestContainerConfiguration;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.orchestrator.testsupport.SagaEvents;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.InboxAssert;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.jayway.jsonpath.JsonPath;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Saga'nın akışları listener'lardan (checkout-saga.md §3): her cevap gönderilir, saga'nın durumu ve outbox'a yazılan
// sonraki komut kontrol edilir. Komutlar Kafka'ya gitmez (connector yok); cevapları test gönderir.
class CheckoutSagaFlowIT extends OrchestratorTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Autowired
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Mutlu yol: order.created → T2 … T5 → COMPLETED; her adımın komutu bir kez outbox'a yazılır")
    void givenOrderCreated_whenEveryStepSucceeds_thenCompleted() {
        // Given
        final UUID orderId = UUID.randomUUID();
        final OrderflowEvent<OrderCreatedPayload> orderCreated = SagaEvents.orderCreated(orderId);

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, orderCreated);
        awaitState(orderId, SagaStatus.RUNNING, CheckoutSagaStep.STOCK_RESERVE);

        messagePublisher.publishEvent(TopicNames.STOCK_RESERVED, SagaEvents.stockReserved(orderId));
        awaitState(orderId, SagaStatus.RUNNING, CheckoutSagaStep.PAYMENT_AUTHORIZE);

        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZED, SagaEvents.paymentAuthorized(orderId));
        awaitState(orderId, SagaStatus.RUNNING, CheckoutSagaStep.PAYMENT_CAPTURE);

        messagePublisher.publishEvent(TopicNames.PAYMENT_CAPTURED, SagaEvents.paymentCaptured(orderId));
        awaitState(orderId, SagaStatus.RUNNING, CheckoutSagaStep.ORDER_COMPLETE);

        messagePublisher.publishEvent(TopicNames.ORDER_COMPLETED, SagaEvents.orderCompleted(orderId));

        // Then
        final CheckoutSaga saga = awaitState(orderId, SagaStatus.COMPLETED, null);
        assertThat(saga.getHistory()).hasSize(9);
        assertThat(saga.getStepDeadline()).isEmpty();

        final OutboxAssert outbox = OutboxAssert.of(jdbcTemplate);
        final OutboxAssert.OutboxRow reserve = outbox.hasEvent(orderId.toString(), EventDefinitions.STOCK_RESERVE_REQUESTED.eventType());
        assertThat(JsonPath.<String>read(reserve.payload(), "$.payload.lines[0].productId")).isEqualTo(OrchestratorValidTestData.Product.ID.toString());
        final OutboxAssert.OutboxRow authorize = outbox.hasEvent(orderId.toString(), EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED.eventType());
        assertThat(JsonPath.<String>read(authorize.payload(), "$.payload.amount.amount")).isEqualTo("514.80");
        outbox.hasEvent(orderId.toString(), EventDefinitions.PAYMENT_CAPTURE_REQUESTED.eventType());
        outbox.hasEvent(orderId.toString(), EventDefinitions.ORDER_COMPLETE_REQUESTED.eventType());

        InboxAssert.of(jdbcTemplate).processedOnce(OrderCreatedKafkaListener.CONSUMER, orderCreated.metadata().eventId());
    }

    @Test
    @DisplayName("Stok reddi: T2 → C1, order.cancel.requested ret sebebiyle; order.cancelled → CANCELLED")
    void givenStockRejected_whenOrderCancelled_thenCancelledWithStockReason() {
        // Given
        final UUID orderId = startedSaga();

        // When
        messagePublisher.publishEvent(TopicNames.STOCK_RESERVE_FAILED, SagaEvents.stockReserveFailed(orderId, "INSUFFICIENT_STOCK"));
        awaitState(orderId, SagaStatus.COMPENSATING, CheckoutSagaStep.ORDER_CANCEL);

        final OutboxAssert.OutboxRow cancel = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.toString(), EventDefinitions.ORDER_CANCEL_REQUESTED.eventType());
        assertThat(JsonPath.<String>read(cancel.payload(), "$.payload.reason")).isEqualTo("INSUFFICIENT_STOCK");

        messagePublisher.publishEvent(TopicNames.ORDER_CANCELLED, SagaEvents.orderCancelled(orderId, "INSUFFICIENT_STOCK"));

        // Then
        final CheckoutSaga saga = awaitState(orderId, SagaStatus.CANCELLED, null);
        assertThat(saga.getCancellationReason()).contains(CancellationReason.INSUFFICIENT_STOCK);
    }

    @Test
    @DisplayName("Ödeme reddi: T3 → C2 (stock.release.requested) → C1 (sebep PAYMENT_DECLINED) → CANCELLED")
    void givenPaymentDeclined_whenCompensated_thenCancelledWithPaymentDeclined() {
        // Given
        final UUID orderId = startedSaga();
        messagePublisher.publishEvent(TopicNames.STOCK_RESERVED, SagaEvents.stockReserved(orderId));
        awaitState(orderId, SagaStatus.RUNNING, CheckoutSagaStep.PAYMENT_AUTHORIZE);

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_FAILED, SagaEvents.paymentAuthorizeFailed(orderId, "INSUFFICIENT_FUNDS"));
        awaitState(orderId, SagaStatus.COMPENSATING, CheckoutSagaStep.STOCK_RELEASE);
        OutboxAssert.of(jdbcTemplate).hasEvent(orderId.toString(), EventDefinitions.STOCK_RELEASE_REQUESTED.eventType());

        messagePublisher.publishEvent(TopicNames.STOCK_RELEASED, SagaEvents.stockReleased(orderId));
        awaitState(orderId, SagaStatus.COMPENSATING, CheckoutSagaStep.ORDER_CANCEL);

        final OutboxAssert.OutboxRow cancel = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.toString(), EventDefinitions.ORDER_CANCEL_REQUESTED.eventType());
        assertThat(JsonPath.<String>read(cancel.payload(), "$.payload.reason")).isEqualTo("PAYMENT_DECLINED");

        messagePublisher.publishEvent(TopicNames.ORDER_CANCELLED, SagaEvents.orderCancelled(orderId, "PAYMENT_DECLINED"));

        // Then
        final CheckoutSaga saga = awaitState(orderId, SagaStatus.CANCELLED, null);
        assertThat(saga.getCancellationReason()).contains(CancellationReason.PAYMENT_DECLINED);
    }

    @Test
    @DisplayName("C3'te bekleyen saga (T3'te timeout): payment.voided → C2, stock.release.requested")
    void givenSagaWaitingForVoid_whenPaymentVoided_thenReleaseStockRequested() {
        // Given: bu duruma timeout'la gelinir; zamanlayıcı 5c'de, saga doğrudan kaydedilir.
        checkoutSagaSavePort.create(CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_VOID));
        final UUID orderId = OrchestratorValidTestData.Order.ID;

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_VOIDED, SagaEvents.paymentVoided(orderId));

        // Then
        final CheckoutSaga saga = awaitState(orderId, SagaStatus.COMPENSATING, CheckoutSagaStep.STOCK_RELEASE);
        assertThat(saga.getCancellationReason()).contains(CancellationReason.SAGA_TIMEOUT);
        OutboxAssert.of(jdbcTemplate).hasEvent(orderId.toString(), EventDefinitions.STOCK_RELEASE_REQUESTED.eventType());
    }

    private UUID startedSaga() {
        final UUID orderId = UUID.randomUUID();
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, SagaEvents.orderCreated(orderId));
        awaitState(orderId, SagaStatus.RUNNING, CheckoutSagaStep.STOCK_RESERVE);
        return orderId;
    }

    // step null: son durum, bekleyen adım yok.
    private CheckoutSaga awaitState(final UUID orderId, final SagaStatus status, final CheckoutSagaStep step) {
        return Awaitility.await("saga %s %s %s".formatted(orderId, status, step))
                .atMost(TIMEOUT)
                .until(() -> checkoutSagaReadPort.findById(new OrderId(orderId)),
                        found -> found.filter(saga -> saga.getStatus() == status && saga.getCurrentStep().equals(Optional.ofNullable(step))).isPresent())
                .orElseThrow();
    }
}
