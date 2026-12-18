# Free deployment (no credit card): Vercel + Render + Neon

| Part | Service | Cost |
|---|---|---|
| Database (PostgreSQL) | Neon | free |
| Backend (Spring Boot) | Render, Docker web service | free (sleeps after ~15 min idle; first request then takes 30-60 s) |
| Frontend (HTML/CSS/JS) | Vercel | free |

The default setup still uses Oracle. This guide switches on the `postgres` profile with one environment variable.
Sign in to all three services with your GitHub account.

## 0. Test it locally first (recommended)
1. Create a local PostgreSQL database, run `DATABASE/postgres/01_schema.sql` then `02_seed_menu_and_inventory.sql`.
2. Start the backend with these environment variables (VS Code launch config or terminal):
   `SPRING_PROFILES_ACTIVE=postgres`, `PG_JDBC_URL=jdbc:postgresql://localhost:5432/restaurant`, `PG_USER=...`, `PG_PASSWORD=...`
3. Open the site, register, add to cart, place an order. Then go on.

## 1. Database on Neon
1. neon.tech > sign in with GitHub > Create project (any name, nearest region).
2. On the dashboard click **Connect**. Note the host (`ep-....neon.tech`), database name (`neondb`), user and password.
3. Open **SQL Editor**, paste all of `DATABASE/postgres/01_schema.sql` and click Run. Then paste and run `02_seed_menu_and_inventory.sql`.
4. Your JDBC URL is `jdbc:postgresql://<HOST>/<DBNAME>?sslmode=require`

## 2. Backend on Render
1. render.com > New > **Web Service** > connect your GitHub repo.
2. Settings: Language **Docker**, Root Directory `BACKEND`, Instance type **Free**.
3. Environment variables:
   | Name | Value |
   |---|---|
   | SPRING_PROFILES_ACTIVE | postgres |
   | PG_JDBC_URL | the JDBC URL from step 1 |
   | PG_USER / PG_PASSWORD | from Neon |
   | JWT_SECRET | a long random string (32+ characters) |
   | RAZORPAY_KEY_ID / RAZORPAY_KEY_SECRET | your Razorpay **test** keys |
   | RAZORPAY_WEBHOOK_SECRET | any secret you also enter in the Razorpay webhook |
4. Deploy. The first build takes about 5-8 minutes. When it is live, open `https://<your-service>.onrender.com/api/menu`: you should see the dishes as JSON.

## 3. Frontend on Vercel
1. In your repo edit `FRONTEND/js/config.js`:
   `window.API_BASE_URL = 'https://<your-service>.onrender.com/api';`
   Commit and push.
2. vercel.com > Add New > Project > import the repo. Set **Root Directory** to `FRONTEND`, Framework Preset **Other**, no build command. Deploy.
3. Open the Vercel link. The menu should load (the first load may be slow while Render wakes up).

## 4. Finish
- Register on the live site, then in the Neon SQL Editor run
  `UPDATE app_user SET role = 'ADMIN' WHERE email = lower('your@email.com');`
  and log in again.
- Razorpay (test mode) > Webhooks: `https://<your-service>.onrender.com/api/payments/razorpay/webhook`, same secret as `RAZORPAY_WEBHOOK_SECRET`.

## Good to know
- Render free sleeps when idle. Open the site a minute before showing it to someone.
- Free tiers can change; check each provider's current limits.
- Going back to Oracle: remove `SPRING_PROFILES_ACTIVE`. Nothing else in the project changed.
