# Local setup

## Prerequisites

- JDK 21 or newer (the build targets Java 21)
- Maven 3.9+
- Oracle Database 19c+ with the schema from [DATABASE_SETUP.md](./DATABASE_SETUP.md)
- Node is not required; the frontend is plain static HTML/CSS/JavaScript.

## Start the backend

In PowerShell:

```powershell
$env:ORACLE_JDBC_URL = "jdbc:oracle:thin:@localhost:1521/FREEPDB1"
$env:ORACLE_DB_USERNAME = "restaurant"
$env:ORACLE_DB_PASSWORD = "your-local-db-password"
$env:JWT_SECRET = "replace-with-a-random-secret-at-least-32-bytes"
$env:RAZORPAY_KEY_ID = "rzp_test_PLACEHOLDER_KEY_ID"  # placeholder - use your Razorpay TEST key id
$env:RAZORPAY_KEY_SECRET = "PLACEHOLDER_KEY_SECRET"  # placeholder - use your Razorpay TEST key secret
Set-Location .\BACKEND
mvn spring-boot:run
```

The Razorpay values above (and the defaults in `application.properties`) are **placeholders**. Menu, cart, cash-on-delivery orders and tracking work without real keys; online checkout needs real Razorpay *test* keys. With Razorpay test keys, pay using sample UPI `success@razorpay` or sample card `4111 1111 1111 1111` (any future expiry, any CVV). See `.env.example` in the project root.

## Serve the frontend

If the backend is not at `http://localhost:8080/api`, set `window.API_BASE_URL` before loading `api.js` (or change its fallback URL). From the workspace root, serve the `FRONTEND` directory using any static HTTP server, for example:

```powershell
python -m http.server 5500 --directory FRONTEND
```

Open `http://localhost:5500/pages/menu.html`. Register a customer first; then use `DATABASE/04_admin_user.sql` to grant admin permissions. Never run with development placeholder secrets in a shared or production environment.
