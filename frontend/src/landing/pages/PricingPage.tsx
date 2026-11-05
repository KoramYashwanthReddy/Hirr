import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { Check, ArrowRight } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

interface PricingPageProps {
  onOpenRegister: () => void;
}

interface PlanDisplay {
  id: string;
  name: string;
  badge: string;
  price: string;
  period: string;
  description: string;
  cta: string;
  popular: boolean;
  isContact?: boolean;
  features: string[];
}

const DEFAULT_PLANS: PlanDisplay[] = [
  {
    id: 'FREE',
    name: 'Free / Starter',
    badge: 'FREE FOREVER',
    price: '₹1',
    period: 'token',
    description: 'Essential tracking tools for active job seekers starting their search.',
    cta: 'Get Started Free',
    popular: false,
    features: [
      'Up to 50 active job applications',
      'Visual drag-and-drop Kanban board',
      'Basic interview calendar view',
      'Standard document storage (5 resumes)',
      'Community knowledge base access',
    ],
  },
  {
    id: 'PREMIUM',
    name: 'Premium Candidate',
    badge: 'MOST POPULAR',
    price: '₹5',
    period: '/mo',
    description: 'Advanced automation, salary intelligence, and analytics for serious professionals.',
    cta: 'Upgrade to Premium',
    popular: true,
    features: [
      'Unlimited job applications & archives',
      'Automated calendar sync (Google & Outlook)',
      'Salary benchmark & percentile intelligence',
      'Resume versioning & A/B performance tracking',
      'Ghost recruiter & fraud detection guard',
      'Export application history (CSV/JSON)',
      'Priority email & chat support',
    ],
  },
  {
    id: 'PRO',
    name: 'Pro Organization / ATS',
    badge: 'ENTERPRISE',
    price: '₹15',
    period: '/mo',
    description: 'Collaborative recruitment suite for hiring teams, recruiters, and companies.',
    cta: 'Upgrade to Pro ATS',
    popular: false,
    isContact: false,
    features: [
      'Multi-seat recruiter & hiring manager seats',
      'Verified job requisition publishing',
      'Structured candidate evaluation scorecards',
      'Automated webhook delivery & REST API',
      'SOC2 Type II & GDPR compliance reports',
      'Dedicated customer success architect',
    ],
  },
];

