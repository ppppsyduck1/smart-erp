CREATE TABLE erp_job (
    job VARCHAR(32) PRIMARY KEY,
    wh VARCHAR(32) NOT NULL,
    sku VARCHAR(32) NOT NULL,
    qty BIGINT NOT NULL,
    done BIGINT NOT NULL DEFAULT 0,
    state VARCHAR(16) NOT NULL,
    FOREIGN KEY(wh,sku) REFERENCES erp_stock(wh,sku),
    CHECK(done BETWEEN 0 AND qty)
);
CREATE TABLE erp_job_part (
    job VARCHAR(32) NOT NULL,
    component VARCHAR(32) NOT NULL,
    units BIGINT NOT NULL,
    PRIMARY KEY(job,component),
    FOREIGN KEY(job) REFERENCES erp_job(job),
    FOREIGN KEY(component) REFERENCES erp_sku(code)
);
ALTER TABLE erp_sku ADD COLUMN safety_qty BIGINT NOT NULL DEFAULT 0;
ALTER TABLE erp_sku ADD COLUMN lot_size BIGINT NOT NULL DEFAULT 1;
