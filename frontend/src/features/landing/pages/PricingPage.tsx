import React, { useState, useEffect } from 'react';
import type { PlanDisplay } from '../types/pricing.types';
import { PricingHero } from '../components/pricing/PricingHero';
import { PricingCardsGrid } from '../components/pricing/PricingCardsGrid';
import { PricingTaxComplianceBanner } from '../components/pricing/PricingTaxComplianceBanner';
import { PricingFeatureMatrix } from '../components/pricing/PricingFeatureMatrix';
import { PricingFaqSection } from '../components/pricing/PricingFaqSection';
import { PricingEnterpriseBanner } from '../components/pricing/PricingEnterpriseBanner';

interface PricingPageProps {
  onOpenRegister: () => void;
}

interface BackendPlanDto {
  planCode?: string;
  code?: string;
  currency?: string;
  currencySymbol?: string;
  priceInr?: number;
  amount?: number;
  price?: number;
}

const DEFAULT_PLANS: PlanDisplay[] = [
  {
    id: 'FREE',
    name: 'Free / Starter',
    badge: 'STARTER FOREVER',
    price: '₹0',
    period: 'forever',
    description: 'Essential tracking tools for active job seekers starting their career search.',
    cta: 'Get Started Free',
    popular: false,
    monthlyInr: 0,
    annualInr: 0,
    gstApplicable: false,
    features: [
      'Up to 50 active job applications',
      'Visual drag-and-drop Kanban board',
      'Basic interview calendar view',
      'Standard document storage (5 resumes)',
      'Community knowledge base access',
      'Local currency ₹ INR tracking',
    ],
  },
  {
    id: 'PREMIUM',
    name: 'Pro Candidate',
    badge: 'MOST POPULAR',
    price: '₹499',
    period: '/mo',
    description: 'AI resume scoring, salary intelligence, and automated calendar sync.',
    cta: 'Upgrade to Pro',
    popular: true,
    monthlyInr: 499,
    annualInr: 399,
    gstApplicable: true,
    sacCode: '998314',
    features: [
      'Unlimited job applications & archives',
      'Automated Google & Outlook calendar sync',
      'Salary benchmark & percentile intelligence',
      'Resume versioning & ATS score optimizer',
      'Ghost recruiter & fraud detection guard',
      'Export application history (CSV/JSON)',
      'Priority email & in-app chat support',
    ],
  },
  {
    id: 'PRO',
    name: 'Pro Organization / ATS',
    badge: 'ENTERPRISE READY',
    price: '₹2,999',
    period: '/mo',
    description: 'Collaborative recruitment suite for hiring teams, company owners, and agencies.',
    cta: 'Register Workspace',
    popular: false,
    isContact: false,
    monthlyInr: 2999,
    annualInr: 2399,
    gstApplicable: true,
    sacCode: '998314',
    features: [
      '15 collaborative recruiter & manager seats',
      'Verified job requisition publishing',
      'Structured candidate evaluation scorecards',
      'Automated webhook delivery & REST API',
      'GST B2B tax invoice with Input Tax Credit (ITC)',
      'SOC 2 Type II & DPDP Act 2023 compliance',
      'Dedicated customer success architect',
    ],
  },
];

export const PricingPage: React.FC<PricingPageProps> = ({ onOpenRegister }) => {
  const [audience, setAudience] = useState<'CANDIDATE' | 'ORGANIZATION'>('CANDIDATE');
  const [annualBilling, setAnnualBilling] = useState(false);
  const [plans, setPlans] = useState<PlanDisplay[]>(DEFAULT_PLANS);

  useEffect(() => {
    // Dynamically load canonical plan definitions from authoritative backend API
    fetch('/api/v1/plans?audience=INDIVIDUAL_USER')
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then((data: { data?: BackendPlanDto[] } | BackendPlanDto[]) => {
        const remotePlans: BackendPlanDto[] = Array.isArray(data) ? data : data?.data || [];
        if (remotePlans.length > 0) {
          setPlans((prevPlans) =>
            prevPlans.map((p) => {
              const matched = remotePlans.find(
                (rp) => (rp.planCode || rp.code || '').toUpperCase() === p.id.toUpperCase()
              );
              if (matched) {
                const currency = matched.currency || 'INR';
                const symbol = currency === 'INR' ? '₹' : (matched.currencySymbol || '₹');
                const priceVal = matched.priceInr ?? matched.amount ?? matched.price;
                return {
                  ...p,
                  price: priceVal !== undefined ? `${symbol}${priceVal}` : p.price,
                  monthlyInr: priceVal !== undefined ? Number(priceVal) : p.monthlyInr,
                };
              }
              return p;
            })
          );
        }
      })
      .catch(() => {
        // Fallback safely to approved platform canonical plans in INR
      });
  }, []);

  return (
    <main id="main-content" className="w-full bg-gradient-to-b from-slate-50/60 via-white to-slate-50/60 py-12 sm:py-16 md:py-20 px-4 sm:px-6 lg:px-8">
      {/* Hero & Toggle Section */}
      <PricingHero
        audience={audience}
        setAudience={setAudience}
        annualBilling={annualBilling}
        setAnnualBilling={setAnnualBilling}
      />

      {/* 3-Tier Enterprise Card Grid */}
      <PricingCardsGrid
        plans={plans}
        annualBilling={annualBilling}
        onOpenRegister={onOpenRegister}
      />

      {/* Govt. of India Tax & Regulatory Framework (SAC 998314 & RBI) */}
      <PricingTaxComplianceBanner />

      {/* Feature Comparison Matrix */}
      <PricingFeatureMatrix />

      {/* Indian Tax & Billing FAQs */}
      <PricingFaqSection />

      {/* Enterprise Organization Callout Banner */}
      <PricingEnterpriseBanner />
    </main>
  );
};

export default PricingPage;
