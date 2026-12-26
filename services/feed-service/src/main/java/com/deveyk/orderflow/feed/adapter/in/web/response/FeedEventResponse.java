package com.deveyk.orderflow.feed.adapter.in.web.response;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

// SSE olayının gövdesi; id stream id'si, SSE'nin id'siyle aynı.
@Builder
public record FeedEventResponse(String id,
                                UUID eventId,
                                String type,
                                UUID orderId,
                                String amount,
                                String currency,
                                String reason,
                                Instant occurredAt) {
}
