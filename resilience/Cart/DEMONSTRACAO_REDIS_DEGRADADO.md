# Demonstração: aplicação não cai quando o Redis está indisponível

## Alterações feitas

### RedisConfiguration

Arquivo: `src/main/java/com/example/cart/config/RedisConfiguration.java`

Incluído:

- `LettuceConnectionFactory` customizada;
- `autoReconnect(true)`;
- delay exponencial de reconexão com `Delay.exponential(...)`;
- `DisconnectedBehavior.REJECT_COMMANDS`, para falhar rápido quando o Redis estiver fora;
- `commandTimeout` e `connectTimeout` baixos;
- pool de conexões com Lettuce;
- `setValidateConnection(false)`, para a aplicação subir mesmo se o Redis estiver indisponível.

### ProductCacheService

Arquivo: `src/main/java/com/example/cart/service/ProductCacheService.java`

Incluído:

- leitura segura do Redis com `getFromCacheSafely(...)`;
- gravação segura do Redis com `saveSafely(...)`;
- logs de degradação com `[CACHE DEGRADED]`;
- fallback para Product API quando o Redis estiver fora;
- refresh ahead sem derrubar a aplicação se o Redis falhar.

### application.yml

Configurações adicionadas:

```yaml
spring:
  data:
    redis:
      timeout: 1s
      connect-timeout: 1s
      lettuce:
        pool:
          max-active: 16
          max-idle: 8
          min-idle: 2
          max-wait: 500ms

app:
  redis:
    reconnect:
      min-delay: 1s
      max-delay: 10s
```

### pom.xml

Dependência adicionada:

```xml
<dependency>
    <groupId>org.apache.commons</groupId>
    <artifactId>commons-pool2</artifactId>
</dependency>
```

---

# Como demonstrar em aula

## Cenário 1 — Subir a aplicação sem Redis

1. Garanta que o Redis esteja desligado.
2. Suba a aplicação Cart:

```bash
./mvnw spring-boot:run
```

Resultado esperado: a aplicação sobe normalmente na porta `8080`, mesmo sem Redis.

Fala sugerida:

> Redis é importante para performance, mas não deve ser obrigatório para a aplicação ficar viva.

---

## Cenário 2 — Chamar um endpoint com Redis fora

Com a Product API rodando em `localhost:8081`, execute:

```bash
curl -X POST http://localhost:8080/carts
```

Depois use o id retornado:

```bash
curl -X POST http://localhost:8080/carts/1/items \
  -H "Content-Type: application/json" \
  -d '{"productId": 1, "quantity": 2}'
```

Resultado esperado: a chamada funciona consultando a Product API diretamente, sem cache.

Logs esperados:

```text
[CACHE DEGRADED] Redis indisponível durante leitura do produto 1. Seguindo sem cache e tentando reconectar em background.
[CACHE MISS] Produto 1 não encontrado no Redis ou cache indisponível. Consultando Product API.
[CACHE DEGRADED] Redis indisponível durante gravação do produto 1. Seguindo sem cache e tentando reconectar em background.
```

---

## Cenário 3 — Ligar o Redis depois da aplicação já estar rodando

Suba o Redis:

```bash
docker run --name redis-cart -p 6379:6379 -d redis:7
```

Execute a mesma chamada novamente.

Resultado esperado:

Primeira chamada após o Redis voltar:

```text
[CACHE MISS] Produto 1 não encontrado no Redis ou cache indisponível. Consultando Product API.
[CACHE SAVE] Produto 1 salvo no Redis com TTL de 300 segundos
```

Chamada seguinte:

```text
[CACHE HIT] Produto 1 encontrado no Redis
```

Fala sugerida:

> O Lettuce tenta reconectar em background. Quando o Redis volta, a aplicação volta a usar cache sem precisar reiniciar.

---

## Cenário 4 — Derrubar o Redis com a aplicação em execução

```bash
docker stop redis-cart
```

Chame novamente o endpoint.

Resultado esperado: a aplicação continua respondendo, mas com logs de degradação.

Fala sugerida:

> Esse é o comportamento desejado para cache: quando disponível, melhora performance; quando cai, a aplicação continua viva com degradação graciosa.

---

# Resumo para slide

```text
Antes:
Redis indisponível → exceção em runtime → endpoint falha.

Depois:
Redis indisponível → log de degradação → fallback para Product API → aplicação continua.
```

Frase de fechamento:

> Alta disponibilidade não é apenas ter Redis Sentinel ou Cluster. Também é garantir que a aplicação saiba sobreviver quando o cache estiver indisponível.
