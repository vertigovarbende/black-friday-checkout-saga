package com.deveyk.orderflow.experiments.postgres.locking;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/locking")
public class LockingController {

    private final LockingExperiment experiment;

    public LockingController(final LockingExperiment experiment) {
        this.experiment = experiment;
    }

    @PostMapping("/run")
    public Map<String, Object> run(@RequestParam final String method,
                                   @RequestParam(defaultValue = "16") final int threads,
                                   @RequestParam(defaultValue = "1000") final int requests,
                                   @RequestParam(defaultValue = "500") final int stock,
                                   @RequestParam(defaultValue = "1") final int products,
                                   @RequestParam(defaultValue = "3") final int maxRetries,
                                   @RequestParam(defaultValue = "0") final int holdMs,
                                   @RequestParam(defaultValue = "false") final boolean gate) throws Exception {

        if (threads < 1 || requests < 1 || stock < 0 || products < 1 || maxRetries < 0 || holdMs < 0) {
            throw new IllegalArgumentException("threads, requests, products >= 1; stock, maxRetries, holdMs >= 0");
        }

        return experiment.run(Method.valueOf(method.toUpperCase(Locale.ROOT)), threads, requests, stock, products, maxRetries, holdMs, gate);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> badRequest(final IllegalArgumentException exception) {
        return Map.of("error", String.valueOf(exception.getMessage()));
    }
}
