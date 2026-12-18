# Restaurant Elegance

Restaurant Elegance is a small online ordering MVP with a Spring Boot REST API, Oracle persistence, JWT authentication, and a static HTML/CSS/JavaScript client.

## Features

- Customer registration and login with signed JWT bearer tokens.
- Browse the menu, maintain a cart, and place delivery orders.
- Cash on delivery or Razorpay checkout.
- Order status updates delivered to tracking pages over WebSocket/STOMP.
- Admin-only menu, order, inventory, and analytics endpoints.
- Feedback after an order is delivered.

## Project layout

- `BACKEND/` — Java 21 and Spring Boot 3.3 API.
- `FRONTEND/` — static client; serve it over HTTP rather than opening pages as `file://`.
- `DATABASE/` — Oracle DDL, indexes, seed data, and example analytics.
- `DOCUMENTATION/` — setup and API reference.

See [PROJECT_SETUP.md](./PROJECT_SETUP.md) to start the application and [DATABASE_SETUP.md](./DATABASE_SETUP.md) to prepare Oracle.

## Configuration and security

Set database, JWT, and payment secrets as environment variables. Do not commit credentials. The example database password and JWT secret in local properties are development placeholders only; replace them before running or deploying the service. Razorpay values shipped in the project are placeholders; online checkout works only after real test/live keys are configured.

This is a starter MVP, not a production deployment recipe: configure HTTPS, a restricted CORS origin, production secrets, operational monitoring, and payment webhook reconciliation before launch.
