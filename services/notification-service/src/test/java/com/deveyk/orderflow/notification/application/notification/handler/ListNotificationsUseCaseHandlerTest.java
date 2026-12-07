package com.deveyk.orderflow.notification.application.notification.handler;

import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.application.notification.usecase.ListNotificationsUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.notification.testsupport.builder.NotificationBuilder;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ListNotificationsUseCaseHandlerTest extends OrderflowUnitTest {

    private static final CustomerId CUSTOMER_ID = NotificationValidTestData.Customer.CUSTOMER_ID;

    @Mock
    private NotificationReadPort notificationReadPort;

    private ListNotificationsUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new ListNotificationsUseCaseHandler(notificationReadPort);
    }

    @Test
    @DisplayName("Müşterinin en yeni bildirimleri en fazla 50 tane istenir ve aynen döner")
    void givenNotifications_whenHandle_thenLatestReturned() {
        // Given
        final Notification notification = new NotificationBuilder()
                .withValidValues()
                .build();

        final List<Notification> latest = List.of(notification);
        Mockito.when(notificationReadPort.findLatestByCustomerId(CUSTOMER_ID, ListNotificationsUseCaseHandler.MAX_NOTIFICATIONS)).thenReturn(latest);

        // When / Then
        assertThat(handler.handle(new ListNotificationsUseCase(CUSTOMER_ID))).isEqualTo(latest);
    }
}
