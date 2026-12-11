package com.deveyk.orderflow.payment.adapter.in.messaging;

import com.deveyk.orderflow.payment.application.payment.port.PaymentReadPort;
import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.domain.common.model.Money;
import com.deveyk.orderflow.payment.domain.payment.model.DeclineReason;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import com.deveyk.orderflow.payment.domain.payment.model.PaymentStatus;
import com.deveyk.orderflow.payment.testsupport.PaymentTestContainerConfiguration;
import com.deveyk.orderflow.payment.testsupport.PaymentValidTestData;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentAuthorizeRequestedEventBuilder;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentCaptureRequestedEventBuilder;
import com.deveyk.orderflow.payment.testsupport.builder.PaymentVoidRequestedEventBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentCaptureRequestedPayload;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentVoidRequestedPayload;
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

class PaymentVoidRequestedKafkaListenerIT extends PaymentTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private PaymentReadPort paymentReadPort;

    @Autowired
    private WalletReadPort walletReadPort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Bloke edilmiş ödeme: VOIDED olur, bloke kalkar, bakiye aynı kalır, payment.voided outbox'a yazılır")
    void givenAuthorizedPayment_whenVoidRequested_thenVoidedAndHoldReleased() {
        // Given
        final OrderId orderId = paymentIn(PaymentStatus.AUTHORIZED);
        final OrderflowEvent<PaymentVoidRequestedPayload> event = new PaymentVoidRequestedEventBuilder()
                .withValidValues()
                .withOrderId(orderId.value())
                .build();

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_VOID_REQUESTED, event);

        // Then
        awaitStatus(orderId, PaymentStatus.VOIDED);
        assertThat(heldOfCustomer()).isEqualTo(tryAmount("0.00"));
        assertThat(walletReadPort.findById(PaymentValidTestData.Customer.CUSTOMER_ID).orElseThrow().getBalance())
                .isEqualTo(PaymentValidTestData.Customer.BALANCE_MONEY);

        final OutboxAssert.OutboxRow reply = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.value().toString(), EventDefinitions.PAYMENT_VOIDED.eventType());
        assertThat(reply.topic()).isEqualTo(TopicNames.PAYMENT_VOIDED);
        InboxAssert.of(jdbcTemplate).processedOnce(PaymentVoidRequestedKafkaListener.CONSUMER, event.metadata().eventId());
    }

    @Test
    @DisplayName("Authorize'dan önce gelen void kapanış kaydı açar; sonra gelen authorize cüzdana dokunmaz, PAYMENT_CLOSED ile reddedilir")
    void givenVoidBeforeAuthorize_whenAuthorizeArrivesLate_thenClosedAndWalletUntouched() {
        // Given
        final OrderflowEvent<PaymentVoidRequestedPayload> voidEvent = new PaymentVoidRequestedEventBuilder()
                .withValidValues()
                .build();

        final OrderId orderId = new OrderId(voidEvent.payload().orderId());
        messagePublisher.publishEvent(TopicNames.PAYMENT_VOID_REQUESTED, voidEvent);

        final Payment closed = awaitStatus(orderId, PaymentStatus.VOIDED);
        assertThat(closed.isClosingRecord()).isTrue();
        OutboxAssert.of(jdbcTemplate).hasEvent(orderId.value().toString(), EventDefinitions.PAYMENT_VOIDED.eventType());

        final OrderflowEvent<PaymentAuthorizeRequestedPayload> lateAuthorize = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withOrderId(orderId.value())
                .build();

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, lateAuthorize);

        // Then
        Awaitility.await("late authorize processed").atMost(TIMEOUT).untilAsserted(() ->
                InboxAssert.of(jdbcTemplate).processedOnce(PaymentAuthorizeRequestedKafkaListener.CONSUMER, lateAuthorize.metadata().eventId()));

        final OutboxAssert.OutboxRow reply = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.value().toString(), EventDefinitions.PAYMENT_AUTHORIZE_FAILED.eventType());
        assertThat(JsonPath.<String>read(reply.payload(), "$.payload.reason")).isEqualTo(DeclineReason.PAYMENT_CLOSED.name());
        assertThat(heldOfCustomer()).isEqualTo(tryAmount("0.00"));
        assertThat(paymentReadPort.findById(orderId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.VOIDED);
    }

    @Test
    @DisplayName("Tahsil edilmiş ödeme geri alınamaz: void retry'sız DLT'ye gider, ödeme CAPTURED kalır")
    void givenCapturedPayment_whenVoidRequested_thenDeadLetteredAndStillCaptured() {
        // Given
        final OrderId orderId = paymentIn(PaymentStatus.CAPTURED);
        final OrderflowEvent<PaymentVoidRequestedPayload> event = new PaymentVoidRequestedEventBuilder()
                .withValidValues()
                .withOrderId(orderId.value())
                .build();

        final String deadLetterTopic = TopicNames.deadLetter(TopicNames.PAYMENT_VOID_REQUESTED, "payment-service");

        try (MessageProbe probe = MessageProbe.on(KAFKA.getBootstrapServers(), deadLetterTopic)) {

            // When
            messagePublisher.publishEvent(TopicNames.PAYMENT_VOID_REQUESTED, event);

            // Then
            final ConsumerRecord<String, String> deadLetter = probe.awaitMessage(orderId.value().toString());
            assertThat(MessageProbe.header(deadLetter, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN))
                    .isEqualTo("com.deveyk.orderflow.payment.domain.payment.exception.InvalidPaymentStateException");

            InboxAssert.of(jdbcTemplate).notProcessed(PaymentVoidRequestedKafkaListener.CONSUMER, event.metadata().eventId());
            OutboxAssert.of(jdbcTemplate).hasEvents(orderId.value().toString(), EventDefinitions.PAYMENT_VOIDED.eventType(), 0);
            assertThat(paymentReadPort.findById(orderId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.CAPTURED);
        }
    }

    // AUTHORIZED ya da CAPTURED bir ödeme: komutlar Kafka'dan, gerçek akışla.
    private OrderId paymentIn(final PaymentStatus status) {
        final OrderId orderId = new OrderId(UUID.randomUUID());

        OrderflowEvent<PaymentAuthorizeRequestedPayload> authorizeRequestedEvent = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withOrderId(orderId.value())
                .build();


        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, authorizeRequestedEvent);
        awaitStatus(orderId, PaymentStatus.AUTHORIZED);

        if (status == PaymentStatus.CAPTURED) {

            OrderflowEvent<PaymentCaptureRequestedPayload> paymentCaptureRequestedEvent =  new PaymentCaptureRequestedEventBuilder()
                    .withValidValues()
                    .withOrderId(orderId.value())
                    .build();

            messagePublisher.publishEvent(TopicNames.PAYMENT_CAPTURE_REQUESTED, paymentCaptureRequestedEvent);
            awaitStatus(orderId, PaymentStatus.CAPTURED);
        }

        return orderId;
    }

    private Payment awaitStatus(final OrderId orderId, final PaymentStatus status) {
        return Awaitility.await("payment %s %s".formatted(orderId.value(), status))
                .atMost(TIMEOUT)
                .until(() -> paymentReadPort.findById(orderId), found -> found.filter(p -> p.getStatus() == status).isPresent())
                .orElseThrow();
    }

    private Money heldOfCustomer() {
        return walletReadPort.findById(PaymentValidTestData.Customer.CUSTOMER_ID).orElseThrow().getHeld();
    }
}
