package com.deveyk.orderflow.orchestrator.adapter.in.messaging;

import com.deveyk.orderflow.orchestrator.application.checkout.usecase.StartCheckoutSagaUseCase;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutLine;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.common.model.CustomerId;
import com.deveyk.orderflow.orchestrator.domain.common.model.Money;
import com.deveyk.orderflow.orchestrator.domain.common.model.ProductId;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.order.OrderCreatedPayload;
import com.deveyk.orderflow.shared.messaging.exception.InvalidEventException;
import com.deveyk.orderflow.shared.messaging.exception.MessagingErrorCode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;

// Mesajın yapısı burada (MSG_00x); tutarın ve satırların kuralları (pozitif tutar, boş liste, adet) domain'de (ORC_xxx).
// placedAt okunmaz: saga başlangıcını kendi saatinden alır.
final class OrderCreatedPayloadToUseCaseMapper {

    private OrderCreatedPayloadToUseCaseMapper() {
    }

    static StartCheckoutSagaUseCase toUseCase(final OrderflowEvent<OrderCreatedPayload> event) {

        final OrderCreatedPayload payload = event.payload();

        if (payload.orderId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.orderId");
        }

        if (payload.customerId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.customerId");
        }

        if (payload.lines() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, "payload.lines");
        }

        final List<CheckoutLine> lines = new ArrayList<>();
        for (int i = 0; i < payload.lines().size(); i++) {
            lines.add(toLine(payload.lines().get(i), "payload.lines[" + i + "]"));
        }

        return new StartCheckoutSagaUseCase(new OrderId(payload.orderId()), new CustomerId(payload.customerId()),
                toMoney(payload.totalAmount(), "payload.totalAmount"), lines, event.metadata().eventId());
    }

    private static CheckoutLine toLine(final OrderCreatedPayload.Line line, final String field) {

        if (line == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, field);
        }

        if (line.productId() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, field + ".productId");
        }

        return new CheckoutLine(new ProductId(line.productId()), line.quantity(), toMoney(line.unitPrice(), field + ".unitPrice"));
    }

    private static Money toMoney(final MoneyAmount money, final String field) {

        if (money == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, field);
        }

        if (money.amount() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, field + ".amount");
        }

        if (money.currency() == null) {
            throw new InvalidEventException(MessagingErrorCode.EVENT_FIELD_MISSING, field + ".currency");
        }

        final BigDecimal amount;
        final Currency currency;
        try {
            amount = new BigDecimal(money.amount());
            currency = Currency.getInstance(money.currency());
        } catch (final IllegalArgumentException e) {   // NumberFormatException de bir IllegalArgumentException
            throw new InvalidEventException(MessagingErrorCode.INVALID_EVENT_FIELD, e, field, money);
        }

        return new Money(amount, currency);
    }
}
