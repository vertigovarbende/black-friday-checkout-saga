package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.PaymentDeclineReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.StockRejectionReason;
import com.deveyk.orderflow.orchestrator.testsupport.SagaEvents;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCancelledPayload;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCompletedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeFailedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCapturedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReleasedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReserveFailedPayload;
import com.deveyk.orderflow.shared.messaging.contract.stock.StockReservedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Dokuz cevabın mapper'ları: hepsinde orderId zorunlu; iki ret cevabında sebep metinden enum'a çevrilir.
class SagaReplyPayloadToUseCaseMapperTest {

    private static final UUID ORDER_ID = UUID.randomUUID();

    @ParameterizedTest(name = "{0}")
    @MethodSource("repliesWithoutOrderId")
    @DisplayName("orderId'si olmayan cevap MSG_002 olur")
    void givenReplyWithoutOrderId_whenToUseCase_thenFieldMissing(final ThrowingCallable mapping) {
        // When / Then
        assertInvalid(mapping, MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
    }

    @ParameterizedTest
    @EnumSource(StockRejectionReason.class)
    @DisplayName("stock.reserve.failed'in her sebebi aynı adlı StockRejectionReason'a çevrilir")
    void givenKnownStockReason_whenToUseCase_thenReasonMapped(final StockRejectionReason reason) {
        // When / Then
        assertThat(StockReserveFailedPayloadToUseCaseMapper.toUseCase(SagaEvents.stockReserveFailed(ORDER_ID, reason.name())).reason())
                .isEqualTo(reason);
    }

    @ParameterizedTest
    @EnumSource(PaymentDeclineReason.class)
    @DisplayName("payment.authorize.failed'in her sebebi aynı adlı PaymentDeclineReason'a çevrilir")
    void givenKnownPaymentReason_whenToUseCase_thenReasonMapped(final PaymentDeclineReason reason) {
        // When / Then
        assertThat(PaymentAuthorizeFailedPayloadToUseCaseMapper.toUseCase(SagaEvents.paymentAuthorizeFailed(ORDER_ID, reason.name())).reason())
                .isEqualTo(reason);
    }

    @Test
    @DisplayName("Bilinmeyen stok ret sebebi MSG_003 olur")
    void givenUnknownStockReason_whenToUseCase_thenInvalidField() {
        // When / Then
        assertInvalid(() -> StockReserveFailedPayloadToUseCaseMapper.toUseCase(SagaEvents.stockReserveFailed(ORDER_ID, "OUT_OF_ORDER")),
                MessagingErrorCode.INVALID_EVENT_FIELD, "payload.reason");
    }

    @Test
    @DisplayName("Sebebi olmayan stock.reserve.failed MSG_002 olur")
    void givenNoStockReason_whenToUseCase_thenFieldMissing() {
        // When / Then
        assertInvalid(() -> StockReserveFailedPayloadToUseCaseMapper.toUseCase(SagaEvents.stockReserveFailed(ORDER_ID, null)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
    }

    @Test
    @DisplayName("Bilinmeyen ödeme ret sebebi MSG_003 olur")
    void givenUnknownPaymentReason_whenToUseCase_thenInvalidField() {
        // When / Then
        assertInvalid(() -> PaymentAuthorizeFailedPayloadToUseCaseMapper.toUseCase(SagaEvents.paymentAuthorizeFailed(ORDER_ID, "CARD_EXPIRED")),
                MessagingErrorCode.INVALID_EVENT_FIELD, "payload.reason");
    }

    @Test
    @DisplayName("Sebebi olmayan payment.authorize.failed MSG_002 olur")
    void givenNoPaymentReason_whenToUseCase_thenFieldMissing() {
        // When / Then
        assertInvalid(() -> PaymentAuthorizeFailedPayloadToUseCaseMapper.toUseCase(SagaEvents.paymentAuthorizeFailed(ORDER_ID, null)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.reason");
    }

    private static Stream<Named<ThrowingCallable>> repliesWithoutOrderId() {
        return Stream.of(
                Named.of("stock.reserved", () -> StockReservedPayloadToUseCaseMapper.toUseCase(
                        SagaEvents.withPayload(EventDefinitions.STOCK_RESERVED, new StockReservedPayload(null, NOW)))),
                Named.of("stock.reserve.failed", () -> StockReserveFailedPayloadToUseCaseMapper.toUseCase(
                        SagaEvents.withPayload(EventDefinitions.STOCK_RESERVE_FAILED, new StockReserveFailedPayload(null, "INSUFFICIENT_STOCK", null)))),
                Named.of("payment.authorized", () -> PaymentAuthorizedPayloadToUseCaseMapper.toUseCase(
                        SagaEvents.withPayload(EventDefinitions.PAYMENT_AUTHORIZED, new PaymentAuthorizedPayload(null, null, NOW)))),
                Named.of("payment.authorize.failed", () -> PaymentAuthorizeFailedPayloadToUseCaseMapper.toUseCase(
                        SagaEvents.withPayload(EventDefinitions.PAYMENT_AUTHORIZE_FAILED, new PaymentAuthorizeFailedPayload(null, "INSUFFICIENT_FUNDS")))),
                Named.of("payment.captured", () -> PaymentCapturedPayloadToUseCaseMapper.toUseCase(
                        SagaEvents.withPayload(EventDefinitions.PAYMENT_CAPTURED, new PaymentCapturedPayload(null, null, NOW)))),
                Named.of("order.completed", () -> OrderCompletedPayloadToUseCaseMapper.toUseCase(
                        SagaEvents.withPayload(EventDefinitions.ORDER_COMPLETED, new OrderCompletedPayload(null, null, null, NOW)))),
                Named.of("payment.voided", () -> PaymentVoidedPayloadToUseCaseMapper.toUseCase(
                        SagaEvents.withPayload(EventDefinitions.PAYMENT_VOIDED, new PaymentVoidedPayload(null, NOW)))),
                Named.of("stock.released", () -> StockReleasedPayloadToUseCaseMapper.toUseCase(
                        SagaEvents.withPayload(EventDefinitions.STOCK_RELEASED, new StockReleasedPayload(null, NOW)))),
                Named.of("order.cancelled", () -> OrderCancelledPayloadToUseCaseMapper.toUseCase(
                        SagaEvents.withPayload(EventDefinitions.ORDER_CANCELLED, new OrderCancelledPayload(null, null, "SAGA_TIMEOUT", NOW)))));
    }

    private static void assertInvalid(final ThrowingCallable mapping, final MessagingErrorCode errorCode, final String field) {
        assertThatThrownBy(mapping)
                .isInstanceOfSatisfying(InvalidEventException.class, e -> assertThat(e.getErrorCode()).isEqualTo(errorCode))
                .hasMessageContaining(field);
    }
}
