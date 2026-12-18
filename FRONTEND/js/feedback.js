document.addEventListener('DOMContentLoaded', function () {
  if (!RestaurantAPI.requireAuth()) return;
  const form = document.querySelector('#feedback-form');
  const orderId = new URLSearchParams(location.search).get('orderId');
  if (orderId) form.elements.orderId.value = orderId;
  form.addEventListener('submit', async function (event) {
    event.preventDefault();
    const message = document.querySelector('#feedback-message');
    const values = Object.fromEntries(new FormData(form).entries());
    values.orderId = Number(values.orderId);
    values.rating = Number(values.rating);
    try {
      await RestaurantAPI.request('/feedback', { method: 'POST', body: JSON.stringify(values) });
      message.textContent = 'Thank you for sharing your feedback.';
      message.className = 'notice';
      form.reset();
    } catch (error) {
      message.textContent = error.message;
      message.className = 'notice error';
    }
  });
});
