package com.deveyk.orderflow.orchestrator.adapter.out.messaging;

import com.deveyk.orderflow.orchestrator.domain.checkout.model.CancellationReason;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaCommand;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorTestContainerConfiguration;
import com.deveyk.orderflow.orchestrator.testsupport.OrchestratorValidTestData;
import com.deveyk.orderflow.shared.messaging.EventDefinition;
import com.deveyk.orderflow.shared.messaging.EventDefinitions;
import com.deveyk.orderflow.shared.testsupport.messaging.OutboxAssert;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class CheckoutSagaCommandAdapterIT extends OrchestratorTestContainerConfiguration {

    private static final OrderId ORDER_ID = OrchestratorValidTestData.Order.ORDER_ID;
    private static final String AGGREGATE_ID = ORDER_ID.value().toString();

    @Autowired
    private CheckoutSagaCommandAdapter checkoutSagaCommandAdapter;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @ParameterizedTest(name = "{1}")
    @MethodSource("commandsWithDefinitions")
    @DisplayName("Her komut kendi topic'ine, tipine ve aggregate tipine sahip bir outbox satırı olur; aggregate = orderId")
    void givenCommand_whenSend_thenOutboxRow(final SagaCommand command, final EventDefinition definition) {
        // When
        transactionTemplate.executeWithoutResult(status -> checkoutSagaCommandAdapter.send(command));

        // Then
        final OutboxAssert.OutboxRow row = OutboxAssert.of(jdbcTemplate).hasEvent(AGGREGATE_ID, definition.eventType());
        assertThat(row.topic()).isEqualTo(definition.topic());
        assertThat(row.aggregateType()).isEqualTo(definition.aggregateType());
        assertThat(JsonPath.<String>read(row.payload(), "$.metadata.source")).isEqualTo("orchestrator-service");
        assertThat(JsonPath.<String>read(row.payload(), "$.payload.orderId")).isEqualTo(AGGREGATE_ID);
    }

    @Test
    @DisplayName("stock.reserve.requested siparişin satırlarını fiyatlarıyla taşır")
    void givenReserveStock_whenSend_thenPayloadCarriesLines() {
        // Given
        final SagaCommand command = new SagaCommand.ReserveStock(ORDER_ID, List.of(OrchestratorValidTestData.Order.LINE));

        // When
        transactionTemplate.executeWithoutResult(status -> checkoutSagaCommandAdapter.send(command));

        // Then
        final String payload = OutboxAssert.of(jdbcTemplate).hasEvent(AGGREGATE_ID, EventDefinitions.STOCK_RESERVE_REQUESTED.eventType()).payload();
        assertThat(JsonPath.<String>read(payload, "$.payload.lines[0].productId")).isEqualTo(OrchestratorValidTestData.Product.ID.toString());
        assertThat(JsonPath.<Integer>read(payload, "$.payload.lines[0].quantity")).isEqualTo(OrchestratorValidTestData.Order.QUANTITY);
        assertThat(JsonPath.<String>read(payload, "$.payload.lines[0].unitPrice.amount")).isEqualTo("257.40");
    }

    @Test
    @DisplayName("Aynı komutun yeniden gönderimi (timeout) yeni eventId'li ikinci bir outbox satırıdır")
    void givenCommandSentTwice_whenSend_thenTwoRowsWithDifferentEventIds() {
        // Given
        final SagaCommand command = new SagaCommand.CapturePayment(ORDER_ID);

        // When
        transactionTemplate.executeWithoutResult(status -> checkoutSagaCommandAdapter.send(command));
        transactionTemplate.executeWithoutResult(status -> checkoutSagaCommandAdapter.send(command));

        // Then
        final List<OutboxAssert.OutboxRow> rows = OutboxAssert.of(jdbcTemplate).hasEvents(AGGREGATE_ID, EventDefinitions.PAYMENT_CAPTURE_REQUESTED.eventType(), 2);
        assertThat(rows.get(0).id()).isNotEqualTo(rows.get(1).id());
    }

    private static Stream<Arguments> commandsWithDefinitions() {
        return Stream.of(
                Arguments.of(new SagaCommand.ReserveStock(ORDER_ID, List.of(OrchestratorValidTestData.Order.LINE)), EventDefinitions.STOCK_RESERVE_REQUESTED),
                Arguments.of(new SagaCommand.AuthorizePayment(ORDER_ID, OrchestratorValidTestData.Customer.CUSTOMER_ID,
                        OrchestratorValidTestData.Order.TOTAL_AMOUNT_MONEY), EventDefinitions.PAYMENT_AUTHORIZE_REQUESTED),
                Arguments.of(new SagaCommand.CapturePayment(ORDER_ID), EventDefinitions.PAYMENT_CAPTURE_REQUESTED),
                Arguments.of(new SagaCommand.CompleteOrder(ORDER_ID), EventDefinitions.ORDER_COMPLETE_REQUESTED),
                Arguments.of(new SagaCommand.CancelOrder(ORDER_ID, CancellationReason.SAGA_TIMEOUT), EventDefinitions.ORDER_CANCEL_REQUESTED),
                Arguments.of(new SagaCommand.ReleaseStock(ORDER_ID), EventDefinitions.STOCK_RELEASE_REQUESTED),
                Arguments.of(new SagaCommand.VoidPayment(ORDER_ID), EventDefinitions.PAYMENT_VOID_REQUESTED));
    }
}
