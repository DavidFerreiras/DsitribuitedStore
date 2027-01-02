begin;

CREATE EXTENSION IF NOT EXISTS citext;

-- No stores and no stock are seeded here: each location owns its data and
-- registers itself (with its stock) through the stock.events queue.

-- PRODUCTS 
WITH p(sku, name, description) AS (
  SELECT
    'P' || to_char(i, 'FM0000') AS sku,
    CASE
      WHEN i<=4 THEN 'Basic Tee '||i
      WHEN i<=8 THEN 'Denim Jeans '||(i-4)
      ELSE 'Sneakers '||(i-8)
    END,
    CASE
      WHEN i<=4 THEN '100% cotton tee'
      WHEN i<=8 THEN 'Regular fit denim'
      ELSE 'Comfort sneakers'
    END
  FROM generate_series(1,12) AS g(i)
)
INSERT INTO retail.products (sku, name, description)
SELECT sku, name, description FROM p
ON CONFLICT (sku) DO NOTHING; -- WARNING This is for demonstration purposes only. Errors should not be ignored!!!!

COMMIT;
