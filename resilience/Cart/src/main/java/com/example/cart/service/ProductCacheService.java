package com.example.cart.service;

import com.example.cart.client.ProductClient;
import com.example.cart.dto.ProductResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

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

        Optional<ProductResponse> cachedProduct = getFromCacheSafely(key, productId);
        if (cachedProduct.isPresent()) {
            log.info("[CACHE HIT] Produto {} encontrado no Redis", productId);
            return cachedProduct.get();
        }

        log.info("[CACHE MISS] Produto {} não encontrado no Redis ou cache indisponível. Consultando Product API.", productId);
        ProductResponse product = findByIdFromProductApi(productId);
        saveSafely(product);
        return product;
    }

    @CircuitBreaker(name = "productApi")
    public ProductResponse findByIdFromProductApi(Long productId) {
        return productClient.findById(productId);
    }

    public void save(ProductResponse product) {
        saveSafely(product);
    }

    public Optional<ProductResponse> findCached(Long productId) {
        return getFromCacheSafely(key(productId), productId);
    }

    @Async
    public void refreshAhead(Long productId) {
        try {
            log.info("[REFRESH AHEAD] Atualizando cache do produto {} em segundo plano", productId);
            ProductResponse product = findByIdFromProductApi(productId);
            saveSafely(product);
        } catch (Exception ex) {
            log.warn("[REFRESH AHEAD] Não foi possível atualizar o cache do produto {}. A aplicação continuará sem depender do Redis. causa={}: {}",
                    productId, ex.getClass().getSimpleName(), ex.getMessage());
        }
    }

    private Optional<ProductResponse> getFromCacheSafely(String key, Long productId) {
        return executeRedisSafely(
                () -> Optional.ofNullable(redisTemplate.opsForValue().get(key)),
                Optional.empty(),
                "leitura",
                productId
        );
    }

    private void saveSafely(ProductResponse product) {
        executeRedisSafely(() -> {
            redisTemplate.opsForValue().set(key(product.id()), product, PRODUCT_CACHE_TTL);
            log.info("[CACHE SAVE] Produto {} salvo no Redis com TTL de {} segundos", product.id(), PRODUCT_CACHE_TTL.toSeconds());
            return null;
        }, null, "gravação", product.id());
    }

    private <T> T executeRedisSafely(Supplier<T> redisOperation, T fallbackValue, String operation, Long productId) {
        try {
            return redisOperation.get();
        } catch (RedisConnectionFailureException | RedisSystemException | QueryTimeoutException ex) {
            log.warn("[CACHE DEGRADED] Redis indisponível durante {} do produto {}. Seguindo sem cache e tentando reconectar em background. causa={}: {}",
                    operation, productId, ex.getClass().getSimpleName(), ex.getMessage());
            return fallbackValue;
        } catch (RuntimeException ex) {
            log.warn("[CACHE DEGRADED] Falha inesperada no Redis durante {} do produto {}. Seguindo sem cache. causa={}: {}",
                    operation, productId, ex.getClass().getSimpleName(), ex.getMessage());
            return fallbackValue;
        }
    }

    private String key(Long productId) {
        return PRODUCT_CACHE_PREFIX + productId;
    }
}
