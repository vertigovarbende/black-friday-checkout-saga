package com.deveyk.orderflow.notification.adapter.in.web.controller;

import com.deveyk.orderflow.notification.application.notification.port.NotificationSavePort;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.notification.testsupport.NotificationTestContainerConfiguration;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.notification.testsupport.builder.NotificationBuilder;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockMvcRequestBuilders;
import com.deveyk.orderflow.shared.testsupport.web.OrderflowMockResultMatchersBuilders;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.util.UUID;

import static com.deveyk.orderflow.notification.testsupport.NotificationValidTestData.LATER;
import static com.deveyk.orderflow.notification.testsupport.NotificationValidTestData.NOW;

class NotificationControllerIT extends NotificationTestContainerConfiguration {

    private static final String BASE_PATH = "/api/v1/notifications";

    @Autowired
    private NotificationSavePort notificationSavePort;

    @Test
    @DisplayName("Müşterinin bildirimleri DB'den en yeniden eskiye okunur; başka müşterinin bildirimi gelmez")
    void givenStoredNotifications_whenList_thenOwnNewestFirst() throws Exception {
        // Given
        final Notification older = new NotificationBuilder()
                .withValidValues()
                .withNotifiedAt(NOW)
                .build();

        final Notification newer = new NotificationBuilder()
                .withValidValues()
                .withOrderId(new OrderId(UUID.randomUUID()))
                .withCancellation(CancellationReason.INSUFFICIENT_STOCK)
                .withNotifiedAt(LATER)
                .build();

        final Notification otherCustomers = new NotificationBuilder()
                .withValidValues()
                .withOrderId(new OrderId(UUID.randomUUID()))
                .withCustomerId(NotificationValidTestData.OtherCustomer.CUSTOMER_ID)
                .build();

        notificationSavePort.create(older);
        notificationSavePort.create(newer);
        notificationSavePort.create(otherCustomers);

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH, NotificationValidTestData.Customer.ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$.length()").value(2))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].type").value("ORDER_CANCELLED"))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].cancellationReason").value("INSUFFICIENT_STOCK"))
                .andExpect(MockMvcResultMatchers.jsonPath("$[1].type").value("ORDER_COMPLETED"))
                .andExpect(MockMvcResultMatchers.jsonPath("$[1].orderId").value(NotificationValidTestData.Order.ID.toString()));
    }
}
