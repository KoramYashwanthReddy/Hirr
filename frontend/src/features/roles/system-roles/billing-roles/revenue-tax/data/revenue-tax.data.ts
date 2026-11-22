import { RevenueTaxMetrics } from '../types/revenue-tax.types';

export const DEFAULT_REVENUE_TAX_METRICS: RevenueTaxMetrics = {
  monthlyRecognizedRevenueFormatted: '$368,900',
  deferredRevenueBalanceFormatted: '$1,240,500',
  activeTaxJurisdictionsCount: 42,
  effectiveTaxRatePct: 8.4,
  waterfall: [
    {
      period: '2026-Q1',
      subscriptionRevenue: 980000,
      servicesRevenue: 45000,
      deferredAmortization: 82000,
      recognizedTotal: 1107000,
    },
    {
      period: '2026-Q2',
      subscriptionRevenue: 1040000,
      servicesRevenue: 62000,
      deferredAmortization: 91000,
      recognizedTotal: 1193000,
    },
    {
      period: '2026-Q3',
      subscriptionRevenue: 1120000,
      servicesRevenue: 78000,
      deferredAmortization: 98000,
      recognizedTotal: 1296000,
    },
  ],
  taxNexus: [
    {
      id: 'tx-us-ca',
      jurisdiction: 'United States — California (CDTFA)',
      taxType: 'US_SALES_TAX',
      ratePct: 7.25,
      nexusEstablished: true,
      complianceStatus: 'CURRENT',
    },
    {
      id: 'tx-us-ny',
      jurisdiction: 'United States — New York (DTF)',
      taxType: 'US_SALES_TAX',
      ratePct: 8.875,
      nexusEstablished: true,
      complianceStatus: 'CURRENT',
    },
    {
      id: 'tx-eu-de',
      jurisdiction: 'European Union — Germany (USt)',
      taxType: 'EU_VAT',
      ratePct: 19.0,
      nexusEstablished: true,
      complianceStatus: 'FILING_PENDING',
    },
    {
      id: 'tx-in-ka',
      jurisdiction: 'India — Karnataka (CGST+SGST)',
      taxType: 'INDIA_GST',
      ratePct: 18.0,
      nexusEstablished: true,
      complianceStatus: 'CURRENT',
    },
  ],
};
