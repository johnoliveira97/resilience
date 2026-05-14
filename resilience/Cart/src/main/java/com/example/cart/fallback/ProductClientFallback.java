package com.example.cart.fallback;

import com.example.cart.client.ProductClient;
import com.example.cart.dto.ProductResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@Component
public class ProductClientFallback implements ProductClient {

    private static final Logger log =
            LoggerFactory.getLogger(ProductClientFallback.class);

    @Override
    public List<ProductResponse> findAll() {
        log.warn(
                "[FALLBACK] Product API indisponível. Retornando lista de produtos vazia={}"
        );

        return Collections.emptyList();
    }

    @Override
    public ProductResponse findById(Long id) {

        log.warn(
                "[FALLBACK] Product API indisponível. Retornando produto padrão para id={}",
                id
        );

        return new ProductResponse(
                id,
                "Produto temporariamente indisponível",
                "Resposta gerada pelo Fallback porque a Product API está indisponível.",
                BigDecimal.ZERO,
                0
        );
    }
}