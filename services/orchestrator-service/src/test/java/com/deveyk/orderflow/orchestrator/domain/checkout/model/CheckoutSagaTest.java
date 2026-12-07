package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.InvalidSagaStateException;
import com.deveyk.orderflow.orchestrator.testsupport.CheckoutSagaScenarios;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.orchestrator.testsupport.builder.CheckoutSagaBuilder;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.POLICY;
import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.STEP_TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// checkout-saga.md §3 (ileri akış ve telafi), §5 (saga tarafının durum koruması) ve §6 (timeout) satır satır.
class CheckoutSagaTest {

    // Senaryoların son değişikliği en geç NOW + 30 s'de (C3: T3'teki timeout); cevaplar ondan sonra gelir.
    private static final Instant LATER = NOW.plusSeconds(35);
    private static final UUID MESSAGE_ID = UUID.fromString("0198a1b2-0000-7000-8000-00000000e401");

    // ---------------------------------------------------------------- başlangıç (T1)

    @Test
    @DisplayName("order.created saga'yı RUNNING · T2'de kurar; T1 SUCCEEDED, T2 STARTED; süre 30 s, ilk gönderim")
    void givenOrderCreated_whenStart_thenRunningAtT2() {
        // When
        final CheckoutSaga saga = CheckoutSaga.start(OrchestratorValidTestData.Order.ORDER_ID, OrchestratorValidTestData.Customer.CUSTOMER_ID,
                OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY, MESSAGE_ID, NOW, POLICY);

        // Then
        assertThat(saga.getId()).isEqualTo(OrchestratorValidTestData.Order.ORDER_ID);
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RESERVE);
        assertThat(saga.getCancellationReason()).isEmpty();
        assertThat(saga.getStepDeadline()).contains(NOW.plus(STEP_TIMEOUT));
        assertThat(saga.getStepAttempts()).isEqualTo(1);
        assertThat(saga.getStartedAt()).isEqualTo(NOW);
        assertThat(saga.getHistory()).containsExactly(
                new SagaStepRecord(CheckoutSagaStep.ORDER_CREATED, SagaStepStatus.SUCCEEDED, MESSAGE_ID, null, NOW),
                new SagaStepRecord(CheckoutSagaStep.STOCK_RESERVE, SagaStepStatus.STARTED, null, null, NOW)
        );
        assertThat(saga.pendingCommand()).as("T2'nin komutu satırlarla, handler'dan gider").isEmpty();
    }

    @Test
    @DisplayName("Mesaj kimliği olmadan saga kurulamaz: geçmiş T1'i neyin başlattığını bilmeli")
    void givenNoMessageId_whenStart_thenMessageIdRequired() {
        // When / Then
        assertThatThrownBy(() -> CheckoutSaga.start(OrchestratorValidTestData.Order.ORDER_ID, OrchestratorValidTestData.Customer.CUSTOMER_ID,
                OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY, null, NOW, POLICY))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.MESSAGE_ID_REQUIRED));
    }

    // ---------------------------------------------------------------- §3 ileri akış ve telafi

    // İleri akış: cevap saga'yı bir sonraki adıma taşır.
    static Stream<Arguments> forwardReplies() {
        return Stream.of(
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE, reply("stock.reserved", s -> s.onStockReserved(MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.PAYMENT_AUTHORIZE),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE, reply("payment.authorized", s -> s.onPaymentAuthorized(MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.PAYMENT_CAPTURE),
                Arguments.of(CheckoutSagaStep.PAYMENT_CAPTURE, reply("payment.captured", s -> s.onPaymentCaptured(MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.ORDER_COMPLETE));
    }

    @ParameterizedTest(name = "{0} + {1} → {2}")
    @MethodSource("forwardReplies")
    @DisplayName("İleri akışta cevap saga'yı bir sonraki adıma taşır; yeni adım ilk gönderimiyle ve 30 s'lik süresiyle başlar")
    void givenForwardStep_whenReply_thenNextStep(final CheckoutSagaStep step, final Predicate<CheckoutSaga> reply,
                                                 final CheckoutSagaStep nextStep) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);

        // When
        final boolean moved = reply.test(saga);

        // Then
        assertThat(moved).isTrue();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(saga.getCurrentStep()).contains(nextStep);
        assertThat(saga.getCancellationReason()).isEmpty();
        assertThat(saga.getStepDeadline()).contains(LATER.plus(STEP_TIMEOUT));
        assertThat(saga.getStepAttempts()).isEqualTo(1);
        assertThat(saga.getLastModifiedAt()).isEqualTo(LATER);
    }

    // Ret: telafi başlar, ret sebebi iptal sebebine çevrilir.
    static Stream<Arguments> rejectionReplies() {
        return Stream.of(
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE,
                        reply("stock.reserve.failed INSUFFICIENT_STOCK", s -> s.onStockReserveFailed(StockRejectionReason.INSUFFICIENT_STOCK, MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.ORDER_CANCEL, CancellationReason.INSUFFICIENT_STOCK),
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE,
                        reply("stock.reserve.failed PRICE_CHANGED", s -> s.onStockReserveFailed(StockRejectionReason.PRICE_CHANGED, MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.ORDER_CANCEL, CancellationReason.PRICE_CHANGED),
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE,
                        reply("stock.reserve.failed UNKNOWN_PRODUCT", s -> s.onStockReserveFailed(StockRejectionReason.UNKNOWN_PRODUCT, MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.ORDER_CANCEL, CancellationReason.UNKNOWN_PRODUCT),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE,
                        reply("payment.authorize.failed INSUFFICIENT_FUNDS", s -> s.onPaymentAuthorizeFailed(PaymentDeclineReason.INSUFFICIENT_FUNDS, MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.STOCK_RELEASE, CancellationReason.PAYMENT_DECLINED),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE,
                        reply("payment.authorize.failed WALLET_NOT_FOUND", s -> s.onPaymentAuthorizeFailed(PaymentDeclineReason.WALLET_NOT_FOUND, MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.STOCK_RELEASE, CancellationReason.PAYMENT_DECLINED));
    }

    @ParameterizedTest(name = "{0} + {1} → {2} ({3})")
    @MethodSource("rejectionReplies")
    @DisplayName("Ret cevabı telafiyi başlatır: saga COMPENSATING, iptal sebebi kaydedilir, telafi adımı 30 s'lik süresiyle başlar")
    void givenForwardStep_whenRejected_thenCompensationStarted(final CheckoutSagaStep step, final Predicate<CheckoutSaga> reply,
                                                               final CheckoutSagaStep compensation, final CancellationReason reason) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);

        // When
        final boolean moved = reply.test(saga);

        // Then
        assertThat(moved).isTrue();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(saga.getCurrentStep()).contains(compensation);
        assertThat(saga.getCancellationReason()).contains(reason);
        assertThat(saga.getStepDeadline()).contains(LATER.plus(STEP_TIMEOUT));
        assertThat(saga.getStepAttempts()).isEqualTo(1);
        assertThat(saga.getLastModifiedAt()).isEqualTo(LATER);
    }

    // Telafi bir adım geri gider: C3 → C2 → C1.
    static Stream<Arguments> compensationReplies() {
        return Stream.of(
                Arguments.of(CheckoutSagaStep.PAYMENT_VOID, reply("payment.voided", s -> s.onPaymentVoided(MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.STOCK_RELEASE),
                Arguments.of(CheckoutSagaStep.STOCK_RELEASE, reply("stock.released", s -> s.onStockReleased(MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.ORDER_CANCEL));
    }

    @ParameterizedTest(name = "{0} + {1} → {2}")
    @MethodSource("compensationReplies")
    @DisplayName("Telafide cevap bir önceki telafi adımına geçer; iptal sebebi değişmez")
    void givenCompensationStep_whenReply_thenPreviousCompensationStep(final CheckoutSagaStep step, final Predicate<CheckoutSaga> reply,
                                                                      final CheckoutSagaStep nextStep) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);
        final Optional<CancellationReason> reason = saga.getCancellationReason();

        // When
        final boolean moved = reply.test(saga);

        // Then
        assertThat(moved).isTrue();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(saga.getCurrentStep()).contains(nextStep);
        assertThat(saga.getCancellationReason()).isEqualTo(reason);
        assertThat(saga.getStepDeadline()).contains(LATER.plus(STEP_TIMEOUT));
        assertThat(saga.getStepAttempts()).isEqualTo(1);
    }

    @Test
    @DisplayName("T5'te order.completed saga'yı bitirir: COMPLETED, adım, süre ve bekleyen komut yok")
    void givenOrderComplete_whenOrderCompleted_thenCompleted() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.ORDER_COMPLETE);

        // When
        final boolean moved = saga.onOrderCompleted(MESSAGE_ID, LATER, POLICY);

        // Then
        assertThat(moved).isTrue();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPLETED);
        assertThat(saga.getCurrentStep()).isEmpty();
        assertThat(saga.getCancellationReason()).isEmpty();
        assertThat(saga.getStepDeadline()).isEmpty();
        assertThat(saga.pendingCommand()).isEmpty();
        assertThat(saga.getLastModifiedAt()).isEqualTo(LATER);
    }

    @Test
    @DisplayName("C1'de order.cancelled saga'yı bitirir: CANCELLED, ilk iptal sebebi kalır, adım, süre ve bekleyen komut yok")
    void givenOrderCancel_whenOrderCancelled_thenCancelled() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.ORDER_CANCEL);

        // When
        final boolean moved = saga.onOrderCancelled(MESSAGE_ID, LATER, POLICY);

        // Then
        assertThat(moved).isTrue();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.CANCELLED);
        assertThat(saga.getCurrentStep()).isEmpty();
        assertThat(saga.getCancellationReason()).contains(CancellationReason.INSUFFICIENT_STOCK);
        assertThat(saga.getStepDeadline()).isEmpty();
        assertThat(saga.pendingCommand()).isEmpty();
        assertThat(saga.getLastModifiedAt()).isEqualTo(LATER);
    }

    static Stream<Arguments> pendingCommands() {
        final OrderId orderId = OrchestratorValidTestData.Order.ORDER_ID;
        return Stream.of(
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE, new SagaCommand.AuthorizePayment(orderId, OrchestratorValidTestData.Customer.CUSTOMER_ID, OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY)),
                Arguments.of(CheckoutSagaStep.PAYMENT_CAPTURE, new SagaCommand.CapturePayment(orderId)),
                Arguments.of(CheckoutSagaStep.ORDER_COMPLETE, new SagaCommand.CompleteOrder(orderId)),
                Arguments.of(CheckoutSagaStep.PAYMENT_VOID, new SagaCommand.VoidPayment(orderId)),
                Arguments.of(CheckoutSagaStep.STOCK_RELEASE, new SagaCommand.ReleaseStock(orderId)),
                Arguments.of(CheckoutSagaStep.ORDER_CANCEL, new SagaCommand.CancelOrder(orderId, CancellationReason.INSUFFICIENT_STOCK)));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("pendingCommands")
    @DisplayName("Beklenen adımın komutu: cevaptan ya da timeout'tan sonra gönderilecek olan")
    void givenWaitingStep_whenPendingCommand_thenCommandOfStep(final CheckoutSagaStep step, final SagaCommand expected) {
        // When / Then
        assertThat(CheckoutSagaScenarios.at(step).pendingCommand()).contains(expected);
    }

    @Test
    @DisplayName("Başarılı cevap geçmişe yoldaki adımın SUCCEEDED'ını (cevabın eventId'siyle) ve yeni adımın STARTED'ını yazar")
    void givenStockReserved_whenReply_thenSucceededAndNextStartedRecorded() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE);

        // When
        saga.onStockReserved(MESSAGE_ID, LATER, POLICY);

        // Then
        assertThat(lastTwo(saga)).containsExactly(
                new SagaStepRecord(CheckoutSagaStep.STOCK_RESERVE, SagaStepStatus.SUCCEEDED, MESSAGE_ID, null, LATER),
                new SagaStepRecord(CheckoutSagaStep.PAYMENT_AUTHORIZE, SagaStepStatus.STARTED, null, null, LATER));
    }

    @Test
    @DisplayName("Ret cevabı yoldaki adımı ret sebebiyle FAILED yazar ve telafi adımını başlatır")
    void givenStockReserveFailed_whenReply_thenFailedWithReasonAndCompensationStarted() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE);

        // When
        saga.onStockReserveFailed(StockRejectionReason.PRICE_CHANGED, MESSAGE_ID, LATER, POLICY);

        // Then
        assertThat(lastTwo(saga)).containsExactly(
                new SagaStepRecord(CheckoutSagaStep.STOCK_RESERVE, SagaStepStatus.FAILED, MESSAGE_ID, "PRICE_CHANGED", LATER),
                new SagaStepRecord(CheckoutSagaStep.ORDER_CANCEL, SagaStepStatus.STARTED, null, null, LATER));
    }

    @Test
    @DisplayName("Telafide ilk sebep kalır: T2 timeout'unun SAGA_TIMEOUT'u stok iade edilince de iptal sebebidir")
    void givenTimeoutReason_whenCompensationContinues_thenFirstReasonKept() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.started();
        saga.onTimeout(NOW.plus(STEP_TIMEOUT), POLICY);

        // When
        saga.onStockReleased(MESSAGE_ID, LATER, POLICY);

        // Then
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.ORDER_CANCEL);
        assertThat(saga.getCancellationReason()).contains(CancellationReason.SAGA_TIMEOUT);
    }

    @Test
    @DisplayName("Ret sebebi olmayan ret cevabı kabul edilmez: REPLY_REASON_REQUIRED")
    void givenNoReason_whenStockReserveFailed_thenReasonRequired() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE);

        // When / Then
        assertThatThrownBy(() -> saga.onStockReserveFailed(null, MESSAGE_ID, LATER, POLICY))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.REPLY_REASON_REQUIRED));
    }

    // ---------------------------------------------------------------- §5 durum koruması

    @Test
    @DisplayName("Geçilmiş adımın cevabı (tekrar gelen stock.reserved) yok sayılır: false, saga ve geçmiş değişmez")
    void givenPassedStep_whenReplyAgain_thenIgnored() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_AUTHORIZE);
        final List<SagaStepRecord> history = saga.getHistory();

        // When
        final boolean moved = saga.onStockReserved(MESSAGE_ID, LATER, POLICY);

        // Then
        assertThat(moved).isFalse();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.PAYMENT_AUTHORIZE);
        assertThat(saga.getHistory()).isEqualTo(history);
        assertThat(saga.getLastModifiedAt()).isEqualTo(NOW);
    }

    static Stream<Named<Predicate<CheckoutSaga>>> lateReserveReplies() {
        return Stream.of(
                reply("stock.reserved", s -> s.onStockReserved(MESSAGE_ID, LATER, POLICY)),
                reply("stock.reserve.failed RESERVATION_CLOSED", s -> s.onStockReserveFailed(StockRejectionReason.RESERVATION_CLOSED, MESSAGE_ID, LATER, POLICY)),
                reply("stock.reserve.failed INSUFFICIENT_STOCK", s -> s.onStockReserveFailed(StockRejectionReason.INSUFFICIENT_STOCK, MESSAGE_ID, LATER, POLICY)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lateReserveReplies")
    @DisplayName("T2 timeout'undan sonra (C2) geç gelen reserve cevabı yok sayılır; etkisini yoldaki release geri alır")
    void givenCompensationAfterT2Timeout_whenLateReserveReply_thenIgnored(final Predicate<CheckoutSaga> reply) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.started();
        saga.onTimeout(NOW.plus(STEP_TIMEOUT), POLICY);

        // When
        final boolean moved = reply.test(saga);

        // Then
        assertThat(moved).isFalse();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RELEASE);
    }

    @Test
    @DisplayName("Bitmiş saga'ya tekrar gelen son cevap yok sayılır")
    void givenCompletedSaga_whenOrderCompletedAgain_thenIgnored() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.completed();

        // When
        final boolean moved = saga.onOrderCompleted(MESSAGE_ID, LATER, POLICY);

        // Then
        assertThat(moved).isFalse();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPLETED);
    }

    static Stream<Arguments> unexpectedReplies() {
        return Stream.of(
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE,
                        reply("payment.captured", s -> s.onPaymentCaptured(MESSAGE_ID, LATER, POLICY))),
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE,
                        reply("order.cancelled", s -> s.onOrderCancelled(MESSAGE_ID, LATER, POLICY))),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE,
                        reply("payment.voided", s -> s.onPaymentVoided(MESSAGE_ID, LATER, POLICY))),
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE,
                        reply("stock.reserve.failed RESERVATION_CLOSED", s -> s.onStockReserveFailed(StockRejectionReason.RESERVATION_CLOSED, MESSAGE_ID, LATER, POLICY))),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE,
                        reply("payment.authorize.failed PAYMENT_CLOSED", s -> s.onPaymentAuthorizeFailed(PaymentDeclineReason.PAYMENT_CLOSED, MESSAGE_ID, LATER, POLICY)))
        );
    }

    @ParameterizedTest(name = "{0} + {1}")
    @MethodSource("unexpectedReplies")
    @DisplayName("Komutu hiç gönderilmemiş adımın cevabı ya da ileri akışta 'kapanmış' reddi InvalidSagaStateException'dır; saga değişmez")
    void givenUnexpectedReply_whenReply_thenInvalidSagaState(final CheckoutSagaStep step, final Predicate<CheckoutSaga> reply) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);
        final int historySize = saga.getHistory().size();

        // When / Then
        assertThatThrownBy(() -> reply.test(saga))
                .isInstanceOfSatisfying(InvalidSagaStateException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.INVALID_SAGA_STATE));
        assertThat(saga.getCurrentStep()).contains(step);
        assertThat(saga.getHistory()).hasSize(historySize);
    }

    // ---------------------------------------------------------------- §6 timeout

    @Test
    @DisplayName("Süre dolmadıysa timeout bir şey değiştirmez")
    void givenDeadlineNotReached_whenTimeout_thenNotDue() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE);

        // When
        final TimeoutOutcome outcome = saga.onTimeout(NOW.plus(STEP_TIMEOUT).minusMillis(1), POLICY);

        // Then
        assertThat(outcome).isEqualTo(TimeoutOutcome.NOT_DUE);
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RESERVE);
        assertThat(saga.getHistory()).hasSize(2);
    }

    static Stream<Arguments> reversibleTimeouts() {
        return Stream.of(
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE, CheckoutSagaStep.STOCK_RELEASE),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE, CheckoutSagaStep.PAYMENT_VOID));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("reversibleTimeouts")
    @DisplayName("Geri alınabilir adımda (T2, T3) timeout telafiye döner: SAGA_TIMEOUT, adım FAILED, telafi STARTED")
    void givenReversibleStep_whenTimeout_thenCompensationStarted(final CheckoutSagaStep step, final CheckoutSagaStep compensation) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);
        final Instant due = NOW.plus(STEP_TIMEOUT);

        // When
        final TimeoutOutcome outcome = saga.onTimeout(due, POLICY);

        // Then
        assertThat(outcome).isEqualTo(TimeoutOutcome.COMPENSATION_STARTED);
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(saga.getCurrentStep()).contains(compensation);
        assertThat(saga.getCancellationReason()).contains(CancellationReason.SAGA_TIMEOUT);
        assertThat(saga.getStepDeadline()).contains(due.plus(STEP_TIMEOUT));
        assertThat(lastTwo(saga)).containsExactly(
                new SagaStepRecord(step, SagaStepStatus.FAILED, null, "SAGA_TIMEOUT", due),
                new SagaStepRecord(compensation, SagaStepStatus.STARTED, null, null, due)
        );
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = CheckoutSagaStep.class, names = {"PAYMENT_CAPTURE", "ORDER_COMPLETE", "ORDER_CANCEL", "STOCK_RELEASE", "PAYMENT_VOID"})
    @DisplayName("Sadece ileri giden adımda timeout aynı komutu yeniden gönderir: ikinci gönderim, yeni süre")
    void givenForwardOnlyStep_whenTimeout_thenRetried(final CheckoutSagaStep step) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);
        final SagaStatus status = saga.getStatus();
        final Instant due = saga.getStepDeadline().orElseThrow();

        // When
        final TimeoutOutcome outcome = saga.onTimeout(due, POLICY);

        // Then
        assertThat(outcome).isEqualTo(TimeoutOutcome.RETRIED);
        assertThat(saga.getStatus()).isEqualTo(status);
        assertThat(saga.getCurrentStep()).contains(step);
        assertThat(saga.getStepAttempts()).isEqualTo(2);
        assertThat(saga.getStepDeadline()).contains(due.plus(STEP_TIMEOUT));
        assertThat(lastTwo(saga)).containsExactly(
                new SagaStepRecord(step, SagaStepStatus.FAILED, null, "SAGA_TIMEOUT", due),
                new SagaStepRecord(step, SagaStepStatus.STARTED, null, null, due)
        );
    }

    @Test
    @DisplayName("Deneme sınırında saga takılır: süre kalkar, zamanlayıcı onu artık seçmez")
    void givenMaxAttemptsReached_whenTimeout_thenStuck() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE);
        for (int attempt = 1; attempt < OrchestratorValidTestData.MAX_STEP_ATTEMPTS; attempt++) {
            saga.onTimeout(saga.getStepDeadline().orElseThrow(), POLICY);
        }
        final Instant due = saga.getStepDeadline().orElseThrow();

        // When
        final TimeoutOutcome outcome = saga.onTimeout(due, POLICY);

        // Then
        assertThat(outcome).isEqualTo(TimeoutOutcome.STUCK);
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.PAYMENT_CAPTURE);
        assertThat(saga.getStepAttempts()).isEqualTo(OrchestratorValidTestData.MAX_STEP_ATTEMPTS);
        assertThat(saga.getStepDeadline()).isEmpty();
        assertThat(saga.getHistory().getLast()).isEqualTo(new SagaStepRecord(CheckoutSagaStep.PAYMENT_CAPTURE, SagaStepStatus.FAILED, null, "SAGA_TIMEOUT", due));
        assertThat(saga.onTimeout(due.plus(STEP_TIMEOUT.multipliedBy(10)), POLICY)).isEqualTo(TimeoutOutcome.NOT_DUE);
    }

    @Test
    @DisplayName("Yeniden gönderimden sonra gelen cevap saga'yı ilerletir; yeni adım yine ilk gönderimle başlar")
    void givenRetriedStep_whenReply_thenNextStepStartsWithFirstAttempt() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.PAYMENT_CAPTURE);
        saga.onTimeout(saga.getStepDeadline().orElseThrow(), POLICY);

        // When
        saga.onPaymentCaptured(MESSAGE_ID, LATER, POLICY);

        // Then
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.ORDER_COMPLETE);
        assertThat(saga.getStepAttempts()).isEqualTo(1);
    }

    @Test
    @DisplayName("Bitmiş saga'nın süresi yoktur: timeout bir şey değiştirmez")
    void givenCancelledSaga_whenTimeout_thenNotDue() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.cancelled();

        // When / Then
        assertThat(saga.onTimeout(NOW.plus(STEP_TIMEOUT.multipliedBy(10)), POLICY)).isEqualTo(TimeoutOutcome.NOT_DUE);
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.CANCELLED);
    }

    // ---------------------------------------------------------------- §4 müşterinin iptal isteği

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = CheckoutSagaStep.class, names = {"STOCK_RESERVE", "PAYMENT_AUTHORIZE"})
    @DisplayName("T2 / T3'te iptal isteği kabul edilir: işaret konur, yoldaki adım ve süresi değişmez, geçmişe CANCEL_REQUEST SUCCEEDED")
    void givenReversibleStep_whenCancelRequested_thenAcceptedAndReplyAwaited(final CheckoutSagaStep step) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);
        final Optional<Instant> deadline = saga.getStepDeadline();

        // When
        final CancelRequestOutcome outcome = saga.onCancelRequested(MESSAGE_ID, LATER);

        // Then
        assertThat(outcome).isEqualTo(CancelRequestOutcome.ACCEPTED);
        assertThat(outcome.rejectionReason()).isEmpty();
        assertThat(saga.isCancelRequested()).isTrue();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(saga.getCurrentStep()).contains(step);
        assertThat(saga.getStepDeadline()).isEqualTo(deadline);
        assertThat(saga.getCancellationReason()).isEmpty();
        assertThat(saga.getLastModifiedAt()).isEqualTo(LATER);
        assertThat(saga.getHistory().getLast())
                .isEqualTo(new SagaStepRecord(CheckoutSagaStep.CANCEL_REQUEST, SagaStepStatus.SUCCEEDED, MESSAGE_ID, null, LATER));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = CheckoutSagaStep.class, names = {"PAYMENT_CAPTURE", "ORDER_COMPLETE"})
    @DisplayName("Capture komutu gönderildiyse (T4, T5) istek reddedilir: ALREADY_CAPTURED; saga devam eder, ret geçmişe yazılır")
    void givenCaptureSent_whenCancelRequested_thenRejectedAlreadyCaptured(final CheckoutSagaStep step) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);

        // When
        final CancelRequestOutcome outcome = saga.onCancelRequested(MESSAGE_ID, LATER);

        // Then
        assertThat(outcome).isEqualTo(CancelRequestOutcome.REJECTED_ALREADY_CAPTURED);
        assertThat(outcome.rejectionReason()).contains(CancelRejectionReason.ALREADY_CAPTURED);
        assertThat(saga.isCancelRequested()).isFalse();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.RUNNING);
        assertThat(saga.getCurrentStep()).contains(step);
        assertThat(saga.getHistory().getLast())
                .isEqualTo(new SagaStepRecord(CheckoutSagaStep.CANCEL_REQUEST, SagaStepStatus.FAILED, MESSAGE_ID, "ALREADY_CAPTURED", LATER));
    }

    @Test
    @DisplayName("Tamamlanmış saga'ya istek reddedilir: ALREADY_COMPLETED, ret geçmişe yazılır")
    void givenCompletedSaga_whenCancelRequested_thenRejectedAlreadyCompleted() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.completed();

        // When
        final CancelRequestOutcome outcome = saga.onCancelRequested(MESSAGE_ID, LATER);

        // Then
        assertThat(outcome).isEqualTo(CancelRequestOutcome.REJECTED_ALREADY_COMPLETED);
        assertThat(outcome.rejectionReason()).contains(CancelRejectionReason.ALREADY_COMPLETED);
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPLETED);
        assertThat(saga.getHistory().getLast())
                .isEqualTo(new SagaStepRecord(CheckoutSagaStep.CANCEL_REQUEST, SagaStepStatus.FAILED, MESSAGE_ID, "ALREADY_COMPLETED", LATER));
    }

    static Stream<Arguments> ignoredCancelRequests() {
        final CheckoutSaga alreadyRequested = CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE);
        alreadyRequested.onCancelRequested(UUID.randomUUID(), NOW);

        return Stream.of(
                Arguments.of("telafide", CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RELEASE)),
                Arguments.of("iptal edilmiş", CheckoutSagaScenarios.cancelled()),
                Arguments.of("zaten istenmiş (çift tıklama)", alreadyRequested));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ignoredCancelRequests")
    @DisplayName("Telafideki, iptal edilmiş ya da zaten iptal istenmiş saga'da istek yok sayılır: saga ve geçmiş değişmez")
    void givenNothingToCancel_whenCancelRequested_thenIgnored(final String name, final CheckoutSaga saga) {
        // Given
        final int historySize = saga.getHistory().size();
        final Instant lastModifiedAt = saga.getLastModifiedAt();

        // When
        final CancelRequestOutcome outcome = saga.onCancelRequested(MESSAGE_ID, LATER);

        // Then
        assertThat(outcome).isEqualTo(CancelRequestOutcome.IGNORED);
        assertThat(saga.getHistory()).hasSize(historySize);
        assertThat(saga.getLastModifiedAt()).isEqualTo(lastModifiedAt);
    }

    static Stream<Arguments> repliesAfterCancelRequest() {
        return Stream.of(
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE, reply("stock.reserved", s -> s.onStockReserved(MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.STOCK_RELEASE),
                Arguments.of(CheckoutSagaStep.STOCK_RESERVE,
                        reply("stock.reserve.failed", s -> s.onStockReserveFailed(StockRejectionReason.INSUFFICIENT_STOCK, MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.ORDER_CANCEL),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE, reply("payment.authorized", s -> s.onPaymentAuthorized(MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.PAYMENT_VOID),
                Arguments.of(CheckoutSagaStep.PAYMENT_AUTHORIZE,
                        reply("payment.authorize.failed", s -> s.onPaymentAuthorizeFailed(PaymentDeclineReason.INSUFFICIENT_FUNDS, MESSAGE_ID, LATER, POLICY)),
                        CheckoutSagaStep.STOCK_RELEASE));
    }

    @ParameterizedTest(name = "{0} + {1} → {2}")
    @MethodSource("repliesAfterCancelRequest")
    @DisplayName("İptal istenmiş saga'da yoldaki cevap telafiyi başlatır; sebep CUSTOMER_REQUESTED (ret sebebi de olsa)")
    void givenCancelRequested_whenReplyArrives_thenCompensationWithCustomerRequested(final CheckoutSagaStep step, final Predicate<CheckoutSaga> reply,
                                                                                    final CheckoutSagaStep compensation) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);
        saga.onCancelRequested(UUID.randomUUID(), NOW);

        // When
        final boolean moved = reply.test(saga);

        // Then
        assertThat(moved).isTrue();
        assertThat(saga.getStatus()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(saga.getCurrentStep()).contains(compensation);
        assertThat(saga.getCancellationReason()).contains(CancellationReason.CUSTOMER_REQUESTED);
    }

    @Test
    @DisplayName("İptal istenmiş saga'nın C1 komutu CUSTOMER_REQUESTED taşır")
    void givenCancelRequestedAndStockRejected_whenPendingCommand_thenCancelOrderWithCustomerRequested() {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(CheckoutSagaStep.STOCK_RESERVE);
        saga.onCancelRequested(UUID.randomUUID(), NOW);
        saga.onStockReserveFailed(StockRejectionReason.INSUFFICIENT_STOCK, MESSAGE_ID, LATER, POLICY);

        // When / Then
        assertThat(saga.pendingCommand()).contains(new SagaCommand.CancelOrder(saga.getId(), CancellationReason.CUSTOMER_REQUESTED));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("reversibleTimeouts")
    @DisplayName("İptal istenmiş saga'da T2 / T3 timeout'u telafiyi CUSTOMER_REQUESTED ile başlatır; adım yine SAGA_TIMEOUT ile FAILED")
    void givenCancelRequested_whenTimeout_thenCompensationWithCustomerRequested(final CheckoutSagaStep step, final CheckoutSagaStep compensation) {
        // Given
        final CheckoutSaga saga = CheckoutSagaScenarios.at(step);
        saga.onCancelRequested(UUID.randomUUID(), NOW);
        final Instant due = NOW.plus(STEP_TIMEOUT);

        // When
        final TimeoutOutcome outcome = saga.onTimeout(due, POLICY);

        // Then
        assertThat(outcome).isEqualTo(TimeoutOutcome.COMPENSATION_STARTED);
        assertThat(saga.getCurrentStep()).contains(compensation);
        assertThat(saga.getCancellationReason()).contains(CancellationReason.CUSTOMER_REQUESTED);
        assertThat(lastTwo(saga)).containsExactly(
                new SagaStepRecord(step, SagaStepStatus.FAILED, null, "SAGA_TIMEOUT", due),
                new SagaStepRecord(compensation, SagaStepStatus.STARTED, null, null, due)
        );
    }

    // ---------------------------------------------------------------- rehydrate: yapısal kurallar

    @Test
    @DisplayName("Geçerli alanlarla rehydrate edilen saga okunduğu gibidir")
    void givenValidFields_whenRehydrate_thenSagaAsStored() {
        // When
        final CheckoutSaga saga = new CheckoutSagaBuilder()
                .withValidValues()
                .withVersion(3L)
                .build();

        // Then
        assertThat(saga.getCurrentStep()).contains(CheckoutSagaStep.STOCK_RESERVE);
        assertThat(saga.getVersion()).isEqualTo(3L);
    }

    static Stream<Arguments> stepsNotAllowed() {
        return Stream.of(
                Arguments.of(SagaStatus.RUNNING, CheckoutSagaStep.ORDER_CANCEL),
                Arguments.of(SagaStatus.RUNNING, CheckoutSagaStep.ORDER_CREATED),
                Arguments.of(SagaStatus.RUNNING, null),
                Arguments.of(SagaStatus.COMPLETED, CheckoutSagaStep.ORDER_COMPLETE));
    }

    @ParameterizedTest(name = "{0} · {1}")
    @MethodSource("stepsNotAllowed")
    @DisplayName("Durumla uyuşmayan adım reddedilir: STEP_NOT_ALLOWED")
    void givenStepNotAllowedByStatus_whenRehydrate_thenRejected(final SagaStatus status, final CheckoutSagaStep step) {
        // When / Then
        assertThatThrownBy(() -> new CheckoutSagaBuilder()
                        .withValidValues()
                        .withStatus(status)
                        .withCurrentStep(step)
                        .withStepDeadline(null)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.STEP_NOT_ALLOWED));
    }

    @Test
    @DisplayName("Telafideki saga'nın iptal sebebi olmalı; ileri akıştakinin olamaz")
    void givenReasonMismatch_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new CheckoutSagaBuilder()
                        .withValidValues()
                        .withStatus(SagaStatus.COMPENSATING)
                        .withCurrentStep(CheckoutSagaStep.STOCK_RELEASE)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.CANCELLATION_REASON_REQUIRED));

        assertThatThrownBy(() -> new CheckoutSagaBuilder()
                        .withValidValues()
                        .withCancellationReason(CancellationReason.SAGA_TIMEOUT)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.CANCELLATION_REASON_NOT_ALLOWED));
    }

    @Test
    @DisplayName("Bitmiş saga'nın süresi olamaz")
    void givenFinalSagaWithDeadline_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new CheckoutSagaBuilder()
                        .withValidValues()
                        .withStatus(SagaStatus.COMPLETED)
                        .withCurrentStep(null)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.STEP_DEADLINE_NOT_ALLOWED));
    }

    @Test
    @DisplayName("Geçmişi boş ya da tutarı sıfır saga okunamaz")
    void givenEmptyHistoryOrZeroAmount_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new CheckoutSagaBuilder()
                        .withValidValues()
                        .withHistory(List.of())
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.HISTORY_REQUIRED));

        assertThatThrownBy(() -> new CheckoutSagaBuilder()
                        .withValidValues()
                        .withTotalAmount(OrchestratorValidTestData.tryAmount("0.00"))
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.TOTAL_AMOUNT_MUST_BE_POSITIVE));
    }

    @Test
    @DisplayName("Kabul edilmiş iptal isteği tamamlanmış ya da capture'ı geçmiş saga'da olamaz: CANCEL_REQUEST_NOT_ALLOWED")
    void givenCancelRequestedAfterCapture_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new CheckoutSagaBuilder()
                        .withValidValues()
                        .withCancelRequested(true)
                        .withCurrentStep(CheckoutSagaStep.PAYMENT_CAPTURE)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.CANCEL_REQUEST_NOT_ALLOWED));

        assertThatThrownBy(() -> new CheckoutSagaBuilder()
                        .withValidValues()
                        .withCancelRequested(true)
                        .withStatus(SagaStatus.COMPLETED)
                        .withCurrentStep(null)
                        .withStepDeadline(null)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.CANCEL_REQUEST_NOT_ALLOWED));
    }

    @Test
    @DisplayName("İptal isteği saga'nın beklediği bir adım olamaz: STEP_NOT_ALLOWED")
    void givenCancelRequestAsCurrentStep_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new CheckoutSagaBuilder()
                        .withValidValues()
                        .withCurrentStep(CheckoutSagaStep.CANCEL_REQUEST)
                        .build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(CheckoutSagaErrorCode.STEP_NOT_ALLOWED));
    }

    // Parametreli testlerde cevabın adı (rapordaki satır) ve saga'ya uygulanışı birlikte.
    private static Named<Predicate<CheckoutSaga>> reply(final String name, final Predicate<CheckoutSaga> reply) {
        return Named.of(name, reply);
    }

    private static List<SagaStepRecord> lastTwo(final CheckoutSaga saga) {
        final List<SagaStepRecord> history = saga.getHistory();
        return history.subList(history.size() - 2, history.size());
    }
}
