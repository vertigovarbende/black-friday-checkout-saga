package com.deveyk.orderflow.orchestrator.config;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Topic'i event'i üreten, DLT'yi tüketen servis açar (event-catalog.md §4): saga'nın yedi komutu. Dinlediği cevapların
// DLT'leri listener'larla gelir (5b-2), checkout.cancel.rejected müşteri iptaliyle (adım 9).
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

    // Connector'ın heartbeat kayıtları (local-development.md §4.3): publication'ı açan servis bunu da açar.
    @Bean
    public NewTopic debeziumHeartbeatTopic(final KafkaTopicProperties properties) {
        return properties.newHeartbeatTopic(TopicNames.debeziumHeartbeat(DEBEZIUM_TOPIC_PREFIX));
    }
}
