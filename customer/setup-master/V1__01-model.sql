-- Customers of every channel. Headquarters' overview of all registered customers.
CREATE TABLE customers (
  customer_id      UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
  nif              VARCHAR(16) UNIQUE,
  name             TEXT        NOT NULL,
  email            TEXT        UNIQUE,        -- always in lower case
  phone            VARCHAR(20),
  address          TEXT,
  password_hash    TEXT,                      -- BCrypt. NULL: registered at a store, has no online account
  registered_at    TEXT        NOT NULL,      -- ONLINE, or the code of the store
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK (email = lower(email)),
  CHECK (password_hash IS NULL OR email IS NOT NULL)
);
