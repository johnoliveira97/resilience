package com.example.cart.fallback;

import com.example.cart.client.ProductClient;
import com.example.cart.dto.ProductResponse;
import feign.RetryableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;

import java.math.BigDecimal;
import java.net.ConnectException;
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

                if (cause instanceof RetryableException) {
                    log.warn("API Product indisponível - Chamando API Product Reserva");
                }

                return  new ProductResponse(id, "Teste", "Teste", BigDecimal.ZERO, 0);
            }
        };
    }
}
