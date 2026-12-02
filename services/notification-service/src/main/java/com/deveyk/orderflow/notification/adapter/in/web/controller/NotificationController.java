package com.deveyk.orderflow.notification.adapter.in.web.controller;

import com.deveyk.orderflow.notification.adapter.in.web.facade.NotificationFacade;
import com.deveyk.orderflow.notification.adapter.in.web.response.NotificationResponse;
import com.deveyk.orderflow.shared.observability.OrderflowHeaders;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

// Müşterinin kendi bildirimleri (X-User-Id), en yeniden eskiye.
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
class NotificationController {

    private final NotificationFacade notificationFacade;

    @GetMapping
    ResponseEntity<List<NotificationResponse>> listNotifications(@RequestHeader(OrderflowHeaders.USER_ID) final UUID userId) {
        return ResponseEntity.ok(notificationFacade.listNotifications(userId));
    }
}
