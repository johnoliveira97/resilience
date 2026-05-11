package com.example.servicea.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = "aFeign", url = "${base-url}")
public interface ServiceAFeignClient {

    @GetMapping("/b")
    String callServiceB();

    @GetMapping("/b/slow")
    String callSlowServiceB();

    @GetMapping("/b/error")
    String callErrorServiceB();

    @GetMapping("/b/flaky")
    String callFlakyServiceB();

    @GetMapping("/b/flaky/reset")
    String resetFlakyServiceB();
}
