# Projeto de Demonstração: OpenFeign + Resilience4J

Este projeto contém dois microsserviços simples para demonstrar chamadas HTTP com OpenFeign e padrões de resiliência com Resilience4J.

- **ServiceA**: aplicação cliente, exposta na porta `8080`.
- **ServiceB**: aplicação externa/simulada, exposta na porta `8081`.

O fluxo principal é:

```text
JMeter/Postman/Navegador -> ServiceA -> OpenFeign -> ServiceB
```

---
## 1. Informações

### 1.1. Cenários separados por endpoint

Para facilitar a apresentação, cada padrão tem um endpoint próprio:

| Padrão | Endpoint no ServiceA | Endpoint chamado no ServiceB |
|---|---|---|
| Chamada normal | `GET /a/callB` | `GET /b` |
| Circuit Breaker | `GET /a/circuit-breaker` | `GET /b/error` |
| Retry | `GET /a/retry` | `GET /b/flaky` |
| Rate Limiter | `GET /a/rate-limiter` | `GET /b` |
| Bulkhead | `GET /a/bulkhead` | `GET /b/slow` |
| Timeout | `GET /a/timeout` | `GET /b/slow` |

---

## 2. Como subir o projeto

Abra dois terminais.

### Terminal 1: ServiceB

```bash
cd ServiceB
./mvnw spring-boot:run
```

No Windows:

```bash
cd ServiceB
mvnw.cmd spring-boot:run
```

Deve subir em:

```text
http://localhost:8081
```

Teste:

```text
GET http://localhost:8081/b
```

Resposta esperada:

```text
Service B is called from Service A
```

### Terminal 2: ServiceA

```bash
cd ServiceA
./mvnw spring-boot:run
```

No Windows:

```bash
cd ServiceA
mvnw.cmd spring-boot:run
```

Deve subir em:

```text
http://localhost:8080
```

Teste:

```text
GET http://localhost:8080/a/callB
```

Resposta esperada:

```text
Service B is called from Service A
```

---

## 3. Configuração principal do ServiceA

Arquivo:

```text
ServiceA/src/main/resources/application.yml
```

```yaml
server:
  port: 8080

base-url: http://localhost:8081

spring:
  cloud:
    openfeign:
      okhttp:
        enabled: true
      circuitbreaker:
        enabled: false
      client:
        config:
          serviceB:
            connectTimeout: 1000
            readTimeout: 2000
            loggerLevel: full
```

### Explicação

- `server.port: 8080`: porta do ServiceA.
- `base-url: http://localhost:8081`: URL base do ServiceB.
- `openfeign.okhttp.enabled: true`: usa OkHttp como client HTTP do Feign.
- `openfeign.circuitbreaker.enabled: false`: evita que o Feign aplique CircuitBreaker automático e atrapalhe a demo.
- `connectTimeout: 1000`: tempo máximo para abrir conexão.
- `readTimeout: 2000`: tempo máximo esperando resposta depois da conexão aberta.
- `loggerLevel: full`: habilita log detalhado do Feign.

---

## 4. Cenário 1: chamada normal

### Objetivo

Validar que o ServiceA consegue chamar o ServiceB via Feign.

### Como testar

```text
GET http://localhost:8080/a/callB
```

### Resultado esperado

```text
Service B is called from Service A
```

### O que explicar na aula

Este é o cenário saudável. O ServiceA recebe a requisição, chama o ServiceB via OpenFeign e devolve a resposta.

---

## 5. Cenário 2: Circuit Breaker

### Objetivo

Demonstrar que o Circuit Breaker abre após uma taxa de falhas.

### Configuração

```yaml
resilience4j:
  circuitbreaker:
    instances:
      serviceA:
        failureRateThreshold: 50
        minimumNumberOfCalls: 5
        waitDurationInOpenState: 5s
        permittedNumberOfCallsInHalfOpenState: 3
        slidingWindowSize: 10
        slidingWindowType: COUNT_BASED
```

### Como testar

Chame várias vezes:

```text
GET http://localhost:8080/a/circuit-breaker
```

O endpoint do ServiceB chamado é:

```text
GET http://localhost:8081/b/error
```

Esse endpoint sempre retorna erro proposital.

### Resultado esperado

No início, o fallback será executado por causa do erro do ServiceB:

```text
Fallback do CircuitBreaker executado. Motivo: InternalServerError
```

