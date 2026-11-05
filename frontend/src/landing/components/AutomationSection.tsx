import React from 'react';
import { Zap, Clock, ShieldCheck, Send } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const AutomationSection: React.FC = () => {
  const cards = [
    {
      icon: <Zap size={22} style={{ color: '#0F172A' }} />,
      title: '1-Click Profile Autofill',
      desc: 'Never re-type your employment history or education again. Your verified profile maps instantly to MNC application requirements with zero manual overhead.',
    },
    {
      icon: <Send size={22} style={{ color: '#0F172A' }} />,
      title: 'Live Application Status Webhooks',
      desc: 'Get instant push notifications the moment a recruiter opens your resume, marks your profile as shortlisted, or requests an interview slot.',
    },
    {
      icon: <Clock size={22} style={{ color: '#0F172A' }} />,
      title: 'SLA Escalation Triggers',
      desc: 'If an MNC hiring team exceeds their agreed response commitment window, our system automatically dispatches priority reminder pings to keep your candidacy moving.',
    },
    {
      icon: <ShieldCheck size={22} style={{ color: '#0F172A' }} />,
      title: 'Scam & Stale Requisition Filter',
      desc: 'Our real-time crawler checks corporate DNS, employer verification, and active requisition status so you only spend time applying to legitimate, active jobs.',
    },
  ];

  return (
    <section className="capabilities container" id="automation" style={{ padding: '80px 0' }}>
      <div className="container">
        <SectionHeader
          eyebrow="APPLICATION AUTOMATION"
          title="Intelligent automation powering your job applications."
          subtitle="Eliminate administrative friction so you can focus 100% on crushing technical interviews."
        />

        <div className="capabilities-grid" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))', gap: '20px' }}>
          {cards.map((card, idx) => (
            <div
              key={idx}
              className="card"
              style={{
                padding: '28px',
                borderRadius: '14px',
                border: '1px solid #E5E7EB',
                background: '#FFFFFF',
                boxShadow: '0 2px 8px rgba(0, 0, 0, 0.04)',
              }}
            >
              <div style={{ width: '38px', height: '38px', borderRadius: '8px', background: '#F3F4F6', display: 'flex', alignItems: 'center', justifyContent: 'center', marginBottom: '16px' }}>
                {card.icon}
              </div>
              <h3 style={{ fontSize: '1.1rem', fontWeight: 700, marginBottom: '8px', color: '#0F172A' }}>
                {card.title}
              </h3>
              <p style={{ color: '#4B5563', fontSize: '0.9rem', lineHeight: '1.55' }}>
                {card.desc}
              </p>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
};
