package com.deveyk.orderflow.payment.adapter.out.persistence.payment;

import com.deveyk.orderflow.payment.application.payment.port.PaymentReadPort;
import com.deveyk.orderflow.payment.application.payment.port.PaymentSavePort;
import com.deveyk.orderflow.payment.domain.payment.exception.PaymentNotFoundException;
import com.deveyk.orderflow.payment.domain.payment.model.OrderId;
import com.deveyk.orderflow.payment.domain.payment.model.Payment;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
@RequiredArgsConstructor
class PaymentAdapter implements PaymentReadPort, PaymentSavePort {

    private final PaymentRepository paymentRepository;

    @Override
    public Optional<Payment> findById(final OrderId orderId) {
        return paymentRepository.findById(orderId.value()).map(PaymentEntityToDomainMapper::toDomain);
    }

    // version null → persist (INSERT'ten önce SELECT yok). Aynı orderId ikinci kez oluşturulursa PK ihlali flush'ta
    // DataIntegrityViolationException olur (iki thread aynı anda ilk authorize'ı işlerse); retry'da ikincisi kaydı görür.
    @Override
    public void create(final Payment payment) {
        paymentRepository.save(PaymentDomainToEntityMapper.toNewEntity(payment));
    }

    // Transaction dışında çağrılırsa entity hemen detach olur ve değişiklik sessizce kaybolur; bu yüzden MANDATORY.
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void update(final Payment payment) {

        final PaymentEntity entity = paymentRepository.findById(payment.getId().value())
                .orElseThrow(() -> new PaymentNotFoundException(payment.getId()));

        if (entity.getVersion() != payment.getVersion()) {

            String msg = "Payment " + payment.getId().value() + " was modified concurrently: read version " + payment.getVersion() + ", current version " + entity.getVersion();
            throw new OptimisticLockingFailureException(msg);

        }

        entity.applyState(payment.getStatus(), payment.getLastModifiedAt());
    }
}
