export interface BillingOverviewData {
  totalRevenue: string;
  totalRevenueSubtext?: string;
  mrr: string;
  arr?: string;
  activeSubscriptions: number;
  activeCompanies: number;
  activeCompaniesSubtext?: string;
  totalUsers: number;
  registeredUsersSubtext?: string;
  pendingInvoices: number;
  pendingInvoicesSubtext?: string;
  overdueInvoices?: number;
  arpu?: string;
  churnRate?: string;
  collectionRate?: string;
}

export interface SubscriptionLifecycleMetrics {
  activeSubscriptions: number;
  cancelScheduledSubscriptions: number;
  inGracePeriodSubscriptions: number;
  pastDueSubscriptions: number;
  expiredSubscriptions: number;
  cancelledSubscriptions: number;
  totalActiveOrAtRisk: number;
}

export interface SubscriptionItem {
  subscriptionId: number;
  id?: number;
  status: 'ACTIVE' | 'IN_GRACE_PERIOD' | 'CANCEL_SCHEDULED' | 'PAST_DUE' | 'EXPIRED' | 'CANCELLED' | 'PAUSED' | 'TRIALING';
  statusDescription?: string;
  subscriberType?: 'COMPANY' | 'INDIVIDUAL_USER';
  cancelAtPeriodEnd: boolean;
  gracePeriodExpiresAt?: string | null;
  currentPeriodEnd?: string | null;
  currentPeriodStart?: string | null;
  lastPaymentFailedAt?: string | null;
  companyId?: number | null;
  companyName?: string | null;
  userId?: number | null;
  userName?: string | null;
  userEmail?: string | null;
  planId?: number | null;
  planCode?: string | null;
  planName?: string | null;
  billingInterval?: 'MONTHLY' | 'ANNUAL' | 'QUARTERLY';
  amount?: number;
  currency?: string;
  autoRenew?: boolean;
  isPaused?: boolean;
  trialEndsAt?: string | null;
}

export interface PlanFeatureItem {
  featureKey: string;
  displayName: string;
  category: string;
  description?: string;
  isMandatory?: boolean;
  entitlementType?: 'BOOLEAN' | 'NUMERIC' | 'METERED';
  limitValue?: number;
}

export interface PlanVersionSummary {
  id: number;
  versionNumber: number;
  name: string;
  price: number;
  currency: string;
  billingInterval: string;
  status: string;
  trialPeriodDays: number;
  publishedAt?: string;
}

export interface PlanDefinition {
  id: number;
  name: string;
  code: string;
  description: string;
  audience: 'COMPANY' | 'INDIVIDUAL_USER' | 'ADDON' | string;
  status: 'DRAFT' | 'ACTIVE' | 'ARCHIVED' | 'DEPRECATED';
  billingInterval?: string;
  currentVersionNumber?: number;
  activeVersion?: PlanVersionSummary | null;
  allVersions?: PlanVersionSummary[];
  currency?: string;
  price?: number;
  annualPrice?: number;
  trialPeriodDays?: number;
  features?: PlanFeatureItem[];
  isPopular?: boolean;
  quotas?: {
    jobPostings?: number;
    recruiterSeats?: number;
    resumeViews?: number;
    unlimitedJobs?: boolean;
    unlimitedSeats?: boolean;
    unlimitedViews?: boolean;
  };
}

export interface InvoiceMetrics {
  totalInvoices: number;
  paidInvoices: number;
  pendingInvoices: number;
  overdueInvoices: number;
  voidInvoices: number;
  totalInvoicedAmount: number;
  totalOutstandingAmount: number;
  totalPaidAmount: number;
  currency: string;
}

export interface InvoiceLineItem {
  id?: number;
  description: string;
  quantity: number;
  unitPrice: number;
  totalPrice: number;
}

export interface InvoiceItem {
  id: number;
  invoiceNumber: string;
  customerName?: string;
  customerEmail?: string;
  companyId?: number;
  billingAccountId?: number;
  subtotal: number;
  taxAmount: number;
  totalAmount: number;
  amountPaid: number;
  amountDue: number;
  status: 'DRAFT' | 'ISSUED' | 'PAID' | 'VOID' | 'OVERDUE';
  paymentStatus: 'UNPAID' | 'PAID' | 'REFUNDED' | 'PARTIALLY_PAID' | 'SETTLED';
  currency: string;
  invoiceDate?: string;
  dueDate?: string;
  createdAt?: string;
  pdfUrl?: string;
  voidReason?: string;
  lineItems?: InvoiceLineItem[];
}

