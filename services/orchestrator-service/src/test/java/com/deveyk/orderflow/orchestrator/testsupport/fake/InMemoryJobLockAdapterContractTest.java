package com.deveyk.orderflow.orchestrator.testsupport.fake;

import com.deveyk.orderflow.orchestrator.application.lock.port.JobLockPort;
import com.deveyk.orderflow.orchestrator.testsupport.contract.JobLockPortContract;

class InMemoryJobLockAdapterContractTest implements JobLockPortContract {

    private final InMemoryJobLockAdapter adapter = new InMemoryJobLockAdapter();

    @Override
    public JobLockPort jobLockPort() {
        return adapter;
    }
}
