import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { BillingSettingsConfig } from '../types/system-admin-billing.types';
import { DEFAULT_BILLING_SETTINGS } from '../data/system-admin-billing.data';

export const systemAdminBillingSettingsApi = {
  async getSettings(): Promise<BillingSettingsConfig> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/settings', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        return {
          legalCompanyName: d.legalCompanyName || DEFAULT_BILLING_SETTINGS.legalCompanyName,
          gstin: d.gstin || DEFAULT_BILLING_SETTINGS.gstin,
          panNumber: d.panNumber || DEFAULT_BILLING_SETTINGS.panNumber,
          sacCode: d.sacCode || DEFAULT_BILLING_SETTINGS.sacCode,
          cgstRate: Number(d.cgstRate ?? DEFAULT_BILLING_SETTINGS.cgstRate),
          sgstRate: Number(d.sgstRate ?? DEFAULT_BILLING_SETTINGS.sgstRate),
          igstRate: Number(d.igstRate ?? DEFAULT_BILLING_SETTINGS.igstRate),
          invoicePrefix: d.invoicePrefix || DEFAULT_BILLING_SETTINGS.invoicePrefix,
          nextSequenceNumber: Number(d.nextSequenceNumber ?? DEFAULT_BILLING_SETTINGS.nextSequenceNumber),
          billingEmail: d.billingEmail || DEFAULT_BILLING_SETTINGS.billingEmail,
          paymentTerms: d.paymentTerms || DEFAULT_BILLING_SETTINGS.paymentTerms,
          invoiceFooterNotes: d.invoiceFooterNotes || DEFAULT_BILLING_SETTINGS.invoiceFooterNotes,
          defaultGracePeriodDays: Number(d.defaultGracePeriodDays ?? DEFAULT_BILLING_SETTINGS.defaultGracePeriodDays),
          defaultTrialDays: Number(d.defaultTrialDays ?? DEFAULT_BILLING_SETTINGS.defaultTrialDays),
          maxDunningRetries: Number(d.maxDunningRetries ?? DEFAULT_BILLING_SETTINGS.maxDunningRetries),
          currency: d.currency || 'INR',
        };
      }
    } catch {
      // Return default configuration
    }
    return DEFAULT_BILLING_SETTINGS;
  },

  async saveSettings(settings: Partial<BillingSettingsConfig>): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/billing/settings', headers, {
      method: 'PUT',
      body: JSON.stringify(settings),
    });
    return res?.json();
  },
};
