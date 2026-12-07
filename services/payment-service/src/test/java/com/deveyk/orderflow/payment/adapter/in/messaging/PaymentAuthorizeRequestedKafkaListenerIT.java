package com.deveyk.orderflow.payment.adapter.in.messaging;

import ch.qos.logback.classic.Level;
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
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.payment.PaymentAuthorizeRequestedPayload;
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

import java.math.BigDecimal;
import java.time.Duration;

import static com.deveyk.orderflow.payment.testsupport.PaymentValidTestData.tryAmount;
import static org.assertj.core.api.Assertions.assertThat;

class PaymentAuthorizeRequestedKafkaListenerIT extends PaymentTestContainerConfiguration {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private PaymentReadPort paymentReadPort;

    @Autowired
    private WalletReadPort walletReadPort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Yeterli bakiye: ödeme AUTHORIZED, tutar bloke edilir, payment.authorized outbox'a ve mesaj inbox'a yazılır")
    void givenEnoughFunds_whenAuthorizeRequested_thenAuthorizedAndReplied() {
        // Given
        final OrderflowEvent<PaymentAuthorizeRequestedPayload> event = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .build();

        final OrderId orderId = new OrderId(event.payload().orderId());

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, event);

        // Then
        final Payment payment = awaitPayment(orderId);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
        assertThat(payment.getAmount()).isEqualTo(PaymentValidTestData.Order.AMOUNT_MONEY);
        assertThat(heldOfCustomer()).isEqualTo(PaymentValidTestData.Order.AMOUNT_MONEY);

