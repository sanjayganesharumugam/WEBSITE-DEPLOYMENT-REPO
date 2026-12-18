
document.addEventListener('DOMContentLoaded', async function () {
  const root = document.querySelector('#dish-detail');
  if (!root) return;

  const id = new URLSearchParams(location.search).get('id');

  if (!id) {
    root.innerHTML = '<p class="notice error">Dish not found.</p>';
    return;
  }

  // Convert the database image path into a path
  // that works from inside the pages folder.
  function getDishImagePath(imageUrl) {
    if (!imageUrl) return '../images/food/placeholder.svg';

    if (/^(https?:|data:|\/)/i.test(imageUrl)) {
      return imageUrl;
    }

    return '../' + imageUrl.replace(/^\.?\//, '');
  }

  try {
    const dish = await RestaurantAPI.request('/menu/' + encodeURIComponent(id));

    const imagePath = getDishImagePath(dish.imageUrl);

    root.innerHTML = `
      <article class="dish-detail panel">
        <img
          src="${RestaurantAPI.escapeHtml(imagePath)}"
          alt="${RestaurantAPI.escapeHtml(dish.name)}"
          onerror="this.onerror=null; this.src='../images/food/placeholder.svg'"
        >
        <div>
          <p class="muted">${RestaurantAPI.escapeHtml(dish.category)}</p>
          <h1>${RestaurantAPI.escapeHtml(dish.name)}</h1>
          <p>${RestaurantAPI.escapeHtml(dish.description || '')}</p>
          <p class="price">${RestaurantAPI.money(dish.price)}</p>
          <button id="add-dish" type="button">Add to cart</button>
        </div>
      </article>`;

    document.querySelector('#add-dish').addEventListener('click', async function () {
      if (!RestaurantAPI.requireAuth()) return;

      try {
        await RestaurantAPI.request('/cart', {
          method: 'POST',
          body: JSON.stringify({ dishId: dish.id, quantity: 1 })
        });

        RestaurantAPI.toast('Added to your cart');
      } catch (error) {
        RestaurantAPI.toast(error.message, true);
      }
    });

  } catch (error) {
    root.innerHTML =
      '<p class="notice error">' +
      RestaurantAPI.escapeHtml(error.message) +
      '</p>';
  }
});
 