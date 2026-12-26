package com.deveyk.orderflow.order.testsupport.fake;

import com.deveyk.orderflow.order.application.order.port.FlashSaleGatePort;
import com.deveyk.orderflow.order.testsupport.contract.FlashSaleGatePortContract;

class InMemoryFlashSaleGateAdapterContractTest implements FlashSaleGatePortContract {

    private final InMemoryFlashSaleGateAdapter adapter = new InMemoryFlashSaleGateAdapter();

    @Override
    public FlashSaleGatePort gatePort() {
        return adapter;
    }
}
