import React from 'react';
import { BookOpen, CheckSquare, Layers, Award } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const GuidesPage: React.FC = () => {
  const guides = [
    {
      icon: <BookOpen size={24} style={{ color: '#2563EB' }} />,
      category: 'ATS Optimization',
      title: 'Cracking the Modern ATS Algorithm in 2026',
      summary: 'How applicant tracking systems parse semantic resumes, extract skill ontologies, and rank candidate pools.',
      steps: '5 Chapters &bull; Checklist included',
    },
    {
      icon: <CheckSquare size={24} style={{ color: '#10B981' }} />,
      category: 'Interview Preparation',
      title: 'The System Design & Distributed Architecture Playbook',
      summary: 'Structured framework for approaching 45-minute architectural interview loops at tier-1 technology companies.',
      steps: '8 Frameworks &bull; Sample diagrams',
    },
    {
      icon: <Layers size={24} style={{ color: '#8B5CF6' }} />,
      category: 'Pipeline Management',
      title: 'Managing Parallel Job Offers & Negotiation Timelines',
      summary: 'How to ethically align multiple final round loops and leverage competing offers for maximum total compensation.',
      steps: 'Step-by-step strategy &bull; Email templates',
    },
    {
      icon: <Award size={24} style={{ color: '#F59E0B' }} />,
      category: 'Recruiter Best Practices',
      title: 'The Hiring Manager Blueprint: Designing Scorecards that Work',
      summary: 'How to craft behavioral and coding evaluation scorecards that your engineering teams will actually enjoy using.',
      steps: '4 Templates &bull; Calibration rubric',
    },
  ];

  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '1000px' }}>
      <SectionHeader
        eyebrow="CAREER ACCELERATION GUIDES"
        title="Tactical playbooks for ambitious professionals."
        subtitle="Step-by-step, actionable guides written by senior hiring leaders and industry veterans."
      />

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))', gap: '24px' }}>
        {guides.map((g, idx) => (
          <div key={idx} className="capability-card" style={{ padding: '32px', borderRadius: 'var(--radius-xl, 24px)' }}>
            <div style={{ marginBottom: '16px' }}>{g.icon}</div>
            <span className="badge-pill" style={{ fontSize: '0.75rem', marginBottom: '12px', display: 'inline-block' }}>
              {g.category}
            </span>
            <h3 style={{ fontSize: '1.25rem', fontWeight: 800, marginBottom: '10px', color: 'var(--color-text-primary)' }}>
              {g.title}
            </h3>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.925rem', lineHeight: '1.6', marginBottom: '20px' }}>
              {g.summary}
            </p>
            <div style={{ fontSize: '0.8rem', fontWeight: 600, color: 'var(--color-text-muted)', borderTop: '1px solid var(--color-border)', paddingTop: '14px' }}>
              {g.steps}
            </div>
          </div>
        ))}
      </div>
    </main>
  );
};

