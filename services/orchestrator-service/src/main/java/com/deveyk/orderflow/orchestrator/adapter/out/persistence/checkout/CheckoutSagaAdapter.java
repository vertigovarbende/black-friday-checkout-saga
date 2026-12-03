package com.deveyk.orderflow.orchestrator.adapter.out.persistence.checkout;

import com.deveyk.orderflow.orchestrator.application.checkout.model.DueCheckoutSaga;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaReadPort;
import com.deveyk.orderflow.orchestrator.application.checkout.port.CheckoutSagaSavePort;
import com.deveyk.orderflow.orchestrator.domain.checkout.exception.CheckoutSagaNotFoundException;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.CheckoutSaga;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.OrderId;
import com.deveyk.orderflow.orchestrator.domain.checkout.model.SagaStepRecord;
import com.deveyk.orderflow.shared.observability.MdcKeys;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

// Saga ve adım geçmişi iki tabloda (08 §11). Geçmiş saga'yla birlikte okunur; yazarken sadece yeni kayıtları eklenir.
@Component
@RequiredArgsConstructor
class CheckoutSagaAdapter implements CheckoutSagaReadPort, CheckoutSagaSavePort {

    private final CheckoutSagaRepository checkoutSagaRepository;
    private final CheckoutSagaStepRepository checkoutSagaStepRepository;

    @Override
    public Optional<CheckoutSaga> findById(final OrderId orderId) {
        return checkoutSagaRepository.findById(orderId.value())
                .map(entity -> CheckoutSagaEntityToDomainMapper.toDomain(entity, checkoutSagaStepRepository.findAllBySagaId(orderId.value())));
    }

    // Geçmiş okunmaz: zamanlayıcıya sadece sipariş ve korelasyon lazım, saga'yı handler yeniden okur.
    @Override
    public List<DueCheckoutSaga> findDue(final Instant now, final int limit) {
        return checkoutSagaRepository.findByStepDeadlineLessThanEqualOrderByStepDeadline(now, Limit.of(limit)).stream()
                .map(entity -> new DueCheckoutSaga(new OrderId(entity.getId()), entity.getCorrelationId()))
                .toList();
    }

    // Saga ve ilk kayıtları birlikte yazılır. version null → persist (INSERT'ten önce SELECT yok); aynı sipariş ikinci
    // kez oluşturulursa PK ihlali DataIntegrityViolationException olur. correlation_id order.created'ın korelasyonu:
    // listener MDC'ye koyar.
    @Override
    @Transactional
    public void create(final CheckoutSaga saga) {
        checkoutSagaRepository.save(CheckoutSagaDomainToEntityMapper.toNewEntity(saga, MDC.get(MdcKeys.CORRELATION_ID)));
        checkoutSagaStepRepository.saveAll(CheckoutSagaDomainToEntityMapper.toStepEntities(saga.getId(), saga.getHistory(), 1));
    }

    // Transaction dışında çağrılırsa entity hemen detach olur ve değişiklik sessizce kaybolur; bu yüzden MANDATORY.
    // Geçmişin DB'de olmayan kayıtları eklenir: ilk storedCount kayıt zaten yazılmıştır (geçmiş sadece büyür).
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void update(final CheckoutSaga saga) {

        final CheckoutSagaEntity entity = checkoutSagaRepository.findById(saga.getId().value())
                .orElseThrow(() -> new CheckoutSagaNotFoundException(saga.getId()));

        if (entity.getVersion() != saga.getVersion()) {
            String msg = "Checkout saga " + saga.getId().value() + " was modified concurrently: read version " + saga.getVersion() + ", current version " + entity.getVersion();
            throw new OptimisticLockingFailureException(msg);
        }

        entity.applyState(saga.getStatus(), saga.getCurrentStep().orElse(null), saga.getCancellationReason().orElse(null),
                saga.getStepDeadline().orElse(null), saga.getStepAttempts(), saga.isCancelRequested(), saga.getLastModifiedAt());

        final List<SagaStepRecord> history = saga.getHistory();
        final int storedCount = (int) checkoutSagaStepRepository.countBySagaId(saga.getId().value());
        checkoutSagaStepRepository.saveAll(CheckoutSagaDomainToEntityMapper.toStepEntities(saga.getId(), history.subList(storedCount, history.size()), storedCount + 1));
    }
}
