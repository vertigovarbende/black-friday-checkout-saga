package com.deveyk.orderflow.notification.config;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// DLT'yi tüketen servis açar (event-catalog.md §4). notification-service event üretmez; order.completed ve
// order.cancelled'ı order-service açar.
@Configuration(proxyBeanMethods = false)
public class KafkaTopicConfiguration {

    @Bean
    public NewTopic orderCompletedDeadLetterTopic(final KafkaTopicProperties properties,
                                                  final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_COMPLETED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic orderCancelledDeadLetterTopic(final KafkaTopicProperties properties,
                                                  final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_CANCELLED, kafkaProperties.getConsumer().getGroupId()));
    }

    // checkout.cancel.rejected'ı orchestrator açar (adım 9b-1).
    @Bean
    public NewTopic checkoutCancelRejectedDeadLetterTopic(final KafkaTopicProperties properties,
                                                          final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.CHECKOUT_CANCEL_REJECTED, kafkaProperties.getConsumer().getGroupId()));
    }
}
