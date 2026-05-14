package com.example.cart.fallback;

import com.example.cart.client.ProductClient;
import com.example.cart.dto.ProductResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@Component
public class ProductClientFallbackFactory implements FallbackFactory<ProductClient> {

    private static final Logger log = LoggerFactory.getLogger(ProductClientFallbackFactory.class);

    @Override
    public ProductClient create(Throwable cause) {
        return new ProductClient() {
            @Override
            public List<ProductResponse> findAll() {
                log.warn("[PRODUCT FALLBACK FACTORY] Fallback acionado em findAll. causa={}: {}",
                        cause.getClass().getSimpleName(), cause.getMessage());
                return Collections.emptyList();
            }

            @Override
            public ProductResponse findById(Long id) {
                log.warn("[PRODUCT FALLBACK FACTORY] Fallback acionado em findById({}). causa={}: {}",
                        id, cause.getClass().getSimpleName(), cause.getMessage());

                return new ProductResponse(
                        id,
                        "Produto temporariamente indisponível",
                        "Resposta gerada pelo FallbackFactory porque a Product API está indisponível.",
                        BigDecimal.ZERO,
                        0
                );
            }
        };
    }
}
