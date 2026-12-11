package com.deveyk.orderflow.notification.testsupport;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

// notification-service'in tükettiği ama açmadığı topic'ler: sahipleri order-service ve orchestrator-service. Testlerin broker'ında otomatik
// oluşturma kapalı; testler burada açar.
@TestConfiguration(proxyBeanMethods = false)
public class NotificationTestTopicConfiguration {

    @Bean
    public NewTopic orderCompletedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_COMPLETED);
    }

    @Bean
    public NewTopic orderCancelledTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_CANCELLED);
    }

    @Bean
    public NewTopic checkoutCancelRejectedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.CHECKOUT_CANCEL_REJECTED);
    }
}
