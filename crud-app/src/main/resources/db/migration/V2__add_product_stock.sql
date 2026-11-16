ALTER TABLE product ADD COLUMN stock INTEGER DEFAULT 0 NOT NULL;

ALTER TABLE product ADD CONSTRAINT product_stock_non_negative CHECK (stock >= 0);
