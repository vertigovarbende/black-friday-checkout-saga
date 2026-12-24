package com.deveyk.orderflow.order.adapter.in.web.controller;

import com.deveyk.orderflow.order.adapter.in.web.request.PlaceOrderRequest;
import com.deveyk.orderflow.order.application.order.port.OrderReadPort;
import com.deveyk.orderflow.order.application.order.port.OrderSavePort;
import com.deveyk.orderflow.order.application.product.port.ProductSnapshotSavePort;
import com.deveyk.orderflow.order.domain.common.model.Quantity;
import com.deveyk.orderflow.order.domain.order.exception.OrderErrorCode;
import com.deveyk.orderflow.order.domain.order.model.CancellationReason;
import com.deveyk.orderflow.order.domain.order.model.Order;
import com.deveyk.orderflow.order.domain.order.model.OrderId;
import com.deveyk.orderflow.order.domain.order.model.OrderLine;
import com.deveyk.orderflow.order.domain.order.model.OrderStatus;
import com.deveyk.orderflow.order.domain.product.model.FlashSale;
import com.deveyk.orderflow.order.domain.product.model.ProductSnapshot;
import com.deveyk.orderflow.order.testsupport.OrderTestContainerConfiguration;
import com.deveyk.orderflow.order.testsupport.OrderValidTestData;
import com.deveyk.orderflow.order.testsupport.builder.OrderBuilder;
import com.deveyk.orderflow.order.testsupport.builder.PlaceOrderRequestBuilder;
import com.deveyk.orderflow.order.testsupport.builder.ProductSnapshotBuilder;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.messaging.TopicNames;
import com.deveyk.orderflow.shared.observability.OrderflowHeaders;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvcRequestBuilders;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockResultMatchersBuilders;
import com.deveyk.orderflow.shared.web.error.CommonErrorCode;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static com.deveyk.orderflow.order.testsupport.OrderValidTestData.TRY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.matchesPattern;

class OrderControllerIT extends OrderTestContainerConfiguration {

    private static final String BASE_PATH = "/api/v1/orders";
    private static final UUID USER_ID = OrderValidTestData.Customer.ID;

    @Autowired
    private OrderReadPort orderReadPort;

    @Autowired
    private OrderSavePort orderSavePort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ProductSnapshotSavePort productSnapshotSavePort;

    @Test
    @DisplayName("Sipariş verilir: 202 döner; kaydedilen siparişin satırlarında ad ve fiyat ürün kopyasındandır")
    void givenSeededProducts_whenPlaceOrder_thenAcceptedAndPendingOrderPersisted() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withLine(OrderValidTestData.Product.ID, 2)
                .withLine(OrderValidTestData.SecondProduct.ID, 1)
                .build();

