export interface SubscriptionSummary {
  subscriptionId?: number;
  status?: string;
  planId?: number;
  planName?: string;
  billingInterval?: string;
  currentPrice?: number;
  currency?: string;
  startDate?: string;
  currentPeriodStart?: string;
  currentPeriodEnd?: string;
  renewalDate?: string;
  nextBillingDate?: string;
  trialExpirationDate?: string;
  autoRenew?: boolean;
  isCancelScheduled?: boolean;
  cancelScheduled?: boolean;
  scheduledCancellationAt?: string;
  cancellationEffectiveDate?: string;
  canCancel?: boolean;
  canReverseCancellation?: boolean;
  cancellationReason?: string;
  companyId?: number;
  companyName?: string;
  billingAccountId?: number;
  pendingPlanId?: number;
  pendingPlanName?: string;
  pendingPlanEffectiveDate?: string;
  features?: string[];
  seatCount?: number;
  maxSeats?: number;
}

export interface EligiblePlan {
  planId: number;
  planVersionId?: number;
  name: string;
  code: string;
  description?: string;
  price: number;
  currency: string;
  billingInterval?: string;
  trialPeriodDays?: number;
  isCurrent?: boolean;
  current?: boolean;
  changeType?: 'UPGRADE' | 'DOWNGRADE' | 'SAME_TIER_CROSSGRADE' | string;
  priceDifference?: number;
  maxSeats?: number;
  features?: string[];
  featureLimits?: Record<string, string | number | boolean>;
  recommended?: boolean;
}

export interface SubscriptionHistoryEvent {
  id?: number;
  eventType?: string;
  description?: string;
  previousStatus?: string;
  newStatus?: string;
  createdAt?: string;
}

export interface CancellationPreview {
  effectiveDate?: string;
  refundAmount?: number;
  currency?: string;
  message?: string;
}

export interface QuotaMetricItem {
  metricKey: string;
  displayName?: string;
  featureKey?: string;
  currentUsage: number;
  activeReservations?: number;
  totalConsumed?: number;
  configuredLimit?: number;
  remainingAllowance?: number;
  unlimited: boolean;
  quotaExceeded: boolean;
  nearLimitWarning: boolean;
  percentConsumed?: number;
  enforcementMode?: string;
  measurementUnit?: string;
  periodEnd?: string;
  resetAt?: string;
}

export interface QuotaSummary {
  billingAccountId?: number;
  companyId?: number;
  periodStart?: string;
  periodEnd?: string;
  quotas: QuotaMetricItem[];
}

export interface FeatureAccessItem {
  featureCode?: string;
  featureName?: string;
  category?: string;
  effectiveAccessState?: string;
  accessReason?: string;
  numericLimit?: number | null;
  currentUsage?: number | null;
  includedInPlan?: boolean;
  requiresUpgrade?: boolean;
  requiresAdmin?: boolean;
  // Legacy fallback fields
  featureKey?: string;
  displayName?: string;
  enabled?: boolean;
  limitDescription?: string;
}

export interface SeatInventory {
  planName?: string;
  planTier?: string;
  totalSeats?: number;
  allocatedSeats?: number;
  reservedSeats?: number;
  availableSeats?: number;
  suspendedSeats?: number;
  unlimited?: boolean;
  overAllocated?: boolean;
  overAllocatedCount?: number;
  utilizationPercentage?: number;
  allocationPolicy?: string;
}

export interface SeatAllocation {
  id: number;
  memberId?: number;
  userId?: number;
  memberName?: string;
  memberEmail?: string;
  role?: string;
  status: string;
  allocatedAt?: string;
}

export interface EligibleSeatMember {
  memberId: number;
  userId: number;
  name?: string;
  email: string;
  role?: string;
}

export interface UsageAlertItem {
  alertType?: string;
  severity?: string;
  title?: string;
  message?: string;
  actionUrl?: string;
  actionLabel?: string;
}

export interface UsageRolloverItem {
  id?: number;
  metricKey: string;
  rolloverQuantityGranted?: number;
  rolloverQuantityConsumed?: number;
  remainingQuantity?: number;
  status?: string;
  expiresAt?: string;
}

export interface UsageOverageItem {
  id?: number;
  metricKey: string;
  overageQuantity?: number;
  billableQuantity?: number;
  unitPrice?: number;
  currency?: string;
  totalCharge?: number;
  status?: string;
}

export interface DashboardSubscriptionInfo {
  subscriptionId?: number;
  planName?: string;
  planCode?: string;
  planTier?: string;
  status?: string;
  currentPeriodStart?: string;
  currentPeriodEnd?: string;
  nextBillingDate?: string;
  nextResetDate?: string;
  autoRenew?: boolean;
  inGracePeriod?: boolean;
  gracePeriodEndDate?: string;
  paymentRecoveryActive?: boolean;
}

