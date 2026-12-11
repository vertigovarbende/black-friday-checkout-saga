package com.deveyk.orderflow.orchestrator.domain.checkout.model;

import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaErrorCode;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.InvalidSagaStateException;
import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;
import com.deveyk.orderflow.shared.domain.AggregateRoot;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

// Bir siparişin checkout saga'sı (checkout-saga.md); kimliği siparişinkidir. Yolda en fazla bir komut vardır:
// currentStep cevabı beklenen adımdır. on… metotları belgenin §3 tablosunun satırlarıdır; true: saga değişti,
// false: cevap yok sayıldı (§5). Gönderilecek komut pendingCommand(); saga komutu kendisi göndermez.
@Getter
public class CheckoutSaga extends AggregateRoot<OrderId> {

    private final OrderId id;
    private final CustomerId customerId;
    private final Money totalAmount;
    private SagaStatus status;
    @Getter(AccessLevel.NONE)
    private CheckoutSagaStep currentStep;           // son durumlarda null
    @Getter(AccessLevel.NONE)
    private CancellationReason cancellationReason;  // ilk kaydedilen sebep; sonra gelen ezmez
    @Getter(AccessLevel.NONE)
    private Instant stepDeadline;                   // son durumlarda ve takılmış saga'da null
    private int stepAttempts;                       // yoldaki komutun kaçıncı gönderimi
    private boolean cancelRequested;                // müşteri iptal istedi (§4): T2 / T3'te yoldaki cevap bekleniyor
    @Getter(AccessLevel.NONE)
    private final List<SagaStepRecord> history;     // sadece ekleme
    private final Instant startedAt;
    private Instant lastModifiedAt;

    @Builder(builderMethodName = "rehydrate", builderClassName = "Rehydrator")
    private CheckoutSaga(final OrderId id,
                         final CustomerId customerId,
                         final Money totalAmount,
                         final SagaStatus status,
                         final CheckoutSagaStep currentStep,
                         final CancellationReason cancellationReason,
                         final Instant stepDeadline,
                         final int stepAttempts,
                         final boolean cancelRequested,
                         final List<SagaStepRecord> history,
                         final Instant startedAt,
                         final Instant lastModifiedAt,
                         final long version) {

        if (id == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.SAGA_ID_REQUIRED);
        }

