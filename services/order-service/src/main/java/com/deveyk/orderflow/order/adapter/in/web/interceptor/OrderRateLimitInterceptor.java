package com.deveyk.orderflow.order.adapter.in.web.interceptor;

import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitDecision;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitPort;
import com.deveyk.orderflow.order.domain.order.model.CustomerId;
import com.deveyk.orderflow.shared.observability.OrderflowHeaders;
import com.deveyk.orderflow.shared.web.error.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;

public final class OrderRateLimitInterceptor implements HandlerInterceptor {

    public static final String PATH = "/api/v1/orders";

    private final RateLimitPort rateLimitPort;

    public OrderRateLimitInterceptor(final RateLimitPort rateLimitPort) {
        this.rateLimitPort = rateLimitPort;
    }

    @Override
    public boolean preHandle(final HttpServletRequest request, final HttpServletResponse response, final Object handler) {

        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }

        final CustomerId customerId = customerId(request.getHeader(OrderflowHeaders.USER_ID));
        if (customerId == null) {
            return true;
        }

        final RateLimitDecision decision = rateLimitPort.tryAcquire(customerId);
        if (decision.allowed()) {
            return true;
        }
        throw new TooManyRequestsException(decision.retryAfter());
    }

    private static CustomerId customerId(final String header) {
        if (header == null) {
            return null;
        }
        try {
            return new CustomerId(UUID.fromString(header));
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }
}
