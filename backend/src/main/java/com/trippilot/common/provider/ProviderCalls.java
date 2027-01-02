package com.trippilot.common.provider;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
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

    /** From when until when a provider did not answer */
    private record Trouble(Instant since, Instant last) { }

    private final Map<String, Trouble> troubles = new ConcurrentHashMap<>();

    public <T> T call(String provider, Supplier<T> request) {
        CircuitBreaker breaker = breakers.circuitBreaker(provider);
        try {
            T answer = Retry.decorateSupplier(retry,
                    CircuitBreaker.decorateSupplier(breaker, request)).get();
            if (breaker.getState() == CircuitBreaker.State.CLOSED) {
                troubles.remove(provider);
            }
            return answer;
        } catch (CallNotPermittedException e) {
            remember(provider, breaker);
            throw new ProviderException(provider + " is temporarily unavailable. Try again shortly.", e);
        } catch (HttpServerErrorException | ResourceAccessException | TooManyRequests e) {
            remember(provider, breaker);
            throw new ProviderException(provider + " did not respond properly. Try again shortly.", e);
        }
    }

    private void remember(String provider, CircuitBreaker breaker) {
        // One failure alone is nothing special.
        if (breaker.getState() != CircuitBreaker.State.CLOSED) {
            Instant now = Instant.now();
            troubles.merge(provider, new Trouble(now, now), (old, last) -> new Trouble(old.since(), now));
        }
    }

    /** Providers that have not answered for this long, and were asked again within the same time. */
    public List<String> failing(Duration time) {
        Instant start = Instant.now().minus(time);
        return troubles.entrySet().stream()
                .filter(entry -> !entry.getValue().since().isAfter(start) && !entry.getValue().last().isBefore(start))
                .map(Map.Entry::getKey).sorted().toList();
    }

    /** All providers that were asked since this server started, and whether they answer. */
    public Map<String, Boolean> working() {
        Map<String, Boolean> working = new TreeMap<>();
        breakers.getAllCircuitBreakers().forEach(breaker -> working.put(breaker.getName(),
                breaker.getState() == CircuitBreaker.State.CLOSED));
        return working;
    }

    private static boolean isTemporary(Throwable error) {
        return error instanceof HttpServerErrorException
                || error instanceof ResourceAccessException
                || error instanceof TooManyRequests
                || error.getCause() instanceof HttpServerErrorException
                || error.getCause() instanceof ResourceAccessException;
    }
}