Depois de chamadas suficientes, o Circuit Breaker tende a abrir e o motivo pode mudar para algo como:

```text
Fallback do CircuitBreaker executado. Motivo: CallNotPermittedException
```

### Logs esperados

```text
[CIRCUIT_BREAKER] Erro registrado: InternalServerError
[CIRCUIT_BREAKER] Transicao de estado: State transition from CLOSED to OPEN
```

### O que explicar na aula

O Circuit Breaker evita insistir em um serviço que está falhando. Quando ele abre, novas chamadas são bloqueadas rapidamente, sem bater no ServiceB.

---

## 6. Cenário 3: Retry

### Objetivo

Demonstrar retentativas automáticas antes de desistir.

### Configuração

```yaml
resilience4j:
  retry:
    instances:
      serviceA:
        maxAttempts: 3
        waitDuration: 1s
```

### Como testar

Primeiro reinicie o contador do endpoint instável:

```text
GET http://localhost:8080/a/retry/reset
```

Depois chame:

```text
GET http://localhost:8080/a/retry
```

O ServiceB falha nas duas primeiras chamadas e responde com sucesso na terceira.

### Resultado esperado

```text
ServiceB respondeu com sucesso na tentativa 3
```

### Logs esperados

```text
[RETRY] Tentativa 1 apos erro: InternalServerError
[RETRY] Tentativa 2 apos erro: InternalServerError
[RETRY] Sucesso apos 2 tentativa(s)
```

### Retry

Retry é útil para falhas transitórias. Ele não deve ser usado sem limite, nem em operações não idempotentes sem cuidado.

---

## 7. Cenário 4: Rate Limiter

### Objetivo

Demonstrar limite de chamadas por janela de tempo.

### Configuração

```yaml
resilience4j:
  ratelimiter:
    instances:
      serviceA:
        limitForPeriod: 5
        limitRefreshPeriod: 10s
        timeoutDuration: 0
```

### Como testar manualmente

Chame rapidamente mais de 5 vezes:

```text
GET http://localhost:8080/a/rate-limiter
```

### Como testar no JMeter

Crie um Thread Group:

```text
Number of Threads: 20
Ramp-up period: 1
Loop Count: 1
```

HTTP Request:

```text
Method: GET
Server Name: localhost
Port: 8080
Path: /a/rate-limiter
```

### Resultado esperado

Algumas chamadas retornam:

```text
Service B is called from Service A
```

As excedentes retornam:

```text
Fallback do RateLimiter executado. Motivo: RequestNotPermitted
```

### Logs esperados

```text
[RATE_LIMITER] Permissao concedida
[RATE_LIMITER] Permissao negada
```

### Rate Limiter

Rate Limiter protege o sistema contra excesso de chamadas em uma janela de tempo.

---

## 8. Cenário 5: Bulkhead

### Objetivo

Demonstrar isolamento por limite de concorrência.

### Configuração

```yaml
resilience4j:
  bulkhead:
    instances:
      serviceA:
        maxConcurrentCalls: 5
        maxWaitDuration: 0
```

### Como funciona o teste

O ServiceA chama:

```text
GET http://localhost:8081/b/slow
```

Esse endpoint demora 10 segundos para responder.

Com `maxConcurrentCalls: 5`, somente 5 chamadas podem ficar em execução ao mesmo tempo. As demais são rejeitadas rapidamente.

### Como testar no JMeter

Thread Group:

```text
Number of Threads: 20
Ramp-up period: 1
Loop Count: 1
```

HTTP Request:

```text
Method: GET
Server Name: localhost
Port: 8080
Path: /a/bulkhead
```

Listeners recomendados:

```text
View Results Tree
Summary Report
Aggregate Report
```

### Resultado esperado

Aproximadamente 5 chamadas devem demorar cerca de 10 segundos e retornar:

```text
Service B respondeu lentamente apos 10 segundos
```

As demais devem retornar rapidamente:

```text
Fallback do Bulkhead executado. Motivo: BulkheadFullException
```

### Logs esperados

```text
[BULKHEAD] Chamada permitida | disponiveis=4
[BULKHEAD] Chamada permitida | disponiveis=3
[BULKHEAD] Chamada permitida | disponiveis=2
[BULKHEAD] Chamada permitida | disponiveis=1
[BULKHEAD] Chamada permitida | disponiveis=0
[BULKHEAD] Chamada rejeitada | disponiveis=0
[BULKHEAD] Chamada finalizada | disponiveis=1
```

