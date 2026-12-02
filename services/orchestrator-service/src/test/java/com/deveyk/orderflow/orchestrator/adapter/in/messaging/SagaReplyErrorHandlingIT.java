package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.TimeoutOutcome;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorTestContainerConfiguration;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.orchestrator.testsupport.SagaEvents;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReserveFailedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReservedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.InboxAssert;
import com.deveyk.orderflow.shared.testsupport.messaging.MessageProbe;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.support.KafkaHeaders;

import java.time.Duration;
import java.util.UUID;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.POLICY;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.STEP_TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;

// Beklenmeyen mesajlar (checkout-saga.md §5, 06 §8): tekrar, yeniden gönderim, saga'sı olmayan cevap, bozuk cevap,
// telafiden sonra gelen geç cevap.
class SagaReplyErrorHandlingIT extends OrchestratorTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String GROUP_ID = "orchestrator-service";

    @Autowired
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Autowired
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Aynı order.created (aynı eventId) iki kez gelir: ikincisi inbox'ta atlanır, tek saga ve tek stock.reserve.requested")
    void givenSameOrderCreatedTwice_whenConsumed_thenProcessedOnce() {
        // Given
        final UUID orderId = UUID.randomUUID();
        final OrderflowEvent<OrderCreatedPayload> event = SagaEvents.orderCreated(orderId);

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, event);
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, event);

        // Then
        Awaitility.await("duplicate skipped").atMost(TIMEOUT).until(() -> logTracker.findMessage(Level.INFO,
                "Duplicate message skipped consumer=" + OrderCreatedKafkaListener.CONSUMER + " eventId=" + event.metadata().eventId()).isPresent());
        OutboxAssert.of(jdbcTemplate).hasEvents(orderId.toString(), EventDefinitions.STOCK_RESERVE_REQUESTED.eventType(), 1);
    }

    @Test
    @DisplayName("Aynı sipariş için yeni eventId'li order.created (connector'ın yeniden gönderimi): saga yeniden kurulmaz, ikinci komut çıkmaz")
    void givenOrderCreatedAgainWithNewEventId_whenConsumed_thenSagaNotStartedAgain() {
        // Given
        final UUID orderId = UUID.randomUUID();
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, SagaEvents.orderCreated(orderId));
        awaitSaga(orderId);
        final OrderflowEvent<OrderCreatedPayload> again = SagaEvents.orderCreated(orderId);

        // When
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, again);

        // Then
        Awaitility.await("second order.created processed").atMost(TIMEOUT).untilAsserted(() ->
                InboxAssert.of(jdbcTemplate).processedOnce(OrderCreatedKafkaListener.CONSUMER, again.metadata().eventId()));
        OutboxAssert.of(jdbcTemplate).hasEvents(orderId.toString(), EventDefinitions.STOCK_RESERVE_REQUESTED.eventType(), 1);
        assertThat(logTracker.findMessage(Level.INFO, "Checkout saga already started, order created ignored orderId=" + orderId)).isPresent();
    }

    @Test
    @DisplayName("Saga'sı olmayan siparişin cevabı: not-found retry'larından sonra DLT'ye gider, inbox kaydı yazılmaz")
    void givenUnknownSaga_whenReplyConsumed_thenRetriedAndDeadLettered() {
        // Given
        final UUID orderId = UUID.randomUUID();
        final OrderflowEvent<StockReservedPayload> event = SagaEvents.stockReserved(orderId);

        try (MessageProbe probe = MessageProbe.on(KAFKA.getBootstrapServers(), TopicNames.deadLetter(TopicNames.STOCK_RESERVED, GROUP_ID))) {

            // When
            messagePublisher.publishEvent(TopicNames.STOCK_RESERVED, event);

            // Then
            final ConsumerRecord<String, String> deadLetter = probe.awaitMessage(orderId.toString());
            assertThat(MessageProbe.header(deadLetter, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN))
                    .isEqualTo("com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException");

            InboxAssert.of(jdbcTemplate).notProcessed(StockReservedKafkaListener.CONSUMER, event.metadata().eventId());
            OutboxAssert.of(jdbcTemplate).hasNoEvent(orderId.toString());
        }
    }

    @Test
    @DisplayName("Bilinmeyen ret sebebi: bozuk mesaj, retry'sız DLT'ye gider; saga değişmez")
    void givenUnknownReason_whenReplyConsumed_thenDeadLetteredAndSagaUnchanged() {
        // Given
        final UUID orderId = UUID.randomUUID();
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, SagaEvents.orderCreated(orderId));
        awaitSaga(orderId);
        final OrderflowEvent<StockReserveFailedPayload> event = SagaEvents.stockReserveFailed(orderId, "OUT_OF_ORDER");

        try (MessageProbe probe = MessageProbe.on(KAFKA.getBootstrapServers(), TopicNames.deadLetter(TopicNames.STOCK_RESERVE_FAILED, GROUP_ID))) {

            // When
            messagePublisher.publishEvent(TopicNames.STOCK_RESERVE_FAILED, event);

            // Then
            final ConsumerRecord<String, String> deadLetter = probe.awaitMessage(orderId.toString());
            assertThat(MessageProbe.header(deadLetter, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN))
                    .isEqualTo("com.deveyk.orderflow.shared.messaging.exception.InvalidEventException");

            InboxAssert.of(jdbcTemplate).notProcessed(StockReserveFailedKafkaListener.CONSUMER, event.metadata().eventId());
            assertThat(checkoutSagaReadPort.findById(new OrderId(orderId)).orElseThrow().getCurrentStep()).contains(CheckoutSagaStep.STOCK_RESERVE);
        }
    }

    @Test
    @DisplayName("T2'de timeout'la telafiye dönmüş saga'ya geç gelen stock.reserved yok sayılır: saga ve geçmiş değişmez, komut çıkmaz")
    void givenCompensatingAfterTimeout_whenLateStockReserved_thenIgnored() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.started();
        assertThat(saga.onTimeout(NOW.plus(STEP_TIMEOUT), POLICY)).isEqualTo(TimeoutOutcome.COMPENSATION_STARTED);
        checkoutSagaSavePort.create(saga);
        final UUID orderId = OrchestratorValidTestData.Order.ID;
        final OrderflowEvent<StockReservedPayload> late = SagaEvents.stockReserved(orderId);

        // When
        messagePublisher.publishEvent(TopicNames.STOCK_RESERVED, late);

        // Then
        Awaitility.await("late reply processed").atMost(TIMEOUT).untilAsserted(() ->
                InboxAssert.of(jdbcTemplate).processedOnce(StockReservedKafkaListener.CONSUMER, late.metadata().eventId()));
        assertThat(logTracker.findMessage(Level.INFO, "Checkout saga reply ignored orderId=" + orderId + " reply=stock.reserved")).isPresent();

        final CheckoutSaga found = checkoutSagaReadPort.findById(new OrderId(orderId)).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(found.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RELEASE);
        assertThat(found.getHistory()).hasSameSizeAs(saga.getHistory());
        assertThat(found.getVersion()).isZero();
        OutboxAssert.of(jdbcTemplate).hasNoEvent(orderId.toString());
    }

    private void awaitSaga(final UUID orderId) {
        Awaitility.await("saga %s".formatted(orderId)).atMost(TIMEOUT)
                .until(() -> checkoutSagaReadPort.findById(new OrderId(orderId)).isPresent());
    }
}
