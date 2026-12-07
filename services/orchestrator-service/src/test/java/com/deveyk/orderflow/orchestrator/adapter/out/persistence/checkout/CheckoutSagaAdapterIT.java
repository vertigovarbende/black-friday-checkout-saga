package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import com.deveyk.orderflow.orchestrator.application.checkout.model.DueCheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancellationReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSagaStep;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStatus;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepRecord;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepStatus;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.StockRejectionReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.TimeoutOutcome;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorTestContainerConfiguration;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.orchestrator.testsupport.builder.CheckoutSagaBuilder;
import com.deveyk.orderflow.shared.observability.MdcKeys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.POLICY;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.STEP_TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CheckoutSagaAdapterIT extends OrchestratorTestContainerConfiguration {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;

    @Autowired
    private CheckoutSagaAdapter checkoutSagaAdapter;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Başlayan saga T2'de, süresi ve ilk iki geçmiş kaydıyla (T1, T2) kaydedilip okunur")
    void givenStartedSaga_whenCreate_thenReadBack() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.started();

        // When
        checkoutSagaAdapter.create(saga);

        // Then
        final CheckoutSaga found = checkoutSagaAdapter.findById(ORDER_ID).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(found.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RESERVE);
        assertThat(found.getStepDeadline()).contains(NOW.plus(STEP_TIMEOUT));
        assertThat(found.getStepAttempts()).isEqualTo(1);
        assertThat(found.getCustomerId()).isEqualTo(OrchestratorValidTestData.Customer.CUSTOMER_ID);
        assertThat(found.getTotalAmount()).isEqualTo(OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY);
        assertThat(found.getHistory()).containsExactlyElementsOf(saga.getHistory());
        assertThat(found.getVersion()).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sagasInEveryState")
    @DisplayName("Her durumdaki saga (bekleyen adım, sebep, süre, geçmiş) yazıldığı gibi okunur; CHECK'ler domain'in kurallarıyla çelişmez")
    void givenSagaInState_whenCreate_thenReadBackUnchanged(final CheckoutSaga saga) {
        // When
        checkoutSagaAdapter.create(saga);

        // Then
        assertThat(checkoutSagaAdapter.findById(ORDER_ID).orElseThrow()).usingRecursiveComparison().isEqualTo(saga);
    }

    @Test
    @DisplayName("Saga order.created'ın korelasyonuyla (MDC) kaydedilir")
    void givenCorrelationIdInMdc_whenCreate_thenCorrelationIdStored() {
        // Given
        MDC.put(MdcKeys.CORRELATION_ID, "black-friday-checkout-1");

        // When
        try {
            checkoutSagaAdapter.create(CheckoutSagaScenarios.started());
        } finally {
            MDC.remove(MdcKeys.CORRELATION_ID);
        }

        // Then
        assertThat(jdbcTemplate.queryForObject("SELECT correlation_id FROM checkout_sagas WHERE id = ?", String.class, ORDER_ID.value()))
                .isEqualTo("black-friday-checkout-1");
    }

    @Test
    @DisplayName("Aynı sipariş için ikinci saga oluşturulamaz (PK = orderId)")
    void givenExistingSaga_whenCreateAgain_thenDataIntegrityViolation() {
        // Given
        checkoutSagaAdapter.create(CheckoutSagaScenarios.started());

        // When / Then
        assertThatThrownBy(() -> checkoutSagaAdapter.create(CheckoutSagaScenarios.started()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Okunup cevap uygulanan saga güncellenir: durum değişir, geçmişe sadece yeni kayıtlar eklenir, sürüm artar")
    void givenReadAndReplyApplied_whenUpdate_thenStateUpdatedAndHistoryAppended() {
        // Given
        checkoutSagaAdapter.create(CheckoutSagaScenarios.started());
        final UUID messageId = UUID.randomUUID();
        final Instant later = NOW.plusSeconds(5);

        // When
        transactionTemplate.executeWithoutResult(status -> {
            final CheckoutSaga saga = checkoutSagaAdapter.findById(ORDER_ID).orElseThrow();
            saga.onStockReserved(messageId, later, POLICY);
            checkoutSagaAdapter.update(saga);
        });

        // Then
        final CheckoutSaga found = checkoutSagaAdapter.findById(ORDER_ID).orElseThrow();
        assertThat(found.getCurrentStep()).contains(CheckoutSagaStep.PAYMENT_AUTHORIZE);
        assertThat(found.getStepDeadline()).contains(later.plus(STEP_TIMEOUT));
        assertThat(found.getLastModifiedAt()).isEqualTo(later);
        assertThat(found.getVersion()).isEqualTo(1L);
        assertThat(found.getHistory()).hasSize(4).endsWith(
                SagaStepRecord.succeeded(CheckoutSagaStep.STOCK_RESERVE, messageId, later),
                SagaStepRecord.started(CheckoutSagaStep.PAYMENT_AUTHORIZE, later));
    }

    @Test
    @DisplayName("Kabul edilen iptal isteği işaretiyle ve CANCEL_REQUEST kaydıyla yazılır, okunur")
    void givenCancelRequestAccepted_whenUpdate_thenFlagAndRecordStored() {
        // Given
        checkoutSagaAdapter.create(CheckoutSagaScenarios.started());
        final UUID messageId = UUID.randomUUID();
        final Instant later = NOW.plusSeconds(5);

        // When
        transactionTemplate.executeWithoutResult(status -> {
            final CheckoutSaga saga = checkoutSagaAdapter.findById(ORDER_ID).orElseThrow();
            saga.onCancelRequested(messageId, later);
            checkoutSagaAdapter.update(saga);
        });

        // Then
        final CheckoutSaga found = checkoutSagaAdapter.findById(ORDER_ID).orElseThrow();
        assertThat(found.isCancelRequested()).isTrue();
        assertThat(found.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RESERVE);
        assertThat(found.getHistory()).hasSize(3).endsWith(SagaStepRecord.succeeded(CheckoutSagaStep.CANCEL_REQUEST, messageId, later));
    }

    @Test
    @DisplayName("Timeout'la telafiye dönen saga sebebiyle güncellenir; başarısız adım SAGA_TIMEOUT koduyla geçmişe yazılır")
    void givenTimedOutAtStockReserve_whenUpdate_thenCompensatingWithTimeoutRecord() {
        // Given
        checkoutSagaAdapter.create(CheckoutSagaScenarios.started());
        final Instant due = NOW.plus(STEP_TIMEOUT);

        // When
        transactionTemplate.executeWithoutResult(status -> {
            final CheckoutSaga saga = checkoutSagaAdapter.findById(ORDER_ID).orElseThrow();
            assertThat(saga.onTimeout(due, POLICY)).isEqualTo(TimeoutOutcome.COMPENSATION_STARTED);
            checkoutSagaAdapter.update(saga);
        });

        // Then
        final CheckoutSaga found = checkoutSagaAdapter.findById(ORDER_ID).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(found.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RELEASE);
        assertThat(found.getCancellationReason()).contains(CancellationReason.SAGA_TIMEOUT);
        final List<SagaStepRecord> history = found.getHistory();
        assertThat(history.get(2).status()).isEqualTo(SagaStepStatus.FAILED);
        assertThat(history.get(2).failureCode()).isEqualTo(CancellationReason.SAGA_TIMEOUT.name());
        assertThat(history.get(2).messageId()).isNull();
    }

    @Test
    @DisplayName("Okunduktan sonra başkası güncellediyse OptimisticLockingFailureException; geçmişe bir şey eklenmez")
    void givenConcurrentUpdate_whenUpdateStaleCopy_thenOptimisticLockFailure() {
        // Given
        checkoutSagaAdapter.create(CheckoutSagaScenarios.started());
        final CheckoutSaga stale = checkoutSagaAdapter.findById(ORDER_ID).orElseThrow();
        transactionTemplate.executeWithoutResult(status -> {
            final CheckoutSaga current = checkoutSagaAdapter.findById(ORDER_ID).orElseThrow();
            current.onStockReserved(UUID.randomUUID(), NOW, POLICY);
            checkoutSagaAdapter.update(current);
        });
        stale.onStockReserveFailed(StockRejectionReason.INSUFFICIENT_STOCK, UUID.randomUUID(), NOW, POLICY);

        // When / Then
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> checkoutSagaAdapter.update(stale)))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(checkoutSagaAdapter.findById(ORDER_ID).orElseThrow().getHistory()).hasSize(4);
    }

    @Test
    @DisplayName("findDue süresi dolmuş saga'ları en eski süre önce, limit kadar döner; süresi olmayan ve dolmamış saga gelmez")
    void givenSagasWithDifferentDeadlines_whenFindDue_thenOnlyDueOldestFirst() {
        // Given
        final OrderId older = new OrderId(UUID.randomUUID());
        final OrderId newer = new OrderId(UUID.randomUUID());
        checkoutSagaAdapter.create(sagaWithDeadline(newer, NOW));
        checkoutSagaAdapter.create(sagaWithDeadline(older, NOW.minusSeconds(10)));
        checkoutSagaAdapter.create(sagaWithDeadline(new OrderId(UUID.randomUUID()), Instant.now().plusSeconds(3600)));
        checkoutSagaAdapter.create(CheckoutSagaScenarios.completed());

        // When
        final List<DueCheckoutSaga> due = checkoutSagaAdapter.findDue(Instant.now(), 10);
        final List<DueCheckoutSaga> first = checkoutSagaAdapter.findDue(Instant.now(), 1);

        // Then
        assertThat(due).extracting(DueCheckoutSaga::orderId).containsExactly(older, newer);
        assertThat(first).extracting(DueCheckoutSaga::orderId).containsExactly(older);
        assertThat(due).extracting(DueCheckoutSaga::correlationId).containsOnlyNulls();
    }

    private static CheckoutSaga sagaWithDeadline(final OrderId orderId, final Instant deadline) {
        return new CheckoutSagaBuilder()
                .withValidValues()
                .withId(orderId)
                .withStepDeadline(deadline)
                .build();
    }

    // CheckoutSagaScenarios'un getirebildiği bütün durumlar; hepsi aynı siparişin saga'sı (her test DB'yi temizler).
    private static Stream<Named<CheckoutSaga>> sagasInEveryState() {
        return Stream.of(
                Named.of("RUNNING · STOCK_RESERVE", CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE)),
                Named.of("RUNNING · PAYMENT_AUTHORIZE", CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_AUTHORIZE)),
                Named.of("RUNNING · PAYMENT_CAPTURE", CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE)),
                Named.of("RUNNING · ORDER_COMPLETE", CheckoutSagaScenarios.at(CheckoutSagaStep.ORDER_COMPLETE)),
                Named.of("COMPENSATING · ORDER_CANCEL", CheckoutSagaScenarios.at(CheckoutSagaStep.ORDER_CANCEL)),
                Named.of("COMPENSATING · STOCK_RELEASE", CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RELEASE)),
                Named.of("COMPENSATING · PAYMENT_VOID", CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_VOID)),
                Named.of("COMPLETED", CheckoutSagaScenarios.completed()),
                Named.of("CANCELLED", CheckoutSagaScenarios.cancelled()));
    }
}