export interface TransactionMetrics {
  totalTransactions: number;
  successfulTransactions: number;
  failedTransactions: number;
  refundedTransactions: number;
  totalVolume: number;
  refundVolume: number;
  currency: string;
}

export interface TransactionItem {
  id: number;
  transactionReference: string;
  orderId?: string;
  provider: 'RAZORPAY' | 'STRIPE' | 'OFFLINE' | string;
  providerPaymentId?: string;
  amount: number;
  currency: string;
  status: 'CAPTURED' | 'FAILED' | 'PENDING' | 'REFUNDED' | 'PARTIALLY_REFUNDED';
  customerName?: string;
  customerEmail?: string;
  customerType?: 'COMPANY' | 'INDIVIDUAL_USER';
  paymentMethod?: string;
  errorMessage?: string;
  createdAt: string;
}

export interface RefundMetrics {
  totalRefunds: number;
  approvedRefunds: number;
  pendingRefunds: number;
  rejectedRefunds: number;
  totalRefundedAmount: number;
  currency: string;
}

export interface RefundItem {
  id: number;
  transactionId: number;
  amount: number;
  currency: string;
  status: 'PENDING' | 'PROCESSED' | 'FAILED' | 'REJECTED';
  reason: string;
  adminNotes?: string;
  requestedBy?: string;
  processedBy?: string;
  processedAt?: string;
  createdAt: string;
}

export interface PaymentProviderConfig {
  provider: string;
  displayName: string;
  enabled: boolean;
  environment: 'SANDBOX' | 'LIVE' | string;
  keyIdMasked?: string;
  supportedCurrencies?: string[];
  supportedMethods?: string[];
  supportsWebhooks?: boolean;
  supportsRefunds?: boolean;
  isDefault?: boolean;
  lastHealthCheck?: string;
  healthStatus?: 'HEALTHY' | 'DEGRADED' | 'OFFLINE';
}

export interface PaymentModesConfig {
  cards: boolean;
  upi: boolean;
  netbanking: boolean;
  wallets: boolean;
  internationalCards: boolean;
  emi: boolean;
}

export interface WebhookStats {
  totalReceived: number;
  processedSuccessfully: number;
  failedRetries: number;
  pendingRetries: number;
  lastReceivedAt?: string;
}

export interface DunningMetrics {
  activeCases: number;
  casesInGracePeriod: number;
  casesPastDue: number;
  recoveredRevenue: number;
  recoveryRatePercent: number;
  currency: string;
}

export interface DunningCaseItem {
  id: number;
  subscriptionId: number;
  customerName: string;
  customerEmail: string;
  overdueAmount: number;
  currency: string;
  failedAttempts: number;
  maxAttempts: number;
  status: 'IN_GRACE_PERIOD' | 'PAST_DUE' | 'RESOLVED' | 'WRITTEN_OFF';
  lastAttemptAt?: string;
  nextRetryAt?: string;
  gracePeriodExpiresAt?: string;
}

export interface CouponMetrics {
  activeCoupons: number;
  totalRedemptions: number;
  totalDiscountGranted: number;
  currency: string;
}

export interface CouponItem {
  id: number;
  code: string;
  description?: string;
  discountType: 'PERCENTAGE' | 'FIXED_AMOUNT';
  discountValue: number;
  currency?: string;
  maxRedemptions?: number;
  currentRedemptions: number;
  validFrom?: string;
  validTo?: string;
  status: 'ACTIVE' | 'DISABLED' | 'EXPIRED';
  audience?: 'ALL' | 'COMPANY' | 'INDIVIDUAL_USER';
  createdAt?: string;
}

export interface CouponRedemptionItem {
  id: number;
  couponCode: string;
  customerName: string;
  customerEmail: string;
  discountApplied: number;
  invoiceNumber?: string;
  redeemedAt: string;
}

export interface BillingSettingsConfig {
  legalCompanyName: string;
  gstin: string;
  panNumber: string;
  sacCode: string;
  cgstRate: number;
  sgstRate: number;
  igstRate: number;
  invoicePrefix: string;
  nextSequenceNumber: number;
  billingEmail: string;
  paymentTerms: string;
  invoiceFooterNotes: string;
  defaultGracePeriodDays: number;
  defaultTrialDays: number;
  maxDunningRetries: number;
  currency: string;
}

