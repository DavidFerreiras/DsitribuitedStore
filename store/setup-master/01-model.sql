drop table if exists payment;
drop table if exists creditcard;
drop table if exists creditcardtype;
drop table if exists customer;

create table customer (
    id serial primary key not null,
    name varchar(256) not null
);

create table creditcardtype (
    creditcardtype_id int primary key not null,
    name varchar(255) not null
);

CREATE TABLE creditcard (
    id serial primary key not null,
    customer_id int not null,
    creditcardtype_id int not null,
    cardnumber varchar(19) unique not null,
    plafond numeric(6,2) default 1000,
    constraint creditcard_customer_fk FOREIGN KEY (customer_id) REFERENCES customer(id),
    constraint creditcard_creditcardtype_fk FOREIGN KEY (creditcardtype_id) REFERENCES creditcardtype(creditcardtype_id)
);

create table payment(
    id serial primary key not null,
    creditcard_id int not null,
    amount numeric(5,2) not null,
    issuer varchar(256) not null,
    transaction varchar(256) not null,
    created_at TIMESTAMP WITH TIME ZONE not null, 
    constraint payment_creditcard_fk FOREIGN KEY (creditcard_id) REFERENCES creditcard(id)
);

--
CREATE SCHEMA IF NOT EXISTS retail;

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

COMMENT ON TABLE retail.stores IS 'Physical store catalog.';
COMMENT ON COLUMN retail.stores.store_id IS 'Human code (e.g. ST-001). This can depend on the implementation.';

CREATE TABLE IF NOT EXISTS retail.products (
  product_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  sku              TEXT        NOT NULL UNIQUE,
  name             TEXT        NOT NULL,
  description      TEXT,
  is_active        BOOLEAN     NOT NULL DEFAULT TRUE,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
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
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (store_id, product_id)
);

COMMENT ON TABLE retail.inventory IS 'Current stock per store/product with last update timestamp.';

