package com.deveyk.orderflow.payment.config;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Topic'i event'i üreten, DLT'yi tüketen servis açar (event-catalog.md §4): payment-service'in ürettiği dört topic.
// Tükettiği komutların DLT'leri listener'larla birlikte gelir (adım 4b-2); komut topic'lerini orchestrator açar (adım 5).
@Configuration(proxyBeanMethods = false)
public class KafkaTopicConfiguration {

    // infra/debezium/payment-outbox.json'daki topic.prefix
    static final String DEBEZIUM_TOPIC_PREFIX = "payment";

    @Bean
    public NewTopic paymentAuthorizedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_AUTHORIZED);
    }

    @Bean
    public NewTopic paymentAuthorizeFailedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_AUTHORIZE_FAILED);
    }

    @Bean
    public NewTopic paymentCapturedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_CAPTURED);
    }

    @Bean
    public NewTopic paymentVoidedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_VOIDED);
    }

    // Connector'ın heartbeat kayıtları (local-development.md §4.3): publication'ı açan servis bunu da açar.
    @Bean
    public NewTopic debeziumHeartbeatTopic(final KafkaTopicProperties properties) {
        return properties.newHeartbeatTopic(TopicNames.debeziumHeartbeat(DEBEZIUM_TOPIC_PREFIX));
    }
}
