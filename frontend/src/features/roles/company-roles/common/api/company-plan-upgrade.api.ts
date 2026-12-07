import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  CheckoutOrderResponse,
  CouponValidationResult,
  EligiblePlan,
  PlanChangePreview,
} from '../types/company-billing.types';

export function parseFeaturesJson(raw: unknown): string[] {
  if (Array.isArray(raw)) return raw.map(String).filter(Boolean);
  if (typeof raw !== 'string' || !raw.trim()) return [];
  try {
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed.map(String).filter(Boolean) : [raw.trim()];
  } catch {
    return raw.replace(/^\[|\]$/g, '').split(',').map((s) => s.trim().replace(/^"|"$/g, '')).filter(Boolean);
  }
}

function parseFeatureLimitsJson(raw: unknown): Record<string, string | number | boolean> {
  if (raw && typeof raw === 'object' && !Array.isArray(raw)) return raw as Record<string, string | number | boolean>;
  if (typeof raw !== 'string' || !raw.trim()) return {};
  try {
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {};
  } catch {
    return {};
  }
}

function resolveMaxSeats(limits: Record<string, string | number | boolean>): number | undefined {
  for (const [key, val] of Object.entries(limits)) {
    if (key.toLowerCase().includes('seat') && typeof val === 'number') {
      if (val === -1) return -1;
      if (val > 0) return val;
    }
  }
  return undefined;
}

export const companyPlanUpgradeApi = {
  async getCatalogPlans(): Promise<EligiblePlan[]> {
    const raw = await companyRequest<Array<Record<string, unknown>>>('/api/v1/plans?audience=COMPANY&activeOnly=true');
    const list = Array.isArray(raw) ? raw : [];
    return list.map((p) => {
      const code = String(p.code || '');
      const codeUpper = code.toUpperCase();
      const limits = parseFeatureLimitsJson(p.featureLimitsJson);
      return {
        planId: Number(p.id),
        planVersionId: p.activeVersionId ? Number(p.activeVersionId) : undefined,
        name: String(p.name || code || 'Plan'),
        code,
        description: p.description ? String(p.description) : undefined,
        price: Number(p.price ?? 0),
        currency: String(p.currency || 'INR'),
        billingInterval: p.billingInterval ? String(p.billingInterval) : 'MONTHLY',
        trialPeriodDays: typeof p.trialPeriodDays === 'number' ? p.trialPeriodDays : undefined,
        features: parseFeaturesJson(p.featuresJson),
        featureLimits: limits,
        maxSeats: resolveMaxSeats(limits),
        recommended: codeUpper.includes('PRO') || codeUpper.includes('GROWTH'),
      };
    });
  },

  async previewPlanChange(
    subscriptionId: number,
    targetPlanId: number,
    timing: 'IMMEDIATE' | 'SCHEDULED_AT_RENEWAL'
  ): Promise<PlanChangePreview> {
    const res = await companyRequest<PlanChangePreview | { preview?: PlanChangePreview }>(
      `/api/v1/billing/subscriptions/${subscriptionId}/plan-change/preview`,
      { method: 'POST', body: JSON.stringify({ targetPlanId, timing }) }
    );
    return (res as { preview?: PlanChangePreview }).preview ?? (res as PlanChangePreview);
  },

  async createPlanChangePaymentOrder(
    subscriptionId: number,
    targetPlanId: number,
    timing: 'IMMEDIATE' | 'SCHEDULED_AT_RENEWAL'
  ): Promise<CheckoutOrderResponse> {
    return companyRequest<CheckoutOrderResponse>(
      `/api/v1/billing/subscriptions/${subscriptionId}/plan-change/payment-order`,
      { method: 'POST', body: JSON.stringify({ targetPlanId, timing }) }
    );
  },

  async changePlan(
    subscriptionId: number,
    targetPlanId: number,
    direction: 'upgrade' | 'downgrade',
    paymentProof?: { providerOrderId?: string; providerPaymentId?: string; providerSignature?: string }
  ): Promise<void> {
    await companyRequest<unknown>(`/api/v1/subscriptions/${direction}`, {
      method: 'POST',
      body: JSON.stringify({
        subscriptionId,
        targetPlanId,
        ...paymentProof,
        idempotencyKey: `plan-${subscriptionId}-${targetPlanId}-${Date.now()}`,
      }),
    });
  },

  async createCheckoutOrder(
    planId: number,
    billingAccountId?: number,
    billingInterval = 'MONTHLY',
    couponCode?: string
  ): Promise<CheckoutOrderResponse> {
    const cid = await resolveActiveCompanyId();
    if (!cid) throw { status: 400, message: 'No active company selected.' };
    return companyRequest<CheckoutOrderResponse>('/api/v1/billing/checkout/payment-order', {
      method: 'POST',
      body: JSON.stringify({
        planId,
        billingAccountId,
        companyId: Number(cid),
        billingInterval,
        couponCode: couponCode?.trim() || undefined,
        idempotencyKey: `chk-${cid}-${planId}-${Date.now()}`,
      }),
    });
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
        body: JSON.stringify({ couponCode: couponCode.trim().toUpperCase(), planId, purchaseAmount, billingInterval, currency }),
      }
    );
    return (res as { data?: CouponValidationResult }).data ?? (res as CouponValidationResult);
  },

  async verifyCheckoutPayment(payload: {
    providerOrderId: string;
    providerPaymentId?: string;
    providerSignature?: string;
  }): Promise<void> {
    await companyRequest<unknown>('/api/v1/billing/checkout/verify', {
      method: 'POST',
      body: JSON.stringify({ ...payload, idempotencyKey: `ver-${payload.providerOrderId}-${Date.now()}` }),
    });
  },
};
