import { companyRequest } from './company-api.client';
import {
  AvailableCoupon,
  CheckoutOrderResponse,
  CouponRedemption,
  CouponValidationResult,
  PaymentVerificationResult,
  TaxPreviewResult,
} from '../types/company-billing.types';

export const companyCheckoutApi = {
  async getAvailableCoupons(
    planId: number,
    purchaseAmount: number,
    billingInterval: string,
    currency: string
  ): Promise<AvailableCoupon[]> {
    const q = new URLSearchParams({
      planId: String(planId),
      purchaseAmount: String(purchaseAmount),
      billingInterval,
      currency,
    });
    const res = await companyRequest<{ coupons?: AvailableCoupon[] }>(`/api/v1/billing/coupons/available?${q.toString()}`);
    return Array.isArray(res?.coupons) ? res.coupons : [];
  },

  async getCustomerRedemptions(): Promise<CouponRedemption[]> {
    const res = await companyRequest<{ redemptions?: CouponRedemption[] }>('/api/v1/billing/coupons/redemptions');
    return Array.isArray(res?.redemptions) ? res.redemptions : [];
  },

  async validateCoupon(
    couponCode: string,
    planId: number,
    purchaseAmount: number,
    billingInterval: string,
    currency: string
  ): Promise<CouponValidationResult> {
    const res = await companyRequest<CouponValidationResult | { data?: CouponValidationResult }>(
      '/api/v1/billing/coupons/validate',
      {
        method: 'POST',
        body: JSON.stringify({ code: couponCode.trim().toUpperCase(), planId, purchaseAmount, billingInterval, currency }),
      }
    );
    return (res as { data?: CouponValidationResult }).data ?? (res as CouponValidationResult);
  },

  async previewTax(
    grossAmount: number,
    discountAmount: number,
    currency: string,
    billingAccountId?: number
  ): Promise<TaxPreviewResult> {
    return companyRequest<TaxPreviewResult>('/api/v1/billing/customer/tax/preview', {
      method: 'POST',
      body: JSON.stringify({
        billingAccountId,
        currency,
        grossAmount,
        discountAmount,
        contextType: 'CHECKOUT_QUOTE',
      }),
    });
  },

  async verifyPayment(payload: {
    providerOrderId: string;
    providerPaymentId?: string;
    providerSignature?: string;
  }): Promise<PaymentVerificationResult> {
    return companyRequest<PaymentVerificationResult>('/api/v1/billing/checkout/verify', {
      method: 'POST',
      body: JSON.stringify({ ...payload, idempotencyKey: `ver-${payload.providerOrderId}-${Date.now()}` }),
    });
  },

  async retryCheckout(transactionId: number): Promise<CheckoutOrderResponse> {
    return companyRequest<CheckoutOrderResponse>(`/api/v1/billing/checkout/payments/${transactionId}/retry`, {
      method: 'POST',
      body: '{}',
    });
  },
};
