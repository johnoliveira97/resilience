# Projeto Carrinho + Produtos com OpenFeign e Resilience4J

Este projeto possui duas APIs Spring Boot:

- **Cart - Carrinho**: API consumida pelo cliente. Permite consultar produtos, adicionar produtos em um carrinho e consultar o carrinho.
- **Product - Produtos**: API de catálogo de produtos. Mantém uma lista fixa de produtos em memória e expõe endpoints para consulta.

O objetivo é demonstrar uma comunicação entre microserviços usando **OpenFeign** e aplicar padrões de resiliência com **Resilience4J** no Cart ao chamar o Product.

## Arquitetura

```text
Cliente HTTP
   |
   v
Cart - Carrinho :8080
   |
   | OpenFeign + Resilience4J
   v
Product - Produtos :8081
```

## Requisitos

- Java 17+
- Maven 3.9+

## Como executar

Abra dois terminais, um para cada serviço.

### 1. Subir o Product - Produtos

```bash
cd Product
./mvnw spring-boot:run
```

No Windows:

```bash
cd Product
mvnw.cmd spring-boot:run
```

A API de produtos ficará disponível em:

```text
http://localhost:8081
```

### 2. Subir o Cart - Carrinho

```bash
cd Cart
./mvnw spring-boot:run
```

No Windows:

```bash
cd Cart
mvnw.cmd spring-boot:run
```

A API de carrinho ficará disponível em:

```text
http://localhost:8080
```

## Endpoints do Product - Produtos

### Listar produtos

```http
GET http://localhost:8081/products
```

Exemplo com curl:

```bash
curl http://localhost:8081/products
```

### Consultar produto por ID

```http
GET http://localhost:8081/products/1
```

Exemplo com curl:

```bash
curl http://localhost:8081/products/1
```

## Endpoints do Cart - Carrinho

O Cart também permite consultar produtos, mas fazendo isso através do Product via OpenFeign.

### Consultar produtos pelo Cart

```http
GET http://localhost:8080/cart/products
```

Exemplo com curl:

```bash
curl http://localhost:8080/cart/products
```

### Consultar produto por ID pelo Cart

```http
GET http://localhost:8080/cart/products/1
```

Exemplo com curl:

```bash
curl http://localhost:8080/cart/products/1
```

### Adicionar produto ao carrinho

```http
POST http://localhost:8080/cart/{customerId}/items
Content-Type: application/json
```

Exemplo com curl:

```bash
curl -X POST http://localhost:8080/cart/cliente-123/items \
  -H "Content-Type: application/json" \
  -d '{"productId":1,"quantity":2}'
```

Exemplo de resposta:

```json
{
  "customerId": "cliente-123",
  "items": [
    {
      "productId": 1,
      "productName": "Teclado Mecanico",
      "quantity": 2,
      "unitPrice": 249.90,
      "subtotal": 499.80
    }
  ],
  "total": 499.80
}
```

### Consultar carrinho

```http
GET http://localhost:8080/cart/{customerId}
```

Exemplo com curl:

```bash
curl http://localhost:8080/cart/cliente-123
```

## Testando a resiliência

O Cart usa `CircuitBreaker` e `Retry` nas chamadas para o Product.

Para testar o fallback:

1. Suba os dois serviços.
2. Consulte produtos pelo Cart:

```bash
curl http://localhost:8080/cart/products
```

3. Pare o Product.
4. Chame novamente o Cart:

```bash
curl http://localhost:8080/cart/products
```

Como o Product estará indisponível, o Cart deve retornar uma lista vazia no endpoint de listagem de produtos, demonstrando o fallback configurado.

Ao tentar adicionar ou consultar um produto específico com o Product fora, o Cart retorna erro `503 Service Unavailable`, pois não é seguro adicionar um produto ao carrinho sem validar o produto e o estoque.

## Produtos cadastrados em memória

O Product possui os seguintes produtos fixos:

| ID | Produto | Preço | Estoque |
|---:|---|---:|---:|
| 1 | Teclado Mecanico | 249.90 | 12 |
| 2 | Mouse Ergonomico | 159.90 | 20 |
| 3 | Headset USB | 199.90 | 8 |
| 4 | Suporte para Notebook | 89.90 | 15 |
| 5 | Monitor 27 Polegadas | 899.90 | 5 |

## Observações

- O carrinho é armazenado em memória no Cart usando `ConcurrentHashMap`.
- Ao reiniciar o Cart, os carrinhos são perdidos.
- O estoque é validado ao adicionar produtos, mas este projeto não decrementa o estoque no Product.
- O foco do projeto é didático: comunicação entre serviços, Feign, fallback, retry e separação de responsabilidades.
