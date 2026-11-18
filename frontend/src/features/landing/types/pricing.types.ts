export interface PlanDisplay {
  id: 'FREE' | 'PREMIUM' | 'PRO' | string;
  name: string;
  badge: string;
  price: string;
  period: string;
  description: string;
  cta: string;
  popular: boolean;
  isContact?: boolean;
  features: string[];
  gstApplicable?: boolean;
  sacCode?: string;
  monthlyInr?: number;
  annualInr?: number;
}

export interface FeatureMatrixCategory {
  category: string;
  rows: {
    feature: string;
    description?: string;
    free: boolean | string;
    pro: boolean | string;
    enterprise: boolean | string;
  }[];
}

export interface IndiaTaxCalculation {
  baseAmount: number;
  cgst: number;
  sgst: number;
  igst: number;
  totalGst: number;
  totalPayable: number;
  sacCode: string;
}
