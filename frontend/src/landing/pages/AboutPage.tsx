import React from 'react';
import { Shield, Target, Users, Zap } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const AboutPage: React.FC = () => {
  const values = [
    {
      icon: <Target size={24} style={{ color: '#2563EB' }} />,
      title: 'Precision & Clarity',
      desc: 'We eliminate the ambiguity of the recruitment funnel by providing clear status visibility, response metrics, and honest timelines.',
    },
    {
      icon: <Shield size={24} style={{ color: '#10B981' }} />,
      title: 'Privacy & Data Sovereignty',
      desc: 'Your career data, resumes, notes, and compensation details belong to you. We never sell personal data or monetize private job search activity.',
    },
    {
      icon: <Zap size={24} style={{ color: '#F59E0B' }} />,
      title: 'Enterprise Reliability',
      desc: 'Built on a modern microservices architecture with Spring Boot 4, Redis caching, and resilient database replication for 99.9% platform availability.',
    },
    {
      icon: <Users size={24} style={{ color: '#8B5CF6' }} />,
      title: 'Collaborative Hiring',
      desc: 'Bridging the divide between top-tier candidates and hiring teams through structured evaluation scorecards and transparent communication.',
    },
  ];

  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px' }}>
      <SectionHeader
        eyebrow="ABOUT HYRRAPP"
        title="Built for professionals, engineered for excellence."
        subtitle="HirrApp was founded to transform chaotic job searches and disjointed recruitment into high-velocity, structured workflows."
      />

      <div className="card" style={{ maxWidth: '860px', margin: '0 auto 64px auto', padding: '40px', lineHeight: 1.8 }}>
        <h3 style={{ fontSize: '1.5rem', fontWeight: 800, marginBottom: '16px', color: 'var(--color-text-primary)' }}>
          Our Mission
        </h3>
        <p style={{ color: 'var(--color-text-secondary)', marginBottom: '24px', fontSize: '1.05rem' }}>
          We believe job seekers deserve the same high-caliber analytical tooling, automation, and pipeline intelligence that enterprise sales teams and recruitment agencies take for granted.
        </p>
        <p style={{ color: 'var(--color-text-secondary)', fontSize: '1.05rem' }}>
          At the same time, growing organizations need a streamlined, modern collaborative workspace that replaces clunky legacy ATS software with structured scorecards, verified company branding, and seamless candidate communication. HirrApp unites both sides in one high-integrity ecosystem.
        </p>
      </div>

      <div style={{ maxWidth: '1040px', margin: '0 auto' }}>
        <h3 style={{ fontSize: '1.75rem', fontWeight: 800, textAlign: 'center', marginBottom: '36px' }}>
          Our Core Principles
        </h3>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '24px' }}>
          {values.map((val, idx) => (
            <div key={idx} className="capability-card" style={{ padding: '28px', borderRadius: 'var(--radius-lg, 16px)' }}>
              <div style={{ marginBottom: '16px' }}>{val.icon}</div>
              <h4 style={{ fontSize: '1.2rem', fontWeight: 700, marginBottom: '8px' }}>{val.title}</h4>
              <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.925rem', lineHeight: '1.6' }}>{val.desc}</p>
            </div>
          ))}
        </div>
      </div>
    </main>
  );
};

