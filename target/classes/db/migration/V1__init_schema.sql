-- 1. Users Table
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 2. Categories (Pre-seeded or User-defined)
CREATE TABLE categories (
    id SERIAL PRIMARY KEY,
    name VARCHAR(100) UNIQUE NOT NULL,
    description TEXT
);

-- Seed some default categories
INSERT INTO categories (name, description) VALUES 
('Groceries', 'Food and household supplies'),
('Dining', 'Restaurants and coffee shops'),
('Transport', 'Fuel, public transit, taxi'),
('Utilities', 'Electricity, water, internet'),
('Entertainment', 'Movies, games, events'),
('Other', 'Uncategorized expenses');

-- 3. Receipts
CREATE TABLE receipts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
    image_url VARCHAR(500) NOT NULL,
    
    -- Extracted Data (Nullable because it might fail initially)
    merchant_name VARCHAR(255),
    purchase_date DATE,
    total_amount DECIMAL(10, 2),
    
    -- Processing State
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING', -- PENDING, PROCESSING, COMPLETED, FAILED
    
    -- Debugging / Re-processing
    raw_ocr_text TEXT, -- Storing full raw text for potential re-parsing later
    
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 4. Receipt Items (Line Items)
CREATE TABLE receipt_items (
    id BIGSERIAL PRIMARY KEY,
    receipt_id BIGINT REFERENCES receipts(id) ON DELETE CASCADE,
    category_id INT REFERENCES categories(id),
    
    raw_description VARCHAR(255), -- What the OCR saw
    normalized_name VARCHAR(255), -- Cleaned name
    
    quantity INT DEFAULT 1,
    unit_price DECIMAL(10, 2),
    total_price DECIMAL(10, 2)
);

-- 5. Alerts
CREATE TABLE alerts (
    id SERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
    category_id INT REFERENCES categories(id),
    threshold_amount DECIMAL(10, 2) NOT NULL,
    period_type VARCHAR(20) DEFAULT 'MONTHLY', -- WEEKLY, MONTHLY
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for Analytics Performance
CREATE INDEX idx_receipts_user_date ON receipts(user_id, purchase_date);
CREATE INDEX idx_receipt_items_category ON receipt_items(category_id);

-- Seed Demo User for MVP Testing (User ID will be 1)
INSERT INTO users (email, password_hash, full_name) VALUES 
('demo@example.com', '$2a$10$dummyhashfordemopurposesonly', 'Demo User');
