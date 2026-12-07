package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.application.payment.port.PaymentReadPort;
import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import com.deveyk.orderflow.payment.testsupport.PaymentTestContainerConfiguration;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentAuthorizeRequestedEventBuilder;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentCaptureRequestedEventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCaptureRequestedPayload;
import com.deveyk.orderflow.shared.testsupport.messaging.InboxAssert;
import com.deveyk.orderflow.shared.testsupport.messaging.MessageProbe;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.jayway.jsonpath.JsonPath;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.support.KafkaHeaders;

import java.time.Duration;
import java.util.UUID;

import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.tryAmount;
import static org.assertj.core.api.Assertions.assertThat;

class PaymentCaptureRequestedKafkaListenerIT extends PaymentTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private PaymentReadPort paymentReadPort;

    @Autowired
    private WalletReadPort walletReadPort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Bloke edilmiş ödeme: CAPTURED olur, tutar bakiyeden düşer ve bloke kalkar, payment.captured outbox'a yazılır")
    void givenAuthorizedPayment_whenCaptureRequested_thenCapturedAndReplied() {
        // Given
        final OrderId orderId = authorizedPayment();
        final OrderflowEvent<PaymentCaptureRequestedPayload> event = new PaymentCaptureRequestedEventBuilder()
                .withValidValues()
                .withOrderId(orderId.value())
                .build();

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_CAPTURE_REQUESTED, event);

        // Then
        awaitStatus(orderId, PaymentStatus.CAPTURED);

        final Wallet wallet = walletReadPort.findById(PaymentValidTestData.Customer.CUSTOMER_ID).orElseThrow();
        assertThat(wallet.getBalance()).isEqualTo(tryAmount("485.20"));
        assertThat(wallet.getHeld()).isEqualTo(tryAmount("0.00"));

        final OutboxAssert.OutboxRow reply = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.value().toString(), EventDefinitions.PAYMENT_CAPTURED.eventType());
        assertThat(reply.topic()).isEqualTo(TopicNames.PAYMENT_CAPTURED);
        assertThat(JsonPath.<String>read(reply.payload(), "$.payload.amount.amount")).isEqualTo("514.80");

        InboxAssert.of(jdbcTemplate).processedOnce(PaymentCaptureRequestedKafkaListener.CONSUMER, event.metadata().eventId());
    }

    @Test
    @DisplayName("Ödemesi olmayan sipariş: not-found retry'larından sonra DLT'ye gider, inbox kaydı yazılmaz")
    void givenUnknownPayment_whenCaptureRequested_thenRetriedAndDeadLettered() {
        // Given
        final OrderflowEvent<PaymentCaptureRequestedPayload> event = new PaymentCaptureRequestedEventBuilder()
                .withValidValues()
                .build();

        final String orderId = event.payload().orderId().toString();
        final String deadLetterTopic = TopicNames.deadLetter(TopicNames.PAYMENT_CAPTURE_REQUESTED, "payment-service");

        try (MessageProbe probe = MessageProbe.on(KAFKA.getBootstrapServers(), deadLetterTopic)) {

            // When
            messagePublisher.publishEvent(TopicNames.PAYMENT_CAPTURE_REQUESTED, event);

            // Then
            final ConsumerRecord<String, String> deadLetter = probe.awaitMessage(orderId);
            assertThat(MessageProbe.header(deadLetter, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN))
                    .isEqualTo("com.deveyk.orderflow.payment.domain.payment.exception.PaymentNotFoundException");

            InboxAssert.of(jdbcTemplate).notProcessed(PaymentCaptureRequestedKafkaListener.CONSUMER, event.metadata().eventId());
            OutboxAssert.of(jdbcTemplate).hasNoEvent(orderId);
        }
    }

    private OrderId authorizedPayment() {
        final UUID orderId = UUID.randomUUID();

        OrderflowEvent<PaymentAuthorizeRequestedPayload> event = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withOrderId(orderId)
                .build();

        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, event);

        return awaitStatus(new OrderId(orderId), PaymentStatus.AUTHORIZED).getId();
    }

    private Payment awaitStatus(final OrderId orderId, final PaymentStatus status) {
        return Awaitility.await("payment %s %s".formatted(orderId.value(), status))
                .atMost(TIMEOUT)
                .until(() -> paymentReadPort.findById(orderId), found -> found.filter(p -> p.getStatus() == status).isPresent())
                .orElseThrow();
    }
}