export interface UsageDashboardSummary {
  billingAccountId?: number;
  companyId?: number;
  companyName?: string;
  subscription?: DashboardSubscriptionInfo | null;
  quotas?: QuotaMetricItem[];
  features?: FeatureAccessItem[];
  seats?: SeatInventory;
  rollovers?: UsageRolloverItem[];
  overages?: UsageOverageItem[];
  alerts?: UsageAlertItem[];
  dataFreshnessTimestamp?: string;
}

export interface InvoiceLineItem {
  id?: number;
  description?: string;
  quantity?: number;
  unitPrice?: number;
  amount?: number;
}

export interface InvoiceDetail {
  id: number;
  invoiceNumber?: string;
  status?: string;
  paymentStatus?: string;
  invoiceDate?: string;
  dueDate?: string;
  periodStart?: string;
  periodEnd?: string;
  currency?: string;
  subtotal?: number;
  discountAmount?: number;
  taxableSubtotal?: number;
  taxRate?: number;
  taxLabel?: string;
  taxAmount?: number;
  creditsApplied?: number;
  totalAmount?: number;
  amountPaid?: number;
  amountRefunded?: number;
  amountDue?: number;
  formattedTotal?: string;
  formattedPaid?: string;
  formattedDue?: string;
  customerName?: string;
  customerEmail?: string;
  billingAddress?: string;
  customerTaxId?: string;
  sellerLegalName?: string;
  sellerTaxId?: string;
  sellerAddress?: string;
  documentStatus?: string;
  lines?: InvoiceLineItem[];
  createdAt?: string;
}

export interface CustomerTransaction {
  id: number;
  transactionNo?: string;
  transactionType?: string;
  planName?: string;
  amount?: number;
  currency?: string;
  provider?: string;
  providerOrderId?: string;
  providerPaymentId?: string;
  status?: string;
  failureReason?: string;
  invoiceNumber?: string;
  refunded?: boolean;
  refundedAmount?: number;
  createdAt?: string;
}

export interface CouponValidationResult {
  valid: boolean;
  code?: string;
  name?: string;
  discountType?: string;
  discountValue?: number;
  originalAmount?: number;
  discountAmount?: number;
  finalAmount?: number;
  currency?: string;
  rejectionReason?: string;
}

export interface AvailableCoupon {
  code: string;
  name: string;
  description?: string;
  discountType?: string;
  discountValue?: number;
  currency?: string;
  minPurchaseAmount?: number;
  validUntil?: string;
  eligible: boolean;
  discountAmount?: number;
  finalAmount?: number;
  rejectionReason?: string;
}

export interface CouponRedemption {
  id?: number;
  couponCode?: string;
  discountAmount?: number;
  currency?: string;
  status?: string;
  redeemedAt?: string;
}

export interface TaxPreviewResult {
  jurisdictionName?: string;
  taxableAmount?: number;
  effectiveTaxRate?: number;
  totalTaxAmount?: number;
  finalTotalAmount?: number;
  currency?: string;
}

export interface PaymentVerificationResult {
  verified: boolean;
  transactionNo?: string;
  providerPaymentId?: string;
  status?: string;
  subscriptionId?: number;
  subscriptionStatus?: string;
  invoiceId?: number;
  invoiceNo?: string;
  message?: string;
}

export interface TaxProfile {
  id?: number;
  billingAccountId?: number;
  companyId?: number;
  legalName?: string;
  countryCode?: string;
  stateRegionCode?: string;
  city?: string;
  postalCode?: string;
  addressLine1?: string;
  maskedTaxId?: string;
  taxIdType?: string;
  taxRegistrationStatus?: string;
  customerClassification?: string;
  exemptionCertificateNumber?: string;
  verifiedAt?: string;
}

export interface TaxProfileUpdatePayload {
  legalName: string;
  countryCode: string;
  stateRegionCode?: string;
  city?: string;
  postalCode?: string;
  addressLine1?: string;
  taxId?: string;
  taxIdType?: string;
}

export interface LedgerJournalEntry {
  id?: number | string;
  journalNumber?: string;
  description?: string;
  sourceModule?: string;
  type?: string;
  totalDebitAmount?: number;
  amount?: number;
  currency?: string;
  postingStatus?: string;
  status?: string;
  createdAt?: string;
}

export interface PlanChangePreview {
  subscriptionId: number;
  currentPlanId?: number;
  currentPlanName?: string;
  currentPrice?: number;
  targetPlanId: number;
  targetPlanName?: string;
  targetPrice?: number;
  currency?: string;
  changeType?: string;
  timing?: string;
  effectiveDate?: string;
  proratedUnusedAmount?: number;
  proratedChargeAmount?: number;
  netAmountDue?: number;
  creditAmount?: number;
  paymentRequired?: boolean;
}

export interface CheckoutOrderResponse {
  transactionNo?: string;
  internalTransactionId?: number;
  provider?: string;
  providerOrderId: string;
  amount?: number;
  discountAmount?: number;
  finalAmount: number;
  currency: string;
  checkoutKeyId?: string;
  planName?: string;
  billingInterval?: string;
}
