(function () {
  // Local development: the page is opened from a different port (Live Server, file://) than the
  // backend, so talk to localhost:8080 directly. Deployed behind one domain (Caddy): use the
  // same-origin "/api" path. Override anything by setting window.API_BASE_URL before this script.
  const isLocalDev = ['localhost', '127.0.0.1', ''].includes(window.location.hostname) && window.location.port !== '8080';
  const baseUrl = window.API_BASE_URL || (isLocalDev ? 'http://localhost:8080/api' : '/api');
  const tokenKey = 'restaurantToken';
  const userKey = 'restaurantUser';

  async function request(path, options) {
    const config = options || {};
    const headers = new Headers(config.headers || {});
    if (config.body && !(config.body instanceof FormData)) headers.set('Content-Type', 'application/json');
    const token = localStorage.getItem(tokenKey);
    if (token) headers.set('Authorization', 'Bearer ' + token);
    const response = await fetch(baseUrl + path, { ...config, headers });
    if (response.status === 204) return null;
    const contentType = response.headers.get('content-type') || '';
    const data = contentType.includes('application/json') ? await response.json() : await response.text();
    if (!response.ok) {
      if (response.status === 401 || response.status === 403) {
        localStorage.removeItem(tokenKey);
        localStorage.removeItem(userKey);
      }
      throw new Error(data && data.error ? data.error : 'Request failed (' + response.status + ')');
    }
    return data;
  }

  function saveSession(data) {
    localStorage.setItem(tokenKey, data.token);
    localStorage.setItem(userKey, JSON.stringify({
      email: data.email,
      fullName: data.fullName,
      role: data.role
    }));
  }

  function user() {
    try { return JSON.parse(localStorage.getItem(userKey) || 'null'); }
    catch { return null; }
  }

  function requireAuth() {
    if (!localStorage.getItem(tokenKey)) {
      window.location.href = 'login.html';
      return false;
    }
    return true;
  }

  function money(amount) {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).format(amount || 0);
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function (char) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char];
    });
  }

  function toast(message, error) {
    const element = document.createElement('div');
    element.className = error ? 'toast error' : 'toast';
    element.setAttribute('role', error ? 'alert' : 'status');
    element.textContent = message;
    document.body.appendChild(element);
    window.setTimeout(() => element.remove(), 3500);
  }

  window.RestaurantAPI = {
    request, saveSession, user, requireAuth, money, escapeHtml, toast,
    webSocketUrl: function () {
      const url = new URL(baseUrl, window.location.origin);
      url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:';
      url.pathname = '/ws';
      url.search = '';
      return url.toString();
    },
    signOut: function () { localStorage.removeItem(tokenKey); localStorage.removeItem(userKey); window.location.href = 'login.html'; }
  };
})();
