ALTER TABLE erp_movement ADD COLUMN published_at TIMESTAMP NULL DEFAULT NULL;
CREATE INDEX idx_movement_pending ON erp_movement(published_at,id);
