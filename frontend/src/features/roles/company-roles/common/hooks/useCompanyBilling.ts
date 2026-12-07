import { useCallback, useEffect, useState } from 'react';
import { companyBillingApi } from '../api/company-billing.api';
import { companyUsageApi } from '../api/company-usage.api';
import { CompanyApiError } from '../types/company-common.types';
import {
  CustomerTransaction,
  DashboardSubscriptionInfo,
  EligiblePlan,
  EligibleSeatMember,
  FeatureAccessItem,
  InvoiceDetail,
  LedgerJournalEntry,
  QuotaMetricItem,
  SeatAllocation,
  SeatInventory,
  SubscriptionHistoryEvent,
  SubscriptionSummary,
  TaxProfile,
  TaxProfileUpdatePayload,
  UsageAlertItem,
  UsageOverageItem,
  UsageRolloverItem,
} from '../types/company-billing.types';

export type BillingView = 'subscription-billing' | 'usage-limits' | 'invoices' | 'tax-compliance' | 'ledger';

export function useCompanyBilling(view: BillingView) {
  const [subscription, setSubscription] = useState<SubscriptionSummary | null>(null);
  const [plans, setPlans] = useState<EligiblePlan[]>([]);
  const [history, setHistory] = useState<SubscriptionHistoryEvent[]>([]);
  const [transactions, setTransactions] = useState<CustomerTransaction[]>([]);
  const [quotas, setQuotas] = useState<QuotaMetricItem[]>([]);
  const [features, setFeatures] = useState<FeatureAccessItem[]>([]);
  const [alerts, setAlerts] = useState<UsageAlertItem[]>([]);
  const [usageSub, setUsageSub] = useState<DashboardSubscriptionInfo | null>(null);
  const [rollovers, setRollovers] = useState<UsageRolloverItem[]>([]);
  const [overages, setOverages] = useState<UsageOverageItem[]>([]);
  const [dataFreshness, setDataFreshness] = useState<string | undefined>(undefined);
  const [seatInventory, setSeatInventory] = useState<SeatInventory | null>(null);
  const [seatAllocations, setSeatAllocations] = useState<SeatAllocation[]>([]);
  const [eligibleMembers, setEligibleMembers] = useState<EligibleSeatMember[]>([]);
  const [invoices, setInvoices] = useState<InvoiceDetail[]>([]);
  const [taxProfile, setTaxProfile] = useState<TaxProfile | null>(null);
  const [ledger, setLedger] = useState<LedgerJournalEntry[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      if (view === 'subscription-billing') {
        const sub = await companyBillingApi.getCurrentSubscription();
        const [pList, hList, txList] = await Promise.all([
          companyBillingApi.getEligiblePlans(sub.subscriptionId).catch(() => []),
          companyBillingApi.getSubscriptionHistory().catch(() => []),
          companyBillingApi.getTransactions().catch(() => []),
        ]);
        setSubscription(sub);
        setPlans(pList);
        setHistory(hList);
        setTransactions(txList);
      } else if (view === 'usage-limits') {
        const [dash, qSum, fList, sInv, sAlloc, sElig] = await Promise.all([
          companyUsageApi.getUsageDashboard().catch(() => null),
          companyUsageApi.getQuotaSummary().catch(() => null),
          companyUsageApi.getFeatureAccess().catch(() => []),
          companyUsageApi.getSeatInventory().catch(() => null),
          companyUsageApi.getSeatAllocations().catch(() => []),
          companyUsageApi.getEligibleSeatMembers().catch(() => []),
        ]);
        setQuotas(qSum?.quotas?.length ? qSum.quotas : (dash?.quotas || []));
        setFeatures(fList.length ? fList : (dash?.features || []));
        setAlerts(dash?.alerts || []);
        setUsageSub(dash?.subscription || null);
        setRollovers(dash?.rollovers || []);
        setOverages(dash?.overages || []);
        setDataFreshness(dash?.dataFreshnessTimestamp);
        setSeatInventory(sInv || dash?.seats || null);
        setSeatAllocations(sAlloc);
        setEligibleMembers(sElig);
      } else if (view === 'invoices') {
        setInvoices(await companyBillingApi.getInvoices());
      } else if (view === 'tax-compliance') {
        const [prof, inv] = await Promise.all([
          companyBillingApi.getTaxProfile().catch(() => null),
          companyBillingApi.getInvoices().catch(() => []),
        ]);
        setTaxProfile(prof);
        setInvoices(inv);
      } else {
        setLedger(await companyBillingApi.getLedgerJournals());
      }
    } catch (err) {
      const apiErr = err as CompanyApiError;
      setError({
        status: apiErr?.status || 500,
        message: apiErr?.message || 'Unable to load billing data.',
        correlationId: apiErr?.correlationId,
      });
    } finally {
      setLoading(false);
    }
  }, [view]);

  useEffect(() => {
    void load();
  }, [load]);

  return {
    subscription,
    plans,
    history,
    transactions,
    quotas,
    features,
    alerts,
    usageSub,
    rollovers,
    overages,
    dataFreshness,
    seatInventory,
    seatAllocations,
    eligibleMembers,
    invoices,
    taxProfile,
    ledger,
    loading,
    error,
    reload: load,
    changePlan: async (planId: number, dir: 'upgrade' | 'downgrade') => {
      if (!subscription?.subscriptionId) throw { message: 'No active subscription to modify.' };
      await companyBillingApi.changePlan(subscription.subscriptionId, planId, dir);
      await load();
    },
    previewCancel: () => companyBillingApi.previewCancellation(),
    cancelSubscription: async (reason: string) => { await companyBillingApi.cancelSubscription(reason); await load(); },
    reverseCancel: async () => { await companyBillingApi.reverseCancellation(); await load(); },
    allocateSeat: async (memberId: number) => { await companyUsageApi.allocateSeat(memberId); await load(); },
    releaseSeat: async (allocId: number) => { await companyUsageApi.releaseSeat(allocId); await load(); },
    downloadInvoicePdf: (id: number, num?: string) => companyBillingApi.downloadInvoicePdf(id, num),
    resendInvoice: (id: number) => companyBillingApi.resendInvoice(id),
    saveTaxProfile: async (p: TaxProfileUpdatePayload) => { setTaxProfile(await companyBillingApi.updateTaxProfile(p)); },
    verifyTaxProfile: async () => { setTaxProfile(await companyBillingApi.verifyTaxProfile()); },
  };
}
