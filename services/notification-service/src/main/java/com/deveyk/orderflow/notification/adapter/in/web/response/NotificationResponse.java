package com.deveyk.orderflow.notification.adapter.in.web.response;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

// cancellationReason sadece ORDER_CANCELLED'da, rejectionReason sadece CANCEL_REJECTED'da dolu.
@Builder
public record NotificationResponse(UUID notificationId,
                                   UUID orderId,
                                   String type,
                                   String cancellationReason,
                                   String rejectionReason,
                                   Instant notifiedAt) {

}
