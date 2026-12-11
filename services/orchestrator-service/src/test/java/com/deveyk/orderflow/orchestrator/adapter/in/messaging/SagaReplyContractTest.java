package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyOrderCancelledUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyOrderCompletedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentAuthorizeFailedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentAuthorizedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentCapturedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyPaymentVoidedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReleasedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReserveFailedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.ApplyStockReservedUseCase;
import com.deveyk.orderflow.orchestrator.application.checkout.usecase.StartCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutLine;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.PaymentDeclineReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.StockRejectionReason;
import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.ProductId;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventJsonReader;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeFailedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReleasedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReserveFailedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReservedPayload;
import com.deveyk.orderflow.shared.testsupport.contract.GoldenJson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.tryAmount;
import static org.assertj.core.api.Assertions.assertThat;

// Tüketici tarafı: saga'nın dinlediği on mesajın golden JSON'u okunur ve use case'e çevrilir; messageId zarfın eventId'si.
// Üretici tarafı gönderen serviste (product, payment; order.cancelled adım 6'da).
class SagaReplyContractTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0198a1b2-0000-7000-8000-00000000a001"));
    private static final EventJsonReader EVENT_JSON_READER = new EventJsonReader(JsonMapper.builder().build());

    @Test
    @DisplayName("order.created golden JSON sözleşmesi (contracts/order.created.v1.json) okunur ve saga'yı başlatan use case'e çevrilir")
    void givenGoldenOrderCreated_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<OrderCreatedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("order.created.v1"), OrderCreatedPayload.class);
        final StartCheckoutSagaUseCase useCase = OrderCreatedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.ORDER_CREATED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORDER_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e001"));
        assertThat(useCase.customerId()).isEqualTo(new CustomerId(UUID.fromString("0198a1b2-0000-7000-8000-000000000001")));
        assertThat(useCase.totalAmount()).isEqualTo(tryAmount("514.80"));
        assertThat(useCase.lines()).containsExactly(
                new CheckoutLine(new ProductId(UUID.fromString("0198a1b2-0000-7000-8000-000000000101")), 2, tryAmount("249.90")),
                new CheckoutLine(new ProductId(UUID.fromString("0198a1b2-0000-7000-8000-000000000102")), 1, tryAmount("15.00")));
    }

    @Test
    @DisplayName("stock.reserve.failed golden JSON sözleşmesi (contracts/stock.reserve.failed.v1.json) okunur, sebep enum'a çevrilir")
    void givenGoldenStockReserveFailed_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<StockReserveFailedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("stock.reserve.failed.v1"), StockReserveFailedPayload.class);
        final ApplyStockReserveFailedUseCase useCase = StockReserveFailedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.STOCK_RESERVE_FAILED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.PRODUCT_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e202"));
        assertThat(useCase.reason()).isEqualTo(StockRejectionReason.INSUFFICIENT_STOCK);
    }

    @Test
    @DisplayName("payment.authorize.failed golden JSON sözleşmesi (contracts/payment.authorize.failed.v1.json) okunur, sebep enum'a çevrilir")
    void givenGoldenPaymentAuthorizeFailed_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<PaymentAuthorizeFailedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("payment.authorize.failed.v1"),
                PaymentAuthorizeFailedPayload.class);
        final ApplyPaymentAuthorizeFailedUseCase useCase = PaymentAuthorizeFailedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.PAYMENT_AUTHORIZE_FAILED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.PAYMENT_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e302"));
        assertThat(useCase.reason()).isEqualTo(PaymentDeclineReason.INSUFFICIENT_FUNDS);
    }

    @Test
    @DisplayName("stock.reserved golden JSON sözleşmesi (contracts/stock.reserved.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenStockReserved_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<StockReservedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("stock.reserved.v1"), StockReservedPayload.class);
        final ApplyStockReservedUseCase useCase = StockReservedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.STOCK_RESERVED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.PRODUCT_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e201"));
    }

    @Test
    @DisplayName("stock.released golden JSON sözleşmesi (contracts/stock.released.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenStockReleased_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<StockReleasedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("stock.released.v1"), StockReleasedPayload.class);
        final ApplyStockReleasedUseCase useCase = StockReleasedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.STOCK_RELEASED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.PRODUCT_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e203"));
    }

    @Test
    @DisplayName("payment.authorized golden JSON sözleşmesi (contracts/payment.authorized.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenPaymentAuthorized_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<PaymentAuthorizedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("payment.authorized.v1"), PaymentAuthorizedPayload.class);
        final ApplyPaymentAuthorizedUseCase useCase = PaymentAuthorizedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.PAYMENT_AUTHORIZED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.PAYMENT_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e301"));
    }

    @Test
    @DisplayName("payment.captured golden JSON sözleşmesi (contracts/payment.captured.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenPaymentCaptured_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<PaymentCapturedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("payment.captured.v1"), PaymentCapturedPayload.class);
        final ApplyPaymentCapturedUseCase useCase = PaymentCapturedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.PAYMENT_CAPTURED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.PAYMENT_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e303"));
    }

    @Test
    @DisplayName("payment.voided golden JSON sözleşmesi (contracts/payment.voided.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenPaymentVoided_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<PaymentVoidedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("payment.voided.v1"), PaymentVoidedPayload.class);
        final ApplyPaymentVoidedUseCase useCase = PaymentVoidedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.PAYMENT_VOIDED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.PAYMENT_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e304"));
    }

    @Test
    @DisplayName("order.completed golden JSON sözleşmesi (contracts/order.completed.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenOrderCompleted_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<OrderCompletedPayload> event = EVENT_JSON_READER.read(GoldenJson.read("order.completed.v1"), OrderCompletedPayload.class);
        final ApplyOrderCompletedUseCase useCase = OrderCompletedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.ORDER_COMPLETED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORDER_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e002"));
    }

    @Test
    @DisplayName("order.cancelled golden JSON sözleşmesi (contracts/order.cancelled.v1.json) okunur ve use case'e çevrilir")
    void givenGoldenOrderCancelled_whenReadAndMap_thenUseCaseMatches() {
        // When
        final OrderflowEvent<OrderCancelledPayload> event = EVENT_JSON_READER.read(GoldenJson.read("order.cancelled.v1"), OrderCancelledPayload.class);
        final ApplyOrderCancelledUseCase useCase = OrderCancelledPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(event.metadata().eventType()).isEqualTo(EventDefinitions.ORDER_CANCELLED.eventType());
        assertThat(event.metadata().source()).isEqualTo(EventSourceNames.ORDER_SERVICE);
        assertThat(useCase.orderId()).isEqualTo(ORDER_ID);
        assertThat(useCase.messageId()).isEqualTo(UUID.fromString("0198a1b2-0000-7000-8000-00000000e005"));
    }
}