        final OutboxAssert.OutboxRow reply = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.value().toString(), EventDefinitions.PAYMENT_AUTHORIZED.eventType());
        assertThat(reply.topic()).isEqualTo(TopicNames.PAYMENT_AUTHORIZED);
        assertThat(JsonPath.<String>read(reply.payload(), "$.payload.orderId")).isEqualTo(orderId.value().toString());
        assertThat(JsonPath.<String>read(reply.payload(), "$.payload.amount.amount")).isEqualTo("514.80");

        final InboxAssert.InboxRow inbox = InboxAssert.of(jdbcTemplate).processedOnce(PaymentAuthorizeRequestedKafkaListener.CONSUMER, event.metadata().eventId());
        assertThat(inbox.eventType()).isEqualTo(EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED.eventType());
    }

    @Test
    @DisplayName("Cüzdanı olmayan müşteri: ödeme DECLINED, payment.authorize.failed WALLET_NOT_FOUND ile yazılır")
    void givenNoWallet_whenAuthorizeRequested_thenDeclinedWithWalletNotFound() {
        // Given
        final OrderflowEvent<PaymentAuthorizeRequestedPayload> event = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withCustomerId(PaymentValidTestData.OtherCustomer.ID)
                .build();

        final OrderId orderId = new OrderId(event.payload().orderId());

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, event);

        // Then
        final Payment payment = awaitPayment(orderId);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(payment.getDeclineReason()).contains(DeclineReason.WALLET_NOT_FOUND);

        final OutboxAssert.OutboxRow reply = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.value().toString(), EventDefinitions.PAYMENT_AUTHORIZE_FAILED.eventType());
        assertThat(reply.topic()).isEqualTo(TopicNames.PAYMENT_AUTHORIZE_FAILED);
        assertThat(JsonPath.<String>read(reply.payload(), "$.payload.reason")).isEqualTo(DeclineReason.WALLET_NOT_FOUND.name());
    }

    @Test
    @DisplayName("Yetersiz bakiye: ödeme DECLINED, cüzdana dokunulmaz, payment.authorize.failed INSUFFICIENT_FUNDS ile yazılır")
    void givenInsufficientFunds_whenAuthorizeRequested_thenDeclinedAndWalletUntouched() {
        // Given
        final OrderflowEvent<PaymentAuthorizeRequestedPayload> event = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withAmount(MoneyAmount.of(new BigDecimal("1000.01"), PaymentValidTestData.TRY))
                .build();

        final OrderId orderId = new OrderId(event.payload().orderId());

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, event);

        // Then
        final Payment payment = awaitPayment(orderId);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(payment.getDeclineReason()).contains(DeclineReason.INSUFFICIENT_FUNDS);
        assertThat(heldOfCustomer()).isEqualTo(tryAmount("0.00"));

        final OutboxAssert.OutboxRow reply = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.value().toString(), EventDefinitions.PAYMENT_AUTHORIZE_FAILED.eventType());
        assertThat(JsonPath.<String>read(reply.payload(), "$.payload.reason")).isEqualTo(DeclineReason.INSUFFICIENT_FUNDS.name());
    }

    @Test
    @DisplayName("Aynı mesaj (aynı eventId) iki kez gelir: ikincisi inbox'ta atlanır, tek cevap ve tek bloke olur")
    void givenSameEventTwice_whenAuthorizeRequested_thenProcessedOnce() {
        // Given
        final OrderflowEvent<PaymentAuthorizeRequestedPayload> event = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .build();

        final OrderId orderId = new OrderId(event.payload().orderId());

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, event);
        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, event);

        // Then
        Awaitility.await("duplicate skipped").atMost(TIMEOUT).until(() -> logTracker.findMessage(Level.INFO,
                "Duplicate message skipped consumer=" + PaymentAuthorizeRequestedKafkaListener.CONSUMER + " eventId=" + event.metadata().eventId()).isPresent());
        OutboxAssert.of(jdbcTemplate).hasEvents(orderId.value().toString(), EventDefinitions.PAYMENT_AUTHORIZED.eventType(), 1);
        assertThat(heldOfCustomer()).isEqualTo(PaymentValidTestData.Order.AMOUNT_MONEY);
    }

    @Test
    @DisplayName("Aynı sipariş için yeni eventId'li komut (orchestrator'ın yeniden gönderimi): ikinci bloke olmaz, cevap yeniden yayınlanır")
    void givenRepeatedIntent_whenAuthorizeRequestedAgain_thenReplyRepublishedWithoutHoldingAgain() {
        // Given
        final OrderflowEvent<PaymentAuthorizeRequestedPayload> first = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .build();

        final OrderId orderId = new OrderId(first.payload().orderId());
        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, first);
        awaitPayment(orderId);

        final OrderflowEvent<PaymentAuthorizeRequestedPayload> again = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withOrderId(orderId.value())
                .build();

        // When
        messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, again);

        // Then
        Awaitility.await("second command processed").atMost(TIMEOUT).untilAsserted(() ->
                InboxAssert.of(jdbcTemplate).processedOnce(PaymentAuthorizeRequestedKafkaListener.CONSUMER, again.metadata().eventId()));
        OutboxAssert.of(jdbcTemplate).hasEvents(orderId.value().toString(), EventDefinitions.PAYMENT_AUTHORIZED.eventType(), 2);
        assertThat(heldOfCustomer()).isEqualTo(PaymentValidTestData.Order.AMOUNT_MONEY);
        assertThat(logTracker.findMessage(Level.INFO, "Payment authorize request repeated, reply published again orderId=" + orderId.value())).isPresent();
    }

    @Test
    @DisplayName("Tutarı olmayan komut retry'sız DLT'ye gider; ödeme, cevap ve inbox kaydı yazılmaz")
    void givenCommandWithoutAmount_whenConsumed_thenDeadLetteredAndNothingWritten() {
        // Given
        final OrderflowEvent<PaymentAuthorizeRequestedPayload> event = new PaymentAuthorizeRequestedEventBuilder()
                .withValidValues()
                .withAmount(null)
                .build();

        final String orderId = event.payload().orderId().toString();
        final String deadLetterTopic = TopicNames.deadLetter(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, "payment-service");

        try (MessageProbe probe = MessageProbe.on(KAFKA.getBootstrapServers(), deadLetterTopic)) {

            // When
            messagePublisher.publishEvent(TopicNames.PAYMENT_AUTHORIZE_REQUESTED, event);

            // Then
            final ConsumerRecord<String, String> deadLetter = probe.awaitMessage(orderId);
            assertThat(MessageProbe.header(deadLetter, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN))
                    .isEqualTo("com.deveyk.orderflow.shared.messaging.exception.InvalidEventException");

            InboxAssert.of(jdbcTemplate).notProcessed(PaymentAuthorizeRequestedKafkaListener.CONSUMER, event.metadata().eventId());
            OutboxAssert.of(jdbcTemplate).hasNoEvent(orderId);
            assertThat(paymentReadPort.findById(new OrderId(event.payload().orderId()))).isEmpty();
        }
    }

    private Payment awaitPayment(final OrderId orderId) {
        return Awaitility.await("payment %s".formatted(orderId.value()))
                .atMost(TIMEOUT)
                .until(() -> paymentReadPort.findById(orderId), found -> found.isPresent())
                .orElseThrow();
    }

    private Money heldOfCustomer() {
        return walletReadPort.findById(PaymentValidTestData.Customer.CUSTOMER_ID).orElseThrow().getHeld();
    }
}
