package com.deveyk.orderflow.feed.application.feed.handler;

import com.deveyk.orderflow.feed.application.feed.port.FeedBroadcastPort;
import com.deveyk.orderflow.feed.application.feed.usecase.BroadcastFeedEventUseCase;
import com.deveyk.orderflow.feed.domain.feed.model.FeedEntryId;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BroadcastFeedEventUseCaseHandler implements UseCaseHandler<FeedEntryId, BroadcastFeedEventUseCase> {

    private final FeedBroadcastPort feedBroadcastPort;

    @Override
    public FeedEntryId handle(final BroadcastFeedEventUseCase useCase) {

        feedBroadcastPort.publish(useCase.entryId(), useCase.event());

        log.debug("Feed event broadcast type={} orderId={} entryId={}", useCase.event().getType(), useCase.event().getOrderId(), useCase.entryId().value());
        return useCase.entryId();
    }
}
