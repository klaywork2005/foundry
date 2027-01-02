-- Cancelled orders keep their history while stock becomes available again.
CREATE INDEX ix_item_history ON order_items (physical_item_id);
-- H2 shares the unique index with the foreign key. Rebuild the FK on the history index.
ALTER TABLE order_items DROP CONSTRAINT fk_order_items_physical_item;
ALTER TABLE order_items DROP CONSTRAINT uq_order_items_physical_item;
ALTER TABLE order_items ADD CONSTRAINT fk_order_items_physical_item
    FOREIGN KEY (physical_item_id) REFERENCES physical_items (id) ON DELETE RESTRICT;
ALTER TABLE physical_items ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN details TEXT;
ALTER TABLE orders ADD COLUMN history TEXT;
UPDATE physical_items SET status = 'AVAILABLE'
WHERE status = 'RESERVED' AND id IN (
  SELECT i.physical_item_id FROM order_items i JOIN orders o ON o.id = i.order_id
  WHERE o.status = 'CANCELLED'
);
