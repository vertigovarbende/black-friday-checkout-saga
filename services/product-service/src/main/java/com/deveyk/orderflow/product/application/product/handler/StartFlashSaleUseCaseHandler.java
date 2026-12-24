package com.deveyk.orderflow.product.application.product.handler;

import com.deveyk.orderflow.product.application.product.port.ProductDomainEventPort;
import com.deveyk.orderflow.product.application.product.port.ProductReadPort;
import com.deveyk.orderflow.product.application.product.port.ProductSavePort;
import com.deveyk.orderflow.product.application.product.usecase.StartFlashSaleUseCase;
import com.deveyk.orderflow.product.domain.product.exception.ProductNotFoundException;
import com.deveyk.orderflow.product.domain.product.model.Product;
import com.deveyk.orderflow.shared.application.UseCaseHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class StartFlashSaleUseCaseHandler implements UseCaseHandler<Product, StartFlashSaleUseCase> {

    private final ProductReadPort productReadPort;
    private final ProductSavePort productSavePort;
    private final ProductDomainEventPort productDomainEventPort;
    private final Clock clock;

    // Ürün ve satışı taşıyan product.changed'in outbox kaydı aynı transaction'da (09 §6).
    @Override
    @Transactional
    public Product handle(final StartFlashSaleUseCase useCase) {

        final Product product = productReadPort.findById(useCase.productId())
                .orElseThrow(() -> new ProductNotFoundException(useCase.productId()));

        product.startFlashSale(useCase.quantity(), useCase.endsAt(), clock.instant());

        productSavePort.update(product);
        productDomainEventPort.publishProductChanged(product);

        log.info("Flash sale started productId={} quantity={} endsAt={} catalogVersion={}", product.getId().value(),
                product.getFlashSale().quantity().value(), product.getFlashSale().endsAt(), product.getCatalogVersion());
        return product;
    }
}
