package com.deveyk.orderflow.feed.domain.feed.model;

import com.deveyk.orderflow.feed.domain.feed.exception.FeedErrorCode;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import lombok.AccessLevel;
import lombok.Getter;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Getter
public final class FeedEvent {

    private final UUID eventId;
    private final FeedEventType type;
    private final UUID orderId;
    @Getter(AccessLevel.NONE)
    private final FeedAmount amount;
    @Getter(AccessLevel.NONE)
    private final String reason;
    private final Instant occurredAt;

    public static FeedEvent orderCreated(final UUID eventId, final UUID orderId, final FeedAmount amount, final Instant occurredAt) {
        return of(eventId, FeedEventType.ORDER_CREATED, orderId, amount, null, occurredAt);
    }

    public static FeedEvent paymentCaptured(final UUID eventId, final UUID orderId, final FeedAmount amount, final Instant occurredAt) {
        return of(eventId, FeedEventType.PAYMENT_CAPTURED, orderId, amount, null, occurredAt);
    }

    public static FeedEvent orderCompleted(final UUID eventId, final UUID orderId, final FeedAmount amount, final Instant occurredAt) {
        return of(eventId, FeedEventType.ORDER_COMPLETED, orderId, amount, null, occurredAt);
    }

    public static FeedEvent orderCancelled(final UUID eventId, final UUID orderId, final String reason, final Instant occurredAt) {
        return of(eventId, FeedEventType.ORDER_CANCELLED, orderId, null, reason, occurredAt);
    }

    public static FeedEvent of(final UUID eventId,
                               final FeedEventType type,
                               final UUID orderId,
                               final FeedAmount amount,
                               final String reason,
                               final Instant occurredAt) {
        return new FeedEvent(eventId, type, orderId, amount, reason, occurredAt);
    }

    private FeedEvent(final UUID eventId,
                      final FeedEventType type,
                      final UUID orderId,
                      final FeedAmount amount,
                      final String reason,
                      final Instant occurredAt) {

        if (eventId == null) {
            throw new DomainValidationException(FeedErrorCode.EVENT_ID_REQUIRED);
        }

        if (type == null) {
            throw new DomainValidationException(FeedErrorCode.EVENT_TYPE_REQUIRED);
        }

        if (orderId == null) {
            throw new DomainValidationException(FeedErrorCode.ORDER_REQUIRED);
        }

        if (occurredAt == null) {
            throw new DomainValidationException(FeedErrorCode.TIMESTAMP_REQUIRED);
        }

        if (type.hasAmount() && amount == null) {
            throw new DomainValidationException(FeedErrorCode.AMOUNT_REQUIRED, type.name());
        }

        if (!type.hasAmount() && amount != null) {
            throw new DomainValidationException(FeedErrorCode.AMOUNT_NOT_ALLOWED, type.name());
        }

        if (type.hasReason() && (reason == null || reason.isBlank())) {
            throw new DomainValidationException(FeedErrorCode.REASON_REQUIRED, type.name());
        }

        if (!type.hasReason() && reason != null) {
            throw new DomainValidationException(FeedErrorCode.REASON_NOT_ALLOWED, type.name());
        }

        this.eventId = eventId;
        this.type = type;
        this.orderId = orderId;
        this.amount = amount;
        this.reason = reason;
        this.occurredAt = occurredAt;
    }

    public Optional<FeedAmount> getAmount() {
        return Optional.ofNullable(amount);
    }

    public Optional<String> getReason() {
        return Optional.ofNullable(reason);
    }
}
