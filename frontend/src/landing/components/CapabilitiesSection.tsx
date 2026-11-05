import React from 'react';
import { Zap, ShieldCheck, Clock, Search, Layers, MessageSquare } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const CapabilitiesSection: React.FC = () => {
  const features = [
    {
      badge: 'EASY APPLY',
      icon: <Zap size={20} style={{ color: '#0F172A' }} />,
      title: '1-Click Easy Apply',
      desc: 'Apply in seconds with your verified profile, cryptographic skill credentials, and tailored resume directly into the hiring manager’s inbox.',
    },
    {
      badge: 'VERIFIED ROLES',
      icon: <ShieldCheck size={20} style={{ color: '#0F172A' }} />,
      title: 'Transparent Compensation',
      desc: 'Every application features verified base salary bands, equity ranges, and authenticated employer identities with zero ghost listings.',
    },
    {
      badge: 'RECRUITER SLA',
      icon: <Clock size={20} style={{ color: '#0F172A' }} />,
      title: 'Guaranteed 24h Response SLA',
      desc: 'Partner MNC recruiters commit to 24–48 hour response windows. Receive instant alerts the moment a hiring lead opens your resume.',
    },
    {
      badge: 'SEMANTIC MATCH',
      icon: <Search size={20} style={{ color: '#0F172A' }} />,
      title: 'Semantic Job Discovery',
      desc: 'Instant natural-language search with query operators and algorithmic relevance scoring that explains why you match target roles.',
    },
    {
      badge: 'STATUS TRACKER',
      icon: <Layers size={20} style={{ color: '#0F172A' }} />,
      title: 'Live Application Tracker',
      desc: 'Track every active application through structured milestones: Submitted → Viewed by Recruiter → Shortlisted → Interviewing → Offer.',
    },
    {
      badge: 'RECRUITER CHAT',
      icon: <MessageSquare size={20} style={{ color: '#0F172A' }} />,
      title: 'Direct InMail & Scheduling',
      desc: 'Connect directly with hiring leads and sync interview rounds automatically across Google Calendar and Microsoft Outlook.',
    },
  ];

  return (
    <section className="capabilities container" id="features" style={{ padding: '72px 0' }}>
      <SectionHeader
        eyebrow="CORE PLATFORM FEATURES"
        title="Everything you need to master your applications."
        subtitle="Engineered like LinkedIn, Indeed, and Naukri to deliver speed, transparency, and guaranteed recruiter responses."
      />

      <div className="capabilities-grid" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '20px' }}>
        {features.map((item, idx) => (
          <div
            key={idx}
            className="card"
            style={{
              padding: '28px',
              borderRadius: '12px',
              border: '1px solid #E5E7EB',
              background: '#FFFFFF',
              boxShadow: '0 2px 8px rgba(0, 0, 0, 0.03)',
            }}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
              <div style={{ width: '36px', height: '36px', borderRadius: '8px', background: '#F1F5F9', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                {item.icon}
              </div>
              <span style={{ fontSize: '0.7rem', fontWeight: 700, padding: '3px 8px', borderRadius: '4px', background: '#F1F5F9', color: '#374151', letterSpacing: '0.04em' }}>
                {item.badge}
              </span>
            </div>
            <h3 style={{ fontSize: '1.1rem', fontWeight: 700, marginBottom: '8px', color: '#0F172A' }}>
              {item.title}
            </h3>
            <p style={{ color: '#4B5563', fontSize: '0.9rem', lineHeight: '1.55' }}>
              {item.desc}
            </p>
          </div>
        ))}
      </div>
    </section>
  );
};
