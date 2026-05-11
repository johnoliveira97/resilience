package com.example.servicea.config;

import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.bulkhead.ThreadPoolBulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
public class BulkheadConfiguration {

    @Bean
    public CommandLineRunner resilience4jEvents(
            //BulkheadRegistry bulkheadRegistry,
            ThreadPoolBulkheadRegistry threadPoolBulkheadRegistry,
            CircuitBreakerRegistry circuitBreakerRegistry,
            RetryRegistry retryRegistry,
            RateLimiterRegistry rateLimiterRegistry
    ) {
        return args -> {
//            bulkheadRegistry.bulkhead("serviceA").getEventPublisher()
//                    .onCallPermitted(event -> log.info("[BULKHEAD] Chamada permitida | disponiveis={}", bulkheadRegistry.bulkhead("serviceA").getMetrics().getAvailableConcurrentCalls()))
//                    .onCallRejected(event -> log.warn("[BULKHEAD] Chamada rejeitada | disponiveis={}", bulkheadRegistry.bulkhead("serviceA").getMetrics().getAvailableConcurrentCalls()))
//                    .onCallFinished(event -> log.info("[BULKHEAD] Chamada finalizada | disponiveis={}", bulkheadRegistry.bulkhead("serviceA").getMetrics().getAvailableConcurrentCalls()));
            threadPoolBulkheadRegistry.bulkhead("serviceA")
                    .getEventPublisher()
                    .onCallPermitted(event ->
                            log.info("[THREAD_POOL_BULKHEAD] Chamada permitida | fila={} | pool={}",
                                    threadPoolBulkheadRegistry.bulkhead("serviceA").getMetrics().getQueueDepth(),
                                    threadPoolBulkheadRegistry.bulkhead("serviceA").getMetrics().getThreadPoolSize()
                            )
                    )
                    .onCallRejected(event ->
                            log.warn("[THREAD_POOL_BULKHEAD] Chamada rejeitada | fila={} | pool={}",
                                    threadPoolBulkheadRegistry.bulkhead("serviceA").getMetrics().getQueueDepth(),
                                    threadPoolBulkheadRegistry.bulkhead("serviceA").getMetrics().getThreadPoolSize()
                            )
                    )
                    .onCallFinished(event ->
                            log.info("[THREAD_POOL_BULKHEAD] Chamada finalizada | fila={} | pool={}",
                                    threadPoolBulkheadRegistry.bulkhead("serviceA").getMetrics().getQueueDepth(),
                                    threadPoolBulkheadRegistry.bulkhead("serviceA").getMetrics().getThreadPoolSize()
                            )
                    );

            circuitBreakerRegistry.circuitBreaker("serviceA").getEventPublisher()
                    .onStateTransition(event -> log.warn("[CIRCUIT_BREAKER] Transicao de estado: {}", event.getStateTransition()))
                    .onError(event -> log.warn("[CIRCUIT_BREAKER] Erro registrado: {}", event.getThrowable().getClass().getSimpleName()))
                    .onSuccess(event -> log.info("[CIRCUIT_BREAKER] Sucesso registrado"));

            retryRegistry.retry("serviceA").getEventPublisher()
                    .onRetry(event -> log.warn("[RETRY] Tentativa {} apos erro: {}", event.getNumberOfRetryAttempts(), event.getLastThrowable().getClass().getSimpleName()))
                    .onSuccess(event -> log.info("[RETRY] Sucesso apos {} tentativa(s)", event.getNumberOfRetryAttempts()))
                    .onError(event -> log.warn("[RETRY] Esgotou tentativas apos {} tentativa(s)", event.getNumberOfRetryAttempts()));

            rateLimiterRegistry.rateLimiter("serviceA").getEventPublisher()
                    .onSuccess(event -> log.info("[RATE_LIMITER] Permissao concedida"))
                    .onFailure(event -> log.warn("[RATE_LIMITER] Permissao negada"));
        };
    }
}
