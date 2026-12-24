package com.deveyk.orderflow.order.domain.product.model;

import com.deveyk.orderflow.order.domain.common.model.Money;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.product.exception.ProductSnapshotErrorCode;
import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
import com.deveyk.orderflow.order.testsupport.builder.ProductSnapshotBuilder;
import com.deveyk.orderflow.shared.domain.exception.DomainValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static com.deveyk.orderflow.order.testsupport.OrderValidTestData.TRY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductSnapshotTest {

    @Test
    @DisplayName("Geçerli alanlarla ürün kopyası kurulur")
    void givenValidValues_whenRehydrate_thenFieldsSet() {
        // When
        final ProductSnapshot product = new ProductSnapshotBuilder()
                .withValidValues()
                .build();

        // Then
        assertThat(product.getId()).isEqualTo(OrderValidTestData.Product.PRODUCT_ID);
        assertThat(product.getName()).isEqualTo(OrderValidTestData.Product.NAME);
        assertThat(product.getUnitPrice()).isEqualTo(OrderValidTestData.Product.UNIT_PRICE_MONEY);
        assertThat(product.getVersion()).isZero();
    }

    @Test
    @DisplayName("Yeni kopya product.changed'deki ürün sürümüyle oluşturulur; kendi optimistic lock sürümü 0'dır")
    void givenValidValues_whenCreate_thenFieldsAndVersionsSet() {
        // When
        final ProductSnapshot product = ProductSnapshot.create(OrderValidTestData.Product.PRODUCT_ID,
                OrderValidTestData.Product.NAME, OrderValidTestData.Product.UNIT_PRICE_MONEY, null, 3L);

        // Then
        assertThat(product.getName()).isEqualTo(OrderValidTestData.Product.NAME);
        assertThat(product.getUnitPrice()).isEqualTo(OrderValidTestData.Product.UNIT_PRICE_MONEY);
        assertThat(product.getProductVersion()).isEqualTo(3L);
        assertThat(product.getVersion()).isZero();
    }

    @Test
    @DisplayName("Negatif ürün sürümüyle kopya oluşturulamaz")
    void givenNegativeProductVersion_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new ProductSnapshotBuilder().withValidValues().withProductVersion(-1L).build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductSnapshotErrorCode.PRODUCT_VERSION_NEGATIVE));
    }

    @Test
    @DisplayName("Daha yeni sürüm uygulanır: ad, fiyat ve ürün sürümü değişir")
    void givenNewerVersion_whenApplyChange_thenApplied() {
        // Given
        final ProductSnapshot product = new ProductSnapshotBuilder().withValidValues().withProductVersion(2L).build();
        final Money newPrice = new Money(new BigDecimal("279.90"), TRY);

        // When
        final boolean applied = product.applyChange("Wireless Headphones Pro", newPrice, null, 3L);

        // Then
        assertThat(applied).isTrue();
        assertThat(product.getName()).isEqualTo("Wireless Headphones Pro");
        assertThat(product.getUnitPrice()).isEqualTo(newPrice);
        assertThat(product.getProductVersion()).isEqualTo(3L);
    }

    @ParameterizedTest(name = "mevcut sürüm 2, gelen sürüm {0}")
    @ValueSource(longs = {2L, 1L, 0L})
    @DisplayName("Aynı ya da eski sürüm (yeniden yayın, geç gelen kopya) hiçbir şeyi değiştirmez")
    void givenSameOrOlderVersion_whenApplyChange_thenIgnored(final long incomingVersion) {
        // Given
        final ProductSnapshot product = new ProductSnapshotBuilder().withValidValues().withProductVersion(2L).build();

        // When
        final boolean applied = product.applyChange("Old Name", new Money(new BigDecimal("1.00"), TRY), null, incomingVersion);

        // Then
        assertThat(applied).isFalse();
        assertThat(product.getName()).isEqualTo(OrderValidTestData.Product.NAME);
        assertThat(product.getUnitPrice()).isEqualTo(OrderValidTestData.Product.UNIT_PRICE_MONEY);
        assertThat(product.getProductVersion()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Daha yeni sürüm de kuralları geçmelidir; geçmezse kopya değişmez")
    void givenNewerVersionWithBlankName_whenApplyChange_thenRejectedAndUnchanged() {
        // Given
        final ProductSnapshot product = new ProductSnapshotBuilder().withValidValues().withProductVersion(2L).build();

        // When / Then
        assertThatThrownBy(() -> product.applyChange(" ", new Money(new BigDecimal("279.90"), TRY), null, 3L))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductSnapshotErrorCode.PRODUCT_NAME_REQUIRED));
        assertThat(product.getName()).isEqualTo(OrderValidTestData.Product.NAME);
        assertThat(product.getProductVersion()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Kimliği olmayan ürün kopyası kurulamaz")
    void givenNoId_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new ProductSnapshotBuilder().withValidValues().withId(null).build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductSnapshotErrorCode.PRODUCT_ID_REQUIRED));
    }

    @Test
    @DisplayName("Adı boş olan ürün kopyası kurulamaz")
    void givenBlankName_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new ProductSnapshotBuilder().withValidValues().withName(" ").build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductSnapshotErrorCode.PRODUCT_NAME_REQUIRED));
    }

    @Test
    @DisplayName("Adı en fazla 200 karakter olabilir; sipariş satırının sınırıyla aynı")
    void givenTooLongName_whenRehydrate_thenRejected() {
        // Given
        final String name = "x".repeat(ProductSnapshot.MAX_NAME_LENGTH + 1);

        // When / Then
        assertThatThrownBy(() -> new ProductSnapshotBuilder().withValidValues().withName(name).build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductSnapshotErrorCode.PRODUCT_NAME_TOO_LONG));
    }

    @Test
    @DisplayName("Fiyatı olmayan ürün kopyası kurulamaz")
    void givenNoUnitPrice_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new ProductSnapshotBuilder().withValidValues().withUnitPrice(null).build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductSnapshotErrorCode.UNIT_PRICE_REQUIRED));
    }

    @Test
    @DisplayName("Fiyatı sıfır olan ürün kopyası kurulamaz")
    void givenZeroUnitPrice_whenRehydrate_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new ProductSnapshotBuilder().withValidValues()
                .withUnitPrice(new Money(BigDecimal.ZERO, TRY)).build())
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductSnapshotErrorCode.UNIT_PRICE_MUST_BE_POSITIVE));
    }

    @Test
    @DisplayName("Daha yeni sürüm flash sale'i de getirir; satış [startsAt, endsAt) aralığında sürer")
    void givenNewerVersionWithFlashSale_whenApplyChange_thenInFlashSaleOnlyDuringSale() {
        // Given
        final ProductSnapshot product = new ProductSnapshotBuilder().withValidValues().withProductVersion(1L).build();
        final FlashSale sale = new FlashSale(new Quantity(5), OrderValidTestData.NOW, OrderValidTestData.NOW.plusSeconds(60));

        // When
        product.applyChange(OrderValidTestData.Product.NAME, OrderValidTestData.Product.UNIT_PRICE_MONEY, sale, 2L);

        // Then
        assertThat(product.getFlashSale()).isEqualTo(sale);
        assertThat(product.isInFlashSaleAt(OrderValidTestData.NOW.minusMillis(1))).isFalse();
        assertThat(product.isInFlashSaleAt(OrderValidTestData.NOW)).isTrue();
        assertThat(product.isInFlashSaleAt(OrderValidTestData.NOW.plusSeconds(60))).isFalse();
    }

    @Test
    @DisplayName("Satışı olmayan kopya hiçbir anda flash sale'de değildir")
    void givenNoFlashSale_whenIsInFlashSaleAt_thenFalse() {
        // Given
        final ProductSnapshot product = new ProductSnapshotBuilder().withValidValues().build();

        // When / Then
        assertThat(product.isInFlashSaleAt(OrderValidTestData.NOW)).isFalse();
    }

    @Test
    @DisplayName("Bitişi başlangıcından sonra olmayan flash sale kurulamaz: ORD_208")
    void givenEndNotAfterStart_whenCreateFlashSale_thenRejected() {
        // When / Then
        assertThatThrownBy(() -> new FlashSale(new Quantity(5), OrderValidTestData.NOW, OrderValidTestData.NOW))
                .isInstanceOfSatisfying(DomainValidationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ProductSnapshotErrorCode.FLASH_SALE_PERIOD_INVALID));
    }
}
