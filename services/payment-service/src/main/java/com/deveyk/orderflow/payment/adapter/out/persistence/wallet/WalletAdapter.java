package com.deveyk.orderflow.payment.adapter.out.persistence.wallet;

import com.deveyk.orderflow.payment.application.wallet.port.WalletReadPort;
import com.deveyk.orderflow.payment.application.wallet.port.WalletSavePort;
import com.deveyk.orderflow.payment.domain.common.model.CustomerId;
import com.deveyk.orderflow.payment.domain.wallet.exception.WalletNotFoundException;
import com.deveyk.orderflow.payment.domain.wallet.model.Wallet;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
@RequiredArgsConstructor
class WalletAdapter implements WalletReadPort, WalletSavePort {

    private final WalletRepository walletRepository;

    @Override
    public Optional<Wallet> findById(final CustomerId customerId) {
        return walletRepository.findById(customerId.value()).map(WalletEntityToDomainMapper::toDomain);
    }

    // Transaction dışında çağrılırsa entity hemen detach olur ve değişiklik sessizce kaybolur; bu yüzden MANDATORY.
    // Değişmemiş cüzdan için Hibernate UPDATE yazmaz.
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void update(final Wallet wallet) {

        final WalletEntity entity = walletRepository.findById(wallet.getId().value())
                .orElseThrow(() -> new WalletNotFoundException(wallet.getId()));

        if (entity.getVersion() != wallet.getVersion()) {

            String msg = "Wallet " + wallet.getId().value() + " was modified concurrently: read version " + wallet.getVersion() + ", current version " + entity.getVersion();
            throw new OptimisticLockingFailureException(msg);

        }

        entity.applyState(wallet.getBalance().amount(), wallet.getHeld().amount());
    }
}
