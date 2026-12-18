
document.addEventListener('DOMContentLoaded', async function () {

  if (!RestaurantAPI.requireAuth()) return;

  const currentUser = RestaurantAPI.user();

  if (!currentUser || currentUser.role !== 'ADMIN') {
    location.href = 'menu.html';
    return;
  }

  const ordersRoot = document.querySelector('#admin-orders');

  // Allowed order status transitions
  const allowedTransitions = {
    PLACED: ['CONFIRMED', 'CANCELLED'],
    CONFIRMED: ['PREPARING', 'CANCELLED'],
    PREPARING: ['OUT_FOR_DELIVERY', 'CANCELLED'],
    OUT_FOR_DELIVERY: ['DELIVERED', 'CANCELLED'],
    DELIVERED: [],
    CANCELLED: []
  };

  function formatStatus(status) {
    return status.replaceAll('_', ' ');
  }

  function renderStatusSelect(order) {

    const nextStatuses = allowedTransitions[order.status] || [];

    const options = [order.status, ...nextStatuses];

    return `
      <label>
        Update status
        <select
          data-status="${order.id}"
          ${nextStatuses.length === 0 ? 'disabled' : ''}
        >
          ${options.map(status => `
            <option
              value="${status}"
              ${status === order.status ? 'selected' : ''}
            >
              ${formatStatus(status)}
            </option>
          `).join('')}
        </select>
      </label>
    `;
  }

  // Load all customer orders
  let orders = [];

  async function loadOrders() {

    orders = await RestaurantAPI.request('/admin/orders');
    orders.sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt));

    if (!orders.length) {
      ordersRoot.innerHTML =
        '<p class="empty">There are no orders yet.</p>';
      return;
    }

    ordersRoot.innerHTML = orders.map(order => `
      <article class="panel order-card">

        <div class="row">
          <strong>Order #${order.id}</strong>
          <span>${RestaurantAPI.money(order.total)}</span>
        </div>

        <p class="muted">
          ${new Date(order.createdAt).toLocaleString()}
          · ${RestaurantAPI.escapeHtml(order.paymentStatus)}
        </p>

        <ul>
          ${order.items.map(item => `
            <li>
              ${RestaurantAPI.escapeHtml(item.dishName)}
              × ${item.quantity}
            </li>
          `).join('')}
        </ul>

        ${renderStatusSelect(order)}

      </article>
    `).join('');
  }

  try {
    await loadOrders();
  } catch (error) {
    ordersRoot.innerHTML =
      '<p class="notice error">' +
      RestaurantAPI.escapeHtml(error.message) +
      '</p>';
  }

  // Update order status
  ordersRoot.addEventListener('change', async function (event) {

    const select = event.target.closest('[data-status]');

    if (!select) return;

    const orderId = select.dataset.status;

    const order = orders.find(
      item => String(item.id) === String(orderId)
    );

    if (!order) return;

    const previousStatus = order.status;
    const newStatus = select.value;

    const allowedStatuses =
      allowedTransitions[previousStatus] || [];

    if (!allowedStatuses.includes(newStatus)) {
      RestaurantAPI.toast('Invalid order status transition', true);
      select.value = previousStatus;
      return;
    }

    select.disabled = true;

    try {

      const updatedOrder = await RestaurantAPI.request(
        '/admin/orders/' + orderId + '/status',
        {
          method: 'PATCH',
          body: JSON.stringify({
            status: newStatus
          })
        }
      );

      // Update the local order information
      const index = orders.findIndex(
        item => String(item.id) === String(orderId)
      );

      if (index !== -1) {
        orders[index] = updatedOrder;
      }

      // Refresh the order card with the new available statuses
      await loadOrders();

      RestaurantAPI.toast('Order status updated successfully');

    } catch (error) {

      RestaurantAPI.toast(error.message, true);

      await loadOrders();
    }
  });

  // Menu management
  const form = document.querySelector('#menu-form');
  const menuRoot = document.querySelector('#admin-menu');

  let dishes = [];

  async function loadMenu() {

    dishes = await RestaurantAPI.request('/menu/admin');

    if (!dishes.length) {
      menuRoot.innerHTML =
        '<tr><td colspan="5">No dishes added.</td></tr>';
      return;
    }

    menuRoot.innerHTML = dishes.map(dish => `
      <tr>
        <td>${RestaurantAPI.escapeHtml(dish.name)}</td>

        <td>${RestaurantAPI.escapeHtml(dish.category)}</td>

        <td>${RestaurantAPI.money(dish.price)}</td>

        <td>${dish.available ? 'Available' : 'Hidden'}</td>

        <td>
          <button
            class="secondary"
            type="button"
            data-edit="${dish.id}"
          >
            Edit
          </button>

          <button
            class="danger"
            type="button"
            data-delete="${dish.id}"
          >
            Delete
          </button>
        </td>
      </tr>
    `).join('');
  }

  try {
    await loadMenu();
  } catch (error) {
    menuRoot.innerHTML =
      '<tr><td colspan="5">' +
      RestaurantAPI.escapeHtml(error.message) +
      '</td></tr>';
  }

  // Add or update a dish
  form.addEventListener('submit', async function (event) {

    event.preventDefault();

    const id = form.elements.id.value;

    const data = Object.fromEntries(
      new FormData(form).entries()
    );

    data.price = Number(data.price);
    data.available = form.elements.available.checked;

    delete data.id;

    try {

      await RestaurantAPI.request(
        '/menu' + (id ? '/' + id : ''),
        {
          method: id ? 'PUT' : 'POST',
          body: JSON.stringify(data)
        }
      );

      form.reset();

      form.elements.available.checked = true;

      await loadMenu();

      RestaurantAPI.toast(
        id ? 'Dish updated' : 'Dish added'
      );

    } catch (error) {

      RestaurantAPI.toast(error.message, true);
    }
  });

  // Cancel dish editing
  document.querySelector('#cancel-edit')
    .addEventListener('click', function () {

      form.reset();

      form.elements.id.value = '';

      form.elements.available.checked = true;
    });

  // Edit or delete dishes
  menuRoot.addEventListener('click', async function (event) {

    const edit = event.target.closest('[data-edit]');
    const remove = event.target.closest('[data-delete]');

    if (edit) {

      const dish = dishes.find(
        item => String(item.id) === edit.dataset.edit
      );

      if (!dish) return;

      form.elements.id.value = dish.id;
      form.elements.name.value = dish.name;
      form.elements.category.value = dish.category;
      form.elements.description.value = dish.description || '';
      form.elements.price.value = dish.price;
      form.elements.imageUrl.value = dish.imageUrl || '';
      form.elements.available.checked = dish.available;

      form.scrollIntoView({
        behavior: 'smooth',
        block: 'center'
      });

    } else if (
      remove &&
      confirm(
        'Delete this dish? Existing orders retain their saved item details.'
      )
    ) {

      try {

        await RestaurantAPI.request(
          '/menu/' + remove.dataset.delete,
          {
            method: 'DELETE'
          }
        );

        await loadMenu();

        RestaurantAPI.toast('Dish deleted');

      } catch (error) {

        RestaurantAPI.toast(error.message, true);
      }
    }
  });

});
