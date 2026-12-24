package com.deveyk.orderflow.order.testsupport.fake;

import com.deveyk.orderflow.order.application.order.model.FlashSaleGateLine;
import com.deveyk.orderflow.order.application.order.model.FlashSaleGateResult;
import com.deveyk.orderflow.order.application.order.port.FlashSaleGatePort;
import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.product.model.FlashSale;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// RedisFlashSaleGateAdapter'ın bellekteki karşılığı; FlashSaleGatePortContract'tan geçer (07 §7). Kapının ömrünü
// (satışın sonu) tutmaz: handler testlerinde zaman ilerlemez.
public class InMemoryFlashSaleGateAdapter implements FlashSaleGatePort {

    private final Map<String, Integer> gates = new HashMap<>();
    private int takeCalls;

    @Override
    public FlashSaleGateResult take(final List<FlashSaleGateLine> lines) {
        takeCalls++;

        final List<ProductId> missing = new ArrayList<>();
        for (final FlashSaleGateLine line : lines) {
            final Integer left = gates.get(key(line.productId(), line.flashSale()));
            if (left == null) {
                missing.add(line.productId());
            } else if (left < line.quantity().value()) {
                return FlashSaleGateResult.soldOut(line.productId());
            }
        }

        if (!missing.isEmpty()) {
            return FlashSaleGateResult.missing(missing);
        }

        for (final FlashSaleGateLine line : lines) {
            gates.merge(key(line.productId(), line.flashSale()), -line.quantity().value(), Integer::sum);
        }
        return FlashSaleGateResult.taken();
    }

    @Override
    public void seed(final ProductId productId, final FlashSale flashSale, final Quantity remaining) {
        gates.putIfAbsent(key(productId, flashSale), remaining.value());
    }

    public int takeCalls() {
        return takeCalls;
    }

    public Integer remaining(final ProductId productId, final FlashSale flashSale) {
        return gates.get(key(productId, flashSale));
    }

    // Redis'teki gibi Redis'in boş açılması
    public void clear() {
        gates.clear();
    }

    private static String key(final ProductId productId, final FlashSale flashSale) {
        return productId.value() + ":" + flashSale.startsAt().toEpochMilli();
    }
}
