package com.deveyk.orderflow.order.adapter.out.redis;

import com.deveyk.orderflow.order.application.order.model.FlashSaleGateLine;
import com.deveyk.orderflow.order.application.order.model.FlashSaleGateResult;
import com.deveyk.orderflow.order.application.order.port.FlashSaleGatePort;
import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.product.model.FlashSale;
import com.deveyk.orderflow.shared.redis.RedisGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

// Kapı Redis'te bir sayaç: key'de ürün ve satışın başlangıcı, ömrü satışın sonuna kadar. Fail-closed (callOrThrow):
// Redis yoksa RedisUnavailableException → 503. Timeout alan bir take Redis'te sonradan çalışmış olabilir (deney 8.2),
// Lettuce yeniden bağlanınca da tekrar gönderebilir (deney 7.6): ikisi de kapıyı eksik sayar, fazla satış olmaz.
@Component
@RequiredArgsConstructor
class RedisFlashSaleGateAdapter implements FlashSaleGatePort {

    static final String USE = "stock-gate";
    static final String KEY_PREFIX = "orderflow:order:stock-gate:";

    private static final long TAKEN = 1;
    private static final long SOLD_OUT = 2;

    static final String TAKE_SCRIPT = "redis/stock-gate-take.lua";
    static final String SEED_SCRIPT = "redis/stock-gate-seed.lua";

    private static final RedisScript<List> TAKE = RedisScript.of(new ClassPathResource(TAKE_SCRIPT), List.class);
    private static final RedisScript<Long> SEED = RedisScript.of(new ClassPathResource(SEED_SCRIPT), Long.class);

    private final StringRedisTemplate redis;
    private final RedisGuard redisGuard;

    @Override
    public FlashSaleGateResult take(final List<FlashSaleGateLine> lines) {

        final List<String> keys = lines.stream()
                .map(line -> key(line.productId(), line.flashSale()))
                .toList();

        final Object[] quantities = lines.stream()
                .map(line -> Integer.toString(line.quantity().value()))
                .toArray();

        final List<?> result = redisGuard.callOrThrow(USE, () -> redis.execute(TAKE, keys, quantities));
        return toResult(result, lines);
    }

    @Override
    public void seed(final ProductId productId, final FlashSale flashSale, final Quantity remaining) {
        final List<String> keys = List.of(key(productId, flashSale));
        redisGuard.callOrThrow(USE, () -> redis.execute(SEED, keys, Integer.toString(remaining.value()), Long.toString(flashSale.endsAt().toEpochMilli())));
    }

    static String key(final ProductId productId, final FlashSale flashSale) {
        return KEY_PREFIX + productId.value() + ":" + flashSale.startsAt().toEpochMilli();
    }

    private static FlashSaleGateResult toResult(final List<?> result, final List<FlashSaleGateLine> lines) {
        final long outcome = ((Number) result.get(0)).longValue();

        if (outcome == TAKEN) {
            return FlashSaleGateResult.taken();
        }

        if (outcome == SOLD_OUT) {
            return FlashSaleGateResult.soldOut(productAt(result.get(1), lines));
        }

        final List<ProductId> missing = new ArrayList<>();
        for (int i = 1; i < result.size(); i++) {
            missing.add(productAt(result.get(i), lines));
        }
        return FlashSaleGateResult.missing(missing);
    }

    private static ProductId productAt(final Object luaIndex, final List<FlashSaleGateLine> lines) {
        return lines.get(((Number) luaIndex).intValue() - 1).productId();
    }
}
