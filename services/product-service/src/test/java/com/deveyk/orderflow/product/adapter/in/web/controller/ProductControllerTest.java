package com.deveyk.orderflow.product.adapter.in.web.controller;

import com.deveyk.orderflow.product.adapter.in.web.facade.ProductFacade;
import com.deveyk.orderflow.product.adapter.in.web.mapper.ProductToResponseMapper;
import com.deveyk.orderflow.product.adapter.in.web.request.ChangeProductDetailsRequest;
import com.deveyk.orderflow.product.adapter.in.web.request.MoneyRequest;
import com.deveyk.orderflow.product.adapter.in.web.request.StartFlashSaleRequest;
import com.deveyk.orderflow.product.domain.common.model.Quantity;
import com.deveyk.orderflow.product.domain.product.exception.ProductErrorCode;
import com.deveyk.orderflow.product.domain.product.exception.ProductNotFoundException;
import com.deveyk.orderflow.product.domain.product.model.FlashSale;
import com.deveyk.orderflow.product.domain.product.model.Product;
import com.deveyk.orderflow.product.testsupport.ProductValidTestData;
import com.deveyk.orderflow.product.testsupport.builder.ProductBuilder;
import com.deveyk.orderflow.shared.testsupport.OrderflowRestControllerTest;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvcRequestBuilders;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockResultMatchersBuilders;
import com.deveyk.orderflow.shared.web.error.CommonErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@WebMvcTest(ProductController.class)
class ProductControllerTest extends OrderflowRestControllerTest {

    private static final String BASE_PATH = "/api/v1/products";
    private static final UUID PRODUCT_ID = ProductValidTestData.Product.ID;

    @MockitoBean
    private ProductFacade productFacade;

    @Test
    @DisplayName("Ürün listesi 200 döner; her üründe fiyat ve stok bilgisi var")
    void givenProducts_whenListProducts_thenOkWithStock() throws Exception {
        // Given
        final Product product = new ProductBuilder()
                .withValidValues()
                .withOnHand(10)
                .withReserved(3)
                .build();

        Mockito.when(productFacade.listProducts()).thenReturn(List.of(ProductToResponseMapper.toProductResponse(product)));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].productId").value(PRODUCT_ID.toString()))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].unitPrice.amount").value("249.90"))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].reserved").value(3))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].available").value(7));
    }

    @Test
    @DisplayName("Geçerli PATCH 200 döner ve güncel ürünü gösterir")
    void givenValidRequest_whenChangeProductDetails_thenOkWithProduct() throws Exception {
        // Given
        final ChangeProductDetailsRequest request = new ChangeProductDetailsRequest(null, new MoneyRequest(new BigDecimal("279.90"), "TRY"));
        final Product product = new ProductBuilder()
                .withValidValues()
                .withCatalogVersion(2L)
                .build();

        Mockito.when(productFacade.changeProductDetails(PRODUCT_ID, request)).thenReturn(ProductToResponseMapper.toProductResponse(product));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.patch(BASE_PATH + "/" + PRODUCT_ID, request))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(OrderflowMockResultMatchersBuilders.response("catalogVersion").value(2));

        // Verify
        Mockito.verify(productFacade).changeProductDetails(PRODUCT_ID, request);
    }

    @Test
    @DisplayName("Geçerli flash sale PUT'u 200 döner ve satışı gösterir")
    void givenValidRequest_whenStartFlashSale_thenOkWithFlashSale() throws Exception {
        // Given
        final StartFlashSaleRequest request = new StartFlashSaleRequest(5, ProductValidTestData.LATER);
        final Product product = new ProductBuilder()
                .withValidValues()
                .withCatalogVersion(2L)
                .withFlashSale(new FlashSale(new Quantity(5), ProductValidTestData.NOW, ProductValidTestData.LATER))
                .build();

        Mockito.when(productFacade.startFlashSale(PRODUCT_ID, request)).thenReturn(ProductToResponseMapper.toProductResponse(product));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.put(BASE_PATH + "/" + PRODUCT_ID + "/flash-sale", request))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(OrderflowMockResultMatchersBuilders.response("flashSale.quantity").value(5))
                .andExpect(OrderflowMockResultMatchersBuilders.response("flashSale.startsAt").value("2026-11-28T10:00:00Z"))
                .andExpect(OrderflowMockResultMatchersBuilders.response("flashSale.endsAt").value("2026-11-28T10:05:00Z"));

        // Verify
        Mockito.verify(productFacade).startFlashSale(PRODUCT_ID, request);
    }

    @Test
    @DisplayName("Adedi olmayan ya da sıfır adetlik flash sale 400 GEN_002 ile reddedilir")
    void givenMissingOrZeroQuantity_whenStartFlashSale_thenValidationError() throws Exception {
        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.put(BASE_PATH + "/" + PRODUCT_ID + "/flash-sale",
                        new StartFlashSaleRequest(null, ProductValidTestData.LATER)), CommonErrorCode.VALIDATION_ERROR)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isBadRequest());
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.put(BASE_PATH + "/" + PRODUCT_ID + "/flash-sale",
                        new StartFlashSaleRequest(0, ProductValidTestData.LATER)), CommonErrorCode.VALIDATION_ERROR)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isBadRequest());

        // Verify
        Mockito.verifyNoInteractions(productFacade);
    }

    @Test
    @DisplayName("Tutarı olmayan fiyat 400 GEN_002 ile reddedilir")
    void givenPriceWithoutAmount_whenChangeProductDetails_thenValidationError() throws Exception {
        // Given
        final ChangeProductDetailsRequest request = new ChangeProductDetailsRequest(null, new MoneyRequest(null, "TRY"));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.patch(BASE_PATH + "/" + PRODUCT_ID, request), CommonErrorCode.VALIDATION_ERROR)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isBadRequest());

        // Verify
        Mockito.verifyNoInteractions(productFacade);
    }

    @Test
    @DisplayName("Bilinmeyen ürün 404 PRD_001 döner")
    void givenUnknownProduct_whenChangeProductDetails_thenNotFound() throws Exception {
        // Given
        final ChangeProductDetailsRequest request = new ChangeProductDetailsRequest("Studio Monitor", null);
        Mockito.when(productFacade.changeProductDetails(PRODUCT_ID, request))
                .thenThrow(new ProductNotFoundException(ProductValidTestData.Product.PRODUCT_ID));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.patch(BASE_PATH + "/" + PRODUCT_ID, request), ProductErrorCode.PRODUCT_NOT_FOUND)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isNotFound());
    }
}
