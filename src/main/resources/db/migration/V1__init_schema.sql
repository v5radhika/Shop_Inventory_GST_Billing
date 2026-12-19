CREATE TABLE users (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(150) NOT NULL UNIQUE,
    password    VARCHAR(100) NOT NULL,
    role        VARCHAR(20)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE products (
    id             BIGSERIAL PRIMARY KEY,
    sku            VARCHAR(50)    NOT NULL UNIQUE,
    barcode        VARCHAR(50)    UNIQUE,
    name           VARCHAR(150)   NOT NULL,
    selling_price  NUMERIC(10, 2) NOT NULL CHECK (selling_price >= 0),
    cost_price     NUMERIC(10, 2) NOT NULL CHECK (cost_price >= 0),
    gst_rate       NUMERIC(5, 2)  NOT NULL CHECK (gst_rate BETWEEN 0 AND 28),
    -- Stock can never go negative, even if application code has a bug.
    stock_qty      INT            NOT NULL DEFAULT 0 CHECK (stock_qty >= 0),
    reorder_level  INT            NOT NULL DEFAULT 5 CHECK (reorder_level >= 0),
    active         BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_products_name ON products (lower(name));

-- Append-only ledger: every change to stock_qty has exactly one row here.
CREATE TABLE stock_movements (
    id               BIGSERIAL PRIMARY KEY,
    product_id       BIGINT      NOT NULL REFERENCES products (id),
    quantity_change  INT         NOT NULL CHECK (quantity_change <> 0),
    reason           VARCHAR(20) NOT NULL,
    reference_id     BIGINT,
    note             VARCHAR(200),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_stock_movements_product ON stock_movements (product_id, created_at DESC);

CREATE TABLE purchases (
    id          BIGSERIAL PRIMARY KEY,
    supplier    VARCHAR(150)   NOT NULL,
    total       NUMERIC(12, 2) NOT NULL,
    created_by  BIGINT         NOT NULL REFERENCES users (id),
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE TABLE purchase_items (
    id           BIGSERIAL PRIMARY KEY,
    purchase_id  BIGINT         NOT NULL REFERENCES purchases (id),
    product_id   BIGINT         NOT NULL REFERENCES products (id),
    quantity     INT            NOT NULL CHECK (quantity > 0),
    unit_cost    NUMERIC(10, 2) NOT NULL CHECK (unit_cost >= 0)
);

CREATE SEQUENCE invoice_seq START 1;

CREATE TABLE sales (
    id               BIGSERIAL PRIMARY KEY,
    invoice_no       VARCHAR(20)    NOT NULL UNIQUE,
    customer_name    VARCHAR(100),
    idempotency_key  VARCHAR(80)    UNIQUE,
    subtotal         NUMERIC(12, 2) NOT NULL,
    cgst             NUMERIC(12, 2) NOT NULL,
    sgst             NUMERIC(12, 2) NOT NULL,
    total            NUMERIC(12, 2) NOT NULL,
    cost_total       NUMERIC(12, 2) NOT NULL,
    created_by       BIGINT         NOT NULL REFERENCES users (id),
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_sales_created_at ON sales (created_at);

CREATE TABLE sale_items (
    id          BIGSERIAL PRIMARY KEY,
    sale_id     BIGINT         NOT NULL REFERENCES sales (id),
    product_id  BIGINT         NOT NULL REFERENCES products (id),
    quantity    INT            NOT NULL CHECK (quantity > 0),
    unit_price  NUMERIC(10, 2) NOT NULL,
    cost_price  NUMERIC(10, 2) NOT NULL,
    gst_rate    NUMERIC(5, 2)  NOT NULL,
    taxable     NUMERIC(12, 2) NOT NULL,
    cgst        NUMERIC(12, 2) NOT NULL,
    sgst        NUMERIC(12, 2) NOT NULL,
    line_total  NUMERIC(12, 2) NOT NULL
);
CREATE INDEX idx_sale_items_sale ON sale_items (sale_id);
CREATE INDEX idx_sale_items_product ON sale_items (product_id);
