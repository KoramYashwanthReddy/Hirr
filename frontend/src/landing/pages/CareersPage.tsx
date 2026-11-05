import React from 'react';
import { Link } from 'react-router-dom';
import { Briefcase, Heart, Sparkles, MapPin, ArrowRight } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const CareersPage: React.FC = () => {
  const openings = [
    {
      title: 'Senior Distributed Backend Engineer (Java 21 / Spring Boot)',
      team: 'Platform Core',
      location: 'San Francisco, CA / Remote',
      type: 'Full-time',
    },
    {
      title: 'Staff Frontend Architect (React / TypeScript)',
      team: 'Design Systems & App Engine',
      location: 'New York, NY / Remote',
      type: 'Full-time',
    },
    {
      title: 'Senior DevOps / SRE Infrastructure Engineer',
      team: 'Site Reliability',
      location: 'Remote (US/EU)',
      type: 'Full-time',
    },
    {
      title: 'Principal Product Manager — ATS & Integrations',
      team: 'Enterprise Product',
      location: 'San Francisco, CA / Remote',
      type: 'Full-time',
    },
  ];

  const perks = [
    { icon: <Heart size={20} style={{ color: '#EF4444' }} />, title: 'Comprehensive Healthcare', desc: '100% paid medical, dental, and vision for employees and dependents.' },
    { icon: <Sparkles size={20} style={{ color: '#F59E0B' }} />, title: 'Flexible Remote-First', desc: 'Work from where you are most productive with home-office equipment stipends.' },
    { icon: <Briefcase size={20} style={{ color: '#2563EB' }} />, title: 'Competitive Equity & Salary', desc: 'Top 10th percentile compensation with meaningful equity ownership.' },
  ];

  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '960px' }}>
      <SectionHeader
        eyebrow="JOIN THE TEAM"
        title="Help us build the future of hiring."
        subtitle="We're a team of engineers, designers, and career advocates building high-impact tools used by thousands daily."
      />

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))', gap: '20px', marginBottom: '56px' }}>
        {perks.map((p, idx) => (
          <div key={idx} className="card" style={{ padding: '24px' }}>
            <div style={{ marginBottom: '12px' }}>{p.icon}</div>
            <h4 style={{ fontSize: '1.1rem', fontWeight: 700, marginBottom: '6px' }}>{p.title}</h4>
            <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.9rem', lineHeight: '1.5' }}>{p.desc}</p>
          </div>
        ))}
      </div>

      <h3 style={{ fontSize: '1.5rem', fontWeight: 800, marginBottom: '24px' }}>
        Open Positions
      </h3>

      <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
        {openings.map((job, idx) => (
          <div
            key={idx}
            className="card"
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              padding: '24px',
              flexWrap: 'wrap',
              gap: '16px',
            }}
          >
            <div>
              <h4 style={{ fontSize: '1.15rem', fontWeight: 700, marginBottom: '6px' }}>{job.title}</h4>
              <div style={{ display: 'flex', alignItems: 'center', gap: '16px', color: 'var(--color-text-muted)', fontSize: '0.85rem' }}>
                <span>{job.team}</span>
                <span>&bull;</span>
                <span style={{ display: 'inline-flex', alignItems: 'center', gap: '4px' }}>
                  <MapPin size={14} /> {job.location}
                </span>
                <span>&bull;</span>
                <span className="badge-pill">{job.type}</span>
              </div>
            </div>

            <Link to="/contact" className="btn btn-secondary btn-sm" style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', textDecoration: 'none' }}>
              Apply Now <ArrowRight size={14} />
            </Link>
          </div>
        ))}
      </div>
    </main>
  );
};

