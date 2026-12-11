package com.deveyk.orderflow.order.config;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Topic'i event'i üreten, DLT'yi tüketen servis açar (event-catalog.md §4). product.changed'i product-service,
// order.complete.requested ve order.cancel.requested'ı orchestrator-service açar.
@Configuration(proxyBeanMethods = false)
public class KafkaTopicConfiguration {

    // infra/debezium/order-outbox.json'daki topic.prefix
    static final String DEBEZIUM_TOPIC_PREFIX = "order";

    @Bean
    public NewTopic orderCreatedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_CREATED);
    }

    @Bean
    public NewTopic orderCompletedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_COMPLETED);
    }

    @Bean
    public NewTopic orderCancelledTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_CANCELLED);
    }

    // Müşterinin iptal isteği (komut): saga'ya giden tek komut ki orchestrator'dan çıkmaz; üreten order-service açar.
    @Bean
    public NewTopic checkoutCancelRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.CHECKOUT_CANCEL_REQUESTED);
    }

    // Connector'ın heartbeat kayıtları (local-development.md §4.3): publication'ı açan servis bunu da açar.
    @Bean
    public NewTopic debeziumHeartbeatTopic(final KafkaTopicProperties properties) {
        return properties.newHeartbeatTopic(TopicNames.debeziumHeartbeat(DEBEZIUM_TOPIC_PREFIX));
    }

    @Bean
    public NewTopic productChangedDeadLetterTopic(final KafkaTopicProperties properties,
                                                  final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.PRODUCT_CHANGED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic orderCompleteRequestedDeadLetterTopic(final KafkaTopicProperties properties,
                                                          final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_COMPLETE_REQUESTED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic orderCancelRequestedDeadLetterTopic(final KafkaTopicProperties properties,
                                                        final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_CANCEL_REQUESTED, kafkaProperties.getConsumer().getGroupId()));
    }
}
