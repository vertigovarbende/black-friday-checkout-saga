package com.deveyk.orderflow.order.config;

import com.deveyk.orderflow.order.adapter.in.web.interceptor.OrderRateLimitInterceptor;
import com.deveyk.orderflow.order.application.ratelimit.port.RateLimitPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Interceptor bir @Configuration'ın bean'i: @WebMvcTest dilimi onu kendiliğinden almaz, testi @Import ile ister.
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitConfiguration {

    @Bean
    @ConditionalOnBooleanProperty(name = "orderflow.rate-limit.enabled", matchIfMissing = true)
    public WebMvcConfigurer orderRateLimitConfigurer(final RateLimitPort rateLimitPort) {
        final OrderRateLimitInterceptor interceptor = new OrderRateLimitInterceptor(rateLimitPort);
        return new WebMvcConfigurer() {

            @Override
            public void addInterceptors(final InterceptorRegistry registry) {
                registry.addInterceptor(interceptor)
                        .addPathPatterns(OrderRateLimitInterceptor.PATH);
            }

        };
    }
}
