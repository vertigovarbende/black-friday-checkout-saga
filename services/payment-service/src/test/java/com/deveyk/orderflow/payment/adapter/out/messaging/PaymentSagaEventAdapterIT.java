package com.deveyk.orderflow.payment.adapter.out.messaging;

import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.payment.testsupport.PaymentTestContainerConfiguration;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentSagaEventAdapterIT extends PaymentTestContainerConfiguration {

    @Autowired
    private PaymentSagaEventAdapter paymentSagaEventAdapter;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("payment.authorized outbox'a tutarıyla yazılır: topic, tip, aggregate = payment / orderId")
    void givenAuthorizedPayment_whenPublishPaymentAuthorized_thenOutboxRow() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withId(new OrderId(UUID.randomUUID()))
                .build();

        // When
        transactionTemplate.executeWithoutResult(status -> paymentSagaEventAdapter.publishPaymentAuthorized(payment));

        // Then
        final OutboxAssert.OutboxRow row = OutboxAssert.of(jdbcTemplate).hasEvent(payment.getId().value().toString(), EventDefinitions.PAYMENT_AUTHORIZED.eventType());

        assertThat(row.topic()).isEqualTo(TopicNames.PAYMENT_AUTHORIZED);
        assertThat(row.aggregateType()).isEqualTo(EventDefinitions.PAYMENT_AUTHORIZED.aggregateType());
        assertThat(JsonPath.<String>read(row.payload(), "$.payload.amount.amount")).isEqualTo(PaymentValidTestData.Order.AMOUNT.toPlainString());
    }

    @Test
    @DisplayName("Kapanmış ödemeye gelen authorize'ın cevabı: payment.authorize.failed, PAYMENT_CLOSED")
    void givenPaymentClosed_whenPublishPaymentAuthorizeFailed_thenOutboxRowWithReason() {
        // Given
        final OrderId orderId = new OrderId(UUID.randomUUID());

        // When
        transactionTemplate.executeWithoutResult(status -> paymentSagaEventAdapter.publishPaymentAuthorizeFailed(orderId, DeclineReason.PAYMENT_CLOSED));

        // Then
        final OutboxAssert.OutboxRow row = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.value().toString(), EventDefinitions.PAYMENT_AUTHORIZE_FAILED.eventType());
        assertThat(row.topic()).isEqualTo(TopicNames.PAYMENT_AUTHORIZE_FAILED);
        assertThat(JsonPath.<String>read(row.payload(), "$.payload.reason")).isEqualTo("PAYMENT_CLOSED");
    }

    @Test
    @DisplayName("payment.captured outbox'a yazılır")
    void givenCapturedPayment_whenPublishPaymentCaptured_thenOutboxRow() {
        // Given
        final Payment payment = new PaymentBuilder()
                .withValidValues()
                .withId(new OrderId(UUID.randomUUID()))
                .withStatus(PaymentStatus.CAPTURED)
                .build();

        // When
        transactionTemplate.executeWithoutResult(status -> paymentSagaEventAdapter.publishPaymentCaptured(payment));

        // Then
        assertThat(OutboxAssert.of(jdbcTemplate).hasEvent(payment.getId().value().toString(), EventDefinitions.PAYMENT_CAPTURED.eventType()).topic())
                .isEqualTo(TopicNames.PAYMENT_CAPTURED);
    }

    @Test
    @DisplayName("Kapanış kaydının cevabı payment.voided outbox'a yazılır (tutarsız ödeme)")
    void givenClosingRecord_whenPublishPaymentVoided_thenOutboxRow() {
        // Given
        final Payment payment = Payment.closed(new OrderId(UUID.randomUUID()), PaymentValidTestData.NOW);

        // When
        transactionTemplate.executeWithoutResult(status -> paymentSagaEventAdapter.publishPaymentVoided(payment));

        // Then
        assertThat(OutboxAssert.of(jdbcTemplate).hasEvent(payment.getId().value().toString(), EventDefinitions.PAYMENT_VOIDED.eventType()).topic())
                .isEqualTo(TopicNames.PAYMENT_VOIDED);
    }
}
