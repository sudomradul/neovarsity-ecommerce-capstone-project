USE ProductService;

ALTER TABLE product ADD COLUMN stock_quantity INT NOT NULL DEFAULT 0;
ALTER TABLE product ADD COLUMN low_stock_threshold INT NOT NULL DEFAULT 0;
