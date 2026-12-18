document.addEventListener('DOMContentLoaded', function () {
  if (!RestaurantAPI.requireAuth()) return;
  const linesRoot = document.querySelector('#cart-lines');
  const totalRoot = document.querySelector('#cart-total');
  const message = document.querySelector('#cart-message');
  let lines = [];

  function getCartImagePath(imageUrl) {
    const placeholder = '../images/food/placeholder.svg';
    if (typeof imageUrl !== 'string' || !imageUrl.trim()) return placeholder;

    const path = imageUrl.trim();
    if (/^(https?:\/\/|data:|\/|\.\.\/)/i.test(path)) return path;
    if (path.startsWith('./')) return '../' + path.slice(2);
    return '../' + path;
  }

  async function render() {
    try {
      lines = await RestaurantAPI.request('/cart');
      if (!lines.length) {
        linesRoot.innerHTML = '<p class="empty">Your cart is empty. <a href="menu.html">Explore the menu</a></p>';
        totalRoot.textContent = RestaurantAPI.money(0);
        document.querySelector('#checkout').disabled = true;
        return;
      }
      linesRoot.innerHTML = lines.map(line => `
        <div class="cart-line">
          <img src="${RestaurantAPI.escapeHtml(getCartImagePath(line.imageUrl))}" alt="" onerror="this.onerror=null;this.src='../images/food/placeholder.svg'">
          <div><strong>${RestaurantAPI.escapeHtml(line.name)}</strong><p class="muted">${RestaurantAPI.money(line.unitPrice)} each</p>
            <div class="quantity"><button type="button" data-quantity="${line.dishId}" data-value="${line.quantity - 1}" aria-label="Decrease quantity" ${line.quantity <= 1 ? 'disabled' : ''}>−</button>
            <span>${line.quantity}</span><button type="button" data-quantity="${line.dishId}" data-value="${line.quantity + 1}" aria-label="Increase quantity">+</button></div></div>
          <div><strong>${RestaurantAPI.money(line.lineTotal)}</strong><p><button class="secondary" type="button" data-remove="${line.dishId}">Remove</button></p></div>
        </div>`).join('');
      totalRoot.textContent = RestaurantAPI.money(lines.reduce((sum, line) => sum + Number(line.lineTotal), 0));
      document.querySelector('#checkout').disabled = false;
    } catch (error) { message.textContent = error.message; message.className = 'notice error'; }
  }

  linesRoot.addEventListener('click', async function (event) {
    const quantity = event.target.closest('[data-quantity]');
    const remove = event.target.closest('[data-remove]');
    try {
      if (quantity && Number(quantity.dataset.value) >= 1) {
        await RestaurantAPI.request('/cart/' + quantity.dataset.quantity + '?quantity=' + quantity.dataset.value, { method: 'PUT' });
        await render();
      } else if (remove) {
        await RestaurantAPI.request('/cart/' + remove.dataset.remove, { method: 'DELETE' });
        await render();
      }
    } catch (error) { RestaurantAPI.toast(error.message, true); }
  });

  document.querySelector('#checkout').addEventListener('click', async function () {
    const button = this;
    const method = document.querySelector('input[name="payment"]:checked').value;
    button.disabled = true;
    message.textContent = '';
    message.className = '';
    try {
      const order = await RestaurantAPI.request('/orders?cashOnDelivery=' + (method === 'cod'), { method: 'POST' });
      if (method === 'cod') {
        window.location.href = 'orders.html';
        return;
      }
      await RestaurantPayment.start(order);
      // The checkout window is open (or was closed again): let the customer retry.
      button.disabled = false;
    } catch (error) {
      message.textContent = error.message;
      message.className = 'notice error';
      button.disabled = false;
    }
  });
  render();
});
