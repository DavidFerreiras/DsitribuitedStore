insert into customer(name) values ('John B Good'),('Mary Shelly');
insert into creditcardtype values (1,'Visa'),(2,'Mastercard');
insert into creditcard(customer_id,creditcardtype_id,cardnumber,plafond) values(1,1,'4003-9410-7938-2960',500),(1,2,'5115-5134-5964-0280',1500),(2,2,'5112-4872-3228-9994',100);
-- 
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

-- PRICES (global default, no overlaps)
-- Effective from Jan 1, 2025 onward
WITH base AS (
  SELECT product_id,
         -- simple price bands
         CASE
           WHEN name ILIKE 'Basic Tee%' THEN 9.99
           WHEN name ILIKE 'Denim Jeans%' THEN 39.90
           ELSE 59.00
         END AS price
  FROM retail.products
)
INSERT INTO retail.prices (product_id, store_id, price, effective)
SELECT product_id, NULL, price, daterange('2025-01-01'::date, NULL, '[)')
FROM base
ON CONFLICT DO NOTHING;

-- store-specific overrides
INSERT INTO retail.prices (product_id, store_id, price, effective)
SELECT p.product_id, s.store_id, b.price * 0.95, daterange('2025-08-01', NULL, '[)')
FROM retail.products p
JOIN retail.stores s ON s.code = 'ST-002'
JOIN (SELECT product_id, price FROM retail.prices WHERE store_id IS NULL) b USING (product_id)
WHERE p.name ILIKE 'Basic Tee%'
ON CONFLICT DO NOTHING;

INSERT INTO retail.inventory (store_id, product_id, qty_on_hand, safety_stock)
SELECT s.store_id, p.product_id, 100, 10
FROM retail.stores s
CROSS JOIN retail.products p
ON CONFLICT (store_id, product_id) DO NOTHING;

DROP FUNCTION IF EXISTS retail._pick(anyarray);

COMMIT;