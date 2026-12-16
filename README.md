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
flowchart LR
    HQ[HQ client]
    CLI[Store CLI] --- DB[(Local stock and sales)]

    subgraph Services
        ORDER[Order service]
        PAYMENT[Payment service]
        STOCK[Stock service]
    end

    HQ --> ORDER
    HQ --> STOCK
    CLI -. when online .-> ORDER
    CLI -. when online .-> STOCK
    ORDER --> PAYMENT
    ORDER --> STOCK
```

## Tech Stack

- Docker and Docker Compose
- Maven (multi-module project)
- Postman
