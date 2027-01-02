# SIC Sales: Service-Based Architecture

## Overview

SIC Sales is moving to a service-based architecture to support both physical stores and online sales. Each store can keep selling during a loss of connectivity, temporary inconsistencies are accepted, and stock is reconciled once the connection returns. All services are configured through environment variables, so they can be deployed in different environments.

## HQ Features

- Acts as a stock location, but makes no local sales
- Supports online sales, using HQ stock first and the stock of the stores when HQ has none (`STOCK_STORE_FALLBACK=false` limits them to HQ)
- Maintains an overview of stock at every location, through the stock service
- Maintains an overview of all registered customers, through the customer service

## Store Features

- Sells products held in local stock
- Keeps selling and registering customers when other services are unreachable
- Processes local payments without the payment service
- Checks product availability through the stock service
- Reconciles stock after connectivity is restored

## Architecture
 
The backend is made of these microservices:
 
| Service | Responsibility |
|---|---|
| Order service | Handles orders, using the stock and payment services |
| Payment service | Processes online payments |
| Customer service | Customer accounts and sign-in. Keeps the overview of all customers |
| Stock service | Keeps a read-only overview of the stock of every location, and reserves stock for online orders by asking the locations |
| Store service | One instance and one database per location, headquarters included. Owns the stock of that location |
 
`web/` is the online shop, a React application served by nginx. nginx is the only way from the browser to the services, and lets through only the paths the shop needs.

There are three kinds of client:
 
- **Online shop:** customers see the catalogue, create an account, buy and follow their orders.
- **Store CLI:** each store runs its own command-line program. Online, it interacts with the services. Offline, it can still view its own stock and register its own sales, which are synchronised with the stock service once reconnected.
- **HQ client:** works only through the services, so it is online only and makes no offline sales.
 
```mermaid
flowchart TB
    CLIENT["Online shop<br/>(React, nginx)"] -->|"create and list orders"| ORDER["Order service<br/>(saga)"]
    CLIENT -->|"register, sign in"| CUSTOMER["Customer service"]
    CLIENT -->|catalogue| STOCK
    CUSTOMER --- CDB[("All customers")]
    TILL["Store till"] -->|local sale| ST1

    ORDER -->|"reserve / release (HTTP, transaction id)"| STOCK["Stock service"]
    ORDER -->|pay / refund| PAYMENT["Payment service"]
    STOCK --- SDB[("Overview of<br/>all stock")]

    STOCK -->|"query, reserve, release"| CMD{{"RabbitMQ<br/>store.commands"}}
    CMD --> HQ["Store service<br/>HQ"]
    CMD --> ST1["Store service<br/>ST-001"]
    CMD --> ST2["Store service<br/>ST-002"]

    HQ --- HDB[("HQ stock")]
    ST1 --- DB1[("ST-001 stock")]
    ST2 --- DB2[("ST-002 stock")]

    HQ & ST1 & ST2 -.->|stock changes| EV{{"RabbitMQ<br/>stock.events"}}
    EV -.-> STOCK
    HQ & ST1 & ST2 -.->|new customers| CEV{{"RabbitMQ<br/>customer.events"}}
    CEV -.-> CUSTOMER
```

### How stock works

- **Ownership.** Only a location writes its own stock. The stock service changes its overview only when a location publishes an event.
- **Local sales** use only the store's database, so they work without the broker and without the stock service. A sale is written in `sales`, `sale_items`, `payments` and `stock_movements`, in the transaction that changes the stock. HQ refuses local sales.
- **Synchronisation.** Each stock change is saved together with a row in `stock_movements`. A job sends the rows that have no `published_at`, and marks them after the broker confirms. Each event carries the current quantity and a version, so repeated or late events do no harm. A full snapshot is also sent at start, after a disconnection and every `STORE_SNAPSHOT_INTERVAL_MS`.
- **ReserveStock.** The stock service asks every location for its stock through the queue, and sends a reserve command to HQ or, if HQ doesn't have enough, to the store with the most stock. The location checks again and decides. Each product comes from one location, and an order is reserved completely or not at all. Online orders never use the safety stock.
- **Idempotency.** The transaction id is the saga id of the order. Repeating it gives the first answer.

### Customers and authentication

