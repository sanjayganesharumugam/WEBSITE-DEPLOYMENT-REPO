document.addEventListener('DOMContentLoaded', function () {
  const form = document.querySelector('[data-auth-form]');
  if (!form) return;
  form.addEventListener('submit', async function (event) {
    event.preventDefault();
    const output = document.querySelector('#form-message');
    const button = form.querySelector('button[type="submit"]');
    output.textContent = '';
    button.disabled = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      const endpoint = form.dataset.authForm === 'register' ? '/auth/register' : '/auth/login';
      const session = await RestaurantAPI.request(endpoint, { method: 'POST', body: JSON.stringify(values) });
      RestaurantAPI.saveSession(session);
      window.location.href = session.role === 'ADMIN' ? 'admin.html' : 'menu.html';
    } catch (error) {
      output.textContent = error.message;
      output.className = 'notice error';
    } finally {
      button.disabled = false;
    }
  });
});
