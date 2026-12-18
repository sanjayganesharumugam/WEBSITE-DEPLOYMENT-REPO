document.addEventListener('DOMContentLoaded', async function () {
  if (!RestaurantAPI.requireAuth()) return;
  const root = document.querySelector('#orders-list');
  try {
    const orders = await RestaurantAPI.request('/orders');
    if (!orders.length) { root.innerHTML = '<p class="empty">No orders yet. <a href="menu.html">Browse the menu</a></p>'; return; }
    root.innerHTML = orders.map(order => `
      <article class="panel order-card">
        <div class="row"><div><strong>Order #${order.id}</strong><p class="muted">${new Date(order.createdAt).toLocaleString()}</p></div>
          <span class="status ${order.status}">${RestaurantAPI.escapeHtml(order.status.replaceAll('_', ' '))}</span></div>
        <ul>${order.items.map(item => '<li>' + RestaurantAPI.escapeHtml(item.dishName) + ' × ' + item.quantity + '</li>').join('')}</ul>
        <div class="row"><span class="muted">Payment: ${RestaurantAPI.escapeHtml(order.paymentStatus)}</span><strong>${RestaurantAPI.money(order.total)}</strong></div>
        <div class="order-actions"><a class="button secondary" href="order-tracking.html?id=${order.id}">Track order</a>
          ${order.paymentStatus === 'PENDING' ? '<button type="button" class="pay-order" data-order="' + order.id + '" data-total="' + order.total + '">Pay online</button>' : ''}
          ${order.status === 'DELIVERED' ? '<a class="button secondary" href="feedback.html?orderId=' + order.id + '">Leave feedback</a>' : ''}</div>
      </article>`).join('');
    root.addEventListener('click', async function (event) {
      const button = event.target.closest('[data-order]');
      if (!button) return;
      button.disabled = true;
      try {
        await RestaurantPayment.start({ id: Number(button.dataset.order), total: Number(button.dataset.total) });
      } catch (error) {
        RestaurantAPI.toast(error.message, true);
        button.disabled = false;
      }
    });
  } catch (error) { root.innerHTML = '<p class="notice error">' + RestaurantAPI.escapeHtml(error.message) + '</p>'; }
});