- **Accounts.** The customer service stores passwords with BCrypt. Registering or signing in returns a token (JWT, HS256) that lasts `JWT_MINUTES` (7 days by default). The shop keeps it in the browser, so the customer stays signed in after closing it, until the token expires or they sign out.
- **Orders belong to a customer.** Creating and reading orders requires `Authorization: Bearer <token>`. The order service checks the token by itself with the same `JWT_SECRET`, so orders work even if the customer service is down. The customer is saved in the order, and the order of another customer is answered with 404.
- **Prices.** The order service asks the stock service for names and prices, and ignores any price sent by the client. The price is the one at HQ plus `STORE_TAX_RATE_PCT`.
- **Customers of the stores.** A store registers customers in its own database, without connectivity, and sends them through `customer.events` when it can. Someone registered at a store can open an online account with the same e-mail and NIF.
- **Limitations.** E-mails aren't confirmed and there is no password recovery. Customers who register online aren't sent to the stores. A token can't be cancelled before it expires.

### Order saga

| State | Next |
|---|---|
| `START` | Reserve stock: `STOCK`, or `STOCK_FAIL` |
| `STOCK` | Pay: `PAYMENT`, or `PAYMENT_FAIL` |
| `PAYMENT` | `END` |
| `STOCK_FAIL` | Release the stock, then `ERROR` |
| `PAYMENT_FAIL` | Refund if it was paid, release the stock, then `ERROR` |

A timeout counts as a failure, and the step is undone because it may have been executed. If a compensation fails, the saga keeps its state and a job tries again. The same job undoes the sagas interrupted by a crash.

### Behaviour under failures

| Failure | Effect | Afterwards |
|---|---|---|
| Broker down | Stores keep selling. Online orders are refused. Stock queries show the last synchronised values | Movements are sent automatically |
| A store is offline | It isn't considered for online orders. Each reservation waits `STOCK_QUERY_TIMEOUT_MS` for it | Pending releases reach it when it returns |
| Stock service down | Stores keep selling. Online orders fail | Events wait in the queue |
| Customer service down | Nobody can register or sign in. Customers already signed in can order, and stores keep registering customers | New customers of the stores are sent automatically |
| Payment service doesn't answer | The order fails | Refund and release are retried until they succeed |
| Order service crashes during an order | The client gets no answer | The order is undone after `ORDER_SAGA_STALE_AFTER_MS` |

Limitations: if the payment service executes a payment only after its refund was refused, the payment stays. If a store's database is recreated while the stock service keeps its own, the stock service ignores the store until its versions pass the old ones.

## Running

```
cp .github/ci.env .env
docker compose up --build -d
```

The shop is at http://localhost:3000. All the configuration is in `.env`, which shouldn't be committed. Change the values copied from `ci.env`, which are only for tests. `JWT_SECRET` has to have at least 32 characters, and `docker compose` doesn't start without it or without `CUSTOMER_API_KEY`. RabbitMQ has a console at http://localhost:15672. If the databases were created before a change to `setup-master`, `docker compose down -v` deletes them so that they are created again.

To pay in the shop, use a test card: `5115-5134-5964-0280` (limit of 1500 €), `4003-9410-7938-2960` (500 €) or `5112-4872-3228-9994` (100 €, useful to see a payment refused).

To change the shop, leave the services running, stop its container and start it in development mode, with the default ports:

```
docker compose stop web
cd web
npm ci
npm run dev
```

### Data

`V1` and `V2` in `store/setup-master` are the retail model and its data, unchanged. `V3` adds what the service needs, and `init-store.sql` runs the three and keeps only the data of the location in `STORE_CODE`. Each store starts with its past sales, and with 100 units of each product minus what those sales took. The past movements are also sent to the stock service. `ST-003` is in the data but has no service in `docker-compose.yml`. A location that isn't in the data starts with `STORE_INITIAL_STOCK`, as headquarters does.

A local sale accepts two optional fields, `customerId` and `paymentMethod` (`CASH` by default):

```
{"saleId": "<uuid>", "customerId": 3, "paymentMethod": "CARD", "items": [{"sku": "P0001", "quantity": 2}]}
```

To test, import the files in `postman/` and run both collections with the `SIC local` environment: `stock-service` for the stock, and `online-sales` for customers and orders. If you changed the API keys in `.env`, change them in the environment as well.

`tests/scenarios.py` breaks the running system (broker stopped, services frozen or killed, concurrent sales) and checks that stock and payments end up correct. It needs Python 3.8 or later:

```
python tests/scenarios.py --list
python tests/scenarios.py
python tests/scenarios.py broker-down
```

The `Tests` workflow in GitHub Actions runs the JUnit tests, both Postman collections and these scenarios on each pull request and each push to `main`.

