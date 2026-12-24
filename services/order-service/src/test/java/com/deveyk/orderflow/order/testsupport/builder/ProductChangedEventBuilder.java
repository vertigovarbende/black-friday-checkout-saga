package com.deveyk.orderflow.order.testsupport.builder;

import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.EventSourceNames;
import com.deveyk.orderflow.shared.messaging.contract.EventMetadata;
import com.deveyk.orderflow.shared.messaging.contract.MoneyAmount;
import com.deveyk.orderflow.shared.messaging.contract.OrderflowEvent;
import com.deveyk.orderflow.shared.messaging.contract.product.FlashSalePayload;
import com.deveyk.orderflow.shared.messaging.contract.product.ProductChangedPayload;
import com.deveyk.orderflow.shared.testsupport.TestDataBuilder;

import java.util.UUID;

// product-service'in (Faz 3) yayınlayacağı product.changed zarfı. eventId ve productId her builder'da yenidir:
// Kafka testler arasında temizlenmez, seed'deki ürünler de değişmemeli (07, karar 13).
public class ProductChangedEventBuilder implements TestDataBuilder<OrderflowEvent<ProductChangedPayload>> {

    private UUID eventId;
    private UUID productId;
    private String name;
    private MoneyAmount unitPrice;
    private Long productVersion;
    private FlashSalePayload flashSale;

    public ProductChangedEventBuilder withValidValues() {
        this.eventId = UUID.randomUUID();
        this.productId = UUID.randomUUID();
        this.name = OrderValidTestData.Product.NAME;
        this.unitPrice = MoneyAmount.of(OrderValidTestData.Product.UNIT_PRICE, OrderValidTestData.TRY);
        this.productVersion = 1L;
        return this;
    }

    public ProductChangedEventBuilder withEventId(final UUID eventId) {
        this.eventId = eventId;
        return this;
    }

    public ProductChangedEventBuilder withProductId(final UUID productId) {
        this.productId = productId;
        return this;
    }

    public ProductChangedEventBuilder withName(final String name) {
        this.name = name;
        return this;
    }

    public ProductChangedEventBuilder withUnitPrice(final MoneyAmount unitPrice) {
        this.unitPrice = unitPrice;
        return this;
    }

    public ProductChangedEventBuilder withProductVersion(final Long productVersion) {
        this.productVersion = productVersion;
        return this;
    }

    public ProductChangedEventBuilder withFlashSale(final FlashSalePayload flashSale) {
        this.flashSale = flashSale;
        return this;
    }

    @Override
    public OrderflowEvent<ProductChangedPayload> build() {
        final EventMetadata metadata = EventMetadata.builder()
                .eventId(eventId)
                .eventType(EventDefinitions.PRODUCT_CHANGED.eventType())
                .aggregateType(EventDefinitions.PRODUCT_CHANGED.aggregateType())
                .aggregateId(String.valueOf(productId))
                .source(EventSourceNames.PRODUCT_SERVICE)
                .version("1")
                .occurredAt(OrderValidTestData.NOW)
                .build();

        final ProductChangedPayload payload = ProductChangedPayload.builder()
                .productId(productId)
                .name(name)
                .unitPrice(unitPrice)
                .productVersion(productVersion)
                .flashSale(flashSale)
                .build();

        return new OrderflowEvent<>(metadata, payload);
    }
}
