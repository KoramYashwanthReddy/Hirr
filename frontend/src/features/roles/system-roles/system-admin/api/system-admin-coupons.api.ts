import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CouponMetrics, CouponItem } from '../types/system-admin-billing.types';
import { EMPTY_COUPON_METRICS } from '../data/system-admin-billing.data';

export const systemAdminCouponsApi = {
  async getCouponStats(): Promise<CouponMetrics> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/coupons/stats', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        return {
          activeCoupons: Number(d.activeCoupons || 0),
          totalRedemptions: Number(d.totalRedemptions || 0),
          totalDiscountGranted: Number(d.totalDiscountGranted || 0),
          currency: d.currency || 'INR',
        };
      }
    } catch {
      // empty metrics
    }
    return EMPTY_COUPON_METRICS;
  },

  async getCoupons(status?: string, search?: string): Promise<CouponItem[]> {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams();
    if (status && status !== 'ALL') params.append('status', status);
    if (search?.trim()) params.append('search', search.trim());

    try {
      const res = await adminFetch(`/api/v1/system-roles/billing/coupons?${params.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        const arr = Array.isArray(list) ? list : list.content || [];
        return arr.map((c: any) => ({
          id: c.id,
          code: c.code,
          description: c.description || '',
          discountType: c.discountType || 'PERCENTAGE',
          discountValue: Number(c.discountValue || 0),
          currency: c.currency || 'INR',
          maxRedemptions: c.maxRedemptions,
          currentRedemptions: Number(c.currentRedemptions || 0),
          validFrom: c.validFrom,
          validTo: c.validTo,
          status: c.status || 'ACTIVE',
          audience: c.audience || 'ALL',
          createdAt: c.createdAt,
        }));
      }
    } catch {
      // empty list
    }
    return [];
  },

  async createCoupon(payload: Partial<CouponItem>): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/billing/coupons', headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    return res?.json();
  },

  async toggleCouponStatus(id: number, newStatus: 'ACTIVE' | 'DISABLED'): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const endpoint = newStatus === 'ACTIVE' ? 'publish' : 'disable';
    const res = await adminFetch(`/api/v1/system-roles/billing/coupons/${id}/${endpoint}`, headers, {
      method: 'POST',
    });
    return res?.json();
  },

  async deleteCoupon(id: number): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/coupons/${id}`, headers, {
      method: 'DELETE',
    });
    return res?.json();
  },
};
