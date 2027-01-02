-- Creates the database of one location. Runs only through psql, when the
-- container is created, with this folder mounted in /setup. Flyway, used in the
-- tests, ignores this file.
--   STORE_CODE           the location that owns this database
--   STORE_NAME           used when the location isn't in the data
--   STORE_INITIAL_STOCK  idem, for its stock (100 by default)
--   STORE_SAFETY_STOCK   idem (10 by default)
\set ON_ERROR_STOP on
\getenv store_code STORE_CODE
\getenv store_name STORE_NAME
\getenv initial_stock STORE_INITIAL_STOCK
\getenv safety_stock STORE_SAFETY_STOCK
\if :{?initial_stock}
\else
  \set initial_stock 100
\endif
\if :{?safety_stock}
\else
  \set safety_stock 10
\endif

-- V2 uses random(). With a fixed seed all locations get the same customers.
SELECT setseed(0.42);
\i /setup/V1__01-model.sql
\i /setup/V2__02-populate.sql
\i /setup/V3__03-service.sql

-- Keep only what this location owns. Products, global prices and customers are common.
BEGIN;

INSERT INTO retail.stores (code, name) VALUES (:'store_code', :'store_name')
ON CONFLICT (code) DO NOTHING;

CREATE TEMP TABLE others ON COMMIT DROP AS
SELECT store_id FROM retail.stores WHERE code <> :'store_code';

DELETE FROM retail.stock_movements WHERE store_id IN (SELECT store_id FROM others);
DELETE FROM retail.sales           WHERE store_id IN (SELECT store_id FROM others);  -- and its items and payments
DELETE FROM retail.inventory       WHERE store_id IN (SELECT store_id FROM others);
DELETE FROM retail.prices          WHERE store_id IN (SELECT store_id FROM others);
DELETE FROM retail.stores          WHERE store_id IN (SELECT store_id FROM others);

-- A location that isn't in the data, such as headquarters, starts with this stock
INSERT INTO retail.inventory (store_id, product_id, qty_on_hand, safety_stock)
SELECT s.store_id, p.product_id, :'initial_stock', :'safety_stock'
FROM retail.stores s CROSS JOIN retail.products p
ON CONFLICT (store_id, product_id) DO NOTHING;

COMMIT;
