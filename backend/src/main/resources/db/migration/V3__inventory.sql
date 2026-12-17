CREATE TABLE erp_sku (
    code VARCHAR(32) PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);
CREATE TABLE erp_partner (
    code VARCHAR(32) PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);
CREATE TABLE erp_stock (
    wh VARCHAR(32) NOT NULL,
    sku VARCHAR(32) NOT NULL,
    qty BIGINT NOT NULL DEFAULT 0,
    reserved BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (wh, sku),
    FOREIGN KEY (wh) REFERENCES erp_warehouse(code),
    FOREIGN KEY (sku) REFERENCES erp_sku(code),
    CHECK (qty >= reserved AND reserved >= 0)
);
CREATE TABLE erp_orders (
    doc VARCHAR(32) PRIMARY KEY,
    kind VARCHAR(16) NOT NULL,
    partner VARCHAR(32) NOT NULL,
    wh VARCHAR(32) NOT NULL,
    sku VARCHAR(32) NOT NULL,
    qty BIGINT NOT NULL,
    price DECIMAL(14,2) NOT NULL,
    done BIGINT NOT NULL DEFAULT 0,
    state VARCHAR(16) NOT NULL,
    FOREIGN KEY (partner) REFERENCES erp_partner(code),
    FOREIGN KEY (wh,sku) REFERENCES erp_stock(wh,sku),
    CHECK (qty > 0 AND done BETWEEN 0 AND qty AND price > 0)
);
CREATE TABLE erp_event (
    ref VARCHAR(32) PRIMARY KEY,
    doc VARCHAR(32) NOT NULL,
    action_type VARCHAR(16) NOT NULL,
    amount BIGINT NOT NULL,
    actor VARCHAR(40) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE erp_movement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ref VARCHAR(32) NOT NULL,
    wh VARCHAR(32) NOT NULL,
    sku VARCHAR(32) NOT NULL,
    delta BIGINT NOT NULL,
    lock_delta BIGINT NOT NULL,
    FOREIGN KEY (wh,sku) REFERENCES erp_stock(wh,sku),
    FOREIGN KEY (ref) REFERENCES erp_event(ref),
    UNIQUE(ref,sku)
);
