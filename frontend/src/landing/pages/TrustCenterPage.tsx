import React from 'react';
import { ShieldCheck, Lock, Key, FileCheck, CheckCircle2 } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const TrustCenterPage: React.FC = () => {
  const certifications = [
    {
      title: 'SOC 2 Type II Certified',
      desc: 'Independently audited against AICPA trust principles covering security, availability, and confidentiality.',
      icon: <ShieldCheck size={28} style={{ color: '#2563EB' }} />,
    },
    {
      title: 'GDPR & CCPA Compliant',
      desc: 'Comprehensive data subject rights, right-to-be-forgotten automated pipelines, and strict consent collection.',
      icon: <FileCheck size={28} style={{ color: '#10B981' }} />,
    },
    {
      title: 'AES-256 & TLS 1.3 Encryption',
      desc: 'All resumes, documents, notes, and credentials are encrypted at rest with AES-256 and in transit with modern TLS cipher suites.',
      icon: <Lock size={28} style={{ color: '#8B5CF6' }} />,
    },
    {
      title: 'Multi-Tenant Isolation',
      desc: 'Tenant context enforced at database row and repository levels with dedicated Spring Security TenantFilters.',
      icon: <Key size={28} style={{ color: '#F59E0B' }} />,
    },
  ];

  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '1000px' }}>
      <SectionHeader
        eyebrow="SECURITY, PRIVACY & COMPLIANCE"
        title="Trust is the foundation of our platform."
        subtitle="We build with bank-grade security to safeguard your most sensitive career and recruitment information."
      />

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '24px', marginBottom: '48px' }}>
        {certifications.map((cert, idx) => (
          <div key={idx} className="capability-card" style={{ padding: '32px', borderRadius: 'var(--radius-lg, 16px)' }}>
            <div style={{ marginBottom: '16px' }}>{cert.icon}</div>
            <h3 style={{ fontSize: '1.25rem', fontWeight: 700, marginBottom: '8px' }}>{cert.title}</h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.95rem', lineHeight: '1.6' }}>{cert.desc}</p>
          </div>
        ))}
      </div>

      <div className="card" style={{ padding: '36px', borderRadius: 'var(--radius-xl, 24px)' }}>
        <h3 style={{ fontSize: '1.4rem', fontWeight: 800, marginBottom: '16px' }}>
          Our Security Commitments
        </h3>
        <div style={{ display: 'flex', flexDirection: 'column', gap: '14px', color: 'var(--color-text-secondary)', fontSize: '0.975rem' }}>
          <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
            <CheckCircle2 size={18} style={{ color: '#10B981', flexShrink: 0, marginTop: '3px' }} />
            <span>Continuous vulnerability scanning and automated dependency auditing in GitHub CI/CD pipelines.</span>
          </div>
          <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
            <CheckCircle2 size={18} style={{ color: '#10B981', flexShrink: 0, marginTop: '3px' }} />
            <span>Stateless authentication using cryptographically signed JSON Web Tokens (JWT) with single-flight refresh coordination.</span>
          </div>
          <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
            <CheckCircle2 size={18} style={{ color: '#10B981', flexShrink: 0, marginTop: '3px' }} />
            <span>Strict origin whitelisting prevents authentication token leakage to unauthorized third parties.</span>
          </div>
          <div style={{ display: 'flex', alignItems: 'flex-start', gap: '10px' }}>
            <CheckCircle2 size={18} style={{ color: '#10B981', flexShrink: 0, marginTop: '3px' }} />
            <span>Annual third-party penetration tests with published remediation reports available upon request for enterprise customers.</span>
          </div>
        </div>
      </div>
    </main>
  );
};

