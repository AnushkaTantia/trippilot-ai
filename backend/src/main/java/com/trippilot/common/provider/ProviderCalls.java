package com.trippilot.common.provider;

import java.time.Duration;
import java.util.function.Supplier;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException.TooManyRequests;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;

/**
 * Wraps calls to outside services with a retry and a circuit breaker. Only temporary problems
 * (no connection, 5xx, too many requests) count: any other 4xx answer means our request was wrong, so
 * repeating it is useless. After "too many requests" we do not ask again at once either.
 * Use it only for reads, or for writes that carry an idempotency key.
 */
@Component
public class ProviderCalls {

    private final CircuitBreakerRegistry breakers = CircuitBreakerRegistry.of(
            CircuitBreakerConfig.custom()
                    .slidingWindowSize(10)
                    .minimumNumberOfCalls(5)
                    .failureRateThreshold(50)
                    .waitDurationInOpenState(Duration.ofSeconds(20))
                    .recordException(ProviderCalls::isTemporary)
                    .build());

    private final Retry retry = Retry.of("providers", RetryConfig.custom()
            .maxAttempts(2)
            .waitDuration(Duration.ofMillis(300))
            .retryOnException(error -> isTemporary(error) && !(error instanceof TooManyRequests))
            .build());

    public <T> T call(String provider, Supplier<T> request) {
        CircuitBreaker breaker = breakers.circuitBreaker(provider);
        try {
            return Retry.decorateSupplier(retry,
                    CircuitBreaker.decorateSupplier(breaker, request)).get();
        } catch (CallNotPermittedException e) {
            throw new ProviderException(provider + " is temporarily unavailable. Try again shortly.", e);
        } catch (HttpServerErrorException | ResourceAccessException | TooManyRequests e) {
            throw new ProviderException(provider + " did not respond properly. Try again shortly.", e);
        }
    }

    private static boolean isTemporary(Throwable error) {
        return error instanceof HttpServerErrorException
                || error instanceof ResourceAccessException
                || error instanceof TooManyRequests
                || error.getCause() instanceof HttpServerErrorException
                || error.getCause() instanceof ResourceAccessException;
    }
}
