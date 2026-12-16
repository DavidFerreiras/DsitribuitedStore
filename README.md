# SIC Sales: Service-Based Architecture

## Overview

SIC Sales is moving to a service-based architecture to support both physical stores and online sales. Each store can keep selling during a loss of connectivity, temporary inconsistencies are accepted, and stock is reconciled once the connection returns. All services are configured through environment variables, so they can be deployed in different environments.

## HQ Features

- Acts as a stock location, but makes no local sales
- Supports online sales, using only HQ stock and the stock and payment services
- Maintains an overview of stock at every location, through the stock service
- Maintains an overview of all registered customers

## Store Features

- Sells products held in local stock
- Keeps selling when other services are unreachable
- Processes local payments without the payment service
- Checks product availability through the stock service
- Reconciles stock after connectivity is restored

## Architecture
 
The backend is made of three microservices:
 
| Service | Responsibility |
|---|---|
| Order service | Handles orders, using the stock and payment services |
| Payment service | Processes online payments |
| Stock service | Keeps the stock of every location and answers availability queries |
 
There are two kinds of client:
 
- **Store CLI:** each store runs its own command-line program. Online, it interacts with the services. Offline, it can still view its own stock and register its own sales, which are synchronised with the stock service once reconnected.
- **HQ client:** works only through the services, so it is online only and makes no offline sales.
 
```mermaid
flowchart TB
    HQ["HQ client<br/>(online only)"]
    CLI["Store CLI<br/>(online and offline)"]
    LOCAL[("Local database<br/>store stock and sales")]
 
    subgraph Backend["Microservices"]
        ORDER["Order service"]
        PAYMENT["Payment service"]
        STOCK["Stock service"]
        SDB[("Stock database<br/>HQ own stock and<br/>overview of store stock")]
    end
 
    HQ -->|online sales| ORDER
    HQ -->|manage HQ stock, view all stock| STOCK
    CLI <-->|works offline| LOCAL
    CLI -.->|orders, when online| ORDER
    CLI -.->|queries and sync, when online| STOCK
    ORDER -->|online payments| PAYMENT
    ORDER -->|reserve stock| STOCK
    STOCK --- SDB
```
 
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
| stores | Stock service | Own row |
| products | Stock service | All rows, read only |
| prices | Stock service | Global prices and own prices |
| inventory | Stock service (all locations, including HQ) | Own rows, authoritative for local sales |
| stock_movements | Stock service (synchronised) | Own movements, created locally |
| customers | Order service | Own customers |
| sales, sale_items | Order service | Own sales |
| payments (online) | Payment service | None |
| payments (local) | Order service (synchronised copy) | Own payments, created locally |


## Tech Stack

- Docker and Docker Compose
- Maven (multi-module project)
- Postman
