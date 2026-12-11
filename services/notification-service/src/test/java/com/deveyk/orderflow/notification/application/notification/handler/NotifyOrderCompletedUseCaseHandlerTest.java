package com.deveyk.orderflow.notification.application.notification.handler;

import ch.qos.logback.classic.Level;
import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSavePort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSenderPort;
import com.deveyk.orderflow.notification.application.notification.usecase.NotifyOrderCompletedUseCase;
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

import static com.deveyk.orderflow.notification.testsupport.NotificationValidTestData.LATER;
import static com.deveyk.orderflow.notification.testsupport.NotificationValidTestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;

class NotifyOrderCompletedUseCaseHandlerTest extends OrderflowUnitTest {

    private static final OrderId ORDER_ID = NotificationValidTestData.Order.ORDER_ID;
    private static final CustomerId CUSTOMER_ID = NotificationValidTestData.Customer.CUSTOMER_ID;
    private static final NotifyOrderCompletedUseCase USE_CASE = new NotifyOrderCompletedUseCase(ORDER_ID, CUSTOMER_ID);

    @Mock
    private NotificationReadPort notificationReadPort;

    @Mock
    private NotificationSavePort notificationSavePort;

    @Mock
    private NotificationSenderPort notificationSenderPort;

    private NotifyOrderCompletedUseCaseHandler handler;

    @BeforeEach
    void setUpHandler() {
        handler = new NotifyOrderCompletedUseCaseHandler(notificationReadPort, notificationSavePort, notificationSenderPort, MutableClock.at(NOW));
    }

    @Test
    @DisplayName("Siparişin ilk tamamlanma bildirimi kaydedilir ve gönderilir")
    void givenNoNotification_whenHandle_thenRecordedAndSent() {
        // Given
        Mockito.when(notificationReadPort.findByOrderIdAndType(ORDER_ID, NotificationType.ORDER_COMPLETED)).thenReturn(Optional.empty());

        // When
        final Notification notification = handler.handle(USE_CASE);

        // Then
        assertThat(notification.getType()).isEqualTo(NotificationType.ORDER_COMPLETED);
        assertThat(notification.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(notification.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(notification.getNotifiedAt()).isEqualTo(NOW);

        // Verify
        Mockito.verify(notificationSavePort, Mockito.times(1)).create(notification);
        Mockito.verify(notificationSenderPort, Mockito.times(1)).send(notification);
    }

    @Test
    @DisplayName("Bildirim zaten varsa (cevap yeni eventId ile yeniden yayınlandı) ikinci bildirim kaydedilmez ve gönderilmez")
    void givenExistingNotification_whenHandle_thenSkipped() {
        // Given
        final Notification existing = new NotificationBuilder()
                .withValidValues()
                .withNotifiedAt(LATER)
                .build();

        Mockito.when(notificationReadPort.findByOrderIdAndType(ORDER_ID, NotificationType.ORDER_COMPLETED)).thenReturn(Optional.of(existing));

        // When
        final Notification result = handler.handle(USE_CASE);

        // Then
        assertThat(result).isSameAs(existing);
        assertThat(logTracker.findMessage(Level.INFO, "Notification already sent, skipped orderId=" + ORDER_ID.value())).isPresent();

        // Verify
        Mockito.verifyNoInteractions(notificationSavePort, notificationSenderPort);
    }
}
