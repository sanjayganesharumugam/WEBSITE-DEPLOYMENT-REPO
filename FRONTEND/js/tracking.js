document.addEventListener('DOMContentLoaded', async function () {
  if (!RestaurantAPI.requireAuth()) return;
  const orderId = new URLSearchParams(location.search).get('id');
  const root = document.querySelector('#tracking-content');
  if (!orderId) { root.innerHTML = '<p class="notice error">Select an order to track.</p>'; return; }
  const stages = ['PLACED', 'CONFIRMED', 'PREPARING', 'OUT_FOR_DELIVERY', 'DELIVERED'];

  function render(order) {
    const position = stages.indexOf(order.status);
    root.innerHTML = `<p>Order <strong>#${order.id}</strong> · <span class="status ${order.status}">${RestaurantAPI.escapeHtml(order.status.replaceAll('_', ' '))}</span></p>
      ${order.status === 'CANCELLED' ? '<p class="notice error">This order was cancelled.</p>' : ''}
      <div class="tracking-steps">${stages.map((stage, index) => '<div class="tracking-step ' +
        (order.status === 'CANCELLED' ? 'cancelled' : index < position ? 'done' : index === position ? 'current' : '') +
        '">' + stage.replaceAll('_', ' ') + '</div>').join('')}</div>
      <p class="muted">Updates refresh automatically when connected; this page also checks periodically.</p>`;
  }

  async function refresh() {
    const orders = await RestaurantAPI.request('/orders');
    const order = orders.find(item => String(item.id) === String(orderId));
    if (!order) throw new Error('Order not found.');
    render(order);
  }
  try { await refresh(); }
  catch (error) { root.innerHTML = '<p class="notice error">' + RestaurantAPI.escapeHtml(error.message) + '</p>'; return; }
  window.setInterval(() => refresh().catch(error => RestaurantAPI.toast(error.message, true)), 15000);

  if (window.StompJs) {
    const client = new StompJs.Client({
      brokerURL: RestaurantAPI.webSocketUrl(),
      reconnectDelay: 5000,
      onConnect: () => client.subscribe('/topic/orders/' + orderId, message => render(JSON.parse(message.body)))
    });
    client.activate();
    window.addEventListener('beforeunload', () => client.deactivate());
  }
});
