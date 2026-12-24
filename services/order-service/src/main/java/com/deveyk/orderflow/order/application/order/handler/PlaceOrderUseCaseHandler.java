package com.deveyk.orderflow.order.application.order.handler;

import com.deveyk.orderflow.order.application.order.model.FlashSaleGateLine;
import com.deveyk.orderflow.order.application.order.model.FlashSaleGateResult;
import com.deveyk.orderflow.order.application.order.port.FlashSaleGatePort;
import com.deveyk.orderflow.order.application.order.port.OrderDomainEventPort;
import com.deveyk.orderflow.order.application.order.port.OrderReadPort;
import com.deveyk.orderflow.order.application.order.port.OrderSavePort;
import com.deveyk.orderflow.order.application.order.usecase.PlaceOrderUseCase;
import com.deveyk.orderflow.order.application.product.port.ProductSnapshotReadPort;
import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.order.exception.FlashSaleSoldOutException;
import com.deveyk.orderflow.order.domain.order.exception.ProductNotAvailableException;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderLine;
import com.deveyk.orderflow.order.domain.product.model.ProductSnapshot;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class PlaceOrderUseCaseHandler implements UseCaseHandler<Order, PlaceOrderUseCase> {

    private final ProductSnapshotReadPort productSnapshotReadPort;
    private final OrderSavePort orderSavePort;
    private final OrderReadPort orderReadPort;
    private final OrderDomainEventPort orderDomainEventPort;
    private final FlashSaleGatePort flashSaleGatePort;
    private final Clock clock;

    @Override
    @Transactional
    public Order handle(final PlaceOrderUseCase useCase) {

        final Set<ProductId> productIds = useCase.lines().stream()
                .map(PlaceOrderUseCase.Line::productId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        final Map<ProductId, ProductSnapshot> products = productSnapshotReadPort.findAllByIds(productIds).stream()
                .collect(Collectors.toMap(ProductSnapshot::getId, Function.identity()));

        final List<ProductId> missing = productIds.stream()
                .filter(productId -> !products.containsKey(productId))
                .toList();

        if (!missing.isEmpty()) {
            throw new ProductNotAvailableException(missing);
        }

        final List<OrderLine> lines = useCase.lines().stream()
                .map(line -> toOrderLine(products.get(line.productId()), line))
                .toList();

        final Instant now = clock.instant();
        final Order order = Order.place(useCase.customerId(), lines, now);
        this.passFlashSaleGate(order, products, now);
        orderSavePort.create(order);
        orderDomainEventPort.publishOrderCreated(order);

        log.info("Order placed orderId={} customerId={} lines={}", order.getId().value(), order.getCustomerId().value(), order.getLines().size());
        return order;
    }

    private void passFlashSaleGate(final Order order, final Map<ProductId, ProductSnapshot> products, final Instant now) {

        final List<FlashSaleGateLine> gateLines = order.getLines().stream()
                .filter(line -> products.get(line.getProductId()).isInFlashSaleAt(now))
                .map(line -> new FlashSaleGateLine(line.getProductId(), products.get(line.getProductId()).getFlashSale(), line.getQuantity()))
                .toList();

        if (gateLines.isEmpty()) {
            return;
        }

        FlashSaleGateResult result = flashSaleGatePort.take(gateLines);

        if (result.outcome() == FlashSaleGateResult.Outcome.MISSING) {
            seedGates(gateLines, result.productIds());
            result = flashSaleGatePort.take(gateLines);
        }

        // Kurulduktan hemen sonra yine MISSING: kapının ömrü (satışın sonu) o arada doldu; satış bitti, tükendi sayılır.
        if (result.outcome() != FlashSaleGateResult.Outcome.TAKEN) {
            throw new FlashSaleSoldOutException(result.productIds());
        }
    }

    private void seedGates(final List<FlashSaleGateLine> gateLines, final List<ProductId> missing) {

        for (final FlashSaleGateLine line : gateLines) {

            if (!missing.contains(line.productId())) {
                continue;
            }

            final long ordered = orderReadPort.sumQuantityOrderedSince(line.productId(), line.flashSale().startsAt());
            final int remaining = (int) Math.max(0, line.flashSale().quantity().value() - ordered);
            flashSaleGatePort.seed(line.productId(), line.flashSale(), new Quantity(remaining));

            log.info("Flash sale gate seeded productId={} startsAt={} quantity={} ordered={} remaining={}", line.productId().value(),
                    line.flashSale().startsAt(), line.flashSale().quantity().value(), ordered, remaining);
        }
    }

    private static OrderLine toOrderLine(final ProductSnapshot product, final PlaceOrderUseCase.Line line) {
        return OrderLine.create(product.getId(), product.getName(), product.getUnitPrice(), line.quantity());
    }
}
