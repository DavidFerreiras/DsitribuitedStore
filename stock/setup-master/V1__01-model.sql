/**
 * 
 * ND, 2025
 * */
 CREATE SCHEMA IF NOT EXISTS retail;

BEGIN;

CREATE TABLE IF NOT EXISTS retail.stores (
  store_id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  code             TEXT        NOT NULL UNIQUE,      -- 
  name             TEXT        NOT NULL,
  address          TEXT,
  phone            TEXT,
  timezone         TEXT        NOT NULL DEFAULT 'Europe/Lisbon',
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS retail.products (
  product_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  sku              TEXT        NOT NULL UNIQUE,
  name             TEXT        NOT NULL,
  description      TEXT,
  is_active        BOOLEAN     NOT NULL DEFAULT TRUE,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS retail.inventory (
  store_id         BIGINT  NOT NULL REFERENCES retail.stores(store_id),
  product_id       BIGINT  NOT NULL REFERENCES retail.products(product_id),
  qty_on_hand      NUMERIC(12,3) NOT NULL DEFAULT 0,
  safety_stock     NUMERIC(12,3) NOT NULL DEFAULT 0,
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (store_id, product_id)
);

CREATE TABLE IF NOT EXISTS retail.stock_movements (
  movement_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  store_id         BIGINT  NOT NULL REFERENCES retail.stores(store_id),
  product_id       BIGINT  NOT NULL REFERENCES retail.products(product_id),
  qty_delta        NUMERIC(12,3) NOT NULL,  -- 
  reason           TEXT    NOT NULL,        -- e.g., SALE, RECEIPT, RETURN, ADJUSTMENT
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_stock_movements_lookup
  ON retail.stock_movements(store_id, product_id, created_at);

-- Triggers: updated_at maintenance 

CREATE OR REPLACE FUNCTION retail.touch_updated_at()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
  NEW.updated_at := clock_timestamp();
  RETURN NEW;
END $$;

DROP TRIGGER IF EXISTS trg_touch_stores ON retail.stores;
CREATE TRIGGER trg_touch_stores
BEFORE UPDATE ON retail.stores
FOR EACH ROW EXECUTE FUNCTION retail.touch_updated_at();

DROP TRIGGER IF EXISTS trg_touch_products ON retail.products;
CREATE TRIGGER trg_touch_products
BEFORE UPDATE ON retail.products
FOR EACH ROW EXECUTE FUNCTION retail.touch_updated_at();

DROP TRIGGER IF EXISTS trg_touch_movements ON retail.stock_movements;
CREATE TRIGGER trg_touch_movements
BEFORE UPDATE ON retail.stock_movements
FOR EACH ROW EXECUTE FUNCTION retail.touch_updated_at();

DROP TRIGGER IF EXISTS trg_touch_inventory ON retail.inventory;
CREATE TRIGGER trg_touch_inventory
BEFORE UPDATE ON retail.inventory
FOR EACH ROW EXECUTE FUNCTION retail.touch_updated_at();


-- Views: current stock 


CREATE OR REPLACE VIEW retail.v_stock AS
SELECT i.store_id, i.product_id, i.qty_on_hand, i.safety_stock, i.updated_at
FROM retail.inventory i;


COMMIT