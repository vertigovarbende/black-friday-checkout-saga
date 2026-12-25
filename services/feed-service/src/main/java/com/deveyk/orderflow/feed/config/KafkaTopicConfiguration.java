package com.deveyk.orderflow.feed.config;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// DLT'yi tüketen servis açar (event-catalog.md §4). feed-service event üretmez; dinlediği dört topic'i order-service ve
// payment-service açar.
@Configuration(proxyBeanMethods = false)
public class KafkaTopicConfiguration {

    @Bean
    public NewTopic orderCreatedDeadLetterTopic(final KafkaTopicProperties properties, final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_CREATED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic paymentCapturedDeadLetterTopic(final KafkaTopicProperties properties, final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.PAYMENT_CAPTURED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic orderCompletedDeadLetterTopic(final KafkaTopicProperties properties, final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_COMPLETED, kafkaProperties.getConsumer().getGroupId()));
    }

    @Bean
    public NewTopic orderCancelledDeadLetterTopic(final KafkaTopicProperties properties, final KafkaProperties kafkaProperties) {
        return properties.newTopic(TopicNames.deadLetter(TopicNames.ORDER_CANCELLED, kafkaProperties.getConsumer().getGroupId()));
    }
}
