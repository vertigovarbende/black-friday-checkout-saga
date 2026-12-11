package com.deveyk.orderflow.orchestrator.testsupport;

import com.deveyk.orderflow.shared.kafka.KafkaTopicProperties;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

// orchestrator-service'in dinlediği ama açmadığı topic'ler: sahipleri order, product ve payment. Testlerin broker'ında
// otomatik oluşturma kapalı ve o servisler çalışmıyor; testler burada açar.
@TestConfiguration(proxyBeanMethods = false)
public class OrchestratorTestTopicConfiguration {

    @Bean
    public NewTopic orderCreatedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_CREATED);
    }

    // Müşterinin iptal isteği: order-service açar (adım 9a).
    @Bean
    public NewTopic checkoutCancelRequestedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.CHECKOUT_CANCEL_REQUESTED);
    }

    @Bean
    public NewTopic stockReservedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.STOCK_RESERVED);
    }

    @Bean
    public NewTopic stockReserveFailedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.STOCK_RESERVE_FAILED);
    }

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
    public NewTopic orderCompletedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_COMPLETED);
    }

    @Bean
    public NewTopic paymentVoidedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.PAYMENT_VOIDED);
    }

    @Bean
    public NewTopic stockReleasedTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.STOCK_RELEASED);
    }

    @Bean
    public NewTopic orderCancelledTopic(final KafkaTopicProperties properties) {
        return properties.newTopic(TopicNames.ORDER_CANCELLED);
    }
}
