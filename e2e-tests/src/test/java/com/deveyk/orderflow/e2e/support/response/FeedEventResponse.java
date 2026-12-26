package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

// SSE olayının gövdesi; id stream id'si, SSE'nin id'siyle aynı.
@JsonIgnoreProperties(ignoreUnknown = true)
public record FeedEventResponse(String id, UUID eventId, String type, UUID orderId, String amount, String currency) {
}
