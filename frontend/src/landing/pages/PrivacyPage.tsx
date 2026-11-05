import React from 'react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const PrivacyPage: React.FC = () => {
  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '860px' }}>
      <SectionHeader
        eyebrow="LEGAL & DISCLOSURES"
        title="Privacy Policy"
        subtitle="Last revised: October 2026 &bull; Effective immediately"
      />

      <div className="card" style={{ padding: '40px', lineHeight: 1.8, color: 'var(--color-text-secondary)', fontSize: '0.975rem' }}>
        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          1. Overview and Scope
        </h3>
        <p style={{ marginBottom: '20px' }}>
          HirrApp (&ldquo;we&rdquo;, &ldquo;our&rdquo;, or &ldquo;the Platform&rdquo;) is committed to protecting your privacy. This policy explains what information we collect, how it is used, and the extensive controls you retain over your personal career documents and recruitment data.
        </p>

        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          2. Information We Collect
        </h3>
        <p style={{ marginBottom: '12px' }}>We collect only the information necessary to provide our services:</p>
        <ul style={{ paddingLeft: '24px', marginBottom: '20px' }}>
          <li><strong>Account Data:</strong> Name, work email address, hashed credentials, and optional company affiliations.</li>
          <li><strong>Application Tracking Data:</strong> Job titles, company names, interview stages, notes, and salary ranges entered into your workspace.</li>
          <li><strong>Document Vault Data:</strong> Resumes, cover letters, and portfolios uploaded to your private storage account.</li>
          <li><strong>Calendar Synchronizations:</strong> OAuth tokens necessary to synchronize interview schedules with Google Calendar or Microsoft Outlook.</li>
        </ul>

        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          3. We Never Sell Your Data
        </h3>
        <p style={{ marginBottom: '20px' }}>
          We do not sell, rent, monetize, or broker personal user data, resumes, or application metrics to third-party ad networks, data brokers, or marketing affiliates under any circumstances.
        </p>

        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          4. Data Sovereignty &amp; Right to Erasure
        </h3>
        <p>
          In compliance with GDPR and CCPA, you retain the unrestricted right to export your complete application history or submit an automated account deletion request at any time via your workspace settings.
        </p>
      </div>
    </main>
  );
};

