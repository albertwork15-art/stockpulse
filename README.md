# StockPulse

[![CI - Fullstack Build & Concurrency Tests](https://github.com/albertwork15-art/stockpulse/actions/workflows/ci.yml/badge.svg)](https://github.com/albertwork15-art/stockpulse/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.5-brightgreen)
![Angular](https://img.shields.io/badge/Angular-19-DD0031)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)

Motor full-stack de inventario y órdenes en tiempo real construido con **Java 21**, **Spring Boot 3**, **Angular 19** y **PostgreSQL 16**, enfocado en resolver tres problemas reales de sistemas de alta demanda: **concurrencia sin sobreventas**, **idempotencia ante reintentos de red** y **actualizaciones en vivo sin polling**.

---

## Arquitectura y flujo

```mermaid
sequenceDiagram
    participant UI as Angular 19 (Signals + EventSource)
    participant API as Spring Boot 3 (Java 21 Virtual Threads)
    participant DB as PostgreSQL 16 (Flyway + @Version)

    UI->>API: GET /api/v1/events/stream (SSE)
    UI->>API: POST /api/v1/orders + Header Idempotency-Key
    API->>DB: Verificar idempotency_key (UNIQUE)
    alt Clave ya procesada
        API-->>UI: 200 OK (replayed=true, stock sin cambios)
    else Nueva orden
        loop Reintento con jitter ante OptimisticLockException
            API->>DB: TX REQUIRES_NEW: UPDATE products SET stock=?, version=version+1 WHERE id=? AND version=?
        end
        API->>DB: INSERT order_records
        API-->>UI: 201 Created
        API-->>UI: SSE event (ORDER_CONFIRMED + nuevo stock y version)
    end
```

---

## Conceptos técnicos implementados

### Backend (`backend/`)
- **Java 21 Virtual Threads:** habilitados en Spring Boot (`spring.threads.virtual.enabled=true`) y usados directamente con `Executors.newVirtualThreadPerTaskExecutor()` en el simulador de *Flash Sale*.
- **Optimistic Locking (`@Version`) con reintentos transaccionales:** cada intento se ejecuta en una transacción independiente (`PROPAGATION_REQUIRES_NEW` vía `TransactionTemplate`) para evitar lecturas obsoletas y resolver colisiones de concurrencia con backoff con jitter sin bloqueos pesados.
- **Idempotencia HTTP (`Idempotency-Key`):** respaldada por restricción `UNIQUE` en base de datos; reenviar la misma clave devuelve `200 OK` (`replayed: true`) sin volver a descontar stock.
- **Server-Sent Events (`SseEmitter`):** difusión push de eventos (`ORDER_CONFIRMED`, `ORDER_REJECTED`, `IDEMPOTENT_REPLAY`, `STOCK_RESET`, `FLASH_SALE_FINISHED`) hacia todos los clientes conectados.
- **RFC 7807 (`ProblemDetail`):** respuestas de error estándar para `400`, `404` y `409` con metadatos de dominio (`availableStock`, `requestedQuantity`, `fieldErrors`).
- **Flyway + `ddl-auto: validate`:** esquema versionado en `V1__init_schema.sql` con restricciones `CHECK (stock >= 0)`.

### Frontend (`frontend/`)
- **Angular 19 Standalone + Signals:** estado reactivo con `signal` y `computed` junto a la sintaxis moderna de control de flujo (`@if`, `@for`, `@empty`).
- **Stream SSE en tiempo real:** `SseStreamService` con reconexión automática e indicador `SSE LIVE`, reflejando cambios de stock y versión (`@Version`) al instante.
- **Simulador interactivo:** permite disparar **25 Virtual Threads simultáneos** contra un producto con stock limitado, probar el **replay de `Idempotency-Key`** con un clic y restaurar el inventario.
- **Nginx Reverse Proxy para SSE:** configuración con `proxy_buffering off` para entregar eventos en streaming sin retardo dentro de Docker.

---

## Ejecución local

### Opción 1: Todo con Docker Compose (recomendado)
```bash
docker compose up --build
```
- **Dashboard Angular:** `http://localhost:4200`
- **API Spring Boot:** `http://localhost:8080`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`

### Opción 2: Desarrollo separado
```bash
# 1. Levantar solo PostgreSQL
docker compose up -d db

# 2. Backend (Java 21)
cd backend
./mvnw spring-boot:run

# 3. Frontend (Node 22 + Angular 19)
cd frontend
npm install
npm start
```

---

## Endpoints principales

| Método | Endpoint | Descripción |
| --- | --- | --- |
| `GET` | `/api/v1/products` | Lista productos con stock actual y `@Version` |
| `POST` | `/api/v1/products/reset` | Restaura el inventario inicial y limpia órdenes |
| `POST` | `/api/v1/orders` | Crea una orden (requiere header `Idempotency-Key`) |
| `GET` | `/api/v1/orders` | Últimas 30 órdenes con conteo de reintentos `@Version` |
| `GET` | `/api/v1/events/stream` | Stream SSE (`text/event-stream`) de eventos en vivo |
| `POST` | `/api/v1/simulator/flash-sale` | Lanza `N` Virtual Threads simultáneos sobre un producto |

---

## Pruebas automatizadas

```bash
cd backend
./mvnw verify
```

Incluye:
- **`OrderConcurrencyTest`:** lanza 25 Virtual Threads al mismo instante sobre un producto con 8 unidades y valida exactamente **8 confirmadas**, **17 rechazadas** y **stock final = 0** (0 sobreventas).
- **`IdempotencyTest`:** comprueba que una misma `Idempotency-Key` solo descuenta stock una vez y devuelve `replayed = true`.
- **`OrderControllerTest`:** valida códigos `201`/`200`/`400`/`409` y contratos RFC 7807 `ProblemDetail`.
