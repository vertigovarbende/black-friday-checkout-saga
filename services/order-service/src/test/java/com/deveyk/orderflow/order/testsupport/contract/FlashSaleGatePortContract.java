package com.deveyk.orderflow.order.testsupport.contract;

import com.deveyk.orderflow.order.application.order.model.FlashSaleGateLine;
import com.deveyk.orderflow.order.application.order.model.FlashSaleGateResult;
import com.deveyk.orderflow.order.application.order.port.FlashSaleGatePort;
import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.product.model.FlashSale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// FlashSaleGatePort sözleşmesi (07 §12.1). Aynı testler bellekteki fake'e (Surefire) ve Redis adapter'ına (Failsafe)
// karşı koşar. Satış gerçek saatle şimdi başlar, bir saat sürer: Redis'teki key'in ömrü satışın sonuna kadar.
public interface FlashSaleGatePortContract {

    FlashSaleGatePort gatePort();

    @Test
    @DisplayName("Kapı kadar adet geçer, fazlası SOLD_OUT; ret kapıyı değiştirmez")
    default void givenSeededGate_whenTakeUntilEmpty_thenSoldOutWithoutChangingGate() {
        // Given
        final ProductId productId = newProduct();
        final FlashSale sale = newSale(3);
        gatePort().seed(productId, sale, new Quantity(3));

        // When
        final FlashSaleGateResult first = gatePort().take(List.of(line(productId, sale, 2)));
        final FlashSaleGateResult tooMany = gatePort().take(List.of(line(productId, sale, 2)));
        final FlashSaleGateResult last = gatePort().take(List.of(line(productId, sale, 1)));
        final FlashSaleGateResult afterEmpty = gatePort().take(List.of(line(productId, sale, 1)));

        // Then
        assertThat(first).isEqualTo(FlashSaleGateResult.taken());
        assertThat(tooMany).isEqualTo(FlashSaleGateResult.soldOut(productId));
        assertThat(last).isEqualTo(FlashSaleGateResult.taken());
        assertThat(afterEmpty).isEqualTo(FlashSaleGateResult.soldOut(productId));
    }

    @Test
    @DisplayName("Hepsi ya da hiçbiri: iki ürünlü siparişte biri yetmezse diğerinin kapısı da düşmez")
    default void givenOneGateTooSmall_whenTakeTwoLines_thenNeitherGateChanges() {
        // Given
        final ProductId large = newProduct();
        final ProductId small = newProduct();
        final FlashSale sale = newSale(5);
        gatePort().seed(large, sale, new Quantity(5));
        gatePort().seed(small, sale, new Quantity(1));

        // When
        final FlashSaleGateResult result = gatePort().take(List.of(line(large, sale, 2), line(small, sale, 2)));

        // Then
        assertThat(result).isEqualTo(FlashSaleGateResult.soldOut(small));
        assertThat(gatePort().take(List.of(line(large, sale, 5)))).isEqualTo(FlashSaleGateResult.taken());
    }

    @Test
    @DisplayName("Kurulmamış kapı MISSING döner ve kurulu kapıyı da düşmez")
    default void givenOneGateMissing_whenTake_thenMissingAndNothingTaken() {
        // Given
        final ProductId seeded = newProduct();
        final ProductId missing = newProduct();
        final FlashSale sale = newSale(5);
        gatePort().seed(seeded, sale, new Quantity(5));

        // When
        final FlashSaleGateResult result = gatePort().take(List.of(line(seeded, sale, 1), line(missing, sale, 1)));

        // Then
        assertThat(result).isEqualTo(FlashSaleGateResult.missing(List.of(missing)));
        assertThat(gatePort().take(List.of(line(seeded, sale, 5)))).isEqualTo(FlashSaleGateResult.taken());
    }

    @Test
    @DisplayName("Kurulu kapıyı yeniden kurmak değerini değiştirmez: iki instance aynı anda kurarsa ilki kazanır")
    default void givenSeededGate_whenSeedAgain_thenFirstValueKept() {
        // Given
        final ProductId productId = newProduct();
        final FlashSale sale = newSale(10);
        gatePort().seed(productId, sale, new Quantity(2));

        // When
        gatePort().seed(productId, sale, new Quantity(10));

        // Then
        assertThat(gatePort().take(List.of(line(productId, sale, 3)))).isEqualTo(FlashSaleGateResult.soldOut(productId));
        assertThat(gatePort().take(List.of(line(productId, sale, 2)))).isEqualTo(FlashSaleGateResult.taken());
    }

    @Test
    @DisplayName("Aynı ürünün yeni satışı ayrı bir kapıdır")
    default void givenNewSaleOfSameProduct_whenTake_thenMissing() {
        // Given
        final ProductId productId = newProduct();
        final FlashSale oldSale = newSale(5);
        final FlashSale newSale = new FlashSale(new Quantity(5), oldSale.startsAt().plusSeconds(1), oldSale.endsAt());
        gatePort().seed(productId, oldSale, new Quantity(5));

        // When
        final FlashSaleGateResult result = gatePort().take(List.of(line(productId, newSale, 1)));

        // Then
        assertThat(result).isEqualTo(FlashSaleGateResult.missing(List.of(productId)));
    }

    private static ProductId newProduct() {
        return new ProductId(UUID.randomUUID());
    }

    private static FlashSale newSale(final int quantity) {
        final Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        return new FlashSale(new Quantity(quantity), now, now.plus(Duration.ofHours(1)));
    }

    private static FlashSaleGateLine line(final ProductId productId, final FlashSale sale, final int quantity) {
        return new FlashSaleGateLine(productId, sale, new Quantity(quantity));
    }
}
