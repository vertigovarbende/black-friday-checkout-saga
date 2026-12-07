package com.deveyk.orderflow.orchestrator.adapter.in.scheduling;

import ch.qos.logback.classic.Level;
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
import com.deveyk.orderflow.orchestrator.testsupport.builder.CheckoutSagaBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.observability.MdcKeys;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.jayway.jsonpath.JsonPath;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

// Görev arka planda çalışmaz (testlerde initial-delay 24 saat); her test run()'ı kendisi çağırır. Test verisindeki
// saga'ların süresi 2026-11-30'da dolar: gerçek saate göre hepsi süresi geçmiş saga'dır.
class SagaTimeoutJobIT extends OrchestratorTestContainerConfiguration {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;
    private static final String CORRELATION_ID = "black-friday-checkout-1";

    @Autowired
    private SagaTimeoutJob sagaTimeoutJob;

    @Autowired
    private CheckoutSagaReadPort checkoutSagaReadPort;

    @Autowired
    private CheckoutSagaSavePort checkoutSagaSavePort;

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("T2'de süresi geçmiş saga telafiye döner; stock.release.requested saga'nın korelasyonuyla outbox'a yazılır")
    void givenStockReserveTimedOut_whenRun_thenReleaseRequestedWithSagaCorrelation() {
        // Given
        createWithCorrelation(CheckoutSagaScenarios.started());

        // When
        final int due = sagaTimeoutJob.run();

        // Then
        assertThat(due).isEqualTo(1);
        final CheckoutSaga saga = checkoutSagaReadPort.findById(ORDER_ID).orElseThrow();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RELEASE);
        assertThat(saga.getCancellationReason()).contains(CancellationReason.SAGA_TIMEOUT);

        final OutboxAssert.OutboxRow release = OutboxAssert.of(jdbcTemplate).hasEvent(ORDER_ID.value().toString(),
                EventDefinitions.STOCK_RELEASE_REQUESTED.eventType());
        assertThat(JsonPath.<String>read(release.payload(), "$.metadata.correlationId")).isEqualTo(CORRELATION_ID);
    }

    @Test
    @DisplayName("T4'te süresi geçmiş saga'nın komutu yeniden gönderilir: aynı adım, ikinci deneme, yeni süre")
    void givenCaptureTimedOut_whenRun_thenCaptureRequestedAgain() {
        // Given
        createWithCorrelation(CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE));

        // When
        sagaTimeoutJob.run();

        // Then
        final CheckoutSaga saga = checkoutSagaReadPort.findById(ORDER_ID).orElseThrow();
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.PAYMENT_CAPTURE);
        assertThat(saga.getStepAttempts()).isEqualTo(2);
        assertThat(saga.getStepDeadline()).hasValueSatisfying(deadline -> assertThat(deadline).isAfter(Instant.now()));
        OutboxAssert.of(jdbcTemplate).hasEvent(ORDER_ID.value().toString(), EventDefinitions.PAYMENT_CAPTURE_REQUESTED.eventType());
    }

    @Test
    @DisplayName("Deneme sınırındaki saga takılır: komut çıkmaz, ERROR yazılır, orderflow.saga.stuck{step} bir artar")
    void givenLastAttemptTimedOut_whenRun_thenStuckAndCounted() {
        // Given
        final CheckoutSaga atLastAttempt = CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE);
        for (int attempt = 1; attempt < OrchestratorValidTestData.MAX_STEP_ATTEMPTS; attempt++) {
            atLastAttempt.onTimeout(atLastAttempt.getStepDeadline().orElseThrow(), OrchestratorValidTestData.POLICY);
        }
        createWithCorrelation(atLastAttempt);
        final double stuckBefore = stuckCount();

        // When
        sagaTimeoutJob.run();

        // Then
        final CheckoutSaga saga = checkoutSagaReadPort.findById(ORDER_ID).orElseThrow();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(saga.getStepDeadline()).isEmpty();
        assertThat(stuckCount()).isEqualTo(stuckBefore + 1);
        assertThat(logTracker.findMessage(Level.ERROR, "Checkout saga stuck, step will not be sent again orderId=" + ORDER_ID.value())).isPresent();
        OutboxAssert.of(jdbcTemplate).hasNoEvent(ORDER_ID.value().toString());

        // Takılmış saga'nın süresi yok: sonraki tarama onu seçmez, sayaç bir daha artmaz.
        assertThat(sagaTimeoutJob.run()).isZero();
        assertThat(stuckCount()).isEqualTo(stuckBefore + 1);
    }

    @Test
    @DisplayName("Süresi dolmamış saga seçilmez ve değişmez")
    void givenDeadlineInFuture_whenRun_thenUntouched() {
        // Given
        final CheckoutSaga notDue = new CheckoutSagaBuilder()
                .withValidValues()
                .withStepDeadline(Instant.now().plus(Duration.ofHours(1)))
                .build();

        checkoutSagaSavePort.create(notDue);

        // When
        final int due = sagaTimeoutJob.run();

        // Then
        assertThat(due).isZero();
        final CheckoutSaga saga = checkoutSagaReadPort.findById(ORDER_ID).orElseThrow();
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RESERVE);
        assertThat(saga.getVersion()).isZero();
        OutboxAssert.of(jdbcTemplate).hasNoEvent(ORDER_ID.value().toString());
    }

    // order.created'ın listener'ındaki gibi: saga MDC'deki korelasyonla kaydedilir (correlation_id).
    private void createWithCorrelation(final CheckoutSaga saga) {
        MDC.put(MdcKeys.CORRELATION_ID, CORRELATION_ID);
        try {
            checkoutSagaSavePort.create(saga);
        } finally {
            MDC.remove(MdcKeys.CORRELATION_ID);
        }
    }

    private double stuckCount() {
        return meterRegistry.counter(SagaTimeoutJob.STUCK_COUNTER, "step", CheckoutSagaStep.PAYMENT_CAPTURE.name()).count();
    }
}
