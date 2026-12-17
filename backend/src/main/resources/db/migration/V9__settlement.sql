CREATE TABLE erp_payment (
    ref VARCHAR(32) PRIMARY KEY,
    doc VARCHAR(32) NOT NULL,
    amount DECIMAL(24,2) NOT NULL,
    actor VARCHAR(40) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (amount > 0),
    FOREIGN KEY(doc) REFERENCES erp_orders(doc)
);
CREATE VIEW erp_balance AS
SELECT o.batch,o.doc,o.partner,o.kind,o.done * o.price AS actual,
       COALESCE(p.paid,0) AS paid,o.done * o.price - COALESCE(p.paid,0) AS outstanding
FROM erp_orders o LEFT JOIN
    (SELECT doc,SUM(amount) AS paid FROM erp_payment GROUP BY doc) p ON p.doc=o.doc
WHERE o.done>0;
