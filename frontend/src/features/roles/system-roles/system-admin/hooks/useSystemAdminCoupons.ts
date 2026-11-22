import { useState, useEffect, useCallback } from 'react';
import { systemAdminBillingApi } from '../api/system-admin-billing.api';
import { CouponMetrics, CouponItem } from '../types/system-admin-billing.types';

export function useSystemAdminCoupons() {
  const [metrics, setMetrics] = useState<CouponMetrics | null>(null);
  const [coupons, setCoupons] = useState<CouponItem[]>([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const fetchData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [m, c] = await Promise.all([
        systemAdminBillingApi.getCouponStats().catch(() => null),
        systemAdminBillingApi.getCoupons(statusFilter, search),
      ]);
      if (m) setMetrics(m);
      setCoupons(c);
    } catch (err: any) {
      setError(err?.message || 'Failed to load coupon registry');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, search]);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  const handleCreateCoupon = async (payload: Partial<CouponItem>) => {
    try {
      await systemAdminBillingApi.createCoupon(payload);
      setActionSuccess(`Coupon ${payload.code} created successfully.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to create coupon');
    }
  };

  const handleToggleStatus = async (id: number, currentStatus: string) => {
    const nextStatus = currentStatus === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
    try {
      await systemAdminBillingApi.toggleCouponStatus(id, nextStatus as 'ACTIVE' | 'DISABLED');
      setActionSuccess(`Coupon status updated to ${nextStatus}.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to update coupon status');
    }
  };

  const handleDeleteCoupon = async (id: number) => {
    try {
      await systemAdminBillingApi.deleteCoupon(id);
      setActionSuccess('Coupon removed from registry.');
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to delete coupon');
    }
  };

  return {
    metrics,
    coupons,
    statusFilter,
    setStatusFilter,
    search,
    setSearch,
    loading,
    error,
    actionSuccess,
    clearActionSuccess: () => setActionSuccess(null),
    reload: fetchData,
    createCoupon: handleCreateCoupon,
    toggleCouponStatus: handleToggleStatus,
    deleteCoupon: handleDeleteCoupon,
  };
}
