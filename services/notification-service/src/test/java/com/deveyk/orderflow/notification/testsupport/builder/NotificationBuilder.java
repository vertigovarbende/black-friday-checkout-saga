package com.deveyk.orderflow.notification.testsupport.builder;

import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationId;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.time.Instant;

public class NotificationBuilder implements TestDataBuilder<Notification> {

    private NotificationId id;
    private OrderId orderId;
    private CustomerId customerId;
    private NotificationType type;
    private CancellationReason cancellationReason;
    private CancelRejectionReason rejectionReason;
    private Instant notifiedAt;
    private long version;

    // Sözleşmelerdeki siparişin tamamlanma bildirimi.
    public NotificationBuilder withValidValues() {
        this.id = NotificationId.newId();
        this.orderId = NotificationValidTestData.Order.ORDER_ID;
        this.customerId = NotificationValidTestData.Customer.CUSTOMER_ID;
        this.type = NotificationType.ORDER_COMPLETED;
        this.cancellationReason = null;
        this.rejectionReason = null;
        this.notifiedAt = NotificationValidTestData.NOW;
        this.version = 0L;
        return this;
    }

    // ORDER_CANCELLED ve sebebi birlikte (tek başına tip ya da sebep geçersiz bildirim kurar).
    public NotificationBuilder withCancellation(final CancellationReason reason) {
        this.type = NotificationType.ORDER_CANCELLED;
        this.cancellationReason = reason;
        return this;
    }

    // CANCEL_REJECTED ve ret sebebi birlikte.
    public NotificationBuilder withCancelRejection(final CancelRejectionReason reason) {
        this.type = NotificationType.CANCEL_REJECTED;
        this.rejectionReason = reason;
        return this;
    }

    public NotificationBuilder withId(final NotificationId id) {
        this.id = id;
        return this;
    }

    public NotificationBuilder withOrderId(final OrderId orderId) {
        this.orderId = orderId;
        return this;
    }

    public NotificationBuilder withCustomerId(final CustomerId customerId) {
        this.customerId = customerId;
        return this;
    }

    public NotificationBuilder withType(final NotificationType type) {
        this.type = type;
        return this;
    }

    public NotificationBuilder withCancellationReason(final CancellationReason cancellationReason) {
        this.cancellationReason = cancellationReason;
        return this;
    }

    public NotificationBuilder withRejectionReason(final CancelRejectionReason rejectionReason) {
        this.rejectionReason = rejectionReason;
        return this;
    }

    public NotificationBuilder withNotifiedAt(final Instant notifiedAt) {
        this.notifiedAt = notifiedAt;
        return this;
    }

    @Override
    public Notification build() {
        return Notification.rehydrate()
                .id(this.id)
                .orderId(this.orderId)
                .customerId(this.customerId)
                .type(this.type)
                .cancellationReason(this.cancellationReason)
                .rejectionReason(this.rejectionReason)
                .notifiedAt(this.notifiedAt)
                .version(this.version)
                .build();
    }
}
