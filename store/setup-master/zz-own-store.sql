-- Leaves in this database only the location that owns it (see STORE_CODE in the
-- .env file). V2 seeds the three demo stores, which the tests also use.
-- Runs only through psql, when the container is created. Flyway ignores this file.
\set ON_ERROR_STOP on
\getenv store_code STORE_CODE
\getenv store_name STORE_NAME
\getenv initial_stock STORE_INITIAL_STOCK
\getenv safety_stock STORE_SAFETY_STOCK

BEGIN;

INSERT INTO retail.stores (code, name) VALUES (:'store_code', :'store_name')
ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name;

DELETE FROM retail.inventory;
DELETE FROM retail.prices
WHERE store_id IN (SELECT store_id FROM retail.stores WHERE code <> :'store_code');
DELETE FROM retail.stores WHERE code <> :'store_code';

INSERT INTO retail.inventory (store_id, product_id, qty_on_hand, safety_stock)
SELECT s.store_id, p.product_id, :'initial_stock', :'safety_stock'
FROM retail.stores s CROSS JOIN retail.products p;

COMMIT;
