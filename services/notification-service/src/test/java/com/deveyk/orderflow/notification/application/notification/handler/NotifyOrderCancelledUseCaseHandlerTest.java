package com.deveyk.orderflow.notification.application.notification.handler;

import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSavePort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSenderPort;
import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCancelledUseCase;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.notification.testsupport.builder.NotificationBuilder;
import com.deveyk.orderflow.shared.testsupport.OrderflowUnitTest;
import com.deveyk.orderflow.shared.testsupport.time.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

import java.util.Optional;

import static com.deveyk.orderflow.notification.testsupport.NotificationValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;

class NotifyOrderCancelledUseCaseHandlerTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = NotificationValidTestData.Order.ORDER_ID;
    private static final CustomerId CUSTOMER_ID = NotificationValidTestData.Customer.CUSTOMER_ID;

    @Mock
    private NotificationReadPort notificationReadPort;

    @Mock
    private NotificationSavePort notificationSavePort;

    @Mock
    private NotificationSenderPort notificationSenderPort;

    private NotifyOrderCancelledUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new NotifyOrderCancelledUseCaseHandler(notificationReadPort, notificationSavePort, notificationSenderPort, MutableClock.at(NOW));
    }

    @Test
    @DisplayName("Siparişin ilk iptal bildirimi sebebiyle kaydedilir ve gönderilir")
    void givenNoNotification_whenHandle_thenRecordedWithReasonAndSent() {
        // Given
        Mockito.when(notificationReadPort.findByOrderIdAndType(ORDER_ID, NotificationType.ORDER_CANCELLED)).thenReturn(Optional.empty());

        // When
        final Notification notification = handler.handle(new NotifyOrderCancelledUseCase(ORDER_ID, CUSTOMER_ID, CancellationReason.INSUFFICIENT_STOCK));

        // Then
        assertThat(notification.getType()).isEqualTo(NotificationType.ORDER_CANCELLED);
        assertThat(notification.getCancellationReason()).contains(CancellationReason.INSUFFICIENT_STOCK);

        // Verify
        Mockito.verify(notificationSavePort, Mockito.times(1)).create(notification);
        Mockito.verify(notificationSenderPort, Mockito.times(1)).send(notification);
    }

    @Test
    @DisplayName("İptal bildirimi zaten varsa ikinci bildirim kaydedilmez ve gönderilmez; ilk kayıt döner")
    void givenExistingNotification_whenHandle_thenSkipped() {
        // Given
        final Notification existing = new NotificationBuilder()
                .withValidValues()
                .withCancellation(CancellationReason.INSUFFICIENT_STOCK)
                .build();

        Mockito.when(notificationReadPort.findByOrderIdAndType(ORDER_ID, NotificationType.ORDER_CANCELLED)).thenReturn(Optional.of(existing));

        // When
        final Notification result = handler.handle(new NotifyOrderCancelledUseCase(ORDER_ID, CUSTOMER_ID, CancellationReason.SAGA_TIMEOUT));

        // Then
        assertThat(result).isSameAs(existing);

        // Verify
        Mockito.verifyNoInteractions(notificationSavePort, notificationSenderPort);
    }
}