export const PricingPage: React.FC<PricingPageProps> = ({ onOpenRegister }) => {
  const [annualBilling, setAnnualBilling] = useState(false);
  const [plans, setPlans] = useState<PlanDisplay[]>(DEFAULT_PLANS);

  useEffect(() => {
    // Dynamically load canonical plan definitions from authoritative backend API
    fetch('/api/v1/plans?audience=INDIVIDUAL_USER')
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then((data) => {
        const remotePlans = data?.data || data;
        if (Array.isArray(remotePlans) && remotePlans.length > 0) {
          // Reconcile dynamic plans if available
          setPlans((prevPlans) =>
            prevPlans.map((p) => {
              const matched = remotePlans.find((rp: any) =>
                (rp.planCode || rp.code || '').toUpperCase() === p.id.toUpperCase()
              );
              if (matched) {
                const currency = matched.currency || 'INR';
                const symbol = currency === 'INR' ? '₹' : (matched.currencySymbol || '₹');
                const priceVal = matched.priceInr || matched.amount || matched.price;
                return {
                  ...p,
                  price: priceVal !== undefined ? `${symbol}${priceVal}` : p.price,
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
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px' }}>
      <SectionHeader
        eyebrow="TRANSPARENT PRICING"
        title="Predictable plans for every career stage."
        subtitle="Start free and upgrade seamlessly as your interview schedule and career demands grow."
      />

      {/* Billing Interval Toggle */}
      <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: '14px', marginBottom: '48px' }}>
        <span style={{ fontWeight: !annualBilling ? 700 : 500, color: !annualBilling ? 'var(--color-text-primary)' : 'var(--color-text-muted)' }}>
          Monthly Billing
        </span>
        <button
          type="button"
          onClick={() => setAnnualBilling(!annualBilling)}
          style={{
            width: '52px',
            height: '28px',
            borderRadius: '14px',
            backgroundColor: annualBilling ? 'var(--color-primary)' : '#CBD5E1',
            border: 'none',
            cursor: 'pointer',
            position: 'relative',
            padding: '2px',
            transition: 'background-color 0.2s',
          }}
          aria-label="Toggle annual billing discount"
        >
          <div
            style={{
              width: '24px',
              height: '24px',
              borderRadius: '50%',
              backgroundColor: '#FFFFFF',
              transform: annualBilling ? 'translateX(24px)' : 'translateX(0)',
              transition: 'transform 0.2s ease',
            }}
          />
        </button>
        <span style={{ fontWeight: annualBilling ? 700 : 500, color: annualBilling ? 'var(--color-text-primary)' : 'var(--color-text-muted)', display: 'flex', alignItems: 'center', gap: '6px' }}>
          Annual Billing
          <span style={{ fontSize: '0.75rem', fontWeight: 700, padding: '2px 8px', borderRadius: '10px', background: '#DCFCE7', color: '#15803D' }}>
            SAVE 20%
          </span>
        </span>
      </div>

      {/* Pricing Cards Grid */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '28px', maxWidth: '1120px', margin: '0 auto 72px auto' }}>
        {plans.map((plan) => (
          <div
            key={plan.id}
            className="capability-card"
            style={{
              display: 'flex',
              flexDirection: 'column',
              padding: '36px',
              borderRadius: 'var(--radius-xl, 24px)',
              position: 'relative',
              borderColor: plan.popular ? 'var(--color-primary)' : 'var(--color-border)',
              boxShadow: plan.popular ? 'var(--shadow-preview)' : 'var(--shadow-sm)',
              background: 'var(--color-surface, #ffffff)',
            }}
          >
            {plan.badge && (
              <span
                className="badge-pill"
                style={{
                  alignSelf: 'flex-start',
                  marginBottom: '16px',
                  background: plan.popular ? '#EFF6FF' : 'var(--color-bg-alt)',
                  color: plan.popular ? '#2563EB' : 'var(--color-text-secondary)',
                  border: plan.popular ? '1px solid #BFDBFE' : '1px solid var(--color-border)',
                }}
              >
                {plan.badge}
              </span>
            )}

            <h3 style={{ fontSize: '1.5rem', fontWeight: 800, marginBottom: '8px' }}>{plan.name}</h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.925rem', marginBottom: '24px', minHeight: '44px' }}>
              {plan.description}
            </p>

            <div style={{ display: 'flex', alignItems: 'baseline', gap: '4px', marginBottom: '28px' }}>
              <span style={{ fontSize: '2.75rem', fontWeight: 900, color: 'var(--color-text-primary)' }}>
                {(() => {
                  const num = parseFloat(plan.price.replace(/[^0-9.]/g, ''));
                  if (isNaN(num) || num <= 1) return plan.price;
                  if (annualBilling) {
                    const discounted = Math.round(num * 0.8);
                    return `₹${discounted}`;
                  }
                  return `₹${num}`;
                })()}
              </span>
              <span style={{ fontSize: '1rem', color: 'var(--color-text-muted)' }}>
                {annualBilling && !plan.price.includes('token') ? '/mo (billed annually)' : plan.period}
              </span>
            </div>

            {plan.isContact ? (
              <Link to="/contact" className="btn btn-secondary btn-lg" style={{ width: '100%', textAlign: 'center', marginBottom: '32px', textDecoration: 'none' }}>
                {plan.cta}
              </Link>
            ) : (
              <button
                type="button"
                className={`btn ${plan.popular ? 'btn-primary' : 'btn-secondary'} btn-lg`}
                style={{ width: '100%', marginBottom: '32px' }}
                onClick={onOpenRegister}
              >
                {plan.cta}
              </button>
            )}

            <div style={{ borderTop: '1px solid var(--color-border)', paddingTop: '24px', marginTop: 'auto' }}>
              <div style={{ fontSize: '0.85rem', fontWeight: 700, textTransform: 'uppercase', color: 'var(--color-text-muted)', marginBottom: '16px' }}>
                Included Capabilities
              </div>
              <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'flex', flexDirection: 'column', gap: '12px' }}>
                {plan.features.map((feat, fidx) => (
                  <li key={fidx} style={{ display: 'flex', alignItems: 'flex-start', gap: '10px', fontSize: '0.9rem', color: 'var(--color-text-secondary)' }}>
                    <Check size={18} style={{ color: '#10B981', flexShrink: 0, marginTop: '2px' }} />
                    <span>{feat}</span>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        ))}
      </div>

      {/* Enterprise Workspace Callout */}
      <div
        className="card"
        style={{
          maxWidth: '1120px',
          margin: '0 auto',
          padding: '36px',
          background: 'linear-gradient(135deg, #EFF6FF 0%, #FFFFFF 100%)',
          border: '1px solid #BFDBFE',
          borderRadius: 'var(--radius-lg, 16px)',
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          flexWrap: 'wrap',
          gap: '24px',
        }}
      >
        <div style={{ maxWidth: '640px' }}>
          <h4 style={{ fontSize: '1.4rem', fontWeight: 800, marginBottom: '8px', color: '#1E3A8A' }}>
            Need to register an Organization Workspace?
          </h4>
          <p style={{ color: '#3B82F6', fontSize: '0.975rem', lineHeight: '1.6' }}>
            HirrApp provides enterprise organization onboarding with company domain verification, team seats, and multi-user recruitment pipelines.
          </p>
        </div>
        <Link to="/company-register" className="btn btn-primary btn-lg" style={{ display: 'inline-flex', alignItems: 'center', gap: '8px', textDecoration: 'none' }}>
          Register Company Workspace <ArrowRight size={18} />
        </Link>
      </div>
    </main>
  );
};

