package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.application.payment.usecase.AuthorizePaymentUseCase;
import com.deveyk.orderflow.payment.application.payment.usecase.CapturePaymentUseCase;
import com.deveyk.orderflow.payment.application.payment.usecase.VoidPaymentUseCase;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCaptureRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Tüketici tarafı: orchestrator'ın ödeme komutlarını okuyabiliyor muyuz? Üretici tarafı (assertMatches) orchestrator'da, adım 5.
class PaymentCommandContractTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0198a1b2-0000-7000-8000-00000000a001"));
    private static final EventJsonReader EVENT_JSON_READER = new EventJsonReader(JsonMapper.builder().build());

    @Test
    @DisplayName("payment.authorize.requested golden JSON sözleşmesi (contracts/payment.authorize.requested.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenAuthorizeRequested_whenReadAndMap_thenUseCaseMatches() {
        // Given
        final String json = GoldenJson.read("payment.authorize.requested.v1");

        // When
        final OrderflowEvent<PaymentAuthorizeRequestedPayload> event = EVENT_JSON_READER.read(json, PaymentAuthorizeRequestedPayload.class);
        final AuthorizePaymentUseCase useCase = PaymentAuthorizeRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED.eventType());
        assertThat(event.metadata().aggregateType()).isEqualTo(EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED.aggregateType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORCHESTRATOR_SERVICE);
        assertThat(event.metadata().aggregateId()).isEqualTo(ORDER_ID.value().toString());

        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.customerId()).isEqualTo(PaymentValidTestData.Customer.CUSTOMER_ID);
        assertThat(useCase.amount()).isEqualTo(PaymentValidTestData.Order.AMOUNT_MONEY);
    }

    @Test
    @DisplayName("payment.capture.requested golden JSON sözleşmesi (contracts/payment.capture.requested.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenCaptureRequested_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<PaymentCaptureRequestedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("payment.capture.requested.v1"),
                PaymentCaptureRequestedPayload.class);
        final CapturePaymentUseCase useCase = PaymentCaptureRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.PAYMENT_CAPTURE_REQUESTED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORCHESTRATOR_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
    }

    @Test
    @DisplayName("payment.void.requested golden JSON sözleşmesi (contracts/payment.void.requested.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenVoidRequested_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<PaymentVoidRequestedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("payment.void.requested.v1"),
                PaymentVoidRequestedPayload.class);
        final VoidPaymentUseCase useCase = PaymentVoidRequestedPayloadToUseCaseMapper.toUseCase(event.payload());

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.PAYMENT_VOID_REQUESTED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORCHESTRATOR_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
    }
}
