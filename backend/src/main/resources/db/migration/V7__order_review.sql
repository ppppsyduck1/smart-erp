ALTER TABLE erp_partner ADD COLUMN contact VARCHAR(80) NOT NULL DEFAULT '';
ALTER TABLE erp_partner ADD COLUMN lead_days INT NOT NULL DEFAULT 0;
ALTER TABLE erp_partner ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE;
CREATE TABLE erp_order_header (
    batch VARCHAR(32) PRIMARY KEY,
    submitted_by VARCHAR(40) NOT NULL,
    decision VARCHAR(16) NOT NULL,
    reviewed_by VARCHAR(40),
    reviewed_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
ALTER TABLE erp_orders ADD COLUMN batch VARCHAR(32);
INSERT INTO erp_order_header(batch,submitted_by,decision) SELECT doc,'legacy','APPROVED' FROM erp_orders;
UPDATE erp_orders SET batch=doc;
ALTER TABLE erp_orders ADD CONSTRAINT fk_order_batch FOREIGN KEY(batch) REFERENCES erp_order_header(batch);
CREATE INDEX idx_order_batch ON erp_orders(batch,state);
