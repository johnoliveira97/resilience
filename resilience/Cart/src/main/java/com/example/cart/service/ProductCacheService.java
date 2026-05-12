package com.example.cart.service;

import com.example.cart.client.ProductClient;
import com.example.cart.dto.ProductResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

@Service
public class ProductCacheService {

    private static final Logger log = LoggerFactory.getLogger(ProductCacheService.class);
    private static final Duration PRODUCT_CACHE_TTL = Duration.ofMinutes(5);
    private static final String PRODUCT_CACHE_PREFIX = "product:";

    private final ProductClient productClient;
    private final RedisTemplate<String, ProductResponse> redisTemplate;

    public ProductCacheService(ProductClient productClient, RedisTemplate<String, ProductResponse> redisTemplate) {
        this.productClient = productClient;
        this.redisTemplate = redisTemplate;
    }

    public ProductResponse findById(Long productId) {
        String key = key(productId);
        ProductResponse cachedProduct = redisTemplate.opsForValue().get(key);

        if (cachedProduct != null) {
            log.info("[CACHE HIT] Produto {} encontrado no Redis", productId);
            return cachedProduct;
        }

        log.info("[CACHE MISS] Produto {} não encontrado no Redis. Consultando Product", productId);
        ProductResponse product = findByIdFromProductApi(productId);
        save(product);
        return product;
    }

    @CircuitBreaker(name = "productApi")
    public ProductResponse findByIdFromProductApi(Long productId) {
        return productClient.findById(productId);
    }

    public void save(ProductResponse product) {
        redisTemplate.opsForValue().set(key(product.id()), product, PRODUCT_CACHE_TTL);
        log.info("[CACHE SAVE] Produto {} salvo no Redis com TTL de {} segundos", product.id(), PRODUCT_CACHE_TTL.toSeconds());
    }

    public Optional<ProductResponse> findCached(Long productId) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(key(productId)));
    }

    @Async
    public void refreshAhead(Long productId) {
        try {
            log.info("[REFRESH AHEAD] Atualizando cache do produto {} em segundo plano", productId);
            ProductResponse product = findByIdFromProductApi(productId);
            save(product);
        } catch (Exception ex) {
            log.warn("[REFRESH AHEAD] Não foi possível atualizar o cache do produto {}: {}", productId, ex.getMessage());
        }
    }

    private String key(Long productId) {
        return PRODUCT_CACHE_PREFIX + productId;
    }
}
