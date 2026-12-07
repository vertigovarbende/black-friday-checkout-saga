package com.deveyk.orderflow.notification.adapter.in.web.controller;

import com.deveyk.orderflow.notification.adapter.in.web.facade.NotificationFacade;
import com.deveyk.orderflow.notification.adapter.in.web.mapper.NotificationToResponseMapper;
import com.deveyk.orderflow.notification.domain.notification.model.CancelRejectionReason;
import com.deveyk.orderflow.notification.domain.notification.model.CancellationReason;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.testsupport.NotificationValidTestData;
import com.deveyk.orderflow.notification.testsupport.builder.NotificationBuilder;
import com.deveyk.orderflow.shared.observability.OrderflowHeaders;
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

import java.util.List;
import java.util.UUID;

@WebMvcTest(NotificationController.class)
class NotificationControllerTest extends OrderflowRestControllerTest {

    private static final String BASE_PATH = "/api/v1/notifications";
    private static final UUID USER_ID = NotificationValidTestData.Customer.ID;

    @MockitoBean
    private NotificationFacade notificationFacade;

    @Test
    @DisplayName("Müşterinin bildirimleri 200 döner: tip, sipariş, sebep ve zaman")
    void givenNotifications_whenList_thenOkWithFields() throws Exception {
        // Given
        final Notification cancelled = new NotificationBuilder()
                .withValidValues()
                .withCancellation(CancellationReason.PAYMENT_DECLINED)
                .build();

        Mockito.when(notificationFacade.listNotifications(USER_ID))
                .thenReturn(List.of(NotificationToResponseMapper.toNotificationResponse(cancelled)));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH, USER_ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].notificationId").value(cancelled.getId().value().toString()))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].orderId").value(NotificationValidTestData.Order.ID.toString()))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].type").value("ORDER_CANCELLED"))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].cancellationReason").value("PAYMENT_DECLINED"))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].notifiedAt").value("2026-11-27T10:10:00Z"));
    }

    @Test
    @DisplayName("İptal reddi bildirimi ret sebebiyle döner")
    void givenCancelRejectedNotification_whenList_thenOkWithRejectionReason() throws Exception {
        // Given
        final Notification rejected = new NotificationBuilder()
                .withValidValues()
                .withCancelRejection(CancelRejectionReason.ALREADY_CAPTURED)
                .build();

        Mockito.when(notificationFacade.listNotifications(USER_ID))
                .thenReturn(List.of(NotificationToResponseMapper.toNotificationResponse(rejected)));

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH, USER_ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].type").value("CANCEL_REJECTED"))
                .andExpect(MockMvcResultMatchers.jsonPath("$[0].rejectionReason").value("ALREADY_CAPTURED"));
    }

    @Test
    @DisplayName("Bildirimi olmayan müşteri için boş liste 200")
    void givenNoNotifications_whenList_thenOkEmpty() throws Exception {
        // Given
        Mockito.when(notificationFacade.listNotifications(USER_ID)).thenReturn(List.of());

        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH, USER_ID))
                .andExpect(OrderflowMockResultMatchersBuilders.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$").isEmpty());
    }

    @Test
    @DisplayName("X-User-Id olmadan 400 GEN_009")
    void givenNoUserHeader_whenList_thenMissingHeader() throws Exception {
        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH), CommonErrorCode.MISSING_REQUEST_HEADER)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isBadRequest());

        // Verify
        Mockito.verifyNoInteractions(notificationFacade);
    }

    @Test
    @DisplayName("UUID olmayan X-User-Id 400 GEN_004")
    void givenInvalidUserHeader_whenList_thenTypeMismatch() throws Exception {
        // When / Then
        orderflowMockMvc.perform(OrderflowMockMvcRequestBuilders.get(BASE_PATH).header(OrderflowHeaders.USER_ID, "not-a-uuid"), CommonErrorCode.TYPE_MISMATCH)
                .andExpect(OrderflowMockResultMatchersBuilders.status().isBadRequest());

        // Verify
        Mockito.verifyNoInteractions(notificationFacade);
    }
}
