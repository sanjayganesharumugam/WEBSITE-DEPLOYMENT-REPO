// Where the backend API lives.
//  - Leave empty when the frontend and backend share one domain (Docker + Caddy, or local dev).
//  - For split hosting (frontend on Vercel, backend on Render) put the full backend URL ending in /api,
//    for example:  window.API_BASE_URL = 'https://restaurant-elegance-api.onrender.com/api';
window.API_BASE_URL = 'https://restaurant-elegance-api.onrender.com/api';
