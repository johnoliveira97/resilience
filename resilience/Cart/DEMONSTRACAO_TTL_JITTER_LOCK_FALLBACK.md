# Demonstração - TTL Jitter, Lock Distribuído e FallbackFactory

Este projeto foi ajustado para demonstrar três práticas importantes em aplicações resilientes com Redis e OpenFeign:

1. **TTL com Jitter** para evitar expiração simultânea de muitas chaves.
2. **Lock distribuído com Redis** para reduzir cache stampede.
3. **FallbackFactory no OpenFeign** para retornar uma resposta alternativa e registrar a causa real da falha.

---

## 1. TTL com Jitter

Arquivo alterado:

```text
src/main/java/com/example/cart/service/ProductCacheService.java
```

Trecho principal:

```java
private static final Duration PRODUCT_CACHE_BASE_TTL = Duration.ofMinutes(5);
private static final Duration PRODUCT_CACHE_JITTER_LIMIT = Duration.ofSeconds(60);

private Duration ttlWithJitter() {
    long jitterSeconds = ThreadLocalRandom.current().nextLong(PRODUCT_CACHE_JITTER_LIMIT.toSeconds() + 1);
    return PRODUCT_CACHE_BASE_TTL.plusSeconds(jitterSeconds);
}
```

Na gravação do cache:

```java
Duration ttl = ttlWithJitter();
redisTemplate.opsForValue().set(key(product.id()), product, ttl);
```

### Explicação

Sem jitter, várias chaves podem expirar ao mesmo tempo.

```text
10 mil chaves com TTL de 5 minutos
↓
Todas expiram às 10:00
↓
Milhares de requisições voltam para a API/banco ao mesmo tempo
```

Com jitter, o TTL recebe uma pequena variação:

```text
5min + 02s
5min + 17s
5min + 41s
5min + 58s
```

Isso espalha a expiração das chaves e reduz picos de carga.

---

## 2. Lock distribuído antes de popular o cache

Arquivo alterado:

```text
src/main/java/com/example/cart/service/ProductCacheService.java
```

Trecho principal:

```java
Boolean.TRUE.equals(stringRedisTemplate.opsForValue()
    .setIfAbsent(lockKey, lockValue, CACHE_LOCK_TTL));
```

Isso equivale ao uso de `SETNX` com TTL.

### Explicação

Imagine que o cache do produto 1 expirou e chegam 500 requisições ao mesmo tempo.

Sem lock:

```text
500 requisições
↓
500 cache misses
↓
500 chamadas para Product API
```

Com lock:

```text
500 requisições
↓
1 requisição pega o lock
↓
1 chamada para Product API
↓
cache é preenchido
↓
demais requisições reutilizam o cache
```

### Logs esperados

Quando uma requisição pega o lock:

```text
[CACHE LOCK] Lock obtido para produto 1. Apenas esta instância irá consultar a Product API e popular o cache.
```

Quando outra requisição encontra o lock ocupado:

```text
[CACHE LOCK] Lock já está em uso para produto 1. Aguardando cache ser preenchido para evitar cache stampede.
```

Quando encontra o cache após aguardar:

```text
[CACHE HIT AFTER WAIT] Produto 1 encontrado após aguardar lock
```

---

## 3. FallbackFactory no OpenFeign

Arquivos alterados/criados:

```text
src/main/java/com/example/cart/client/ProductClient.java
src/main/java/com/example/cart/client/ProductClientFallbackFactory.java
src/main/resources/application.yml
```

### ProductClient

```java
@FeignClient(
    name = "product-client",
    url = "${clients.product.url}",
    path = "/products",
    fallbackFactory = ProductClientFallbackFactory.class
)
public interface ProductClient {
    ...
}
```

### ProductClientFallbackFactory

A FallbackFactory recebe a exceção original:

```java
public ProductClient create(Throwable cause) {
```

Isso permite logar o motivo da falha:

```text
[PRODUCT FALLBACK FACTORY] Fallback acionado em findById(1). causa=ConnectException: Connection refused
```

### Configuração necessária

No `application.yml`:

```yaml
spring:
  cloud:
    openfeign:
      circuitbreaker:
        enabled: true
```

### Diferença prática

Fallback simples:

```text
Retorna uma resposta alternativa, mas não sabe a causa original da falha.
```

FallbackFactory:

```text
Retorna uma resposta alternativa e conhece a causa original da falha.
```

---

## Roteiro de demonstração

### Demonstração 1 - Redis funcionando

1. Suba o Redis.
2. Suba a aplicação Cart.
3. Suba ou simule a Product API em `http://localhost:8081`.
4. Faça uma chamada para buscar/adicionar produto.
5. Observe os logs:

```text
[CACHE MISS]
[CACHE LOCK]
[CACHE SAVE]
```

Na segunda chamada, observe:

```text
[CACHE HIT]
```

---

### Demonstração 2 - TTL Jitter

Faça várias chamadas para produtos diferentes.

Observe logs como:

```text
[CACHE SAVE] Produto 1 salvo no Redis com TTL base=300s, jitter máximo=60s, TTL aplicado=347s
[CACHE SAVE] Produto 2 salvo no Redis com TTL base=300s, jitter máximo=60s, TTL aplicado=315s
```

Explique que cada chave terá um tempo de expiração levemente diferente.

---

### Demonstração 3 - Lock distribuído

Dispare múltiplas requisições simultâneas para o mesmo produto.

Exemplo com `curl` em Git Bash/Linux:

```bash
for i in {1..20}; do curl -s http://localhost:8080/carts/products/1 & done; wait
```

Logs esperados:

```text
[CACHE LOCK] Lock obtido para produto 1
[CACHE LOCK] Lock já está em uso para produto 1
[CACHE HIT AFTER WAIT] Produto 1 encontrado após aguardar lock
```

---

### Demonstração 4 - FallbackFactory

1. Pare a Product API.
2. Mantenha a aplicação Cart ligada.
3. Faça uma chamada para buscar produto.

Log esperado:

```text
[PRODUCT FALLBACK FACTORY] Fallback acionado em findById(1). causa=...
```

Resposta esperada:

```json
{
  "id": 1,
  "name": "Produto temporariamente indisponível",
  "description": "Resposta gerada pelo FallbackFactory porque a Product API está indisponível.",
  "price": 0,
  "stockQuantity": 0
}
```

---

## Observações importantes para a aula

- O lock possui TTL para evitar lock preso caso a instância morra.
- O lock é granular por produto: `lock:product:{id}`.
- O TTL jitter evita que muitas chaves expirem ao mesmo tempo.
- O FallbackFactory é mais útil que o fallback simples quando precisamos observar a causa da falha.
- Em produção, para liberar lock com segurança máxima, o ideal é usar script Lua ou biblioteca como Redisson.
