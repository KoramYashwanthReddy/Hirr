import React from 'react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const TermsPage: React.FC = () => {
  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '860px' }}>
      <SectionHeader
        eyebrow="LEGAL AGREEMENTS"
        title="Terms of Service"
        subtitle="Last revised: October 2026 &bull; HirrApp Enterprise Platform"
      />

      <div className="card" style={{ padding: '40px', lineHeight: 1.8, color: 'var(--color-text-secondary)', fontSize: '0.975rem' }}>
        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          1. Acceptance of Terms
        </h3>
        <p style={{ marginBottom: '20px' }}>
          By creating an account or accessing HirrApp, you agree to comply with and be bound by these Terms of Service. If you are entering into this agreement on behalf of an organization, you certify that you have the requisite authority.
        </p>

        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          2. Permitted Use &amp; User Conduct
        </h3>
        <p style={{ marginBottom: '12px' }}>Users agree to:</p>
        <ul style={{ paddingLeft: '24px', marginBottom: '20px' }}>
          <li>Provide accurate account information and maintain password confidentiality.</li>
          <li>Never post fraudulent job openings, pyramid marketing schemes, or scrape candidate profiles unlawfully.</li>
          <li>Refrain from attempting to bypass rate limits, internal service boundaries, or multi-tenant isolation barriers.</li>
        </ul>

        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          3. Subscriptions &amp; Billing
        </h3>
        <p style={{ marginBottom: '20px' }}>
          Subscription fees for paid tiers are billed in advance on a recurring monthly or annual basis. You may cancel at any time, with cancellation taking effect at the conclusion of the active billing period.
        </p>

        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          4. Limitation of Liability
        </h3>
        <p>
          To the maximum extent permitted by applicable law, HirrApp Platform Engineering shall not be liable for indirect, incidental, special, consequential, or punitive damages resulting from your use of the platform.
        </p>
      </div>
    </main>
  );
};

