package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancellationReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepRecord;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepStatus;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorTestContainerConfiguration;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.orchestrator.testsupport.SagaEvents;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.checkout.CheckoutCancelRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.InboxAssert;
import com.deveyk.orderflow.shared.testsupport.messaging.MessageProbe;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.jayway.jsonpath.JsonPath;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.support.KafkaHeaders;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

// Müşterinin iptal isteği (checkout-saga.md §4): kabulde yoldaki cevap telafiyi başlatır, capture'dan sonra ret
// checkout.cancel.rejected ile duyurulur, saga'sı olmayan istek retry'dan sonra DLT'ye gider.
class CheckoutCancelRequestedKafkaListenerIT extends OrchestratorTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String GROUP_ID = "orchestrator-service";

    @Autowired
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Autowired
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("T2'de kabul: stock.reserved gelince C2 (stock.release.requested), sebep CUSTOMER_REQUESTED; capture'a gidilmez")
    void givenSagaAtStockReserve_whenCancelRequestedAndStockReserved_thenCompensatedWithCustomerRequested() {
        // Given
        final UUID orderId = UUID.randomUUID();
        messagePublisher.publishEvent(TopicNames.ORDER_CREATED, SagaEvents.orderCreated(orderId));
        awaitSaga(orderId, saga -> saga.getCurrentStep().equals(Optional.of(CheckoutSagaStep.STOCK_RESERVE)));
        final OrderflowEvent<CheckoutCancelRequestedPayload> cancelRequested = SagaEvents.checkoutCancelRequested(orderId);

        // When
        messagePublisher.publishEvent(TopicNames.CHECKOUT_CANCEL_REQUESTED, cancelRequested);
        awaitSaga(orderId, CheckoutSaga::isCancelRequested);
        messagePublisher.publishEvent(TopicNames.STOCK_RESERVED, SagaEvents.stockReserved(orderId));

        // Then
        final CheckoutSaga saga = awaitSaga(orderId, s -> s.getStatus() == SagaStatus.COMPENSATING);
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RELEASE);
        assertThat(saga.getCancellationReason()).contains(CancellationReason.CUSTOMER_REQUESTED);

        final OutboxAssert outbox = OutboxAssert.of(jdbcTemplate);
        outbox.hasEvent(orderId.toString(), EventDefinitions.STOCK_RELEASE_REQUESTED.eventType());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM outbox_event WHERE aggregate_id = ? AND event_type = ?", Integer.class,
                orderId.toString(), EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED.eventType())).isZero();

        InboxAssert.of(jdbcTemplate).processedOnce(CheckoutCancelRequestedKafkaListener.CONSUMER, cancelRequested.metadata().eventId());
    }

    @Test
    @DisplayName("T4'te ret: checkout.cancel.rejected ALREADY_CAPTURED ile outbox'a yazılır; saga T4'te devam eder, ret geçmişte")
    void givenSagaAtPaymentCapture_whenCancelRequested_thenRejectedAndPublished() {
        // Given
        checkoutSagaSavePort.create(CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE));
        final UUID orderId = OrchestratorValidTestData.Order.ID;

        // When
        messagePublisher.publishEvent(TopicNames.CHECKOUT_CANCEL_REQUESTED, SagaEvents.checkoutCancelRequested(orderId));

        // Then
        final CheckoutSaga saga = awaitSaga(orderId, s -> s.getHistory().getLast().step() == CheckoutSagaStep.CANCEL_REQUEST);
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.PAYMENT_CAPTURE);
        assertThat(saga.isCancelRequested()).isFalse();
        final SagaStepRecord rejection = saga.getHistory().getLast();
        assertThat(rejection.status()).isEqualTo(SagaStepStatus.FAILED);
        assertThat(rejection.failureCode()).isEqualTo("ALREADY_CAPTURED");

        final OutboxAssert.OutboxRow rejected = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.toString(), EventDefinitions.CHECKOUT_CANCEL_REJECTED.eventType());
        assertThat(rejected.topic()).isEqualTo(TopicNames.CHECKOUT_CANCEL_REJECTED);
        assertThat(JsonPath.<String>read(rejected.payload(), "$.payload.reason")).isEqualTo("ALREADY_CAPTURED");
        assertThat(JsonPath.<String>read(rejected.payload(), "$.payload.customerId")).isEqualTo(OrchestratorValidTestData.Customer.ID.toString());
    }

    @Test
    @DisplayName("Saga'sı olmayan siparişin iptal isteği: not-found retry'larından sonra DLT'ye gider, inbox kaydı yazılmaz")
    void givenUnknownSaga_whenCancelRequested_thenRetriedAndDeadLettered() {
        // Given
        final UUID orderId = UUID.randomUUID();
        final OrderflowEvent<CheckoutCancelRequestedPayload> event = SagaEvents.checkoutCancelRequested(orderId);

        try (MessageProbe probe = MessageProbe.on(KAFKA.getBootstrapServers(), TopicNames.deadLetter(TopicNames.CHECKOUT_CANCEL_REQUESTED, GROUP_ID))) {

            // When
            messagePublisher.publishEvent(TopicNames.CHECKOUT_CANCEL_REQUESTED, event);

            // Then
            final ConsumerRecord<String, String> deadLetter = probe.awaitMessage(orderId.toString());
            assertThat(MessageProbe.header(deadLetter, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN))
                    .isEqualTo("com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException");

            InboxAssert.of(jdbcTemplate).notProcessed(CheckoutCancelRequestedKafkaListener.CONSUMER, event.metadata().eventId());
            OutboxAssert.of(jdbcTemplate).hasNoEvent(orderId.toString());
        }
    }

    private CheckoutSaga awaitSaga(final UUID orderId, final Predicate<CheckoutSaga> condition) {
        return Awaitility.await("saga %s".formatted(orderId))
                .atMost(TIMEOUT)
                .until(() -> checkoutSagaReadPort.findById(new OrderId(orderId)), found -> found.filter(condition).isPresent())
                .orElseThrow();
    }
}
