import React from 'react';
import { Link } from 'react-router-dom';
import { Building2, Users2, ShieldCheck, FileSpreadsheet, ArrowRight, CheckCircle2 } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const OrganizationPage: React.FC = () => {
  const features = [
    {
      icon: <Users2 size={26} style={{ color: '#2563EB' }} />,
      title: 'Multi-Role Team Seats',
      desc: 'Seamless collaboration across Company Owners, Administrators, Recruiters, Hiring Managers, and Interviewers with strict RBAC boundary enforcement.',
    },
    {
      icon: <FileSpreadsheet size={26} style={{ color: '#10B981' }} />,
      title: 'Structured Interview Scorecards',
      desc: 'Standardize evaluations with rubric-based scorecards, objective criteria, and blind feedback collection to minimize cognitive bias.',
    },
    {
      icon: <ShieldCheck size={26} style={{ color: '#8B5CF6' }} />,
      title: 'Verified Corporate Identity',
      desc: 'Secure domain validation and automated company legitimacy checks to build candidate trust and prevent counterfeit job postings.',
    },
    {
      icon: <Building2 size={26} style={{ color: '#F59E0B' }} />,
      title: 'Department & Requisition Ownership',
      desc: 'Organize hiring by department, budget code, and hiring manager with automated requisition approval workflows and audit trails.',
    },
  ];

  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px' }}>
      <SectionHeader
        eyebrow="ENTERPRISE WORKSPACE"
        title="Modern collaborative hiring for forward-thinking organizations."
        subtitle="Transform how your company discovers, evaluates, and hires top talent with a high-velocity, structured recruitment platform."
      />

      {/* Hero CTA Card */}
      <div
        className="card"
        style={{
          maxWidth: '1000px',
          margin: '0 auto 64px auto',
          padding: '48px',
          background: 'linear-gradient(135deg, #0F172A 0%, #1E293B 100%)',
          color: '#FFFFFF',
          borderRadius: 'var(--radius-xl, 24px)',
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))',
          gap: '32px',
          alignItems: 'center',
        }}
      >
        <div>
          <span className="badge-pill" style={{ background: 'rgba(37,99,235,0.3)', color: '#93C5FD', border: '1px solid #3B82F6', marginBottom: '16px', display: 'inline-block' }}>
            ORGANIZATION PORTAL
          </span>
          <h3 style={{ fontSize: '2rem', fontWeight: 800, marginBottom: '16px', color: '#FFFFFF' }}>
            Set up your Organization in minutes.
          </h3>
          <p style={{ color: '#94A3B8', fontSize: '1rem', lineHeight: '1.6', marginBottom: '28px' }}>
            Invite hiring managers, sync interview calendars, and configure structured interview scorecards with zero IT overhead.
          </p>
          <Link to="/company-register" className="btn btn-primary btn-lg" style={{ display: 'inline-flex', alignItems: 'center', gap: '8px', textDecoration: 'none' }}>
            Register Organization Workspace <ArrowRight size={18} />
          </Link>
        </div>

        <div style={{ background: 'rgba(255,255,255,0.05)', padding: '24px', borderRadius: 'var(--radius-lg, 16px)', border: '1px solid rgba(255,255,255,0.1)' }}>
          <div style={{ fontSize: '0.9rem', fontWeight: 700, color: '#93C5FD', marginBottom: '16px', textTransform: 'uppercase' }}>
            Enterprise Benefits Included
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', fontSize: '0.9rem', color: '#E2E8F0' }}>
              <CheckCircle2 size={18} style={{ color: '#10B981' }} />
              <span>Unlimited Active Requisitions</span>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', fontSize: '0.9rem', color: '#E2E8F0' }}>
              <CheckCircle2 size={18} style={{ color: '#10B981' }} />
              <span>Company Branded Career Portal</span>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', fontSize: '0.9rem', color: '#E2E8F0' }}>
              <CheckCircle2 size={18} style={{ color: '#10B981' }} />
              <span>Real-time Candidate Pipeline Sync</span>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', fontSize: '0.9rem', color: '#E2E8F0' }}>
              <CheckCircle2 size={18} style={{ color: '#10B981' }} />
              <span>Audit Logging & SOC2 Governance</span>
            </div>
          </div>
        </div>
      </div>

      {/* Feature Grid */}
      <div style={{ maxWidth: '1040px', margin: '0 auto' }}>
        <h3 style={{ fontSize: '1.75rem', fontWeight: 800, textAlign: 'center', marginBottom: '36px' }}>
          Designed for high-impact talent acquisition
        </h3>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '24px' }}>
          {features.map((feat, idx) => (
            <div key={idx} className="capability-card" style={{ padding: '28px', borderRadius: 'var(--radius-lg, 16px)' }}>
              <div style={{ marginBottom: '16px' }}>{feat.icon}</div>
              <h4 style={{ fontSize: '1.2rem', fontWeight: 700, marginBottom: '8px' }}>{feat.title}</h4>
              <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.925rem', lineHeight: '1.6' }}>{feat.desc}</p>
            </div>
          ))}
        </div>
      </div>
    </main>
  );
};

