package com.example.serviceb.controller;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/b")
public class ServiceBController {

    private final AtomicInteger flakyCounter = new AtomicInteger(0);

    @GetMapping
    public String serviceB() {
        return "Service B is called from Service A";
    }

    @GetMapping("/slow")
    public String slowServiceB() throws InterruptedException {
        Thread.sleep(10000);
        return "Service B respondeu lentamente apos 10 segundos";
    }

    @GetMapping("/error")
    public String errorServiceB() {
        throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Erro proposital do ServiceB");
    }

    @GetMapping("/flaky")
    public String flakyServiceB() {
        int attempt = flakyCounter.incrementAndGet();

        if (attempt <= 4) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Falha proposital na tentativa " + attempt);
        }

        return "ServiceB respondeu com sucesso na tentativa " + attempt;
    }

    @GetMapping("/flaky/reset")
    public String resetFlakyServiceB() {
        flakyCounter.set(0);
        return "Contador do endpoint flaky reiniciado";
    }
}
