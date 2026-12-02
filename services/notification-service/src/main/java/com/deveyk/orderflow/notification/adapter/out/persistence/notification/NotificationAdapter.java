package com.deveyk.orderflow.notification.adapter.out.persistence.notification;

import com.deveyk.orderflow.notification.application.notification.port.NotificationReadPort;
import com.deveyk.orderflow.notification.application.notification.port.NotificationSavePort;
import com.deveyk.orderflow.notification.domain.notification.model.CustomerId;
import com.deveyk.orderflow.notification.domain.notification.model.Notification;
import com.deveyk.orderflow.notification.domain.notification.model.NotificationType;
import com.deveyk.orderflow.notification.domain.notification.model.OrderId;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
class NotificationAdapter implements NotificationReadPort, NotificationSavePort {

    private final NotificationRepository notificationRepository;

    @Override
    public Optional<Notification> findByOrderIdAndType(final OrderId orderId, final NotificationType type) {
        return notificationRepository.findByOrderIdAndType(orderId.value(), type).map(NotificationEntityToDomainMapper::toDomain);
    }

    @Override
    public List<Notification> findLatestByCustomerId(final CustomerId customerId, final int limit) {
        return notificationRepository.findByCustomerIdOrderByNotifiedAtDesc(customerId.value(), Limit.of(limit)).stream()
                .map(NotificationEntityToDomainMapper::toDomain)
                .toList();
    }

    // version null → persist (INSERT'ten önce SELECT yok). Aynı sipariş ve tip ikinci kez yazılırsa unique ihlali
    // flush'ta DataIntegrityViolationException olur.
    @Override
    public void create(final Notification notification) {
        notificationRepository.save(NotificationDomainToEntityMapper.toNewEntity(notification));
    }
}