        if (customerId == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.CUSTOMER_REQUIRED);
        }

        if (totalAmount == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.TOTAL_AMOUNT_REQUIRED);
        }

        if (!totalAmount.isPositive()) {
            throw new DomainValidationException(CheckoutSagaErrorCode.TOTAL_AMOUNT_MUST_BE_POSITIVE);
        }

        if (status == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.SAGA_STATUS_REQUIRED);
        }

        if (!status.allows(currentStep)) {
            throw new DomainValidationException(CheckoutSagaErrorCode.STEP_NOT_ALLOWED, status.name(), currentStep == null ? "-" : currentStep.name());
        }

        if (status.needsCancellationReason() && cancellationReason == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.CANCELLATION_REASON_REQUIRED, status.name());
        }

        if (!status.needsCancellationReason() && cancellationReason != null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.CANCELLATION_REASON_NOT_ALLOWED, status.name());
        }

        if (status.isFinal() && stepDeadline != null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.STEP_DEADLINE_NOT_ALLOWED, status.name());
        }

        if (stepAttempts < 0) {
            throw new DomainValidationException(CheckoutSagaErrorCode.STEP_ATTEMPTS_NEGATIVE, String.valueOf(stepAttempts));
        }

        // Kabul edilmiş istek saga'yı ya geri alınabilir adımda bekletir ya da telafiye götürür; tamamlanamaz.
        if (cancelRequested && !(status.needsCancellationReason() || (status == SagaStatus.RUNNING && isCancellableStep(currentStep)))) {
            throw new DomainValidationException(CheckoutSagaErrorCode.CANCEL_REQUEST_NOT_ALLOWED, status.name(), currentStep == null ? "-" : currentStep.name());
        }

        if (history == null || history.isEmpty() || history.stream().anyMatch(Objects::isNull)) {
            throw new DomainValidationException(CheckoutSagaErrorCode.HISTORY_REQUIRED);
        }

        if (startedAt == null || lastModifiedAt == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.TIMESTAMP_REQUIRED);
        }

        this.id = id;
        this.customerId = customerId;
        this.totalAmount = totalAmount;
        this.status = status;
        this.currentStep = currentStep;
        this.cancellationReason = cancellationReason;
        this.stepDeadline = stepDeadline;
        this.stepAttempts = stepAttempts;
        this.cancelRequested = cancelRequested;
        this.history = new ArrayList<>(history);
        this.startedAt = startedAt;
        this.lastModifiedAt = lastModifiedAt;
        restoreVersion(version);
    }

    // §1 · order.created (T1) → RUNNING T2 (stock.reserve.requested). Komutu satırlarla handler gönderir.
    public static CheckoutSaga start(final OrderId orderId,
                                     final CustomerId customerId,
                                     final Money totalAmount,
                                     final UUID messageId,
                                     final Instant now,
                                     final SagaTimeoutPolicy policy) {

        requireMessageId(messageId);
        requireNow(now);
        requirePolicy(policy);

        final List<SagaStepRecord> history = List.of(
                SagaStepRecord.succeeded(CheckoutSagaStep.ORDER_CREATED, messageId, now),
                SagaStepRecord.started(CheckoutSagaStep.STOCK_RESERVE, now)
        );

        return new CheckoutSaga(orderId, customerId, totalAmount, SagaStatus.RUNNING, CheckoutSagaStep.STOCK_RESERVE, null, policy.deadlineFrom(now), 1, false, history, now, now, 0L);
    }

    // ---------------------------------------------------------------- §3 ileri akış

    // RUNNING T2 + stock.reserved → RUNNING T3 (payment.authorize.requested); iptal istendiyse → C2 (§4)
    public boolean onStockReserved(final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireReply(messageId, now, policy);

        if (!isWaitingFor(CheckoutSagaStep.STOCK_RESERVE)) {
            return false;
        }

        completeCurrentStep(messageId, now);

        if (cancelRequested) {
            startCompensation(CheckoutSagaStep.STOCK_RELEASE, CancellationReason.CUSTOMER_REQUESTED, now, policy);
        } else {
            startStep(CheckoutSagaStep.PAYMENT_AUTHORIZE, now, policy);
        }

        return true;
    }

    // RUNNING T2 + stock.reserve.failed → COMPENSATING C1 (order.cancel.requested); ret sebebi iptal sebebi olur,
    // iptal istendiyse CUSTOMER_REQUESTED (§4)
    public boolean onStockReserveFailed(final StockRejectionReason reason, final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireReason(reason, "StockReserveFailed");
        requireReply(messageId, now, policy);

        if (!isWaitingFor(CheckoutSagaStep.STOCK_RESERVE)) {
            return false;
        }

        final CancellationReason cancellation = reason.asCancellationReason()
                .orElseThrow(() -> new InvalidSagaStateException(id, status, currentStep, CheckoutSagaStep.STOCK_RESERVE.name() + " " + reason.name()));

        failCurrentStep(reason.name(), messageId, now);
        startCompensation(CheckoutSagaStep.ORDER_CANCEL, requestedOr(cancellation), now, policy);
        return true;
    }

    // RUNNING T3 + payment.authorized → RUNNING T4 (payment.capture.requested); iptal istendiyse → C3 (§4)
    public boolean onPaymentAuthorized(final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireReply(messageId, now, policy);

        if (!isWaitingFor(CheckoutSagaStep.PAYMENT_AUTHORIZE)) {
            return false;
        }

        completeCurrentStep(messageId, now);

        if (cancelRequested) {
            startCompensation(CheckoutSagaStep.PAYMENT_VOID, CancellationReason.CUSTOMER_REQUESTED, now, policy);
        } else {
            startStep(CheckoutSagaStep.PAYMENT_CAPTURE, now, policy);
        }

        return true;
    }

    // RUNNING T3 + payment.authorize.failed → COMPENSATING C2 (stock.release.requested), sebep PAYMENT_DECLINED;
    // iptal istendiyse CUSTOMER_REQUESTED (§4)
    public boolean onPaymentAuthorizeFailed(final PaymentDeclineReason reason, final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireReason(reason, "PaymentAuthorizeFailed");
        requireReply(messageId, now, policy);

        if (!isWaitingFor(CheckoutSagaStep.PAYMENT_AUTHORIZE)) {
            return false;
        }

        final CancellationReason cancellation = reason.asCancellationReason()
                .orElseThrow(() -> new InvalidSagaStateException(id, status, currentStep, CheckoutSagaStep.PAYMENT_AUTHORIZE.name() + " " + reason.name()));

        failCurrentStep(reason.name(), messageId, now);
        startCompensation(CheckoutSagaStep.STOCK_RELEASE, requestedOr(cancellation), now, policy);
        return true;
    }

    // RUNNING T4 + payment.captured → RUNNING T5 (order.complete.requested)
    public boolean onPaymentCaptured(final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireReply(messageId, now, policy);

        if (!isWaitingFor(CheckoutSagaStep.PAYMENT_CAPTURE)) {
            return false;
        }

        completeCurrentStep(messageId, now);
        startStep(CheckoutSagaStep.ORDER_COMPLETE, now, policy);
        return true;
    }

    // RUNNING T5 + order.completed → COMPLETED
    public boolean onOrderCompleted(final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireReply(messageId, now, policy);

        if (!isWaitingFor(CheckoutSagaStep.ORDER_COMPLETE)) {
            return false;
        }

        completeCurrentStep(messageId, now);
        finish(SagaStatus.COMPLETED, now);
        return true;
    }

    // ---------------------------------------------------------------- §3 telafi (C3 → C2 → C1)

    // COMPENSATING C3 + payment.voided → COMPENSATING C2 (stock.release.requested)
    public boolean onPaymentVoided(final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireReply(messageId, now, policy);

        if (!isWaitingFor(CheckoutSagaStep.PAYMENT_VOID)) {
            return false;
        }

        completeCurrentStep(messageId, now);
        startStep(CheckoutSagaStep.STOCK_RELEASE, now, policy);
        return true;
    }

    // COMPENSATING C2 + stock.released → COMPENSATING C1 (order.cancel.requested)
    public boolean onStockReleased(final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireReply(messageId, now, policy);

        if (!isWaitingFor(CheckoutSagaStep.STOCK_RELEASE)) {
            return false;
        }

        completeCurrentStep(messageId, now);
        startStep(CheckoutSagaStep.ORDER_CANCEL, now, policy);
        return true;
    }

    // COMPENSATING C1 + order.cancelled → CANCELLED
    public boolean onOrderCancelled(final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireReply(messageId, now, policy);

        if (!isWaitingFor(CheckoutSagaStep.ORDER_CANCEL)) {
            return false;
        }

        completeCurrentStep(messageId, now);
        finish(SagaStatus.CANCELLED, now);
        return true;
    }

    // ---------------------------------------------------------------- §4 müşterinin iptal isteği

    // T2 / T3: işaret konur, yoldaki cevap beklenir; telafiyi cevap başlatır. T4 / T5: capture komutu gönderildi, ret.
    // COMPLETED: ret. Telafide, iptalde ya da işaret zaten varsa (çift tıklama) yok sayılır. Kabul ve ret geçmişe
    // CANCEL_REQUEST kaydıyla yazılır; yok sayılan yazılmaz.
    public CancelRequestOutcome onCancelRequested(final UUID messageId, final Instant now) {

        requireMessageId(messageId);
        requireNow(now);

        if (status == SagaStatus.COMPLETED) {
            return rejectCancelRequest(CancelRequestOutcome.REJECTED_ALREADY_COMPLETED, messageId, now);
        }

        if (status != SagaStatus.RUNNING || cancelRequested) {
            return CancelRequestOutcome.IGNORED;
        }

        if (!isCancellableStep(currentStep)) {
            return rejectCancelRequest(CancelRequestOutcome.REJECTED_ALREADY_CAPTURED, messageId, now);
        }

        this.cancelRequested = true;
        this.lastModifiedAt = now;
        append(SagaStepRecord.succeeded(CheckoutSagaStep.CANCEL_REQUEST, messageId, now));
        return CancelRequestOutcome.ACCEPTED;
    }

    // ---------------------------------------------------------------- §6 timeout

    // T2 → C2 ve T3 → C3 (geri alınabilir adımlar telafiye döner); diğer adımların komutu yeniden gönderilir, deneme
    // sınırında saga takılır: süresi kalkar, zamanlayıcı onu artık seçmez.
    public TimeoutOutcome onTimeout(final Instant now, final SagaTimeoutPolicy policy) {

        requireNow(now);
        requirePolicy(policy);

        if (stepDeadline == null || now.isBefore(stepDeadline)) {
            return TimeoutOutcome.NOT_DUE;
        }

        failCurrentStep(CancellationReason.SAGA_TIMEOUT.name(), null, now);

        // İptal istendiyse sebep CUSTOMER_REQUESTED: istek timeout'tan önce geldi, ilk sebep kalır (§4).
        if (currentStep == CheckoutSagaStep.STOCK_RESERVE) {
            startCompensation(CheckoutSagaStep.STOCK_RELEASE, requestedOr(CancellationReason.SAGA_TIMEOUT), now, policy);
            return TimeoutOutcome.COMPENSATION_STARTED;
        }

        if (currentStep == CheckoutSagaStep.PAYMENT_AUTHORIZE) {
            startCompensation(CheckoutSagaStep.PAYMENT_VOID, requestedOr(CancellationReason.SAGA_TIMEOUT), now, policy);
            return TimeoutOutcome.COMPENSATION_STARTED;
        }

        if (stepAttempts >= policy.maxStepAttempts()) {
            this.stepDeadline = null;
            this.lastModifiedAt = now;
            return TimeoutOutcome.STUCK;
        }

        this.stepAttempts++;
        this.stepDeadline = policy.deadlineFrom(now);
        this.lastModifiedAt = now;

        append(SagaStepRecord.started(currentStep, now));
        return TimeoutOutcome.RETRIED;
    }

    // ---------------------------------------------------------------- sorgular

    // Beklenen adımın komutu: bir cevaptan ya da timeout'tan sonra gönderilir. T2'nin komutu sadece başlangıçta,
    // satırlarla gider (satırlar saklanmaz); son durumlarda komut yoktur.
    public Optional<SagaCommand> pendingCommand() {

        return getCurrentStep().flatMap(step -> switch (step) {
            case ORDER_CREATED, STOCK_RESERVE, CANCEL_REQUEST -> Optional.empty();
            case PAYMENT_AUTHORIZE -> Optional.of(new SagaCommand.AuthorizePayment(id, customerId, totalAmount));
            case PAYMENT_CAPTURE -> Optional.of(new SagaCommand.CapturePayment(id));
            case ORDER_COMPLETE -> Optional.of(new SagaCommand.CompleteOrder(id));
            case ORDER_CANCEL -> Optional.of(new SagaCommand.CancelOrder(id, cancellationReason));
            case STOCK_RELEASE -> Optional.of(new SagaCommand.ReleaseStock(id));
            case PAYMENT_VOID -> Optional.of(new SagaCommand.VoidPayment(id));
        });

    }

    public Optional<CheckoutSagaStep> getCurrentStep() {
        return Optional.ofNullable(currentStep);
    }

    public Optional<CancellationReason> getCancellationReason() {
        return Optional.ofNullable(cancellationReason);
    }

    public Optional<Instant> getStepDeadline() {
        return Optional.ofNullable(stepDeadline);
    }

    public List<SagaStepRecord> getHistory() {
        return List.copyOf(history);
    }

    // ---------------------------------------------------------------- iç yardımcılar

    // §5: yoldaki adımın cevabı → true. Geçilmiş adımın cevabı ya da telafide gelen ileri adım cevabı → false
    // (yok sayılır; geç cevabın etkisini yoldaki telafi komutu geri alır). Komutu hiç gönderilmemiş adımın cevabı
    // gelemez: InvalidSagaStateException.
    private boolean isWaitingFor(final CheckoutSagaStep step) {

        final boolean commandSent = history.stream().anyMatch(r -> r.step() == step && r.status() == SagaStepStatus.STARTED);

        if (!commandSent) {
            throw new InvalidSagaStateException(id, status, currentStep, step.name());
        }

        return currentStep == step;
    }

    private void completeCurrentStep(final UUID messageId, final Instant now) {
        append(SagaStepRecord.succeeded(currentStep, messageId, now));
    }

    private void failCurrentStep(final String failureCode, final UUID messageId, final Instant now) {
        append(SagaStepRecord.failed(currentStep, messageId, failureCode, now));
    }

    // Yeni adım: yönü RUNNING mi COMPENSATING mi olduğunu belirler; ilk gönderim, yeni süre.
    private void startStep(final CheckoutSagaStep step, final Instant now, final SagaTimeoutPolicy policy) {

        this.status = step.direction() == SagaDirection.FORWARD ? SagaStatus.RUNNING : SagaStatus.COMPENSATING;
        this.currentStep = step;
        this.stepAttempts = 1;
        this.stepDeadline = policy.deadlineFrom(now);
        this.lastModifiedAt = now;

        append(SagaStepRecord.started(step, now));
    }

    private CancelRequestOutcome rejectCancelRequest(final CancelRequestOutcome outcome, final UUID messageId, final Instant now) {
        append(SagaStepRecord.failed(CheckoutSagaStep.CANCEL_REQUEST, messageId, outcome.rejectionReason().orElseThrow().name(), now));
        this.lastModifiedAt = now;
        return outcome;
    }

    // Müşteri iptal istediyse telafinin sebebi odur (§4).
    private CancellationReason requestedOr(final CancellationReason reason) {
        return cancelRequested ? CancellationReason.CUSTOMER_REQUESTED : reason;
    }

    // İptal isteğinin kabul edildiği adımlar: capture komutundan önceki, geri alınabilir adımlar.
    private static boolean isCancellableStep(final CheckoutSagaStep step) {
        return step == CheckoutSagaStep.STOCK_RESERVE || step == CheckoutSagaStep.PAYMENT_AUTHORIZE;
    }

    // İlk iptal sebebi kalır: telafi sürerken gelen ikinci sebep onu ezmez.
    private void startCompensation(final CheckoutSagaStep step, final CancellationReason reason, final Instant now, final SagaTimeoutPolicy policy) {

        if (this.cancellationReason == null) {
            this.cancellationReason = reason;
        }

        startStep(step, now, policy);
    }

    private void finish(final SagaStatus finalStatus, final Instant now) {

        this.status = finalStatus;
        this.currentStep = null;
        this.stepDeadline = null;
        this.stepAttempts = 0;
        this.lastModifiedAt = now;

    }

    private void append(final SagaStepRecord stepRecord) {
        history.add(stepRecord);
    }

    private static void requireReply(final UUID messageId, final Instant now, final SagaTimeoutPolicy policy) {

        requireMessageId(messageId);
        requireNow(now);
        requirePolicy(policy);

    }

    private static void requireReason(final Enum<?> reason, final String reply) {
        if (reason == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.REPLY_REASON_REQUIRED, reply);
        }
    }

    private static void requireMessageId(final UUID messageId) {
        if (messageId == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.MESSAGE_ID_REQUIRED);
        }
    }

    private static void requireNow(final Instant now) {
        if (now == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.TIMESTAMP_REQUIRED);
        }
    }

    private static void requirePolicy(final SagaTimeoutPolicy policy) {
        if (policy == null) {
            throw new DomainValidationException(CheckoutSagaErrorCode.TIMEOUT_POLICY_REQUIRED);
        }
    }
}
