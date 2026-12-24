package com.deveyk.orderflow.product.application.product.handler;

import com.deveyk.orderflow.product.application.product.port.ProductDomainEventPort;
import com.deveyk.orderflow.product.application.product.port.ProductReadPort;
import com.deveyk.orderflow.product.application.product.port.ProductSavePort;
import com.deveyk.orderflow.product.application.product.usecase.StartFlashSaleUseCase;
import com.deveyk.orderflow.product.domain.common.model.ProductId;
import com.deveyk.orderflow.product.domain.common.model.Quantity;
import com.deveyk.orderflow.product.domain.product.exception.FlashSaleExceedsAvailableException;
import com.deveyk.orderflow.product.domain.product.exception.ProductNotFoundException;
import com.deveyk.orderflow.product.domain.product.model.FlashSale;
import com.deveyk.orderflow.product.domain.product.model.Product;
import com.deveyk.orderflow.product.testsupport.ProductValidTestData;
import com.deveyk.orderflow.product.testsupport.builder.ProductBuilder;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StartFlashSaleUseCaseHandlerTest extends OrderflowUnitTest {

    private static final ProductId PRODUCT_ID = ProductValidTestData.Product.PRODUCT_ID;

    @Mock
    private ProductReadPort productReadPort;

    @Mock
    private ProductSavePort productSavePort;

    @Mock
    private ProductDomainEventPort productDomainEventPort;

    private StartFlashSaleUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        final Clock clock = Clock.fixed(ProductValidTestData.NOW, ZoneOffset.UTC);
        handler = new StartFlashSaleUseCaseHandler(productReadPort, productSavePort, productDomainEventPort, clock);
    }

    @Test
    @DisplayName("Satış uygulamanın saatiyle başlar; ürün kaydedilir ve product.changed yayınlanır")
    void givenEnoughStock_whenHandle_thenSaleStartsNowAndEventPublished() {
        // Given
        final Product product = new ProductBuilder()
                .withValidValues()
                .build();

        Mockito.when(productReadPort.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        // When
        final Product result = handler.handle(new StartFlashSaleUseCase(PRODUCT_ID, new Quantity(5), ProductValidTestData.LATER));

        // Then
        assertThat(result.getFlashSale()).isEqualTo(new FlashSale(new Quantity(5), ProductValidTestData.NOW, ProductValidTestData.LATER));
        Mockito.verify(productSavePort).update(product);
        Mockito.verify(productDomainEventPort).publishProductChanged(product);
    }

    @Test
    @DisplayName("Stoktan büyük satış reddedilir; kaydedilmez, product.changed yayınlanmaz")
    void givenQuantityAboveAvailable_whenHandle_thenRejectedAndNothingSaved() {
        // Given
        final Product product = new ProductBuilder()
                .withValidValues()
                .build();

        Mockito.when(productReadPort.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        // When / Then
        assertThatThrownBy(() -> handler.handle(new StartFlashSaleUseCase(PRODUCT_ID, new Quantity(11), ProductValidTestData.LATER)))
                .isInstanceOf(FlashSaleExceedsAvailableException.class);

        // Verify
        Mockito.verifyNoInteractions(productSavePort, productDomainEventPort);
    }

    @Test
    @DisplayName("Ürün yoksa ProductNotFoundException (404)")
    void givenUnknownProduct_whenHandle_thenNotFound() {
        // Given
        Mockito.when(productReadPort.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> handler.handle(new StartFlashSaleUseCase(PRODUCT_ID, new Quantity(5), ProductValidTestData.LATER)))
                .isInstanceOf(ProductNotFoundException.class);
    }
}
