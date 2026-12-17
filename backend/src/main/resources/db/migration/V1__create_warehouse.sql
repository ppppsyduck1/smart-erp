CREATE TABLE erp_warehouse (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(100) NOT NULL,
    CONSTRAINT uk_warehouse_code UNIQUE (code)
);
