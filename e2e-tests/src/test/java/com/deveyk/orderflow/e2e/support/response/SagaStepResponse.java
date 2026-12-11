package com.deveyk.orderflow.e2e.support.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SagaStepResponse(String step, String status, String failureCode) {
}
