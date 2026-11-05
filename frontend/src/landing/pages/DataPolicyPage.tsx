import React from 'react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const DataPolicyPage: React.FC = () => {
  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '860px' }}>
      <SectionHeader
        eyebrow="ENTERPRISE DATA GOVERNANCE"
        title="Data Retention & Management Policy"
        subtitle="Standard operating procedures for document lifecycle, backups, and encryption standards."
      />

      <div className="card" style={{ padding: '40px', lineHeight: 1.8, color: 'var(--color-text-secondary)', fontSize: '0.975rem' }}>
        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          1. Data Storage &amp; Encryption Standards
        </h3>
        <p style={{ marginBottom: '20px' }}>
          All customer documents (including PDF resumes, cover letters, and company verification proofs) are stored in isolated encrypted object volumes with strict POSIX permission masks and AES-256 server-side encryption.
        </p>

        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          2. Retention Schedules
        </h3>
        <p style={{ marginBottom: '12px' }}>We enforce deterministic data lifecycles:</p>
        <ul style={{ paddingLeft: '24px', marginBottom: '20px' }}>
          <li><strong>Active Accounts:</strong> Application records and candidate pipelines remain accessible indefinitely while the account is active.</li>
          <li><strong>Archived Applications:</strong> Users can soft-delete or hard-purge archived applications at their discretion.</li>
          <li><strong>Account Deletion:</strong> Upon account closure, all associated records, files, and tokens are permanently scrubbed from production databases within 30 days.</li>
        </ul>

        <h3 style={{ fontSize: '1.3rem', fontWeight: 800, color: 'var(--color-text-primary)', marginBottom: '12px' }}>
          3. Disaster Recovery &amp; Redundancy
        </h3>
        <p>
          Automated daily point-in-time recovery (PITR) backups are maintained in geographically redundant secondary regions with automated integrity verification to ensure continuous business continuity.
        </p>
      </div>
    </main>
  );
};

