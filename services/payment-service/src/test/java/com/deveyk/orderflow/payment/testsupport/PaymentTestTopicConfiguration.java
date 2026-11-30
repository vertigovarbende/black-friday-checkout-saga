package com.deveyk.orderflow.payment.testsupport;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

// payment-service'in tükettiği ama açmadığı topic'ler: sahibi orchestrator (adım 5). Testlerin broker'ında otomatik
// oluşturma kapalı; orchestrator gelene kadar testler burada açar.
@TestConfiguration(proxyBeanMethods = false)
public class PaymentTestTopicConfiguration {

    @Bean
    public NewTopic paymentAuthorizeRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_AUTHORIZE_REQUESTED);
    }

    @Bean
    public NewTopic paymentCaptureRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_CAPTURE_REQUESTED);
    }

    @Bean
    public NewTopic paymentVoidRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_VOID_REQUESTED);
    }
}
