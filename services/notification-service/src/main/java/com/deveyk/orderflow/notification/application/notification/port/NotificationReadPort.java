package com.deveyk.orderflow.notification.application.notification.port;

import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;

import java.util.List;
import java.util.Optional;

public interface NotificationReadPort {

    Optional<Notification> findByOrderIdAndType(OrderId orderId, NotificationType type);

    // Müşterinin bildirimleri, en yeniden eskiye; en fazla limit tane.
    List<Notification> findLatestByCustomerId(CustomerId customerId, int limit);
}
