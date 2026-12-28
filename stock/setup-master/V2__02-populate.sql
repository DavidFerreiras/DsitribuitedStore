begin;

CREATE EXTENSION IF NOT EXISTS citext;

CREATE OR REPLACE FUNCTION retail._pick(arr anyarray) RETURNS anyelement
LANGUAGE sql IMMUTABLE STRICT AS $$
  SELECT arr[1 + (random() * (array_length(arr,1)-1))::int]
$$;


-- === 1) STORES ===============================================================
WITH s(code, name, address, phone, tz) AS (
  VALUES
    ('ST-001','Chiado Store','Rua Garrett 50, Lisboa','+351210000001','Europe/Lisbon'),
    ('ST-002','Porto Store','Rua de Santa Catarina 400, Porto','+351220000002','Europe/Lisbon'),
    ('ST-003','Faro Store','Rua de Santo António 10, Faro','+351289000003','Europe/Lisbon')
)
INSERT INTO retail.stores (code, name, address, phone, timezone)
SELECT code, name, address, phone, tz FROM s
ON CONFLICT (code) DO NOTHING
RETURNING store_id, code;
-- END helpers 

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

INSERT INTO retail.inventory (store_id, product_id, qty_on_hand, safety_stock)
SELECT s.store_id, p.product_id, 100, 10
FROM retail.stores s
CROSS JOIN retail.products p
ON CONFLICT (store_id, product_id) DO NOTHING;

WITH cte AS (
  SELECT
    p.*, row_number() OVER (ORDER BY p.product_id) AS rn,
    count (*) OVER (PARTITION BY 1) AS total,
    (random()*10+1)::integer AS quantity
  from retail.products p
),rn AS (
SELECT *
FROM cte
WHERE rn BETWEEN total * 0.2 and total * 0.9
ORDER BY random())
INSERT INTO retail.stock_movements
(store_id, product_id, qty_delta, reason, created_at)
SELECT s.store_id , rn.product_id, rn.quantity, 'SALE', now() FROM retail.stores s CROSS JOIN rn;

DROP FUNCTION IF EXISTS retail._pick(anyarray);


COMMIT;