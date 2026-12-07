CREATE INDEX idx_products_active_created_at ON products (active, created_at DESC);
CREATE INDEX idx_products_manager_id ON products (manager_id);
CREATE INDEX idx_products_price ON products (price);