export interface TenantQuotaItem {
  companyId: number;
  companyName: string;
  planName: string;
  activeJobsUsed: number;
  activeJobsLimit: number;
  recruiterSeatsUsed: number;
  recruiterSeatsLimit: number;
  resumeViewsUsed: number;
  resumeViewsLimit: number;
  unlimitedJobs?: boolean;
  unlimitedSeats?: boolean;
  unlimitedViews?: boolean;
  updatedAt?: string;
}

export interface BillingNotificationItem {
  id: number;
  recipientEmail: string;
  subject: string;
  templateType: string;
  status: 'DELIVERED' | 'PENDING' | 'FAILED';
  sentAt?: string;
  retryCount: number;
  errorMessage?: string;
  bodyPreview?: string;
}

export interface ReconciliationItem {
  id: number;
  transactionReference: string;
  orderId?: string;
  invoiceNumber?: string;
  gatewayAmount: number;
  ledgerAmount: number;
  difference: number;
  provider: string;
  status: 'MATCHED' | 'DISCREPANCY' | 'RESOLVED';
  reason?: string;
  reconciledAt: string;
}

export interface WebhookEventItem {
  id: number;
  provider: string;
  eventType: string;
  eventId: string;
  status: 'PROCESSED' | 'FAILED' | 'RETRYING';
  attempts: number;
  payloadJson?: string;
  receivedAt: string;
}

export interface PlanComparisonData {
  planA?: { id?: number; name?: string; price?: number; audience?: string };
  planB?: { id?: number; name?: string; price?: number; audience?: string };
  comparisonItems?: Array<{
    featureKey: string;
    displayName?: string;
    category?: string;
    entitlementType?: string;
    planAEnabled?: boolean;
    planALimit?: number;
    planAUnlimited?: boolean;
    planBEnabled?: boolean;
    planBLimit?: number;
    planBUnlimited?: boolean;
    isIdentical?: boolean;
  }>;
  comparisonMatrix?: Array<{
    featureKey: string;
    featureName?: string;
    category?: string;
    planAValue?: string | number | boolean;
    planBValue?: string | number | boolean;
    differenceType?: 'IDENTICAL' | 'DIFFERENT' | 'EXCLUSIVE_A' | 'EXCLUSIVE_B';
  }>;
}

export interface CompanyOverrideItem {
  id: number;
  companyId: number;
  companyName: string;
  featureKey: string;
  featureName: string;
  overrideType: 'GRANT' | 'REVOKE' | 'CUSTOM_LIMIT';
  overrideValue?: string | number;
  reason?: string;
  expiresAt?: string | null;
  createdAt: string;
  createdBy: string;
}

export interface CatalogFeatureItem {
  key: string;
  displayName: string;
  description: string;
  category: string;
  entitlementType: 'BOOLEAN' | 'NUMERIC_LIMIT' | 'STRUCTURED_CONFIG';
  defaultValue?: string | number | boolean;
  isActive: boolean;
}

export interface CacheClusterStats {
  status: string;
  redisVersion?: string;
  usedMemoryBytes: number;
  totalKeys: number;
  hitRatio: number;
  connectedClients: number;
  uptimeSeconds: number;
  keyPrefixes: Array<{ prefix: string; count: number }>;
}

export interface SystemDiagnosticsReport {
  overallHealth: 'HEALTHY' | 'DEGRADED' | 'UNHEALTHY';
  jvmMemoryUsedMb: number;
  jvmMemoryMaxMb: number;
  activeThreads: number;
  dbPoolActiveConnections: number;
  dbPoolMaxConnections: number;
  dbLatencyMs: number;
  cacheLatencyMs: number;
  timestamp: string;
}

export interface MessagingDlqItem {
  id: string;
  queueName: string;
  messageType: string;
  failureReason: string;
  retryAttempts: number;
  failedAt: string;
  payloadPreview?: string;
}

export interface FeatureFlagDefinition {
  id: number;
  key: string;
  name: string;
  description: string;
  enabled: boolean;
  strategy: 'GLOBAL' | 'PERCENTAGE' | 'TARGETED' | 'PERMISSION';
  rolloutPercentage?: number;
  environment: string;
  createdAt: string;
}
