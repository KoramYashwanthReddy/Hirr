import { companyCheckoutApi } from '../api/company-checkout.api';
import { CheckoutOrderResponse, PaymentVerificationResult } from '../types/company-billing.types';

interface RazorpayResp {
  razorpay_order_id?: string;
  razorpay_payment_id?: string;
  razorpay_signature?: string;
}

declare global {
  interface Window {
    Razorpay?: new (opts: Record<string, unknown>) => { open: () => void };
  }
}

export async function loadRazorpayScript(): Promise<boolean> {
  if (window.Razorpay) return true;
  return new Promise((resolve) => {
    const s = document.createElement('script');
    s.src = 'https://checkout.razorpay.com/v1/checkout.js';
    s.async = true;
    s.onload = () => resolve(Boolean(window.Razorpay));
    s.onerror = () => resolve(false);
    document.body.appendChild(s);
  });
}

export async function openRazorpayForProof(
  order: CheckoutOrderResponse,
  description: string,
  onPaid: (proof: { providerOrderId: string; providerPaymentId?: string; providerSignature?: string }) => Promise<void> | void,
  onFailure: (reason: string) => void
): Promise<void> {
  if (order.checkoutKeyId && (await loadRazorpayScript()) && window.Razorpay) {
    new window.Razorpay({
      key: order.checkoutKeyId,
      amount: Math.round(order.finalAmount * 100),
      currency: order.currency || 'INR',
      name: 'HirrApp',
      description,
      order_id: order.providerOrderId,
      modal: { ondismiss: () => onFailure('Payment window closed before completion.') },
      handler: async (resp: RazorpayResp) => {
        try {
          await onPaid({
            providerOrderId: resp.razorpay_order_id || order.providerOrderId,
            providerPaymentId: resp.razorpay_payment_id,
            providerSignature: resp.razorpay_signature,
          });
        } catch (err) {
          onFailure((err as { message?: string })?.message || 'Plan upgrade payment verification failed.');
        }
      },
    }).open();
  } else {
    onFailure('Payment gateway checkout is not available in this browser session.');
  }
}

export async function executeCheckoutPayment(
  order: CheckoutOrderResponse,
  planName: string,
  onSuccess: (ver: PaymentVerificationResult) => Promise<void> | void,
  onFailure: (reason: string) => void
): Promise<void> {
  if (order.finalAmount <= 0) {
    const ver = await companyCheckoutApi.verifyPayment({ providerOrderId: order.providerOrderId });
    await onSuccess(ver);
    return;
  }
  if (order.checkoutKeyId && (await loadRazorpayScript()) && window.Razorpay) {
    new window.Razorpay({
      key: order.checkoutKeyId,
      amount: Math.round(order.finalAmount * 100),
      currency: order.currency || 'INR',
      name: 'HirrApp',
      description: `Subscription: ${planName}`,
      order_id: order.providerOrderId,
      modal: { ondismiss: () => onFailure('Payment window closed before completion.') },
      handler: async (resp: RazorpayResp) => {
        try {
          const ver = await companyCheckoutApi.verifyPayment({
            providerOrderId: resp.razorpay_order_id || order.providerOrderId,
            providerPaymentId: resp.razorpay_payment_id,
            providerSignature: resp.razorpay_signature,
          });
          await onSuccess(ver);
        } catch (err) {
          onFailure((err as { message?: string })?.message || 'Payment verification failed.');
        }
      },
    }).open();
  } else {
    onFailure('Payment gateway checkout is not available in this browser session.');
  }
}
