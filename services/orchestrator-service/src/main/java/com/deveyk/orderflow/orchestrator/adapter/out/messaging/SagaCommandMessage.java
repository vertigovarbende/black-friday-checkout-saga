package com.deveyk.orderflow.orchestrator.adapter.out.messaging;

import com.deveyk.orderflow.shared.messaging.EventDefinition;

// Bir komutun mesajı: hangi tanımla (topic, tip, aggregate tipi) ve hangi payload'la gider.
record SagaCommandMessage(EventDefinition definition, Object payload) {
}
