import React from 'react';
import { FileCode, FileSpreadsheet, Mail, Download } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const TemplatesPage: React.FC = () => {
  const templates = [
    {
      type: 'Job Description',
      title: 'Staff Distributed Systems Engineer',
      format: 'Markdown & DOCX',
      icon: <FileCode size={24} style={{ color: '#2563EB' }} />,
      desc: 'Complete role specification including core competencies, high-scale deliverables, tech stack requirements, and transparent compensation bands.',
    },
    {
      type: 'Evaluation Rubric',
      title: 'Senior Architecture Interview Scorecard',
      format: 'Google Sheet & PDF',
      icon: <FileSpreadsheet size={24} style={{ color: '#10B981' }} />,
      desc: 'Standardized 4-level evaluation matrix (Below, Meets, Exceeds, Exceptional) across trade-off analysis, failure recovery, and observability.',
    },
    {
      type: 'Email Template',
      title: 'Recruiter Follow-up & Commitment Reminder',
      format: 'Text & Markdown',
      icon: <Mail size={24} style={{ color: '#8B5CF6' }} />,
      desc: 'Professional, assertive email sequence designed to politely prompt recruiters when standard review deadlines have elapsed.',
    },
    {
      type: 'Negotiation Model',
      title: 'Competing Offer Total Compensation Calculator',
      format: 'Spreadsheet & CSV',
      icon: <FileSpreadsheet size={24} style={{ color: '#F59E0B' }} />,
      desc: 'Side-by-side equity vesting schedule calculator comparing ISO vs NSO tax implications and 401(k) matching tiers.',
    },
  ];

  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '1000px' }}>
      <SectionHeader
        eyebrow="RESOURCES & TEMPLATES"
        title="Production-ready hiring & career templates."
        subtitle="Download free, battle-tested templates created by enterprise recruitment teams and engineering hiring managers."
      />

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '24px' }}>
        {templates.map((tpl, idx) => (
          <div key={idx} className="capability-card" style={{ padding: '32px', borderRadius: 'var(--radius-xl, 24px)', display: 'flex', flexDirection: 'column' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
              {tpl.icon}
              <span className="badge-pill" style={{ fontSize: '0.75rem' }}>{tpl.format}</span>
            </div>
            <span style={{ fontSize: '0.8rem', fontWeight: 700, color: 'var(--color-primary)', textTransform: 'uppercase', marginBottom: '6px' }}>
              {tpl.type}
            </span>
            <h3 style={{ fontSize: '1.25rem', fontWeight: 800, marginBottom: '10px', color: 'var(--color-text-primary)' }}>
              {tpl.title}
            </h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.925rem', lineHeight: '1.6', marginBottom: '24px' }}>
              {tpl.desc}
            </p>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              style={{ marginTop: 'auto', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: '8px' }}
              onClick={() => alert(`Template "${tpl.title}" downloaded.`)}
            >
              <Download size={14} /> Download Template
            </button>
          </div>
        ))}
      </div>
    </main>
  );
};

