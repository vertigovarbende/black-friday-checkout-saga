package com.deveyk.orderflow.order.testsupport;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

// order-service'in tükettiği ama açmadığı topic'ler: product.changed'i product-service, saga komutlarını
// orchestrator-service açar. Testlerin broker'ında otomatik oluşturma kapalı; testler burada açar.
@TestConfiguration(proxyBeanMethods = false)
public class OrderTestTopicConfiguration {

    @Bean
    public NewTopic productChangedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PRODUCT_CHANGED);
    }

    @Bean
    public NewTopic orderCompleteRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_COMPLETE_REQUESTED);
    }

    @Bean
    public NewTopic orderCancelRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_CANCEL_REQUESTED);
    }
}
