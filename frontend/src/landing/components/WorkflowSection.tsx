import React from 'react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const WorkflowSection: React.FC = () => {
  const steps = [
    {
      step: '01',
      title: 'Discover Verified Roles',
      desc: 'Search high-impact engineering and tech requisitions from verified Fortune 500 tech companies with transparent salary ranges.',
    },
    {
      step: '02',
      title: '1-Click Easy Apply',
      desc: 'Submit your application instantly using your verified profile, cryptographic skill credentials, and tailored resume.',
    },
    {
      step: '03',
      title: 'Live Application Tracking',
      desc: 'Receive real-time read receipts when the hiring team opens your resume, backed by guaranteed 24–48h recruiter response SLAs.',
    },
    {
      step: '04',
      title: 'Interview & Offer',
      desc: 'Sync calendar rounds directly with technical interviewers, review interview scorecards, and negotiate competitive MNC compensation.',
    },
  ];

  return (
    <section className="how-it-works" id="how-it-works" style={{ padding: '72px 0', background: '#FAFAFA' }}>
      <div className="container">
        <SectionHeader
          eyebrow="APPLICATION LIFECYCLE"
          title="From discovery to verified offer in 4 steps."
          subtitle="A structured application journey designed to eliminate black holes, endless forms, and recruiter ghosting."
        />

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))', gap: '20px' }}>
          {steps.map((item, idx) => (
            <div
              key={idx}
              className="card"
              style={{
                padding: '28px',
                borderRadius: '12px',
                border: '1px solid #E5E7EB',
                background: '#FFFFFF',
                boxShadow: '0 2px 6px rgba(0, 0, 0, 0.03)',
                position: 'relative',
              }}
            >
              <div
                style={{
                  fontSize: '1.5rem',
                  fontWeight: 900,
                  color: '#0F172A',
                  opacity: 0.15,
                  lineHeight: 1,
                  marginBottom: '12px',
                }}
              >
                {item.step}
              </div>
              <h3 style={{ fontSize: '1.05rem', fontWeight: 700, marginBottom: '8px', color: '#0F172A' }}>
                {item.title}
              </h3>
              <p style={{ color: '#4B5563', fontSize: '0.875rem', lineHeight: '1.55' }}>
                {item.desc}
              </p>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
};
