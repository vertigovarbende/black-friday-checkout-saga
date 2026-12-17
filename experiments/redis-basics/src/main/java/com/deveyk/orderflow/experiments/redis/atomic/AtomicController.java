package com.deveyk.orderflow.experiments.redis.atomic;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/atomic")
public class AtomicController {

    private final CounterExperiment counter;
    private final StockGateExperiment stockGate;
    private final BusyScriptExperiment busyScript;

    public AtomicController(final CounterExperiment counter,
                            final StockGateExperiment stockGate,
                            final BusyScriptExperiment busyScript) {
        this.counter = counter;
        this.stockGate = stockGate;
        this.busyScript = busyScript;
    }

    @DeleteMapping("/counter")
    public Map<String, Object> resetCounter() {
        counter.reset();
        return Map.of("deleted", CounterExperiment.KEY);
    }

    @PostMapping("/counter")
    public Map<String, Object> increment(@RequestParam final String mode,
                                         @RequestParam(defaultValue = "8") final int threads,
                                         @RequestParam(defaultValue = "1000") final int times) throws Exception {

        return counter.increment(mode, threads, times);
    }

    @PostMapping("/stock")
    public Map<String, Object> openStock(@RequestParam(defaultValue = "10") final int quantity) {
        return stockGate.open(quantity);
    }

    @PostMapping("/stock/take")
    public Map<String, Object> takeStock(@RequestParam final String mode,
                                         @RequestParam(defaultValue = "16") final int threads,
                                         @RequestParam(defaultValue = "100") final int requests,
                                         @RequestParam(defaultValue = "0") final int fault) throws Exception {

        return stockGate.take(mode, threads, requests, fault);
    }

    @PostMapping("/busy")
    public Map<String, Object> busy(@RequestParam(defaultValue = "15") final int seconds,
                                    @RequestParam(defaultValue = "false") final boolean write) {

        return busyScript.run(seconds, write);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> badRequest(final IllegalArgumentException exception) {
        return Map.of("error", exception.getMessage());
    }
}
