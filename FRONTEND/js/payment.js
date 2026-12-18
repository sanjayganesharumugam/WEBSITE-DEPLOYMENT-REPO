(function () {
  async function start(order) {
    if (!window.Razorpay) throw new Error('Razorpay checkout did not load. Check your internet connection and try again.');
    const options = await RestaurantAPI.request('/payments/razorpay/order/' + order.id, { method: 'POST' });
    const checkout = new Razorpay({
      key: options.keyId,
      amount: options.amount,
      currency: options.currency,
      name: 'Restaurant Elegance',
      description: 'Order #' + order.id,
      order_id: options.razorpayOrderId,
      handler: async function (response) {
        try {
          await RestaurantAPI.request('/payments/razorpay/verify', {
            method: 'POST',
            body: JSON.stringify({
              orderId: order.id,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpayOrderId: response.razorpay_order_id,
              razorpaySignature: response.razorpay_signature
            })
          });
          window.location.href = 'orders.html';
        } catch (error) { RestaurantAPI.toast(error.message, true); }
      },
      prefill: (function () {
        const user = RestaurantAPI.user();
        return user ? { name: user.fullName || '', email: user.email || '' } : {};
      })(),
      theme: { color: '#047857' },
      modal: { ondismiss: function () { RestaurantAPI.toast('Payment was not completed. You can retry from the cart or from My orders.'); } }
    });
    checkout.open();
  }
  window.RestaurantPayment = { start };
})();
