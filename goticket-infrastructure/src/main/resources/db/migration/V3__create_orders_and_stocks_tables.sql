-- Update tickets table with stock, price, version
ALTER TABLE tickets ADD COLUMN IF NOT EXISTS price DECIMAL(10,2) DEFAULT 0.00 NOT NULL;
ALTER TABLE tickets ADD COLUMN IF NOT EXISTS stock INT DEFAULT 0 NOT NULL;
ALTER TABLE tickets ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0 NOT NULL;

-- Create orders table
CREATE TABLE IF NOT EXISTS orders (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    ticket_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    total_price DECIMAL(10,2) NOT NULL,
    status VARCHAR(50) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_orders_user_id ON orders(user_id);
CREATE INDEX IF NOT EXISTS idx_orders_ticket_id ON orders(ticket_id);
