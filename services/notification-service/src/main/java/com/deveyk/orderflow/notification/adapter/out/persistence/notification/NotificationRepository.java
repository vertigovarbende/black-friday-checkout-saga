package com.deveyk.orderflow.notification.adapter.out.persistence.notification;

import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {

    // notifications_order_type_uk
    Optional<NotificationEntity> findByOrderIdAndType(UUID orderId, NotificationType type);

    // notifications_customer_notified_at_ix
    List<NotificationEntity> findByCustomerIdOrderByNotifiedAtDesc(UUID customerId, Limit limit);
}
