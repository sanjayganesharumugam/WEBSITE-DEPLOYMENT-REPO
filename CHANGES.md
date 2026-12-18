# UI redesign + error fixes

## Theme
Emerald / white / tangerine, light and dark. Toggle in the header (remembers the choice, defaults to the OS setting).
Colours live in `FRONTEND/css/style.css` (`:root` = light, `:root[data-theme="dark"]` = dark).

## Errors fixed
1. `css/inventory.css`: invalid `minmax(1.2fr, 1.5fr)` made the whole grid rule ignored (form fields stacked) -> `minmax(0, 1.5fr)`.
2. Paneer Tikka image: seed data points to `images/food/paneer-tikka.jpg` which did not exist -> file added (copy of the existing photo).
3. `cart.js`: "Place order" stayed disabled after closing the online-payment window (cart is kept until payment) -> re-enabled.
4. `cart.js`: "-" at quantity 1 did nothing silently -> disabled at 1; image `onerror` could loop -> guarded.
5. Sign out missing on Inventory, Analytics, Cart, Orders, Dish and Tracking pages; inline `onclick` removed -> one shared `data-signout` handler (`js/theme.js`).
6. `order-tracking.html` did not load `responsive.css`.
7. Admin orders were shown in database order -> newest first.
8. Error toasts used a hard-coded colour -> themed `.toast.error`.
9. Docs said JDK 25 but `pom.xml` targets Java 21 -> docs corrected.

## Placeholder payment values (replace with real Razorpay TEST keys)
- `BACKEND/src/main/resources/application.properties`: `rzp_test_PLACEHOLDER_KEY_ID`, `PLACEHOLDER_KEY_SECRET`, `PLACEHOLDER_WEBHOOK_SECRET`
- `.env.example` (new): same three values
- `DOCUMENTATION/PROJECT_SETUP.md` and `README.md`: placeholder env vars + note
- `FRONTEND/pages/cart.html`: "Test mode" box with sample UPI `success@razorpay` and sample card `4111 1111 1111 1111`
- `FRONTEND/js/payment.js`: checkout brand colour only (no payment data); name/email prefilled from the signed-in user
