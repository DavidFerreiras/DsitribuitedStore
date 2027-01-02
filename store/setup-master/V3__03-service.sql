-- What the store service needs on top of the retail model of V1 and V2, which
-- are kept exactly as they were given.

-- Grows with every change; orders the events sent to the stock service
ALTER TABLE retail.inventory ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- Every stock change is written here in the same transaction as the change.
-- Rows without published_at are still to be sent to the stock service, so a
-- store that sells offline synchronises by itself when the connection returns.
-- The movements that come with the data are sent too.
ALTER TABLE retail.stock_movements
  ADD COLUMN event_id       UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
  ADD COLUMN transaction_id UUID,                      -- sale id of the till, or order of an online reservation
  ADD COLUMN published_at   TIMESTAMPTZ,
  ADD UNIQUE (transaction_id, product_id, reason);     -- a repeated sale or reservation counts once

CREATE INDEX idx_stock_movements_unpublished
  ON retail.stock_movements (movement_id) WHERE published_at IS NULL;

-- Customers without published_at are still to be sent to the customer service,
-- where headquarters has the overview. Includes the ones that come with the data.
ALTER TABLE retail.customers ADD COLUMN published_at TIMESTAMPTZ;

-- Stock held for online orders. RELEASED and REJECTED rows are kept so that a
-- repeated or late command gets the same answer.
CREATE TABLE retail.reservations (
  reservation_id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  transaction_id   UUID          NOT NULL,
  product_id       BIGINT        NOT NULL REFERENCES retail.products(product_id),
  qty              NUMERIC(12,3) NOT NULL,
  status           TEXT          NOT NULL CHECK (status IN ('RESERVED', 'REJECTED', 'RELEASED')),
  created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
  UNIQUE (transaction_id, product_id)
);

-- Working tables that V2 leaves behind
DROP TABLE IF EXISTS tmp_sales_map, tmp_sales_stage, tmp_items_stage, tmp_items_priced;

-- V1 uses now(), which is the same during a whole transaction. Two updates in
-- one transaction must have different times.
CREATE OR REPLACE FUNCTION retail.touch_updated_at()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
  NEW.updated_at := clock_timestamp();
  RETURN NEW;
END $$;
