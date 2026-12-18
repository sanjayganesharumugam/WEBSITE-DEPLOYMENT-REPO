# REST API

Base URL: `http://localhost:8080/api`. Protected routes require `Authorization: Bearer <token>`. JSON is used for request and response bodies.

## Authentication

| Method | Path | Access | Body |
|---|---|---|---|
| POST | `/auth/register` | Public | `{ "fullName": "Asha", "email": "asha@example.com", "password": "password123" }` |
| POST | `/auth/login` | Public | `{ "email": "asha@example.com", "password": "password123" }` |

Authentication responses contain `token`, `email`, `fullName`, and `role`.

## Customer

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/menu?category=Mains` | Public | Lists available dishes; category is optional. |
| GET | `/menu/{id}` | Public | Retrieves one dish. |
| GET | `/cart` | Customer | Gets the signed-in user's cart. |
| POST | `/cart` | Customer | `{ "dishId": 1, "quantity": 2 }` |
| PUT | `/cart/{dishId}?quantity=2` | Customer | Sets quantity. |
| DELETE | `/cart/{dishId}` | Customer | Removes a dish. |
| GET | `/orders` | Customer | Lists the signed-in user's orders. |
| POST | `/orders?cashOnDelivery=true` | Customer | Places the current cart as COD. Omit/false for online payment. |
| POST | `/payments/razorpay/order/{orderId}` | Customer | Creates a Razorpay order for that customer's pending order. |
| POST | `/payments/razorpay/verify` | Customer | `{ "orderId": 1, "razorpayPaymentId": "...", "razorpayOrderId": "...", "razorpaySignature": "..." }` |
| POST | `/feedback` | Customer | `{ "orderId": 1, "rating": 5, "comments": "Excellent" }`; delivered orders only. |

## Admin

Admin paths require a user whose `APP_USER.ROLE` is `ADMIN`.

| Method | Path | Notes |
|---|---|---|
| POST/PUT/DELETE | `/menu` and `/menu/{id}` | Create, update, and remove dishes. |
| GET | `/menu/admin` | Lists all dishes, including hidden dishes, for menu management. |
| GET | `/admin/orders` | Lists all orders. |
| PATCH | `/admin/orders/{id}/status` | `{ "status": "PREPARING" }`. Valid statuses are `PLACED`, `CONFIRMED`, `PREPARING`, `OUT_FOR_DELIVERY`, `DELIVERED`, `CANCELLED`. |
| GET/POST | `/inventory` | List or add inventory. |
| PUT/DELETE | `/inventory/{id}` | Update or remove an inventory item. |
| GET | `/analytics` | Order totals, revenue, statuses, and low-stock inventory. |

## Order status WebSocket

Connect STOMP to `ws://localhost:8080/ws` and subscribe to `/topic/orders/{orderId}`. Admin status changes are published to that destination. Authorization of WebSocket subscriptions should be strengthened before production use.

Errors use a JSON object with `timestamp`, `status`, and `error`.
