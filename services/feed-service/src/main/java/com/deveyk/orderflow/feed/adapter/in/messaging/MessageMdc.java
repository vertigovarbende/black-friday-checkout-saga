package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.observability.MdcKeys;
import org.slf4j.MDC;

import java.util.LinkedHashMap;
import java.util.Map;

final class MessageMdc {

    private MessageMdc() {
    }

    static void run(final String consumer, final EventMetadata metadata, final Runnable work) {

        final Map<String, String> context = context(consumer, metadata);
        context.forEach(MDC::put);

        try {
            work.run();
        } finally {
            context.keySet().forEach(MDC::remove);
        }
    }

    private static Map<String, String> context(final String consumer, final EventMetadata metadata) {

        final Map<String, String> context = new LinkedHashMap<>();

        context.put(MdcKeys.CONSUMER, consumer);
        context.put(MdcKeys.EVENT_ID, String.valueOf(metadata.eventId()));
        context.put(MdcKeys.EVENT_TYPE, String.valueOf(metadata.eventType()));
        context.put(MdcKeys.AGGREGATE_ID, String.valueOf(metadata.aggregateId()));

        if (metadata.correlationId() != null) {
            context.put(MdcKeys.CORRELATION_ID, metadata.correlationId());
        }

        return context;
    }
}
