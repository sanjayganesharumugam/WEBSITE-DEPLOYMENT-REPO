
document.addEventListener('DOMContentLoaded', async function () {

    // Get menu elements
    const grid = document.querySelector('#menu-list');
    const filters = document.querySelector('#category-filters');

    if (!grid || !filters) return;

    // Update navigation based on login status
    function updateNavigation() {

        const nav = document.querySelector('#main-navigation');

        if (!nav) return;

        const user = RestaurantAPI.user();

        if (!user) {
            nav.innerHTML = `
                <a class="active" href="menu.html">Menu</a>
                <a href="login.html">Sign in</a>
                <a href="register.html">Create account</a>
            `;
            return;
        }

        if (user.role === 'ADMIN') {
            nav.innerHTML = `
                <a href="menu.html">Menu</a>
                <a href="admin.html">Admin Dashboard</a>
                <a href="#" id="sign-out-link">Sign out</a>
            `;
        } else {
            nav.innerHTML = `
                <a class="active" href="menu.html">Menu</a>
                <a href="cart.html">Cart</a>
                <a href="orders.html">My orders</a>
                <a href="#" id="sign-out-link">Sign out</a>
            `;
        }
    }

    // Display correct navigation
    updateNavigation();

    // Handle sign out
    const navigation = document.querySelector('#main-navigation');

    if (navigation) {
        navigation.addEventListener('click', function (event) {

            if (event.target.id === 'sign-out-link') {
                event.preventDefault();
                RestaurantAPI.signOut();
            }

        });
    }

    // Store all dishes in browser memory
    let allDishes = [];
    let selected = '';

    // Convert image path
    function getImagePath(imageUrl) {

        if (!imageUrl || !imageUrl.trim()) {
            return '../images/food/placeholder.svg';
        }

        const trimmedUrl = imageUrl.trim();

        // Keep external image URLs unchanged
        if (/^https?:\/\//i.test(trimmedUrl)) {
            return trimmedUrl;
        }

        // Handle existing local image paths
        return '../' + trimmedUrl;
    }

    // Display dishes without making another API request
    function displayDishes() {

        const dishes = selected
            ? allDishes.filter(dish => dish.category === selected)
            : allDishes;

        if (!dishes.length) {
            grid.innerHTML =
                '<p class="empty">No dishes in this category yet.</p>';
            return;
        }

        grid.innerHTML = dishes.map((dish, index) => `
            <article class="dish-card" style="--i:${Math.min(index, 8)}">

                <a href="dish-detail.html?id=${encodeURIComponent(dish.id)}">
                    <img
                        src="${RestaurantAPI.escapeHtml(getImagePath(dish.imageUrl))}"
                        alt="${RestaurantAPI.escapeHtml(dish.name)}"
                        onerror="this.onerror=null; this.src='../images/food/placeholder.svg';"
                    >
                </a>

                <div class="dish-card-body">

                    <p class="muted">
                        ${RestaurantAPI.escapeHtml(dish.category)}
                    </p>

                    <h3>
                        <a href="dish-detail.html?id=${encodeURIComponent(dish.id)}">
                            ${RestaurantAPI.escapeHtml(dish.name)}
                        </a>
                    </h3>

                    <p class="muted">
                        ${RestaurantAPI.escapeHtml(dish.description || '')}
                    </p>

                    <div class="dish-card-footer">

                        <span class="price">
                            ${RestaurantAPI.money(dish.price)}
                        </span>

                        <button type="button" data-add="${dish.id}">
                            Add
                        </button>

                    </div>

                </div>
            </article>
        `).join('');
    }

    // Create category buttons
    function createCategoryFilters() {

        const categories = [
            ...new Set(allDishes.map(dish => dish.category))
        ].sort();

        filters.innerHTML = ['All', ...categories].map(category => {

            const value = category === 'All' ? '' : category;

            return `
                <button
                    type="button"
                    class="${value === selected ? 'selected' : 'secondary'}"
                    data-category="${RestaurantAPI.escapeHtml(value)}"
                >
                    ${RestaurantAPI.escapeHtml(category)}
                </button>
            `;

        }).join('');
    }

    // Fetch the menu only once
    async function initializeMenu() {

        grid.innerHTML = '<div class="skeleton" aria-hidden="true"></div>'.repeat(3);
        grid.setAttribute('aria-busy', 'true');

        try {

            allDishes = await RestaurantAPI.request('/menu');

            grid.removeAttribute('aria-busy');
            createCategoryFilters();
            displayDishes();

        } catch (error) {

            grid.innerHTML =
                '<p class="notice error">' +
                RestaurantAPI.escapeHtml(error.message) +
                '</p>';

            filters.innerHTML = '';

        }
    }

    // Handle category selection
    filters.addEventListener('click', function (event) {

        const button = event.target.closest('[data-category]');

        if (!button) return;

        selected = button.dataset.category;

        filters.querySelectorAll('button').forEach(item => {
            item.className =
                item === button ? 'selected' : 'secondary';
        });

        // Filter locally; no API request
        displayDishes();

    });

    // Handle Add to Cart
    grid.addEventListener('click', async function (event) {

        const button = event.target.closest('[data-add]');

        if (!button) return;

        if (!RestaurantAPI.requireAuth()) return;

        try {

            await RestaurantAPI.request('/cart', {
                method: 'POST',
                body: JSON.stringify({
                    dishId: Number(button.dataset.add),
                    quantity: 1
                })
            });

            RestaurantAPI.toast('Added to your cart');

        } catch (error) {

            RestaurantAPI.toast(error.message, true);

        }

    });

    // Start application
    initializeMenu();

});
