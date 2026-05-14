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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

@Service
public class ProductCacheService {

    private static final Logger log = LoggerFactory.getLogger(ProductCacheService.class);

    private static final Duration PRODUCT_CACHE_BASE_TTL = Duration.ofMinutes(5);
    private static final Duration PRODUCT_CACHE_JITTER_LIMIT = Duration.ofSeconds(60);
    private static final Duration CACHE_LOCK_TTL = Duration.ofSeconds(10);
    private static final Duration CACHE_LOCK_WAIT_LIMIT = Duration.ofSeconds(1);
    private static final Duration CACHE_LOCK_RETRY_INTERVAL = Duration.ofMillis(100);

    private static final String PRODUCT_CACHE_PREFIX = "product:";
    private static final String PRODUCT_LOCK_PREFIX = "lock:product:";

    private final ProductClient productClient;
    private final RedisTemplate<String, ProductResponse> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    public ProductCacheService(ProductClient productClient,
                               RedisTemplate<String, ProductResponse> redisTemplate,
                               StringRedisTemplate stringRedisTemplate) {
        this.productClient = productClient;
        this.redisTemplate = redisTemplate;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public ProductResponse findById(Long productId) {
        String key = key(productId);

        Optional<ProductResponse> cachedProduct = findCached(productId);
        if (cachedProduct.isPresent()) {
            log.info("[CACHE HIT] Produto {} encontrado no Redis", productId);
            return cachedProduct.get();
        }

        log.info("[CACHE MISS] Produto {} não encontrado no Redis ou cache indisponível. Consultando Product API.", productId);
        return loadProductAndPopulateCacheWithLock(productId, key);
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

    private ProductResponse loadProductAndPopulateCacheWithLock(Long productId, String key) {
        String lockKey = lockKey(productId);
        String lockValue = UUID.randomUUID().toString();

        boolean locked = tryAcquireLock(lockKey, lockValue, productId);

        if (locked) {
            try {
                // Double check: outra instância pode ter preenchido o cache entre o MISS e a obtenção do lock.
                Optional<ProductResponse> cachedAfterLock = getFromCacheSafely(key, productId);
                if (cachedAfterLock.isPresent()) {
                    log.info("[CACHE HIT AFTER LOCK] Produto {} foi preenchido por outra requisição", productId);
                    return cachedAfterLock.get();
                }

                log.info("[CACHE LOCK] Lock obtido para produto {}. Apenas esta instância irá consultar a Product API e popular o cache.", productId);
                ProductResponse product = findByIdFromProductApi(productId);
                saveSafely(product);
                return product;
            } finally {
                releaseLockSafely(lockKey, lockValue, productId);
            }
        }

        log.warn("[CACHE LOCK] Lock já está em uso para produto {}. Aguardando cache ser preenchido para evitar cache stampede.", productId);
        Optional<ProductResponse> cachedAfterWait = waitForCache(productId, key);
        if (cachedAfterWait.isPresent()) {
            log.info("[CACHE HIT AFTER WAIT] Produto {} encontrado após aguardar lock", productId);
            return cachedAfterWait.get();
        }

        log.warn("[CACHE LOCK TIMEOUT] Cache do produto {} não foi preenchido a tempo. Chamando Product API sem gravar cache para preservar resposta ao usuário.", productId);
        return findByIdFromProductApi(productId);
    }

    private boolean tryAcquireLock(String lockKey, String lockValue, Long productId) {
        return executeRedisSafely(
                () -> Boolean.TRUE.equals(stringRedisTemplate.opsForValue().setIfAbsent(lockKey, lockValue, CACHE_LOCK_TTL)),
                false,
                "obtenção de lock",
                productId
        );
    }

    private Optional<ProductResponse> waitForCache(Long productId, String key) {
        long deadline = System.nanoTime() + CACHE_LOCK_WAIT_LIMIT.toNanos();

        while (System.nanoTime() < deadline) {
            sleep(CACHE_LOCK_RETRY_INTERVAL);

            Optional<ProductResponse> cachedProduct = getFromCacheSafely(key, productId);
            if (cachedProduct.isPresent()) {
                return cachedProduct;
            }
        }

        return Optional.empty();
    }

    private void releaseLockSafely(String lockKey, String expectedValue, Long productId) {
        executeRedisSafely(() -> {
            String currentValue = stringRedisTemplate.opsForValue().get(lockKey);
            if (expectedValue.equals(currentValue)) {
                stringRedisTemplate.delete(lockKey);
                log.info("[CACHE LOCK] Lock liberado para produto {}", productId);
            } else {
                log.info("[CACHE LOCK] Lock do produto {} não foi liberado porque já expirou ou pertence a outra instância", productId);
            }
            return null;
        }, null, "liberação de lock", productId);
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
            Duration ttl = ttlWithJitter();
            redisTemplate.opsForValue().set(key(product.id()), product, ttl);
            log.info("[CACHE SAVE] Produto {} salvo no Redis com TTL base={}s, jitter máximo={}s, TTL aplicado={}s",
                    product.id(), PRODUCT_CACHE_BASE_TTL.toSeconds(), PRODUCT_CACHE_JITTER_LIMIT.toSeconds(), ttl.toSeconds());
            return null;
        }, null, "gravação", product.id());
    }

    private Duration ttlWithJitter() {
        long jitterSeconds = ThreadLocalRandom.current().nextLong(PRODUCT_CACHE_JITTER_LIMIT.toSeconds() + 1);
        return PRODUCT_CACHE_BASE_TTL.plusSeconds(jitterSeconds);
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

    private void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private String key(Long productId) {
        return PRODUCT_CACHE_PREFIX + productId;
    }

    private String lockKey(Long productId) {
        return PRODUCT_LOCK_PREFIX + productId;
    }
}
