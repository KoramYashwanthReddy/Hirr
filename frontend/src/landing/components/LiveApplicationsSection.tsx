import React, { useState } from 'react';
import { SectionHeader } from '../../shared/components/SectionHeader';
import { MapPin, Clock, ShieldCheck, Zap } from 'lucide-react';

interface JobCard {
  id: string;
  title: string;
  company: string;
  location: string;
  salary: string;
  type: string;
  category: string;
  sla: string;
  matchScore: number;
  applicantsCount: number;
  tags: string[];
}

export const LiveApplicationsSection: React.FC<{ onOpenRegister?: () => void }> = ({ onOpenRegister = () => {} }) => {
  const [activeTab, setActiveTab] = useState<'all' | 'easy_apply' | 'fast_sla' | 'remote' | 'staff'>('all');

  const jobs: JobCard[] = [
    {
      id: 'job-1',
      title: 'Staff Distributed Systems Engineer',
      company: 'Stripe',
      location: 'Remote (US / Global)',
      salary: '$220,000 – $270,000 / yr',
      type: 'Full-time',
      category: 'easy_apply',
      sla: '< 24h Response SLA',
      matchScore: 98,
      applicantsCount: 18,
      tags: ['Java 21', 'Distributed Systems', 'Kafka', 'High Concurrency'],
    },
    {
      id: 'job-2',
      title: 'Lead Cloud Infrastructure Architect (Java / Spring)',
      company: 'Netflix',
      location: 'Los Gatos, CA (Hybrid)',
      salary: '$240,000 – $295,000 / yr',
      type: 'Full-time',
      category: 'fast_sla',
      sla: '< 24h Response SLA',
      matchScore: 96,
      applicantsCount: 24,
      tags: ['Spring Boot', 'AWS', 'Microservices', 'Distributed Cache'],
    },
    {
      id: 'job-3',
      title: 'Principal Software Engineer • Cloud Runtime',
      company: 'Google Cloud',
      location: 'Sunnyvale, CA (Hybrid)',
      salary: '$230,000 – $285,000 / yr',
      type: 'Full-time',
      category: 'staff',
      sla: '< 48h Response SLA',
      matchScore: 95,
      applicantsCount: 31,
      tags: ['Kubernetes', 'Go / Java', 'GCP Architecture', 'Scalability'],
    },
    {
      id: 'job-4',
      title: 'Senior Full Stack Platform Lead',
      company: 'Microsoft',
      location: 'Redmond, WA (Remote Eligible)',
      salary: '$205,000 – $255,000 / yr',
      type: 'Full-time',
      category: 'remote',
      sla: '< 24h Response SLA',
      matchScore: 97,
      applicantsCount: 14,
      tags: ['React 19', 'TypeScript', 'Azure', 'Design Systems'],
    },
    {
      id: 'job-5',
      title: 'Staff Site Reliability Engineer (Core Services)',
      company: 'Amazon Web Services',
      location: 'Seattle, WA (Remote Eligible)',
      salary: '$215,000 – $265,000 / yr',
      type: 'Full-time',
      category: 'staff',
      sla: '< 48h Response SLA',
      matchScore: 94,
      applicantsCount: 22,
      tags: ['Reliability', 'Distributed Systems', 'Multi-Region', 'Telemetry'],
    },
    {
      id: 'job-6',
      title: 'Senior Backend Engineer • Dispatch Engine',
      company: 'Uber',
      location: 'San Francisco, CA (Remote)',
      salary: '$210,000 – $260,000 / yr',
      type: 'Full-time',
      category: 'remote',
      sla: '< 24h Response SLA',
      matchScore: 96,
      applicantsCount: 19,
      tags: ['Java', 'High Throughput', 'Redis', 'Kafka Streams'],
    },
  ];

  const filteredJobs = jobs.filter((job) => {
    if (activeTab === 'all') return true;
    if (activeTab === 'easy_apply') return job.category === 'easy_apply' || job.sla.includes('24h');
    if (activeTab === 'fast_sla') return job.sla.includes('24h');
    if (activeTab === 'remote') return job.location.toLowerCase().includes('remote');
    if (activeTab === 'staff') return job.title.toLowerCase().includes('staff') || job.title.toLowerCase().includes('principal');
    return true;
  });

  return (
    <section className="live-applications" id="live-applications" style={{ padding: '80px 0', background: '#FAFAFA' }}>
      <div className="container">
        <SectionHeader
          eyebrow="VERIFIED MNC APPLICATIONS"
          title="Explore live roles from top global tech teams."
          subtitle="Apply directly with 1-click Easy Apply, view transparent salary bands, and track recruiter responses with zero ghosting."
        />

        {/* Filter Navigation Tabs */}
        <div style={{ display: 'flex', justifyContent: 'center', gap: '8px', flexWrap: 'wrap', marginBottom: '32px' }}>
          {[
            { id: 'all', label: 'All Verified Roles' },
            { id: 'easy_apply', label: '⚡ 1-Click Easy Apply' },
            { id: 'fast_sla', label: '🕒 Guaranteed 24h SLA' },
            { id: 'remote', label: '🌍 100% Remote' },
            { id: 'staff', label: '💼 Staff & Principal' },
          ].map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => setActiveTab(tab.id as any)}
              style={{
                padding: '8px 16px',
                borderRadius: '8px',
                fontSize: '0.875rem',
                fontWeight: 600,
                cursor: 'pointer',
                border: '1px solid',
                borderColor: activeTab === tab.id ? '#0F172A' : '#E5E7EB',
                background: activeTab === tab.id ? '#0F172A' : '#FFFFFF',
                color: activeTab === tab.id ? '#FFFFFF' : '#4B5563',
                transition: 'all 0.15s ease',
              }}
            >
              {tab.label}
            </button>
          ))}
        </div>

        {/* Live Job & Application Cards Grid */}
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(340px, 1fr))', gap: '20px', marginBottom: '48px' }}>
          {filteredJobs.map((job) => (
            <div
              key={job.id}
              className="card"
              style={{
                padding: '24px',
                borderRadius: '14px',
                border: '1px solid #E5E7EB',
                background: '#FFFFFF',
                display: 'flex',
                flexDirection: 'column',
                justifyContent: 'space-between',
                boxShadow: '0 2px 8px rgba(0, 0, 0, 0.04)',
              }}
            >
              <div>
                {/* Header row: Company & Badges */}
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: '12px' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
                    <div style={{ width: '38px', height: '38px', borderRadius: '8px', background: '#0F172A', color: '#FFFFFF', display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 800, fontSize: '1rem' }}>
                      {job.company.charAt(0)}
                    </div>
                    <div>
                      <div style={{ fontWeight: 700, fontSize: '0.975rem', color: '#0F172A', display: 'flex', alignItems: 'center', gap: '4px' }}>
                        {job.company}
                        <ShieldCheck size={15} style={{ color: '#0F172A' }} />
                      </div>
                      <div style={{ fontSize: '0.8rem', color: '#6B7280' }}>
                        Verified MNC Employer
                      </div>
                    </div>
                  </div>

                  <span style={{ fontSize: '0.75rem', fontWeight: 700, padding: '3px 8px', borderRadius: '6px', background: '#F3F4F6', color: '#374151' }}>
                    {job.matchScore}% Match
                  </span>
                </div>

                {/* Job Title */}
                <h3 style={{ fontSize: '1.1rem', fontWeight: 700, color: '#0F172A', marginBottom: '8px', lineHeight: 1.35 }}>
                  {job.title}
                </h3>

                {/* Details: Location & Salary */}
                <div style={{ fontSize: '0.875rem', color: '#4B5563', marginBottom: '14px', display: 'flex', flexDirection: 'column', gap: '4px' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                    <MapPin size={14} style={{ color: '#6B7280' }} />
                    <span>{job.location}</span>
                  </div>
                  <div style={{ fontWeight: 700, color: '#0F172A', fontSize: '0.925rem' }}>
                    {job.salary}
                  </div>
                </div>

                {/* Tags */}
                <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginBottom: '18px' }}>
                  {job.tags.map((t, idx) => (
                    <span
                      key={idx}
                      style={{
                        fontSize: '0.75rem',
                        padding: '2px 8px',
                        background: '#F3F4F6',
                        color: '#4B5563',
                        borderRadius: '4px',
                        fontWeight: 500,
                      }}
                    >
                      {t}
                    </span>
                  ))}
                </div>
              </div>

              {/* Action Bottom Row: SLA & Easy Apply Button */}
              <div style={{ borderTop: '1px solid #F3F4F6', paddingTop: '16px', display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: '4px', fontSize: '0.8rem', color: '#6B7280', fontWeight: 500 }}>
                  <Clock size={14} />
                  <span>{job.sla}</span>
                </div>

                <button
                  type="button"
                  onClick={onOpenRegister}
                  className="btn btn-primary"
                  style={{
                    padding: '8px 16px',
                    fontSize: '0.85rem',
                    fontWeight: 600,
                    borderRadius: '8px',
                    background: '#0F172A',
                    color: '#FFFFFF',
                    border: 'none',
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: '6px',
                    cursor: 'pointer',
                  }}
                >
                  <Zap size={14} /> Easy Apply
                </button>
              </div>
            </div>
          ))}
        </div>

        {/* Application Lifecycle Card */}
        <div
          className="card"
          style={{
            background: '#FFFFFF',
            border: '1px solid #E5E7EB',
            borderRadius: '16px',
            padding: '36px',
            boxShadow: '0 4px 20px -2px rgba(0, 0, 0, 0.05)',
          }}
        >
          <div style={{ textAlign: 'center', marginBottom: '28px' }}>
            <h3 style={{ fontSize: '1.4rem', fontWeight: 800, color: '#0F172A', marginBottom: '6px' }}>
              How your application moves from submission to verified offer
            </h3>
            <p style={{ color: '#6B7280', fontSize: '0.95rem', maxWidth: '640px', margin: '0 auto' }}>
              Every step is logged with real-time timestamps and read receipts. You always know exactly where you stand.
            </p>
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '14px' }}>
            <div style={{ padding: '16px', borderRadius: '10px', background: '#F9FAFB', border: '1px solid #E5E7EB', textAlign: 'center' }}>
              <div style={{ width: '32px', height: '32px', borderRadius: '50%', background: '#0F172A', color: '#FFFFFF', fontWeight: 700, display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 10px auto', fontSize: '0.85rem' }}>
                1
              </div>
              <div style={{ fontWeight: 700, fontSize: '0.9rem', color: '#0F172A', marginBottom: '4px' }}>
                1-Click Easy Apply
              </div>
              <div style={{ fontSize: '0.785rem', color: '#6B7280' }}>
                Applied in &lt; 60 seconds with verified profile
              </div>
            </div>

            <div style={{ padding: '16px', borderRadius: '10px', background: '#F9FAFB', border: '1px solid #E5E7EB', textAlign: 'center' }}>
              <div style={{ width: '32px', height: '32px', borderRadius: '50%', background: '#0F172A', color: '#FFFFFF', fontWeight: 700, display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 10px auto', fontSize: '0.85rem' }}>
                2
              </div>
              <div style={{ fontWeight: 700, fontSize: '0.9rem', color: '#0F172A', marginBottom: '4px' }}>
                Recruiter Read Receipt
              </div>
              <div style={{ fontSize: '0.785rem', color: '#6B7280' }}>
                Instant alert when hiring lead views your resume
              </div>
            </div>

            <div style={{ padding: '16px', borderRadius: '10px', background: '#F9FAFB', border: '1px solid #E5E7EB', textAlign: 'center' }}>
              <div style={{ width: '32px', height: '32px', borderRadius: '50%', background: '#0F172A', color: '#FFFFFF', fontWeight: 700, display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 10px auto', fontSize: '0.85rem' }}>
                3
              </div>
              <div style={{ fontWeight: 700, fontSize: '0.9rem', color: '#0F172A', marginBottom: '4px' }}>
                SLA Review Guarantee
              </div>
              <div style={{ fontSize: '0.785rem', color: '#6B7280' }}>
                Commitment to respond within 24–48 hours
              </div>
            </div>

            <div style={{ padding: '16px', borderRadius: '10px', background: '#F9FAFB', border: '1px solid #E5E7EB', textAlign: 'center' }}>
              <div style={{ width: '32px', height: '32px', borderRadius: '50%', background: '#0F172A', color: '#FFFFFF', fontWeight: 700, display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 10px auto', fontSize: '0.85rem' }}>
                4
              </div>
              <div style={{ fontWeight: 700, fontSize: '0.9rem', color: '#0F172A', marginBottom: '4px' }}>
                Technical Rounds
              </div>
              <div style={{ fontSize: '0.785rem', color: '#6B7280' }}>
                Direct calendar booking with interview panel
              </div>
            </div>

            <div style={{ padding: '16px', borderRadius: '10px', background: '#F9FAFB', border: '1px solid #E5E7EB', textAlign: 'center' }}>
              <div style={{ width: '32px', height: '32px', borderRadius: '50%', background: '#10B981', color: '#FFFFFF', fontWeight: 700, display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 10px auto', fontSize: '0.85rem' }}>
                ✓
              </div>
              <div style={{ fontWeight: 700, fontSize: '0.9rem', color: '#0F172A', marginBottom: '4px' }}>
                Verified Offer
              </div>
              <div style={{ fontSize: '0.785rem', color: '#6B7280' }}>
                Transparent compensation and signed terms
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
};
