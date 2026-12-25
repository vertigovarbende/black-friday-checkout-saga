package com.deveyk.orderflow.feed.application.feed.handler;

import com.deveyk.orderflow.feed.application.feed.port.FeedStreamPort;
import com.deveyk.orderflow.feed.application.feed.usecase.RecordFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEvent;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

// Veritabanı yok, transaction yok: tekrar koruması akışın kendisinde (XADD IDMP, deney 12.7).
@Slf4j
@Component
@RequiredArgsConstructor
public class RecordFeedEventUseCaseHandler implements UseCaseHandler<FeedEntryId, RecordFeedEventUseCase> {

    private final FeedStreamPort feedStreamPort;

    @Override
    public FeedEntryId handle(final RecordFeedEventUseCase useCase) {

        final FeedEvent event = useCase.event();
        final FeedEntryId entryId = feedStreamPort.append(event);

        log.info("Feed event recorded type={} orderId={} entryId={}", event.getType(), event.getOrderId(), entryId.value());
        return entryId;
    }
}
