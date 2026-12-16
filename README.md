# SIC Sales: Service-Based Architecture

## Overview

SIC Sales is moving to a service-based architecture to support both physical stores and online sales. Each store can keep selling during a loss of connectivity, temporary inconsistencies are accepted, and stock is reconciled once the connection returns. All services are configured through environment variables, so they can be deployed in different environments.

## HQ Features

- Acts as a stock location, but makes no local sales
- Maintains an overview of stock at every location, through the stock service
- Maintains an overview of all registered customers
- Supports online sales, using only HQ stock and the stock and payment services

## Store Features

- Sells products held in local stock
- Keeps selling when other services are unreachable
- Processes local payments without the payment service
- Checks product availability through the stock service
- Reconciles stock after connectivity is restored

## Tech Stack

- Docker and Docker Compose
- Maven (multi-module project)
- Postman
