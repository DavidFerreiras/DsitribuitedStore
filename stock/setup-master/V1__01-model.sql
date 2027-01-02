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
  location_type    TEXT        NOT NULL DEFAULT 'STORE' CHECK (location_type IN ('HQ', 'STORE')),
  last_sync_at     TIMESTAMPTZ,                      -- last event received from this location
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

-- Read-only copy of each location's stock. Each location owns its own stock:
-- this table changes only when a location publishes an event.
CREATE TABLE IF NOT EXISTS retail.inventory (
  store_id         BIGINT  NOT NULL REFERENCES retail.stores(store_id),
  product_id       BIGINT  NOT NULL REFERENCES retail.products(product_id),
  qty_on_hand      NUMERIC(12,3) NOT NULL DEFAULT 0,
  safety_stock     NUMERIC(12,3) NOT NULL DEFAULT 0,
  price            NUMERIC(12,2),                     -- current price at the location, without VAT
  version          BIGINT        NOT NULL DEFAULT 0,  -- set by the store; older events are ignored
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (store_id, product_id)
);

CREATE TABLE IF NOT EXISTS retail.stock_movements (
  movement_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  store_id         BIGINT  NOT NULL REFERENCES retail.stores(store_id),
  product_id       BIGINT  NOT NULL REFERENCES retail.products(product_id),
  qty_delta        NUMERIC(12,3) NOT NULL,  -- 
  reason           TEXT    NOT NULL,        -- SALE, ADJUSTMENT, ONLINE_RESERVATION, RESERVATION_RELEASE
  transaction_id   UUID,                    -- order (online) or sale (local) that caused the movement
  event_id         UUID    UNIQUE,          -- id given by the store, so a repeated event is stored once
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_stock_movements_lookup
  ON retail.stock_movements(store_id, product_id, created_at);

-- One row per order transaction: makes ReserveStock idempotent
CREATE TABLE IF NOT EXISTS retail.reservation_requests (
  transaction_id   UUID        PRIMARY KEY,
  status           TEXT        NOT NULL CHECK (status IN ('IN_PROGRESS', 'RESERVED', 'REJECTED', 'RELEASED')),
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- One row per attempt to reserve a product at a location.
-- RELEASING rows are retried until the location confirms the release.
CREATE TABLE IF NOT EXISTS retail.reservations (
  reservation_id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  transaction_id   UUID          NOT NULL REFERENCES retail.reservation_requests(transaction_id),
  store_id         BIGINT        NOT NULL REFERENCES retail.stores(store_id),
  product_id       BIGINT        NOT NULL REFERENCES retail.products(product_id),
  qty              NUMERIC(12,3) NOT NULL CHECK (qty > 0),
  status           TEXT          NOT NULL CHECK (status IN ('PENDING', 'RESERVED', 'REJECTED', 'RELEASING', 'RELEASED')),
  created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
  UNIQUE (transaction_id, store_id, product_id)
);

CREATE INDEX IF NOT EXISTS idx_reservations_status
  ON retail.reservations(status);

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


COMMIT;
