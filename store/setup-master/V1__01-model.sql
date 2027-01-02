--
CREATE SCHEMA IF NOT EXISTS retail;

CREATE TABLE IF NOT EXISTS retail.stores (
  store_id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  code             TEXT        NOT NULL UNIQUE,      -- 
  name             TEXT        NOT NULL,
  address          TEXT,
  phone            TEXT,
  timezone         TEXT        NOT NULL DEFAULT 'Europe/Lisbon',
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now(), --COLOCAR NOT NULL
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON TABLE retail.stores IS 'Physical store catalog.';
COMMENT ON COLUMN retail.stores.store_id IS 'Human code (e.g. ST-001). This can depend on the implementation.';

CREATE TABLE IF NOT EXISTS retail.products (
  product_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  sku              TEXT        NOT NULL UNIQUE,
  name             TEXT        NOT NULL,
  description      TEXT,
  is_active        BOOLEAN     NOT NULL DEFAULT TRUE,
  created_at       TIMESTAMPTZ  DEFAULT now(),
  updated_at       TIMESTAMPTZ  DEFAULT now()
);
COMMENT ON TABLE retail.products IS 'Products master.';

CREATE TABLE IF NOT EXISTS retail.prices (
  price_id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  product_id       BIGINT      NOT NULL REFERENCES retail.products(product_id),
  store_id         BIGINT          NULL REFERENCES retail.stores(store_id),
  price            NUMERIC(12,2) NOT NULL CHECK (price >= 0),
  effective        DATERANGE     NOT NULL,
  CHECK (lower(effective) < upper(effective))
);
-- Prevent overlapping price ranges per (product, store)
CREATE EXTENSION IF NOT EXISTS btree_gist;
CREATE UNIQUE INDEX IF NOT EXISTS ux_prices_product_store_effective
  ON retail.prices (product_id, store_id, effective)
  WHERE TRUE;

CREATE INDEX IF NOT EXISTS idx_prices_lookup
  ON retail.prices (product_id, store_id, effective);

COMMENT ON TABLE retail.prices IS 'Time-aware prices; use current_date and effective to pick today’s price.';
COMMENT ON COLUMN retail.prices.store_id IS 'Store-specific price overrides are supported; NULL store_id means "global/default'; 


CREATE TABLE IF NOT EXISTS retail.inventory (
  store_id         BIGINT  NOT NULL REFERENCES retail.stores(store_id),
  product_id       BIGINT  NOT NULL REFERENCES retail.products(product_id),
  qty_on_hand      NUMERIC(12,3) NOT NULL DEFAULT 0,
  safety_stock     NUMERIC(12,3) NOT NULL DEFAULT 0,
  version          BIGINT        NOT NULL DEFAULT 0,  -- grows with every change; orders the events sent to the stock service
  updated_at       TIMESTAMPTZ  DEFAULT now(),
  PRIMARY KEY (store_id, product_id)
);

COMMENT ON TABLE retail.inventory IS 'Current stock per store/product with last update timestamp.';

-- Every stock change, written in the same transaction as the change itself.
-- Rows without published_at are still to be sent to the stock service, so a
-- store that sells offline synchronises by itself when the connection returns.
CREATE TABLE IF NOT EXISTS retail.stock_movements (
  movement_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  event_id         UUID          NOT NULL UNIQUE,
  store_id         BIGINT        NOT NULL REFERENCES retail.stores(store_id),
  product_id       BIGINT        NOT NULL REFERENCES retail.products(product_id),
  qty_delta        NUMERIC(12,3) NOT NULL,
  reason           TEXT          NOT NULL CHECK (reason IN ('SALE', 'ADJUSTMENT', 'ONLINE_RESERVATION', 'RESERVATION_RELEASE')),
  transaction_id   UUID,
  created_at       TIMESTAMPTZ   NOT NULL,
  published_at     TIMESTAMPTZ,
  UNIQUE (transaction_id, product_id, reason)         -- a repeated sale or reservation counts once
);
CREATE INDEX IF NOT EXISTS idx_stock_movements_unpublished
  ON retail.stock_movements (movement_id) WHERE published_at IS NULL;

-- Stock held for online orders. RELEASED and REJECTED rows are kept so that a
-- repeated or late command gets the same answer.
CREATE TABLE IF NOT EXISTS retail.reservations (
  reservation_id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  transaction_id   UUID          NOT NULL,
  product_id       BIGINT        NOT NULL REFERENCES retail.products(product_id),
  qty              NUMERIC(12,3) NOT NULL,
  status           TEXT          NOT NULL CHECK (status IN ('RESERVED', 'REJECTED', 'RELEASED')),
  created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
  UNIQUE (transaction_id, product_id)
);

CREATE OR REPLACE FUNCTION retail.touch_updated_at()
RETURNS TRIGGER LANGUAGE plpgsql AS $$ BEGIN 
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

DROP TRIGGER IF EXISTS trg_touch_prices ON retail.prices;
CREATE TRIGGER trg_touch_prices
BEFORE UPDATE ON retail.prices
FOR EACH ROW EXECUTE FUNCTION retail.touch_updated_at();

DROP TRIGGER IF EXISTS trg_touch_inventory ON retail.inventory;
CREATE TRIGGER trg_touch_inventory
BEFORE UPDATE ON retail.inventory
FOR EACH ROW EXECUTE FUNCTION retail.touch_updated_at();
