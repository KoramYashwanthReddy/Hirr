import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { BillingOverviewData } from '../types/system-admin-billing.types';
import { EMPTY_BILLING_OVERVIEW } from '../data/system-admin-billing.data';

export const systemAdminBillingOverviewApi = {
  async getBillingOverview(): Promise<BillingOverviewData> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/overview', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        return {
          totalRevenue: d.totalRevenue ? String(d.totalRevenue) : '₹0',
          totalRevenueSubtext: d.totalRevenueSubtext || 'Current billing cycle',
          mrr: d.mrr ? String(d.mrr) : '₹0',
          arr: d.arr ? String(d.arr) : '₹0',
          activeSubscriptions: Number(d.activeSubscriptions || 0),
          activeCompanies: Number(d.totalCompanies || d.activeCompanies || 0),
          activeCompaniesSubtext: `${Number(d.totalCompanies || d.activeCompanies || 0)} active enterprise tenants`,
          totalUsers: Number(d.totalUsers || 0),
          registeredUsersSubtext: `${Number(d.totalUsers || 0)} registered platform users`,
          pendingInvoices: Number(d.pendingInvoices || 0),
          pendingInvoicesSubtext: `${Number(d.pendingInvoices || 0)} invoices pending`,
          overdueInvoices: Number(d.overdueInvoices || 0),
          arpu: d.arpu ? String(d.arpu) : '₹0',
          churnRate: d.churnRate ? String(d.churnRate) : '0.0%',
          collectionRate: d.collectionRate ? String(d.collectionRate) : '0.0%',
        };
      }
    } catch {
      // Return honest empty state
    }
    return EMPTY_BILLING_OVERVIEW;
  },

  async triggerLifecycleSweep(): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/billing/lifecycle/trigger-sweep', headers, {
      method: 'POST',
    });
    return res?.json();
  },
};
