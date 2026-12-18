document.addEventListener('DOMContentLoaded', async function () {
  if (!RestaurantAPI.requireAuth()) return;
  const currentUser = RestaurantAPI.user();
  if (!currentUser || currentUser.role !== 'ADMIN') { location.href = 'menu.html'; return; }
  const root = document.querySelector('#analytics-content');
  try {
    const data = await RestaurantAPI.request('/analytics');
    root.innerHTML = `<div class="grid metric-grid">
      <div class="metric">Total orders<strong>${data.orderCount}</strong></div>
      <div class="metric">Gross revenue<strong>${RestaurantAPI.money(data.revenue)}</strong></div>
      <div class="metric">Low-stock items<strong>${data.lowStockCount}</strong></div></div>
      <section class="panel"><h2>Orders by status</h2><div class="table-wrap"><table><thead><tr><th>Status</th><th>Count</th></tr></thead>
      <tbody>${Object.entries(data.ordersByStatus).map(([status, count]) => '<tr><td>' + RestaurantAPI.escapeHtml(status.replaceAll('_', ' ')) + '</td><td>' + count + '</td></tr>').join('')}</tbody></table></div></section>
      <section class="panel"><h2>Low-stock inventory</h2>${data.lowStockItems.length ? '<ul>' +
        data.lowStockItems.map(item => '<li>' + RestaurantAPI.escapeHtml(item.name) + ': ' + RestaurantAPI.escapeHtml(item.quantity) + ' ' + RestaurantAPI.escapeHtml(item.unit) + '</li>').join('') +
        '</ul>' : '<p class="muted">No low-stock items.</p>'}</section>`;
  } catch (error) { root.innerHTML = '<p class="notice error">' + RestaurantAPI.escapeHtml(error.message) + '</p>'; }
});
