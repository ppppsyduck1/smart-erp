CREATE TABLE erp_bom_revision (id INT PRIMARY KEY, revision BIGINT NOT NULL);
INSERT INTO erp_bom_revision VALUES (1,0);
CREATE TABLE erp_bom (
    parent_code VARCHAR(32) NOT NULL,
    component VARCHAR(32) NOT NULL,
    units BIGINT NOT NULL,
    PRIMARY KEY(parent_code,component),
    FOREIGN KEY(parent_code) REFERENCES erp_sku(code),
    FOREIGN KEY(component) REFERENCES erp_sku(code),
    CHECK(units > 0)
);
CREATE TABLE erp_invoice (
    invoice VARCHAR(32) PRIMARY KEY,
    doc VARCHAR(32) NOT NULL UNIQUE,
    billed BIGINT NOT NULL,
    price DECIMAL(14,2) NOT NULL,
    FOREIGN KEY(doc) REFERENCES erp_orders(doc)
);
