package com.deveyk.orderflow.feed.testsupport;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

// feed-service'in tükettiği ama açmadığı topic'ler: sahipleri order-service ve payment-service. Testlerin broker'ında
// otomatik oluşturma kapalı; testler burada açar.
@TestConfiguration(proxyBeanMethods = false)
public class FeedTestTopicConfiguration {

    @Bean
    public NewTopic orderCreatedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_CREATED);
    }

    @Bean
    public NewTopic paymentCapturedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_CAPTURED);
    }

    @Bean
    public NewTopic orderCompletedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_COMPLETED);
    }

    @Bean
    public NewTopic orderCancelledTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_CANCELLED);
    }
}
