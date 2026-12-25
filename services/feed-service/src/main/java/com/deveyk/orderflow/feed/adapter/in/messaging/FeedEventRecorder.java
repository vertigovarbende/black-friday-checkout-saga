package com.deveyk.orderflow.feed.adapter.in.messaging;

import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.observability.MdcKeys;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
class FeedEventRecorder {

    private final UseCaseHandler<FeedEntryId, RecordFeedEventUseCase> recordFeedEventUseCaseHandler;

    void record(final String consumer, final EventMetadata metadata, final Supplier<RecordFeedEventUseCase> useCase) {

        final Map<String, String> context = mdcContext(consumer, metadata);
        context.forEach(MDC::put);

        try {
            recordFeedEventUseCaseHandler.handle(useCase.get());
        } finally {
            context.keySet().forEach(MDC::remove);
        }
    }

    private static Map<String, String> mdcContext(final String consumer, final EventMetadata metadata) {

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
