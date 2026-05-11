package com.example.servicea.service;

import com.example.servicea.client.ServiceAFeignClient;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@Slf4j
public class ServiceAService {

    private final ServiceAFeignClient client;

    public ServiceAService(ServiceAFeignClient client) {
        this.client = client;
    }

    public String callServiceB() {
        logThreadInfo("NORMAL");
        return client.callServiceB();
    }

    @CircuitBreaker(name = "serviceA", fallbackMethod = "circuitBreakerFallback")
    public String callServiceBWithCircuitBreaker() {
        logThreadInfo("CIRCUIT_BREAKER");
        return client.callErrorServiceB();
    }

    @Retry(name = "serviceA")
    public String callServiceBWithRetry() {
        logThreadInfo("RETRY");
        return client.callFlakyServiceB();
    }

    @RateLimiter(name = "serviceA", fallbackMethod = "rateLimiterFallback")
    public String callServiceBWithRateLimiter() {
        logThreadInfo("RATE_LIMITER");
        return client.callServiceB();
    }

    @Bulkhead(name = "serviceA", type = Bulkhead.Type.THREADPOOL, fallbackMethod = "bulkheadFallbackThreads")
    public CompletableFuture<String> callServiceBWithBulkhead() {
        logThreadInfo("THREAD_POOL_BULKHEAD");
        return CompletableFuture.supplyAsync(client::callSlowServiceB);
    }

    public CompletableFuture<String> bulkheadFallbackThreads(Throwable ex) {
        return CompletableFuture.completedFuture(
                "Fallback ThreadPool Bulkhead: " + ex.getClass().getSimpleName()
        );
    }

    @CircuitBreaker(name = "serviceA", fallbackMethod = "timeoutFallback")
    public String callServiceBWithTimeout() {
        logThreadInfo("TIMEOUT");
        return client.callSlowServiceB();
    }

    public String resetFlakyCounter() {
        return client.resetFlakyServiceB();
    }

    public String circuitBreakerFallback(Throwable ex) {
        return "Fallback do CircuitBreaker executado. Motivo: " + ex.getClass().getSimpleName();
    }

    public String retryFallback(Throwable ex) {
        return "Fallback do Retry executado. Motivo: " + ex.getClass().getSimpleName();
    }

    public String rateLimiterFallback(Throwable ex) {
        return "Fallback do RateLimiter executado. Motivo: " + ex.getClass().getSimpleName();
    }

    public String bulkheadFallback(Throwable ex) {
        return "Fallback do Bulkhead executado. Motivo: " + ex.getClass().getSimpleName();
    }

    public String timeoutFallback(Throwable ex) {
        return "Fallback de Timeout executado. Motivo: " + ex.getClass().getSimpleName();
    }

    private void logThreadInfo(String scenario) {
        log.info("[{}] Thread atual: {} | Threads ativas JVM: {}", scenario, Thread.currentThread().getName(), Thread.activeCount());
    }
}