### Bulkhead

Bulkhead impede que uma integração lenta consuma toda a capacidade da aplicação. É como compartimentos de um navio: se uma parte alaga, o navio inteiro não afunda.

---

## 9. Cenário 6: Timeout

### Objetivo

Demonstrar falha por tempo de resposta excedido.

### Configuração do Feign

```yaml
spring:
  cloud:
    openfeign:
      client:
        config:
          serviceB:
            connectTimeout: 1000
            readTimeout: 2000
```

### Como testar

```text
GET http://localhost:8080/a/timeout
```

O ServiceB demora 10 segundos:

```text
GET http://localhost:8081/b/slow
```

Mas o Feign espera apenas 2 segundos para leitura.

### Resultado esperado

```text
Fallback de Timeout executado. Motivo: RetryableException
```

Dependendo da versão do Feign/client HTTP, o nome da exceção pode variar, mas normalmente será algo relacionado a timeout/leitura.

### Timeout

Timeout evita que threads fiquem presas indefinidamente esperando uma resposta lenta.

---

## 10. Como ver métricas no Actuator

Com o ServiceA em execução:

```text
GET http://localhost:8080/actuator/health
```

Métricas disponíveis:

```text
GET http://localhost:8080/actuator/metrics
```

Algumas métricas úteis:

```text
GET http://localhost:8080/actuator/metrics/resilience4j.bulkhead.available.concurrent.calls
GET http://localhost:8080/actuator/metrics/resilience4j.bulkhead.max.allowed.concurrent.calls
GET http://localhost:8080/actuator/metrics/resilience4j.circuitbreaker.calls
GET http://localhost:8080/actuator/metrics/resilience4j.ratelimiter.available.permissions
```

---

## 11. Como configurar o JMeter

### 11.1. Criar Test Plan

Abra o JMeter e crie:

```text
Test Plan
  Thread Group
    HTTP Request
    View Results Tree
    Summary Report
    Aggregate Report
```

### 11.2. Configuração do Thread Group para Bulkhead

```text
Number of Threads: 20
Ramp-up period: 1
Loop Count: 1
```

### 11.3. HTTP Request

Para Bulkhead:

```text
Method: GET
Server Name or IP: localhost
Port Number: 8080
Path: /a/bulkhead
```

Importante: não coloque espaço antes do path. Isto está errado:

```text
 /a/bulkhead
```

Isto está certo:

```text
/a/bulkhead
```

Se aparecer `%20` na URL, significa que existe um espaço no path.

### 11.4. Como saber sucesso ou erro

No `View Results Tree`:

- Verde: requisição HTTP 2xx.
- Vermelho: erro HTTP 4xx/5xx ou falha de conexão.

Como os fallbacks retornam `String`, muitos cenários retornam HTTP 200 mesmo quando o fallback foi acionado. Para a apresentação, olhe também o corpo da resposta e os logs da aplicação.

---

## 12. Problemas comuns

### 12.1. `Connection refused`

Significa que o ServiceA tentou chamar o ServiceB, mas o ServiceB não estava rodando ou a porta está errada.

Confira:

```text
GET http://localhost:8081/b
```

### 12.2. `NoFallbackAvailableException`

Geralmente ocorre quando o Circuit Breaker automático do Feign está habilitado e não existe fallback configurado no Feign.

Para esta demo, deixe:

```yaml
spring:
  cloud:
    openfeign:
      circuitbreaker:
        enabled: false
```

### 12.3. Não aparecem logs de Bulkhead

Verifique:

1. Se o método está anotado com `@Bulkhead`.
2. Se existe `spring-boot-starter-aop` no `pom.xml`.
3. Se o teste realmente chama `/a/bulkhead`.
4. Se há concorrência suficiente no JMeter.
5. Se o endpoint do ServiceB é lento o bastante para manter chamadas simultâneas.

### 13.4. Bulkhead não rejeita chamadas

Aumente a concorrência no JMeter:

```text
Number of Threads: 50
Ramp-up period: 1
Loop Count: 1
```

E garanta que o ServiceB demora:

```java
Thread.sleep(10000);
```

### 12.5. Retry parece não acontecer

Reinicie o contador antes:

```text
GET http://localhost:8080/a/retry/reset
```

Depois:

```text
GET http://localhost:8080/a/retry
```

