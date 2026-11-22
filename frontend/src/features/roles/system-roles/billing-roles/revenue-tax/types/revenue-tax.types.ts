export interface Asc606WaterfallItem {
  period: string;
  subscriptionRevenue: number;
  servicesRevenue: number;
  deferredAmortization: number;
  recognizedTotal: number;
}

export interface StatutoryTaxNexusItem {
  id: string;
  jurisdiction: string;
  taxType: 'US_SALES_TAX' | 'EU_VAT' | 'INDIA_GST' | 'UK_VAT';
  ratePct: number;
  nexusEstablished: boolean;
  complianceStatus: 'CURRENT' | 'FILING_PENDING';
}

export interface RevenueTaxMetrics {
  monthlyRecognizedRevenueFormatted: string;
  deferredRevenueBalanceFormatted: string;
  activeTaxJurisdictionsCount: number;
  effectiveTaxRatePct: number;
  waterfall: Asc606WaterfallItem[];
  taxNexus: StatutoryTaxNexusItem[];
}
