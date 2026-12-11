package com.deveyk.orderflow.notification.adapter.in.web.facade;

import com.deveyk.orderflow.notification.adapter.in.web.response.NotificationResponse;

import java.util.List;
import java.util.UUID;

public interface NotificationFacade {

    List<NotificationResponse> listNotifications(UUID userId);
}
