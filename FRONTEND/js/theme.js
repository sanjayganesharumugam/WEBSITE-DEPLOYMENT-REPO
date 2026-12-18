/*
 * Shared UI behaviour for every page (no business logic lives here):
 *  - light / dark theme, remembered in localStorage, defaults to the OS setting
 *  - theme toggle button in the header
 *  - one consistent "Sign out" link for signed-in users
 *  - scroll-reveal animation for static blocks
 * Load this file in <head> (without defer) so the theme is applied before first paint.
 */
(function () {
  var KEY = 'restaurantTheme';
  var root = document.documentElement;

  function read() {
    try { return localStorage.getItem(KEY); } catch (e) { return null; }
  }
  function write(value) {
    try { localStorage.setItem(KEY, value); } catch (e) { /* storage unavailable */ }
  }
  function systemTheme() {
    return window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
  }
  function apply(theme) {
    root.setAttribute('data-theme', theme);
    var meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', theme === 'dark' ? '#021b14' : '#065f46');
    var button = document.querySelector('.theme-toggle');
    if (button) {
      button.setAttribute('aria-pressed', String(theme === 'dark'));
      button.setAttribute('aria-label', theme === 'dark' ? 'Switch to light theme' : 'Switch to dark theme');
    }
  }

  apply(read() || systemTheme());

  var SUN = '<svg class="i-sun" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/></svg>';
  var MOON = '<svg class="i-moon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/></svg>';

  function mountToggle() {
    var header = document.querySelector('.site-header');
    var nav = header && header.querySelector('.main-nav');
    if (!header || !nav || header.querySelector('.theme-toggle')) return;

    var end = document.createElement('div');
    end.className = 'header-end';
    header.insertBefore(end, nav);
    end.appendChild(nav);

    var button = document.createElement('button');
    button.type = 'button';
    button.className = 'theme-toggle';
    button.innerHTML = SUN + MOON;
    button.addEventListener('click', function () {
      var next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
      apply(next);
      write(next);
    });
    end.appendChild(button);
    apply(root.getAttribute('data-theme'));
  }

  function ensureSignOut() {
    var nav = document.querySelector('.main-nav');
    if (!nav || !window.RestaurantAPI || !RestaurantAPI.user()) return;
    if (nav.querySelector('[data-signout], #sign-out-link')) return;
    var link = document.createElement('a');
    link.href = '#';
    link.textContent = 'Sign out';
    link.setAttribute('data-signout', '');
    nav.appendChild(link);
  }

  function reveal() {
    if (!('IntersectionObserver' in window)) return;
    if (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    var targets = document.querySelectorAll(
      '.page-heading, .cart-items-panel, .order-summary, .experience-visual, .experience-copy, ' +
      '.chef-note-content, .menu-heading, .toolbar, .admin-section > form, .inventory-form'
    );
    var observer = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          entry.target.classList.add('in');
          observer.unobserve(entry.target);
        }
      });
    }, { threshold: 0.12 });
    targets.forEach(function (el) {
      el.classList.add('reveal');
      observer.observe(el);
    });
  }

  document.addEventListener('click', function (event) {
    var link = event.target.closest && event.target.closest('[data-signout]');
    if (!link) return;
    event.preventDefault();
    if (window.RestaurantAPI) RestaurantAPI.signOut();
  });

  document.addEventListener('DOMContentLoaded', function () {
    mountToggle();
    ensureSignOut();
    reveal();
  });
})();
