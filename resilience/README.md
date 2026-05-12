# Resilience + Redis + SQL + OpenFeign

## Visão Geral

Este projeto demonstra uma arquitetura simples de microserviços utilizando:

* Spring Boot 3
* OpenFeign
* Redis
* H2 Database
* Spring Data JPA
* Cache Aside
* Refresh Ahead
* Docker
* Comunicação entre microserviços

O projeto possui dois microserviços:

| Serviço | Porta | Responsabilidade                  |
| ------- | ----- | --------------------------------- |
| Product | 8081  | Cadastro e consulta de produtos   |
| Cart    | 8080  | Carrinho de compras + cache Redis |

---

# Arquitetura

```text
Cliente
   ↓
Cart Service (8080)
   ↓
Redis Cache
   ↓
Feign Client
   ↓
Product Service (8081)
   ↓
H2 Database
```

---

# Tecnologias Utilizadas

## Product Service

* Spring Boot Web
* Spring Data JPA
* H2 Database

## Cart Service

* Spring Boot Web
* Spring Data JPA
* OpenFeign
* Redis
* Spring Cache
* Async Processing

---

# Subindo o Redis

## Docker

```bash
docker run -d --name redis-cart -p 6379:6379 redis:7
```

---

# Subindo os Microserviços

## Product

```bash
cd Product
mvn spring-boot:run
```

---

## Cart

```bash
cd Cart
mvn spring-boot:run
```

---

# Consoles H2

## Product

URL:

```text
http://localhost:8081/h2-console
```

JDBC URL:

```text
jdbc:h2:mem:productdb
```

Usuário:

```text
sa
```

Senha:

```text
(vazio)
```

---

## Cart

URL:

```text
http://localhost:8080/h2-console
```

JDBC URL:

```text
jdbc:h2:mem:cartdb
```

Usuário:

```text
sa
```

Senha:

```text
(vazio)
```

---

# Produtos Pré-Cadastrados

Ao iniciar o Product Service, alguns produtos são automaticamente inseridos.

---

# 1. Consultar Produtos

## Request

```http
GET http://localhost:8081/products
```

## Objetivo

Demonstrar:

* API Product
* SQL/H2
* Spring Data JPA

---

# 2. Consultar Produto por ID

## Request

```http
GET http://localhost:8081/products/1
```

---

# 3. Criar Novo Produto

## Request

```http
POST http://localhost:8081/products
Content-Type: application/json
```

## Body

```json
{
  "name": "Monitor Ultrawide",
  "description": "Monitor Gamer 34 polegadas",
  "price": 2500.00,
  "stockQuantity": 12
}
```

---

# 4. Criar Carrinho

## Request

```http
POST http://localhost:8080/carts
```

## Response Esperada

```json
{
  "id": 1,
  "items": [],
  "total": 0
}
```

---

# 5. Adicionar Item ao Carrinho

## Request

```http
POST http://localhost:8080/carts/1/items
Content-Type: application/json
```

## Body

```json
{
  "productId": 1,
  "quantity": 2
}
```

---

# Fluxo Demonstrado

```text
Cart Service
↓
Consulta Redis
↓
Cache MISS
↓
Feign Client
↓
Product Service
↓
Banco SQL
↓
Salva no Redis
↓
Retorna resposta
```

---

# 6. Consultar Carrinho

## Request

```http
GET http://localhost:8080/carts/1
```

---

# 7. Consultar Produto via Cache

## Primeira chamada

```http
GET http://localhost:8080/products/1
```

## Fluxo

```text
Redis MISS
↓
Product Service
↓
SQL
↓
Redis SAVE
```

---

# 8. Repetir Consulta

## Request

```http
GET http://localhost:8080/products/1
```

## Fluxo

```text
Redis HIT
↓
Resposta imediata
```

---

# 9. Visualizar Cache no Redis

## Entrar no Redis CLI

```bash
docker exec -it redis-cart redis-cli
```

---

## Listar chaves

```bash
KEYS *
```

Exemplo esperado:

```text
product:1
```

---

## Consultar valor salvo

```bash
GET product:1
```

---

# 10. Demonstrar Refresh Ahead

Ao adicionar um item ao carrinho:

```http
POST http://localhost:8080/carts/1/items
```

o sistema dispara:

```text
Refresh Ahead Async
```

em segundo plano.

---

# Fluxo do Refresh Ahead

```text
Usuário adiciona item
↓
Sistema atualiza banco
↓
Atualiza cache Redis
↓
Dispara atualização assíncrona do cache
```

---

# 11. Derrubar Redis

## Parar container

```bash
docker stop redis-cart
```

---

# Objetivo

Demonstrar:

* Dependência externa
* Ponto único de falha
* Introdução à resiliência

---

# Próximos Assuntos

Este projeto pode evoluir para:

* Redis Sentinel
* Alta Disponibilidade
* Cache distribuído resiliente
* Revisão Geral da Capacitação

---

# Conceitos Demonstrados

| Conceito                        | Implementado |
| ------------------------------- | ------------ |
| SQL Database                    | Sim          |
| Redis Cache                     | Sim          |
| Cache Aside                     | Sim          |
| Refresh Ahead                   | Sim          |
| OpenFeign                       | Sim          |
| Comunicação entre microserviços | Sim          |
| Async Processing                | Sim          |
| H2 Database                     | Sim          |
| Spring Data JPA                 | Sim          |
| Serialização JSON               | Sim          |
