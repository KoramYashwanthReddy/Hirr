import React from 'react';
import { XCircle, CheckCircle2 } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const ProblemSolutionSection: React.FC = () => {
  const comparisons = [
    {
      problem: 'Tedious 45-minute application forms that force you to re-type your entire resume line-by-line',
      solution: 'LinkedIn-style 1-click Easy Apply that submits your complete verified profile and portfolio in seconds',
    },
    {
      problem: 'Black-hole applications where resumes vanish forever with chronic recruiter ghosting',
      solution: 'Naukri-style recruiter response SLA guarantees with instant read receipts when hiring teams view your profile',
    },
    {
      problem: 'Vague listings with hidden compensation bands, bait-and-switch titles, and stale requisitions',
      solution: 'Indeed-style transparent verified salary bands and live requisition status across all MNC listings',
    },
    {
      problem: 'Unverified applicant queues where your qualifications are buried beneath thousands of random resumes',
      solution: 'Verified Career Passport with cryptographically verified skills that jump straight to the recruiter shortlist',
    },
  ];

  return (
    <section className="problem-solution" id="why-hirr" style={{ padding: '72px 0' }}>
      <div className="container">
        <SectionHeader
          eyebrow="WHY CANDIDATES CHOOSE HIRR"
          title="Traditional job applications are broken. We fixed them."
          subtitle="Stop spending hours filling out repetitive forms and waiting months for responses that never come."
        />

        <div style={{ maxWidth: '960px', margin: '0 auto', display: 'flex', flexDirection: 'column', gap: '14px' }}>
          {comparisons.map((item, idx) => (
            <div
              key={idx}
              className="card"
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))',
                gap: '20px',
                padding: '24px',
                borderRadius: '12px',
                border: '1px solid #E5E7EB',
                background: '#FFFFFF',
                alignItems: 'center',
                boxShadow: '0 2px 6px rgba(0, 0, 0, 0.03)',
              }}
            >
              <div style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <XCircle size={18} style={{ color: '#EF4444', flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <div style={{ fontSize: '0.75rem', fontWeight: 700, color: '#EF4444', textTransform: 'uppercase', marginBottom: '4px' }}>
                    The Old Way
                  </div>
                  <div style={{ color: '#6B7280', fontSize: '0.875rem', lineHeight: 1.5 }}>{item.problem}</div>
                </div>
              </div>

              <div style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <CheckCircle2 size={18} style={{ color: '#10B981', flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <div style={{ fontSize: '0.75rem', fontWeight: 700, color: '#059669', textTransform: 'uppercase', marginBottom: '4px' }}>
                    The Hirr Way
                  </div>
                  <div style={{ color: '#0F172A', fontWeight: 600, fontSize: '0.875rem', lineHeight: 1.5 }}>
                    {item.solution}
                  </div>
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
};
