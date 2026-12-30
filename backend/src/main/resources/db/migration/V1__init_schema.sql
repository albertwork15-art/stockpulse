CREATE TABLE products (
    id          BIGSERIAL PRIMARY KEY,
    sku         VARCHAR(40)    NOT NULL UNIQUE,
    name        VARCHAR(120)   NOT NULL,
    price       NUMERIC(10, 2) NOT NULL CHECK (price > 0),
    stock       INTEGER        NOT NULL CHECK (stock >= 0),
    initial_stock INTEGER      NOT NULL CHECK (initial_stock >= 0),
    version     BIGINT         NOT NULL DEFAULT 0,
    updated_at  TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE order_records (
    id              BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(100)   NOT NULL UNIQUE,
    product_id      BIGINT         NOT NULL REFERENCES products (id),
    product_sku     VARCHAR(40)    NOT NULL,
    quantity        INTEGER        NOT NULL CHECK (quantity >= 1),
    total_amount    NUMERIC(10, 2) NOT NULL,
    status          VARCHAR(20)    NOT NULL,
    retries         INTEGER        NOT NULL DEFAULT 0,
    created_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_order_records_created_at ON order_records (created_at DESC);
