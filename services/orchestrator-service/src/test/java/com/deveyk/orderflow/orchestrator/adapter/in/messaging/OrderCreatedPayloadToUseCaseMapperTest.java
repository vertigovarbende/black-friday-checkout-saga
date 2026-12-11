package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.StartCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.orchestrator.testsupport.SagaEvents;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderCreatedPayloadToUseCaseMapperTest {

    private static final UUID ORDER_ID = OrchestratorValidTestData.Order.ID;
    private static final UUID CUSTOMER_ID = OrchestratorValidTestData.Customer.ID;
    private static final MoneyAmount TOTAL = new MoneyAmount("514.80", "TRY");
    private static final OrderCreatedPayload.Line LINE = new OrderCreatedPayload.Line(OrchestratorValidTestData.Product.ID, 2,
            new MoneyAmount("257.40", "TRY"));

    @Test
    @DisplayName("order.created saga'yı başlatan use case'e çevrilir: müşteri, tutar, satırlar ve messageId (zarfın eventId'si)")
    void givenOrderCreated_whenToUseCase_thenUseCaseMatches() {
        // Given
        final OrderflowEvent<OrderCreatedPayload> event = SagaEvents.orderCreated(ORDER_ID);

        // When
        final StartCheckoutSagaUseCase useCase = OrderCreatedPayloadToUseCaseMapper.toUseCase(event);

        // Then
        assertThat(useCase.orderId()).isEqualTo(new OrderId(ORDER_ID));
        assertThat(useCase.customerId()).isEqualTo(OrchestratorValidTestData.Customer.CUSTOMER_ID);
        assertThat(useCase.totalAmount()).isEqualTo(OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY);
        assertThat(useCase.lines()).containsExactly(OrchestratorValidTestData.Order.LINE);
        assertThat(useCase.messageId()).isEqualTo(event.metadata().eventId());
    }

    @Test
    @DisplayName("Müşterisi olmayan order.created MSG_002 olur")
    void givenNoCustomer_whenToUseCase_thenFieldMissing() {
        // When / Then
        assertInvalid(() -> map(new OrderCreatedPayload(ORDER_ID, null, NOW, TOTAL, List.of(LINE))),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.customerId");
    }

    @Test
    @DisplayName("Satır listesi olmayan order.created MSG_002 olur")
    void givenNoLines_whenToUseCase_thenFieldMissing() {
        // When / Then
        assertInvalid(() -> map(new OrderCreatedPayload(ORDER_ID, CUSTOMER_ID, NOW, TOTAL, null)),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.lines");
    }

    @Test
    @DisplayName("Ürünü olmayan satır MSG_002 olur; alan adı satırın sırasını taşır")
    void givenLineWithoutProduct_whenToUseCase_thenFieldMissingWithIndex() {
        // Given
        final OrderCreatedPayload.Line withoutProduct = new OrderCreatedPayload.Line(null, 1, new MoneyAmount("257.40", "TRY"));

        // When / Then
        assertInvalid(() -> map(new OrderCreatedPayload(ORDER_ID, CUSTOMER_ID, NOW, TOTAL, List.of(LINE, withoutProduct))),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.lines[1].productId");
    }

    @Test
    @DisplayName("Para birimi olmayan birim fiyat MSG_002 olur")
    void givenUnitPriceWithoutCurrency_whenToUseCase_thenFieldMissing() {
        // Given
        final OrderCreatedPayload.Line withoutCurrency = new OrderCreatedPayload.Line(OrchestratorValidTestData.Product.ID, 2,
                new MoneyAmount("257.40", null));

        // When / Then
        assertInvalid(() -> map(new OrderCreatedPayload(ORDER_ID, CUSTOMER_ID, NOW, TOTAL, List.of(withoutCurrency))),
                MessagingErrorCode.EVENT_FIELD_MISSING, "payload.lines[0].unitPrice.currency");
    }

    @Test
    @DisplayName("Sayı olmayan toplam tutar MSG_003 olur")
    void givenTotalAmountNotANumber_whenToUseCase_thenInvalidField() {
        // When / Then
        assertInvalid(() -> map(new OrderCreatedPayload(ORDER_ID, CUSTOMER_ID, NOW, new MoneyAmount("abc", "TRY"), List.of(LINE))),
                MessagingErrorCode.INVALID_EVENT_FIELD, "payload.totalAmount");
    }

    private static StartCheckoutSagaUseCase map(final OrderCreatedPayload payload) {
        return OrderCreatedPayloadToUseCaseMapper.toUseCase(SagaEvents.withPayload(EventDefinitions.ORDER_CREATED, payload));
    }

    private static void assertInvalid(final ThrowingCallable mapping, final MessagingErrorCode errorCode, final String field) {
        assertThatThrownBy(mapping)
                .isInstanceOfSatisfying(InvalidEventException.class, e -> assertThat(e.getErrorCode()).isEqualTo(errorCode))
                .hasMessageContaining(field);
    }
}
