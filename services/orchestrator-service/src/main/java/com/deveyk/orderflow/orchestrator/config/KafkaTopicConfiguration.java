package com.deveyk.orderflow.orchestrator.config;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Topic'i event'i üreten, DLT'yi tüketen servis açar (event-catalog.md §4): saga'nın yedi komutu ve dinlediği on
// cevabın DLT'leri. checkout.cancel.requested ve checkout.cancel.rejected müşteri iptaliyle gelir (adım 9).
@Configuration(proxyBeanMethods = false)
public class KafkaTopicConfiguration {

    // infra/debezium/orchestrator-outbox.json'daki topic.prefix (5c)
    static final String DEBEZIUM_TOPIC_PREFIX = "orchestrator";

    @Bean
    public NewTopic stockReserveRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.STOCK_RESERVE_REQUESTED);
    }

    @Bean
    public NewTopic paymentAuthorizeRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_AUTHORIZE_REQUESTED);
    }

    @Bean
    public NewTopic paymentCaptureRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_CAPTURE_REQUESTED);
    }

    @Bean
    public NewTopic orderCompleteRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_COMPLETE_REQUESTED);
    }

    @Bean
    public NewTopic orderCancelRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_CANCEL_REQUESTED);
    }

    @Bean
    public NewTopic stockReleaseRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.STOCK_RELEASE_REQUESTED);
    }

    @Bean
    public NewTopic paymentVoidRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_VOID_REQUESTED);
    }

    // Müşterinin iptal isteği (adım 9): reddini saga yayınlar, isteği order-service açar; DLT'si burada.
    @Bean
    public NewTopic checkoutCancelRejectedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.CHECKOUT_CANCEL_REJECTED);
    }

    // Connector'ın heartbeat kayıtları (local-development.md §4.3): publication'ı açan servis bunu da açar.
    @Bean
    public NewTopic debeziumHeartbeatTopic(final KafkaTopicProperties properties) {
        return properties.newHeartbeatTopic(TopicNames.debeziumHeartbeat(DEBEZIUM_TOPIC_PREFIX));
    }

    @Bean
    public NewTopic orderCreatedDeadLetterTopic(final KafkaTopicProperties properties,
                                                final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_CREATED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic stockReservedDeadLetterTopic(final KafkaTopicProperties properties,
                                                 final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.STOCK_RESERVED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic stockReserveFailedDeadLetterTopic(final KafkaTopicProperties properties,
                                                      final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.STOCK_RESERVE_FAILED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic paymentAuthorizedDeadLetterTopic(final KafkaTopicProperties properties,
                                                     final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.PAYMENT_AUTHORIZED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic paymentAuthorizeFailedDeadLetterTopic(final KafkaTopicProperties properties,
                                                          final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.PAYMENT_AUTHORIZE_FAILED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic paymentCapturedDeadLetterTopic(final KafkaTopicProperties properties,
                                                   final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.PAYMENT_CAPTURED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic orderCompletedDeadLetterTopic(final KafkaTopicProperties properties,
                                                  final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_COMPLETED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic paymentVoidedDeadLetterTopic(final KafkaTopicProperties properties,
                                                 final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.PAYMENT_VOIDED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic stockReleasedDeadLetterTopic(final KafkaTopicProperties properties,
                                                 final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.STOCK_RELEASED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic orderCancelledDeadLetterTopic(final KafkaTopicProperties properties,
                                                  final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_CANCELLED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic checkoutCancelRequestedDeadLetterTopic(final KafkaTopicProperties properties,
                                                           final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.CHECKOUT_CANCEL_REQUESTED, kafkaProperties.getConsumer().getGroupId()));
    }
}
