package com.example.servicea.controller;

import com.example.servicea.service.ServiceAService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/a")
public class ServiceAController {

    private final ServiceAService service;

    public ServiceAController(ServiceAService service) {
        this.service = service;
    }

    @GetMapping("/callB")
    public String callServiceB() {
        return service.callServiceB();
    }

    @GetMapping("/circuit-breaker")
    public String circuitBreaker() {
        return service.callServiceBWithCircuitBreaker();
    }

    @GetMapping("/retry")
    public String retry() {
        return service.callServiceBWithRetry();
    }

    @GetMapping("/rate-limiter")
    public String rateLimiter() {
        return service.callServiceBWithRateLimiter();
    }

    @GetMapping("/bulkhead")
    public CompletableFuture<String> bulkhead() {
        return service.callServiceBWithBulkhead();
    }

    @GetMapping("/timeout")
    public String timeout() {
        return service.callServiceBWithTimeout();
    }

    @GetMapping("/retry/reset")
    public String resetRetryScenario() {
        return service.resetFlakyCounter();
    }
}
