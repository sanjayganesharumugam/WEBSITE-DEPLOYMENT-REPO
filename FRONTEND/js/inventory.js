document.addEventListener('DOMContentLoaded', async function () {
  if (!RestaurantAPI.requireAuth()) return;
  const currentUser = RestaurantAPI.user();
  if (!currentUser || currentUser.role !== 'ADMIN') { location.href = 'menu.html'; return; }
  const table = document.querySelector('#inventory-list');
  const form = document.querySelector('#inventory-form');
  let items = [];

  async function load() {
    items = await RestaurantAPI.request('/inventory');
    table.innerHTML = items.map(item => `<tr><td>${RestaurantAPI.escapeHtml(item.name)}</td>
      <td><input data-quantity="${item.id}" type="number" min="0" step="0.001" value="${RestaurantAPI.escapeHtml(item.quantity)}" aria-label="Quantity for ${RestaurantAPI.escapeHtml(item.name)}"> ${RestaurantAPI.escapeHtml(item.unit)}</td>
      <td><input data-threshold="${item.id}" type="number" min="0" step="1" value="${item.lowStockThreshold}" aria-label="Low stock threshold for ${RestaurantAPI.escapeHtml(item.name)}"></td>
      <td class="${Number(item.quantity) <= item.lowStockThreshold ? 'low-stock' : ''}">
        ${Number(item.quantity) <= item.lowStockThreshold ? 'Reorder' : 'OK'}</td>
      <td><button type="button" data-save="${item.id}">Save</button>
      <button class="danger" type="button" data-delete="${item.id}">Delete</button></td></tr>`).join('');
  }
  try { await load(); }
  catch (error) { table.innerHTML = '<tr><td colspan="5">' + RestaurantAPI.escapeHtml(error.message) + '</td></tr>'; }

  form.addEventListener('submit', async function (event) {
    event.preventDefault();
    try {
      const data = Object.fromEntries(new FormData(form).entries());
      data.quantity = Number(data.quantity);
      data.lowStockThreshold = Number(data.lowStockThreshold);
      await RestaurantAPI.request('/inventory', { method: 'POST', body: JSON.stringify(data) });
      form.reset();
      await load();
      RestaurantAPI.toast('Inventory item saved');
    } catch (error) { RestaurantAPI.toast(error.message, true); }
  });
  table.addEventListener('click', async function (event) {
    const save = event.target.closest('[data-save]');
    const button = event.target.closest('[data-delete]');
    if (save) {
      const item = items.find(entry => String(entry.id) === save.dataset.save);
      const row = save.closest('tr');
      if (!item || !row) return;
      try {
        await RestaurantAPI.request('/inventory/' + item.id, {
          method: 'PUT',
          body: JSON.stringify({
            name: item.name, unit: item.unit,
            quantity: Number(row.querySelector('[data-quantity]').value),
            lowStockThreshold: Number(row.querySelector('[data-threshold]').value)
          })
        });
        await load();
        RestaurantAPI.toast('Inventory updated');
      } catch (error) { RestaurantAPI.toast(error.message, true); }
      return;
    }
    if (!button || !confirm('Remove this inventory item?')) return;
    try {
      await RestaurantAPI.request('/inventory/' + button.dataset.delete, { method: 'DELETE' });
      await load();
    } catch (error) { RestaurantAPI.toast(error.message, true); }
  });
});
