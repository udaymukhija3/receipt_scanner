-- Seed Demo Receipts for User ID 1 to populate the dashboard
INSERT INTO receipts (user_id, image_url, merchant_name, purchase_date, total_amount, status, raw_ocr_text) VALUES 
(1, 'demo/receipt1.jpg', 'Walmart Supercenter', '2024-12-05', 45.20, 'COMPLETED', 'Walmart Supercenter\nDate 12/05/2024\nMilk 3.00\nEggs 4.00\nBread 2.50\nTotal: 45.20'),
(1, 'demo/receipt2.jpg', 'Starbucks Coffee', '2024-12-06', 12.50, 'COMPLETED', 'Starbucks Coffee\nDate 12/06/2024\nLatte 5.50\nCroissant 7.00\nTotal: 12.50'),
(1, 'demo/receipt3.jpg', 'Shell Gas Station', '2024-12-07', 55.00, 'COMPLETED', 'Shell\nDate 12/07/2024\nGasoline\nTotal: 55.00'),
(1, 'demo/receipt4.jpg', 'Target', '2024-12-08', 89.99, 'COMPLETED', 'Target\nDate 12/08/2024\nHousehold Items\nTotal: 89.99'),
(1, 'demo/receipt5.jpg', 'Chipotle', '2024-12-09', 18.75, 'COMPLETED', 'Chipotle Mexican Grill\nDate 12/09/2024\nBurrito Bowl 12.00\nGuacamole 3.00\nDrink 3.75\nTotal: 18.75');

-- Seed some receipt items with categories for analytics
INSERT INTO receipt_items (receipt_id, category_id, raw_description, normalized_name, quantity, unit_price, total_price) VALUES
-- Receipt 1 (Walmart) - Groceries
(1, 1, 'Milk', 'Milk', 1, 3.00, 3.00),
(1, 1, 'Eggs', 'Eggs', 1, 4.00, 4.00),
(1, 1, 'Bread', 'Bread', 1, 2.50, 2.50),

-- Receipt 2 (Starbucks) - Dining
(2, 2, 'Latte', 'Latte', 1, 5.50, 5.50),
(2, 2, 'Croissant', 'Croissant', 1, 7.00, 7.00),

-- Receipt 3 (Shell) - Transport
(3, 3, 'Gasoline', 'Gasoline', 1, 55.00, 55.00),

-- Receipt 4 (Target) - Other
(4, 6, 'Household Items', 'Household Items', 1, 89.99, 89.99),

-- Receipt 5 (Chipotle) - Dining
(5, 2, 'Burrito Bowl', 'Burrito Bowl', 1, 12.00, 12.00),
(5, 2, 'Guacamole', 'Guacamole', 1, 3.00, 3.00),
(5, 2, 'Drink', 'Drink', 1, 3.75, 3.75);
