package com.deveyk.orderflow.order.application.order.handler;

import com.deveyk.orderflow.order.application.order.port.OrderDomainEventPort;
import com.deveyk.orderflow.order.application.order.usecase.PlaceOrderUseCase;
import com.deveyk.orderflow.order.application.product.port.ProductSnapshotReadPort;
import com.deveyk.orderflow.order.domain.common.model.Money;
import com.deveyk.orderflow.order.domain.common.model.ProductId;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.order.exception.FlashSaleSoldOutException;
import com.deveyk.orderflow.order.domain.order.exception.OrderErrorCode;
import com.deveyk.orderflow.order.domain.order.exception.ProductNotAvailableException;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderLine;
import com.deveyk.orderflow.order.domain.order.model.OrderStatus;
import com.deveyk.orderflow.order.domain.product.model.FlashSale;
import com.deveyk.orderflow.order.domain.product.model.ProductSnapshot;
import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
import com.deveyk.orderflow.order.testsupport.builder.OrderBuilder;
import com.deveyk.orderflow.order.testsupport.builder.OrderLineBuilder;
import com.deveyk.orderflow.order.testsupport.builder.PlaceOrderUseCaseBuilder;
import com.deveyk.orderflow.order.testsupport.builder.ProductSnapshotBuilder;
import com.deveyk.orderflow.order.testsupport.fake.InMemoryFlashSaleGateAdapter;
import com.deveyk.orderflow.order.testsupport.fake.InMemoryOrderAdapter;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import com.deveyk.orderflow.shared.testsupport.time.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.deveyk.orderflow.order.testsupport.OrderValidTestData.NOW;
import static com.deveyk.orderflow.order.testsupport.OrderValidTestData.TRY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class PlaceOrderUseCaseHandlerTest extends OrderflowUnitTest {

    private static final ProductSnapshot HEADPHONES = new ProductSnapshotBuilder()
            .withValidValues()
            .build();

    private static final ProductSnapshot CABLE = new ProductSnapshotBuilder()
            .withValidValues()
            .withSecondProduct()
            .build();

    @Mock
    private ProductSnapshotReadPort productSnapshotReadPort;

    @Mock
    private OrderDomainEventPort orderDomainEventPort;

    private final InMemoryOrderAdapter orderAdapter = new InMemoryOrderAdapter();

    private final InMemoryFlashSaleGateAdapter flashSaleGate = new InMemoryFlashSaleGateAdapter();

    private final MutableClock clock = MutableClock.at(NOW);

    private PlaceOrderUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new PlaceOrderUseCaseHandler(productSnapshotReadPort, orderAdapter, orderAdapter, orderDomainEventPort, flashSaleGate, clock);
    }

    @Test
    @DisplayName("Satırların adı ve fiyatı ürün kopyasından alınır; sipariş PENDING olarak kaydedilir")
    void givenKnownProducts_whenHandle_thenOrderPlacedWithSnapshotNameAndPrice() {
        // Given
        final PlaceOrderUseCase useCase = new PlaceOrderUseCaseBuilder()
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .withLine(HEADPHONES.getId(), 2)
                .withLine(CABLE.getId(), 1)
                .build();
        Mockito.when(productSnapshotReadPort.findAllByIds(Set.of(HEADPHONES.getId(), CABLE.getId())))
                .thenReturn(List.of(CABLE, HEADPHONES));

        // When
        final Order placed = handler.handle(useCase);

        // Then
        assertThat(placed.getCustomerId()).isEqualTo(OrderValidTestData.Customer.CUSTOMER_ID);
        assertThat(placed.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(placed.getPlacedAt()).isEqualTo(NOW);
        assertThat(placed.getTotal()).isEqualTo(new Money(new BigDecimal("514.80"), TRY));
        assertThat(placed.getLines())
                .extracting(OrderLine::getProductId, OrderLine::getProductName, OrderLine::getUnitPrice, OrderLine::getQuantity)
                .containsExactly(
                        tuple(HEADPHONES.getId(), HEADPHONES.getName(), HEADPHONES.getUnitPrice(), new Quantity(2)),
                        tuple(CABLE.getId(), CABLE.getName(), CABLE.getUnitPrice(), new Quantity(1))
                );
        assertThat(orderAdapter.findById(placed.getId())).contains(placed);

        // Verify
        Mockito.verify(productSnapshotReadPort, Mockito.times(1))
                .findAllByIds(Set.of(HEADPHONES.getId(), CABLE.getId()));
        Mockito.verify(orderDomainEventPort, Mockito.times(1)).publishOrderCreated(placed);
    }

    @Test
    @DisplayName("Kopyada olmayan ürün sipariş edilemez; eksik ürünler hatada listelenir ve hiçbir şey kaydedilmez")
    void givenUnknownProduct_whenHandle_thenProductNotAvailableAndNothingSaved() {
        // Given
        final ProductId unknown = new ProductId(UUID.fromString("0198a1b2-0000-7000-8000-00000000dead"));
        final PlaceOrderUseCase useCase = new PlaceOrderUseCaseBuilder()
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .withLine(HEADPHONES.getId(), 1)
                .withLine(unknown, 1)
                .build();
        Mockito.when(productSnapshotReadPort.findAllByIds(Set.of(HEADPHONES.getId(), unknown)))
                .thenReturn(List.of(HEADPHONES));

        // When / Then
        assertThatThrownBy(() -> handler.handle(useCase))
                .isInstanceOfSatisfying(ProductNotAvailableException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(OrderErrorCode.PRODUCT_NOT_AVAILABLE);
                    assertThat(e.getMessage()).contains(unknown.value().toString())
                            .doesNotContain(HEADPHONES.getId().value().toString());
                });
        assertThat(orderAdapter.storedCount()).isZero();

        // Verify
        Mockito.verifyNoInteractions(orderDomainEventPort);
    }

    @Test
    @DisplayName("Sipariş zamanı handler'a verilen saatten alınır")
    void givenAdvancedClock_whenHandle_thenPlacedAtFromClock() {
        // Given
        clock.advance(Duration.ofMinutes(5));
        final PlaceOrderUseCase useCase = new PlaceOrderUseCaseBuilder()
                .withValidValues()
                .build();
        Mockito.when(productSnapshotReadPort.findAllByIds(Set.of(HEADPHONES.getId())))
                .thenReturn(List.of(HEADPHONES));

        // When
        final Order placed = handler.handle(useCase);

        // Then
        assertThat(placed.getPlacedAt()).isEqualTo(NOW.plusSeconds(300));
        assertThat(placed.getLastModifiedAt()).isEqualTo(NOW.plusSeconds(300));
    }

    @Test
    @DisplayName("Satışta olmayan ürünün siparişi stok kapısına hiç gitmez")
    void givenNoFlashSale_whenHandle_thenGateNotUsed() {
        // Given
        final PlaceOrderUseCase useCase = new PlaceOrderUseCaseBuilder()
                .withValidValues()
                .build();
        Mockito.when(productSnapshotReadPort.findAllByIds(Set.of(HEADPHONES.getId())))
                .thenReturn(List.of(HEADPHONES));

        // When
        handler.handle(useCase);

        // Then
        assertThat(flashSaleGate.takeCalls()).isZero();
    }

    @Test
    @DisplayName("Kapı yoksa veritabanından kurulur (satış 5, önceden 3 sipariş → 2 kalır); 2'lik sipariş geçer, sonraki tükenir ve kaydedilmez")
    void givenMissingGate_whenHandle_thenGateSeededFromOrdersAndThenSoldOut() {
        // Given
        final FlashSale sale = new FlashSale(new Quantity(5), NOW.minusSeconds(60), NOW.plusSeconds(3600));
        final ProductSnapshot flashProduct = new ProductSnapshotBuilder()
                .withValidValues()
                .withFlashSale(sale)
                .build();
        final OrderLine earlierLine = new OrderLineBuilder()
                .withValidValues()
                .withQuantity(new Quantity(3))
                .build();
        orderAdapter.create(new OrderBuilder()
                .withValidValues()
                .withLines(List.of(earlierLine))
                .build());
        Mockito.when(productSnapshotReadPort.findAllByIds(Set.of(flashProduct.getId())))
                .thenReturn(List.of(flashProduct));

        // When
        handler.handle(new PlaceOrderUseCaseBuilder()
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .withLine(flashProduct.getId(), 2)
                .build());

        // Then
        assertThat(flashSaleGate.remaining(flashProduct.getId(), sale)).isZero();
        assertThatThrownBy(() -> handler.handle(new PlaceOrderUseCaseBuilder()
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .withLine(flashProduct.getId(), 1)
                .build()))
                .isInstanceOfSatisfying(FlashSaleSoldOutException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(OrderErrorCode.FLASH_SALE_SOLD_OUT));
        assertThat(orderAdapter.storedCount()).isEqualTo(2);

        // Verify
        Mockito.verify(orderDomainEventPort, Mockito.times(1)).publishOrderCreated(Mockito.any());
    }

    @Test
    @DisplayName("Satış bittiyse (şimdi ≥ endsAt) sipariş kapıya gitmez")
    void givenEndedFlashSale_whenHandle_thenGateNotUsed() {
        // Given
        final FlashSale sale = new FlashSale(new Quantity(1), NOW.minusSeconds(3600), NOW);
        final ProductSnapshot flashProduct = new ProductSnapshotBuilder()
                .withValidValues()
                .withFlashSale(sale)
                .build();
        Mockito.when(productSnapshotReadPort.findAllByIds(Set.of(flashProduct.getId())))
                .thenReturn(List.of(flashProduct));

        // When
        handler.handle(new PlaceOrderUseCaseBuilder()
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .withLine(flashProduct.getId(), 5)
                .build());

        // Then
        assertThat(flashSaleGate.takeCalls()).isZero();
    }
}
