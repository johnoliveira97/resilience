package com.example.cart.client;

import com.example.cart.dto.ProductResponse;
import com.example.cart.fallback.ProductClientFallbackFactory;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.example.cart.fallback.ProductClientFallback;

import java.util.List;

@FeignClient(
        name = "product-client",
        url = "${clients.product.url}",
        path = "/products",
        fallbackFactory = ProductClientFallbackFactory.class
        //fallback = ProductClientFallback.class
)
public interface ProductClient {

    @GetMapping
    List<ProductResponse> findAll();

    @GetMapping("/{id}")
    ProductResponse findById(@PathVariable("id") Long id);
}
