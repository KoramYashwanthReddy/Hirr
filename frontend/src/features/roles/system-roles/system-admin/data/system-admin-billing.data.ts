import {
  BillingOverviewData,
  SubscriptionLifecycleMetrics,
  InvoiceMetrics,
  TransactionMetrics,
  PaymentModesConfig,
  WebhookStats,
  DunningMetrics,
  CouponMetrics,
  BillingSettingsConfig,
} from '../types/system-admin-billing.types';

export const EMPTY_BILLING_OVERVIEW: BillingOverviewData = {
  totalRevenue: '₹0',
  totalRevenueSubtext: '0% from last month',
  mrr: '₹0',
  arr: '₹0',
  activeSubscriptions: 0,
  activeCompanies: 0,
  activeCompaniesSubtext: '0 active enterprise tenants',
  totalUsers: 0,
  registeredUsersSubtext: '0 registered users across clusters',
  pendingInvoices: 0,
  pendingInvoicesSubtext: '₹0 awaiting settlement',
  overdueInvoices: 0,
  arpu: '₹0',
  churnRate: '0.0%',
  collectionRate: '0.0%',
};

export const EMPTY_LIFECYCLE_METRICS: SubscriptionLifecycleMetrics = {
  activeSubscriptions: 0,
  cancelScheduledSubscriptions: 0,
  inGracePeriodSubscriptions: 0,
  pastDueSubscriptions: 0,
  expiredSubscriptions: 0,
  cancelledSubscriptions: 0,
  totalActiveOrAtRisk: 0,
};

export const EMPTY_INVOICE_METRICS: InvoiceMetrics = {
  totalInvoices: 0,
  paidInvoices: 0,
  pendingInvoices: 0,
  overdueInvoices: 0,
  voidInvoices: 0,
  totalInvoicedAmount: 0,
  totalOutstandingAmount: 0,
  totalPaidAmount: 0,
  currency: 'INR',
};

export const EMPTY_TRANSACTION_METRICS: TransactionMetrics = {
  totalTransactions: 0,
  successfulTransactions: 0,
  failedTransactions: 0,
  refundedTransactions: 0,
  totalVolume: 0,
  refundVolume: 0,
  currency: 'INR',
};

export const DEFAULT_PAYMENT_MODES: PaymentModesConfig = {
  cards: true,
  upi: true,
  netbanking: true,
  wallets: true,
  internationalCards: false,
  emi: false,
};

export const EMPTY_WEBHOOK_STATS: WebhookStats = {
  totalReceived: 0,
  processedSuccessfully: 0,
  failedRetries: 0,
  pendingRetries: 0,
  lastReceivedAt: undefined,
};

export const EMPTY_DUNNING_METRICS: DunningMetrics = {
  activeCases: 0,
  casesInGracePeriod: 0,
  casesPastDue: 0,
  recoveredRevenue: 0,
  recoveryRatePercent: 0,
  currency: 'INR',
};

export const EMPTY_COUPON_METRICS: CouponMetrics = {
  activeCoupons: 0,
  totalRedemptions: 0,
  totalDiscountGranted: 0,
  currency: 'INR',
};

export const DEFAULT_BILLING_SETTINGS: BillingSettingsConfig = {
  legalCompanyName: 'HirrApp Technologies Private Limited',
  gstin: '36AAACH7409R1ZZ',
  panNumber: 'AAACH7409R',
  sacCode: '998311',
  cgstRate: 9,
  sgstRate: 9,
  igstRate: 18,
  invoicePrefix: 'INV-HIRR-',
  nextSequenceNumber: 1001,
  billingEmail: 'billing@hyrrapp.com',
  paymentTerms: 'Due Upon Receipt',
  invoiceFooterNotes: 'Computer generated invoice. Registered in accordance with Section 31 of CGST Act 2017.',
  defaultGracePeriodDays: 7,
  defaultTrialDays: 14,
  maxDunningRetries: 4,
  currency: 'INR',
};

export const SUBSCRIPTION_STATUS_FILTERS = [
  { label: 'All Statuses', value: 'ALL' },
  { label: 'Active', value: 'ACTIVE' },
  { label: 'In Grace Period', value: 'IN_GRACE_PERIOD' },
  { label: 'Cancel Scheduled', value: 'CANCEL_SCHEDULED' },
  { label: 'Past Due', value: 'PAST_DUE' },
  { label: 'Trialing', value: 'TRIALING' },
  { label: 'Paused', value: 'PAUSED' },
  { label: 'Expired', value: 'EXPIRED' },
  { label: 'Cancelled', value: 'CANCELLED' },
];

export const AUDIENCE_FILTERS = [
  { label: 'All Audiences', value: 'ALL' },
  { label: 'Company Tenants', value: 'COMPANY' },
  { label: 'Individual Users', value: 'INDIVIDUAL_USER' },
  { label: 'Add-on Products', value: 'ADDON' },
];

export const INVOICE_STATUS_FILTERS = [
  { label: 'All Invoices', value: 'ALL' },
  { label: 'Paid & Settled', value: 'PAID' },
  { label: 'Issued (Unpaid)', value: 'ISSUED' },
  { label: 'Overdue', value: 'OVERDUE' },
  { label: 'Voided', value: 'VOID' },
];

export const TRANSACTION_STATUS_FILTERS = [
  { label: 'All Statuses', value: 'ALL' },
  { label: 'Captured', value: 'CAPTURED' },
  { label: 'Failed', value: 'FAILED' },
  { label: 'Refunded', value: 'REFUNDED' },
  { label: 'Pending', value: 'PENDING' },
];

export const GATEWAY_OPTIONS = [
  { label: 'All Gateways', value: 'ALL' },
  { label: 'Razorpay', value: 'RAZORPAY' },
  { label: 'Stripe', value: 'STRIPE' },
  { label: 'Offline Wire', value: 'OFFLINE_BANK_TRANSFER' },
];

export const NOTIFICATION_STATUS_FILTERS = [
  { label: 'All Statuses', value: 'ALL' },
  { label: 'Delivered', value: 'DELIVERED' },
  { label: 'Pending', value: 'PENDING' },
  { label: 'Failed', value: 'FAILED' },
];