| Endpoint | |
|---|---|
| `GET /stock-service/inventory/product/{sku}?live=` | GetStockPorProduto |
| `GET /stock-service/inventory/store/{code}?live=` | GetStockPorLoja |
| `POST /stock-service/reservations` | ReserveStock |
| `GET` and `DELETE /stock-service/reservations/{transactionId}` | State and release of a reservation |
| `GET /stock-service/catalog`, `GET /stock-service/catalog/{sku}` | Products with price, VAT included, and availability |
| `POST /store-service/sale` | Local sale |
| `GET` and `POST /store-service/customers` | Customers of the store, and registration of a new one |
| `POST /customer-service/register`, `POST /customer-service/login` | New account and sign-in. Both answer with a token |
| `GET /customer-service/me` | The signed-in customer |
| `GET /customer-service/customers` | All customers, for HQ. Requires `X-API-KEY` |
| `POST /order-service/create`, `GET /order-service/{transactionId}` | Online order and its state. Require a token |
| `GET /order-service/orders` | Orders of the signed-in customer |

With `live=true` the locations are asked through the queue. Otherwise the answer is the last synchronised stock.

To add a store, copy `store2-db` and `store2` in `docker-compose.yml` and their `STORE2_*` variables in `.env` under a new name, with a new code and ports, and add the new volume. The stock service needs no change: the store registers itself.
 
## Data Model
 
```mermaid
erDiagram
    stores ||--o{ inventory : holds
    stores ||--o{ stock_movements : records
    stores |o--o{ prices : overrides
    stores ||--o{ sales : "sells at"
    stores |o--o{ customers : registers
    products ||--o{ inventory : "stocked as"
    products ||--o{ stock_movements : moves
    products ||--o{ prices : priced
    products ||--o{ sale_items : "sold as"
    customers |o--o{ sales : makes
    sales ||--|{ sale_items : contains
    sales ||--o{ payments : "paid by"
    sales |o--o{ stock_movements : causes
 
    stores {
        int store_id PK
        string location_type "HQ or STORE"
        string code UK
        string name
        string address
        string phone
        string timezone
        timestamp created_at
        timestamp updated_at
    }
    products {
        int product_id PK
        string sku UK
        string name
        string description
        boolean is_active
        timestamp created_at
        timestamp updated_at
    }
    prices {
        int price_id PK
        int product_id FK
        int store_id FK "null means global price"
        decimal price
        date effective
    }
    inventory {
        int product_id PK
        int store_id PK
        int qty_on_hand
        int safety_stock
        timestamp updated_at
    }
    stock_movements {
        uuid movement_id PK
        int product_id FK
        int store_id FK
        uuid ref_sale_id FK
        int qty_delta
        string reason
        timestamp created_at
    }
    customers {
        uuid customer_id PK
        int store_id FK "null if registered online"
        string name
        string nif
        string email
        string phone
        string address
        timestamp created_at
        timestamp updated_at
    }
    sales {
        uuid sale_id PK
        int store_id FK "HQ for online sales"
        uuid customer_id FK
        int sale_number
        string channel "STORE or ONLINE"
        string status
        string currency
        decimal total_gross
        decimal total_discount
        decimal total_tax
        decimal total_net
        timestamp sale_datetime
        timestamp created_at
        timestamp updated_at
    }
    sale_items {
        uuid sale_item_id PK
        uuid sale_id FK
        int product_id FK
        int quantity
        decimal unit_price
        decimal discount_amount
        decimal tax_rate_pct
        decimal line_total
        timestamp created_at
    }
    payments {
        uuid payment_id PK
        uuid sale_id FK
        decimal amount
        string method
        string status
        string provider_ref
        timestamp created_at
    }
```
 
### Data ownership and decomposition
 
Each service has its own database. References between services are by ID only, with no foreign keys across databases.
 
| Table | Owner | Copy in each store's local database |
|---|---|---|
| stores | Each location its own row (the stock service keeps a copy) | Own row |
| products | Stock service | All rows, read only |
| prices | Stock service | Global prices and own prices |
| inventory | Each location, including HQ (the stock service keeps a read-only copy) | Own rows |
| stock_movements | Each location (the stock service keeps a copy) | Own movements |
| reservation_requests | Stock service | None |
| reservations | Each location for the stock it holds. The stock service records where each one is | Own reservations |
| sagalog | Order service | None |
| customers | Each store for those it registers, and the customer service for those who register online. The customer service has all of them | The initial customers and its own |
| sales, sale_items (local) | Each store | Own sales |
| online orders | Order service (`sagalog`). They aren't written in `sales` | None |
| payments (online) | Payment service | None |
| payments (local) | Each store | Own payments |


## Tech Stack

- Java 8 and Spring Boot 2.3
- RabbitMQ
- PostgreSQL
- React and Vite, served by nginx
- Docker and Docker Compose
- Maven (multi-module project)
- Postman
