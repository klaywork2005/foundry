-- ============================================================
-- Foundry V1 Initial Schema (MariaDB 12)
-- Separates reusable designs/variants from physical printed units
-- ============================================================

CREATE TABLE product_designs (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    sku_prefix  VARCHAR(20)  NOT NULL,
    name        VARCHAR(150) NOT NULL,
    description TEXT         NULL,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uq_product_designs_sku_prefix UNIQUE (sku_prefix)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE product_sizes (
    id          BIGINT         NOT NULL AUTO_INCREMENT,
    size_inches INT            NOT NULL,
    base_price  DECIMAL(10, 2) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uq_product_sizes_inches UNIQUE (size_inches),
    CONSTRAINT chk_product_sizes_positive CHECK (size_inches > 0),
    CONSTRAINT chk_product_sizes_price CHECK (base_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE product_finishes (
    id              BIGINT         NOT NULL AUTO_INCREMENT,
    code            VARCHAR(10)    NOT NULL,
    name            VARCHAR(80)    NOT NULL,
    is_handpainted  BOOLEAN        NOT NULL DEFAULT FALSE,
    price_surcharge DECIMAL(10, 2) NOT NULL DEFAULT 0.00,

    PRIMARY KEY (id),
    CONSTRAINT uq_product_finishes_code UNIQUE (code),
    CONSTRAINT uq_product_finishes_name UNIQUE (name),
    CONSTRAINT chk_product_finishes_surcharge CHECK (price_surcharge >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE materials (
    id             BIGINT         NOT NULL AUTO_INCREMENT,
    name           VARCHAR(120)   NOT NULL,
    category       VARCHAR(30)    NOT NULL,
    unit           VARCHAR(20)    NOT NULL,
    unit_cost      DECIMAL(10, 4) NOT NULL,
    stock_quantity DECIMAL(10, 3) NOT NULL DEFAULT 0.000,
    created_at     DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uq_materials_name UNIQUE (name),
    CONSTRAINT chk_materials_category CHECK (category IN ('FILAMENT', 'PAINT', 'PACKAGING')),
    CONSTRAINT chk_materials_unit CHECK (unit IN ('KG', 'LITER', 'EACH')),
    CONSTRAINT chk_materials_unit_cost CHECK (unit_cost >= 0),
    CONSTRAINT chk_materials_stock CHECK (stock_quantity >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE physical_items (
    id              BIGINT         NOT NULL AUTO_INCREMENT,
    design_id       BIGINT         NOT NULL,
    size_id         BIGINT         NOT NULL,
    finish_id       BIGINT         NOT NULL,
    item_code       VARCHAR(40)    NOT NULL,
    status          VARCHAR(30)    NOT NULL DEFAULT 'PRINTING',
    production_cost DECIMAL(10, 2) NULL,
    created_at      DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uq_physical_items_code UNIQUE (item_code),
    CONSTRAINT fk_physical_items_design
        FOREIGN KEY (design_id) REFERENCES product_designs (id) ON DELETE RESTRICT,
    CONSTRAINT fk_physical_items_size
        FOREIGN KEY (size_id) REFERENCES product_sizes (id) ON DELETE RESTRICT,
    CONSTRAINT fk_physical_items_finish
        FOREIGN KEY (finish_id) REFERENCES product_finishes (id) ON DELETE RESTRICT,
    CONSTRAINT chk_physical_items_status
        CHECK (status IN ('PRINTING', 'CLEANUP', 'ASSEMBLY', 'PRIMING', 'PAINTING', 'AVAILABLE', 'RESERVED', 'SOLD')),
    CONSTRAINT chk_physical_items_cost
        CHECK (production_cost IS NULL OR production_cost >= 0),
    INDEX idx_physical_items_status (status),
    INDEX idx_physical_items_design_size_finish (design_id, size_id, finish_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE orders (
    id           BIGINT         NOT NULL AUTO_INCREMENT,
    order_number VARCHAR(40)    NOT NULL,
    channel      VARCHAR(30)    NOT NULL,
    status       VARCHAR(30)    NOT NULL DEFAULT 'NEW',
    total_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    ordered_at   DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uq_orders_number UNIQUE (order_number),
    CONSTRAINT chk_orders_status
        CHECK (status IN ('NEW', 'IN_PROGRESS', 'READY_TO_SHIP', 'SHIPPED', 'CANCELLED')),
    CONSTRAINT chk_orders_total CHECK (total_amount >= 0),
    INDEX idx_orders_status (status),
    INDEX idx_orders_ordered_at (ordered_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE order_items (
    id               BIGINT         NOT NULL AUTO_INCREMENT,
    order_id         BIGINT         NOT NULL,
    physical_item_id BIGINT         NOT NULL,
    unit_price       DECIMAL(10, 2) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uq_order_items_physical_item UNIQUE (physical_item_id),
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_items_physical_item
        FOREIGN KEY (physical_item_id) REFERENCES physical_items (id) ON DELETE RESTRICT,
    CONSTRAINT chk_order_items_unit_price CHECK (unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- Seed Foundry's standard size and finish pricing tables
-- ============================================================

INSERT INTO product_sizes (size_inches, base_price) VALUES
    (6,  30.00),
    (8,  40.00),
    (10, 50.00),
    (12, 70.00),
    (13, 100.00);

INSERT INTO product_finishes (code, name, is_handpainted, price_surcharge) VALUES
    ('WHT', 'White',                 FALSE, 0.00),
    ('BEI', 'Beige',                 FALSE, 0.00),
    ('MRB', 'Marble',                FALSE, 0.00),
    ('BRZ', 'Handpainted Bronze',    TRUE,  10.00),
    ('GRP', 'Handpainted Graphite',  TRUE,  10.00);