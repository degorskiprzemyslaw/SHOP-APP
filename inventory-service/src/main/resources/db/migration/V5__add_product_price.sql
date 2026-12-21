ALTER TABLE products ADD COLUMN price NUMERIC(19, 2);

UPDATE products SET price = 349.00 WHERE id = '3fa85f64-5717-4562-b3fc-2c963f66afa6';
UPDATE products SET price = 29.99  WHERE id = '7c9e6679-7425-40de-944b-e07fc1f90ae7';

-- Products created locally before this migration (not part of the sample data)
UPDATE products SET price = 0.00 WHERE price IS NULL;

ALTER TABLE products ALTER COLUMN price SET NOT NULL;
ALTER TABLE products ADD CONSTRAINT products_price_not_negative CHECK (price >= 0);