        // When
        final MvcResult result = orderflowMockMvc
                .perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted())
                .andExpect(OrderflowMockResultMatchersBuilders.response("status").value("PENDING"))
                .andReturn();

        // Then
        final UUID orderId = UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.orderId"));
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("http://localhost" + BASE_PATH + "/" + orderId);

        // Verify
        final Order persisted = orderReadPort.findById(new OrderId(orderId)).orElseThrow();
        assertThat(persisted.getCustomerId()).isEqualTo(OrderValidTestData.Customer.CUSTOMER_ID);
        assertThat(persisted.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(persisted.getLines())
                .extracting(OrderLine::getProductId, OrderLine::getProductName, OrderLine::getUnitPrice, OrderLine::getQuantity)
                .containsExactly(
                        tuple(OrderValidTestData.Product.PRODUCT_ID, OrderValidTestData.Product.NAME, OrderValidTestData.Product.UNIT_PRICE_MONEY, new Quantity(2)),
                        tuple(OrderValidTestData.SecondProduct.PRODUCT_ID, OrderValidTestData.SecondProduct.NAME, OrderValidTestData.SecondProduct.UNIT_PRICE_MONEY, new Quantity(1))
                );
        final OutboxAssert.OutboxRow event = OutboxAssert.of(jdbcTemplate).hasEvent(orderId.toString(), EventDefinitions.ORDER_CREATED.eventType());
        assertThat(event.topic()).isEqualTo(TopicNames.ORDER_CREATED);
    }

    @Test
    @DisplayName("Kopyada olmayan ürünle sipariş 422 ORD_023 döner ve hiçbir sipariş kaydedilmez")
    void givenUnknownProduct_whenPlaceOrder_thenBusinessRuleErrorAndNothingPersisted() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withLine(OrderValidTestData.Product.ID, 1)
                .withLine(UUID.randomUUID(), 1)
                .build();

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request), OrderErrorCode.PRODUCT_NOT_AVAILABLE)
                .andExpect(OrderflowMockResultMatchersBuilders.status().is(422));

        // Verify
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM orders", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM outbox_event", Integer.class)).isZero();
    }

    @Test
    @DisplayName("Müşteri 10 siparişten sonra 429 GEN_012 ve Retry-After alır; okuma uçları sınırlanmaz (09 §5)")
    void givenTenOrdersPlaced_whenPlaceEleventh_thenTooManyRequestsAndReadsStillAllowed() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withLine(OrderValidTestData.Product.ID, 1)
                .build();

        final MvcResult first = orderflowMockMvc
                .perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted())
                .andReturn();

        for (int i = 1; i < 10; i++) {
            orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request))
                    .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted());
        }

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request), CommonErrorCode.TOO_MANY_REQUESTS)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isTooManyRequests())
                .andExpect(MockMvcResultMatchers.header().string(HttpHeaders.RETRY_AFTER, matchesPattern("[1-6]")));

        final String orderId = JsonPath.read(first.getResponse().getContentAsString(), "$.orderId");

        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + orderId, USER_ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk());

        // Verify
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM orders", Integer.class)).isEqualTo(10);
    }

    @Test
    @DisplayName("Flash sale kapısı: 3'lük satışta 2 + 1 geçer, Redis boşalsa da kapı siparişlerden kurulur, sonraki 422 ORD_024 (09 §6)")
    void givenFlashSaleOfThree_whenOrdersAcrossRedisFlush_thenGateRebuiltAndFourthRejected() throws Exception {
        // Given
        final Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        final ProductSnapshot flashProduct = new ProductSnapshotBuilder()
                .withValidValues()
                .withRandomProduct()
                .withFlashSale(new FlashSale(new Quantity(3), now.minusSeconds(60), now.plus(Duration.ofHours(1))))
                .build();
        productSnapshotSavePort.create(flashProduct);

        final PlaceOrderRequest two = new PlaceOrderRequestBuilder()
                .withLine(flashProduct.getId().value(), 2)
                .build();
        final PlaceOrderRequest one = new PlaceOrderRequestBuilder()
                .withLine(flashProduct.getId().value(), 1)
                .build();

        // When
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, two))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted());

        flushRedis();

        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, one))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted());

        // Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, one), OrderErrorCode.FLASH_SALE_SOLD_OUT)
                .andExpect(OrderflowMockResultMatchersBuilders.status().is(422));

        // Verify
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM orders", Integer.class)).isEqualTo(2);
    }

    @Test
    @DisplayName("Müşteri kendi siparişini okur: 200, tutarlar string")
    void givenOwnOrder_whenGetOrder_thenReturnOrder() throws Exception {
        // Given
        final Order order = new OrderBuilder()
                .withValidValues()
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .build();
        orderSavePort.create(order);

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + order.getId().value(), USER_ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(OrderflowMockResultMatchersBuilders.response("orderId").value(order.getId().value().toString()))
                .andExpect(OrderflowMockResultMatchersBuilders.response("status").value("PENDING"))
                .andExpect(OrderflowMockResultMatchersBuilders.response("lines[0].productName")
                        .value(OrderValidTestData.Product.NAME))
                .andExpect(OrderflowMockResultMatchersBuilders.response("lines[0].unitPrice.amount").value("249.90"))
                .andExpect(OrderflowMockResultMatchersBuilders.response("total.amount").value("249.90"))
                .andExpect(OrderflowMockResultMatchersBuilders.response("total.currency").value("TRY"));
    }

    @Test
    @DisplayName("Başka müşterinin siparişi yokmuş gibi davranılır: 404 ORD_001")
    void givenSomeoneElsesOrder_whenGetOrder_thenNotFound() throws Exception {
        // Given
        final Order order = new OrderBuilder()
                .withValidValues()
                .withCustomerId(OrderValidTestData.OtherCustomer.CUSTOMER_ID)
                .build();
        orderSavePort.create(order);

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH + "/" + order.getId().value(), USER_ID), OrderErrorCode.ORDER_NOT_FOUND)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isNotFound())
                .andExpect(OrderflowMockResultMatchersBuilders.response("traceId").isNotEmpty());
    }

    @Test
    @DisplayName("PENDING siparişe iptal isteği: 202; sipariş değişmez, checkout.cancel.requested outbox'a yazılır")
    void givenOwnPendingOrder_whenRequestCancellation_thenAcceptedAndCommandInOutbox() throws Exception {
        // Given
        final Order order = new OrderBuilder()
                .withValidValues()
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .build();
        orderSavePort.create(order);
        final String orderId = order.getId().value().toString();

        // When
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH + "/" + orderId + "/cancel", USER_ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted());

        // Then
        assertThat(orderReadPort.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.PENDING);

        final OutboxAssert.OutboxRow command = OutboxAssert.of(jdbcTemplate).hasEvent(orderId, EventDefinitions.CHECKOUT_CANCEL_REQUESTED.eventType());
        assertThat(command.topic()).isEqualTo(TopicNames.CHECKOUT_CANCEL_REQUESTED);
        assertThat(JsonPath.<String>read(command.payload(), "$.payload.orderId")).isEqualTo(orderId);
        assertThat(JsonPath.<String>read(command.payload(), "$.payload.customerId")).isEqualTo(USER_ID.toString());
        assertThat(JsonPath.<String>read(command.payload(), "$.payload.requestedAt")).isNotBlank();
    }

    @Test
    @DisplayName("Son durumdaki siparişe iptal isteği 409 ORD_002 döner; outbox'a bir şey yazılmaz")
    void givenFinalOrder_whenRequestCancellation_thenConflictAndNothingInOutbox() throws Exception {
        // Given
        final Order completed = new OrderBuilder()
                .withValidValues()
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .withStatus(OrderStatus.COMPLETED)
                .build();
        final Order cancelled = new OrderBuilder()
                .withValidValues()
                .withCustomerId(OrderValidTestData.Customer.CUSTOMER_ID)
                .withStatus(OrderStatus.CANCELLED)
                .withCancellationReason(CancellationReason.PAYMENT_DECLINED)
                .build();
        orderSavePort.create(completed);
        orderSavePort.create(cancelled);

        // When / Then
        for (final Order order : List.of(completed, cancelled)) {
            orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH + "/" + order.getId().value() + "/cancel", USER_ID),
                            OrderErrorCode.INVALID_ORDER_STATE)
                    .andExpect(OrderflowMockResultMatchersBuilders.status().is(409));
        }

        // Verify
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM outbox_event", Integer.class)).isZero();
    }

    @Test
    @DisplayName("Başka müşterinin siparişine iptal isteği 404 ORD_001 döner; outbox'a bir şey yazılmaz")
    void givenSomeoneElsesOrder_whenRequestCancellation_thenNotFoundAndNothingInOutbox() throws Exception {
        // Given
        final Order order = new OrderBuilder()
                .withValidValues()
                .withCustomerId(OrderValidTestData.OtherCustomer.CUSTOMER_ID)
                .build();
        orderSavePort.create(order);

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH + "/" + order.getId().value() + "/cancel", USER_ID),
                        OrderErrorCode.ORDER_NOT_FOUND)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isNotFound());

        // Verify
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM outbox_event", Integer.class)).isZero();
    }

    @Test
    @DisplayName("Verilen X-Correlation-Id cevapta aynen döner; X-Trace-Id isteğin trace'ini gösterir")
    void givenCorrelationIdHeader_whenPlaceOrder_thenCorrelationIdEchoedAndTraceIdReturned() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withValidValues()
                .build();

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request)
                        .header(OrderflowHeaders.CORRELATION_ID, "black-friday-checkout-1"))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted())
                .andExpect(MockMvcResultMatchers.header().string(OrderflowHeaders.CORRELATION_ID, "black-friday-checkout-1"))
                .andExpect(MockMvcResultMatchers.header().string(OrderflowHeaders.TRACE_ID, matchesPattern("[0-9a-f]{32}")));
    }

    @Test
    @DisplayName("Verilen X-Correlation-Id ve isteğin trace'i order.created zarfına ve outbox satırına taşınır")
    void givenCorrelationIdHeader_whenPlaceOrder_thenOrderCreatedCarriesCorrelationAndTrace() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withValidValues()
                .build();

        // When
        final MvcResult result = orderflowMockMvc
                .perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request)
                        .header(OrderflowHeaders.CORRELATION_ID, "black-friday-checkout-1"))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted())
                .andReturn();

        // Then
        final String orderId = JsonPath.read(result.getResponse().getContentAsString(), "$.orderId");
        final String traceId = result.getResponse().getHeader(OrderflowHeaders.TRACE_ID);
        final OutboxAssert.OutboxRow event = OutboxAssert.of(jdbcTemplate).hasEvent(orderId, EventDefinitions.ORDER_CREATED.eventType());
        assertThat(JsonPath.<String>read(event.payload(), "$.metadata.correlationId")).isEqualTo("black-friday-checkout-1");
        assertThat(JsonPath.<String>read(event.payload(), "$.metadata.traceId")).isEqualTo(traceId);
        assertThat(event.traceparent()).startsWith("00-" + traceId + "-");
    }

    @Test
    @DisplayName("X-Correlation-Id verilmezse correlationId isteğin traceId'sidir")
    void givenNoCorrelationIdHeader_whenPlaceOrder_thenCorrelationIdIsTraceId() throws Exception {
        // Given
        final PlaceOrderRequest request = new PlaceOrderRequestBuilder()
                .withValidValues()
                .build();

        // When
        final MvcResult result = orderflowMockMvc
                .perform(OrderflowMockMvcRequestBuilders.post(BASE_PATH, USER_ID, request))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isAccepted())
                .andReturn();

        // Then
        assertThat(result.getResponse().getHeader(OrderflowHeaders.TRACE_ID)).isNotBlank();
        assertThat(result.getResponse().getHeader(OrderflowHeaders.CORRELATION_ID))
                .isEqualTo(result.getResponse().getHeader(OrderflowHeaders.TRACE_ID));
    }
}
