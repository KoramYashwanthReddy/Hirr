import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { Search, Shield, Kanban, Calendar, Users, CreditCard, LifeBuoy, ArrowRight } from 'lucide-react';
import { SectionHeader } from '../../shared/components/SectionHeader';

export const HelpCenterPage: React.FC = () => {
  const [searchQuery, setSearchQuery] = useState('');

  const categories = [
    {
      icon: <Shield size={24} style={{ color: '#2563EB' }} />,
      title: 'Account & Security',
      topics: ['Two-Factor Authentication Setup', 'Device Trust Verification', 'Resetting Your Password', 'OAuth SSO with Google & Microsoft'],
    },
    {
      icon: <Kanban size={24} style={{ color: '#10B981' }} />,
      title: 'Applications & Kanban Board',
      topics: ['Creating Custom Pipeline Stages', 'Importing Applications via Link', 'Archiving vs Deleting Applications', 'Tracking Salary Bands'],
    },
    {
      icon: <Calendar size={24} style={{ color: '#8B5CF6' }} />,
      title: 'Calendar & Notifications',
      topics: ['Connecting Google Calendar', 'Connecting Microsoft Outlook', 'WebPush Notifications Troubleshooting', 'Collision Prevention Rules'],
    },
    {
      icon: <Users size={24} style={{ color: '#F59E0B' }} />,
      title: 'Organization & Workspace',
      topics: ['Inviting Team Members & Assigning Roles', 'Configuring Interview Scorecards', 'Domain Verification & DNS Records', 'Department Requisition Ownership'],
    },
    {
      icon: <CreditCard size={24} style={{ color: '#EC4899' }} />,
      title: 'Billing & Subscriptions',
      topics: ['Upgrading to Professional', 'Enterprise Seat Management', 'Downloading VAT & GST Invoices', 'Cancellation & Refund Policies'],
    },
    {
      icon: <LifeBuoy size={24} style={{ color: '#06B6D4' }} />,
      title: 'Data & Privacy Sovereignty',
      topics: ['Exporting Data to CSV / JSON', 'GDPR Right-to-be-Forgotten Request', 'Document Vault Encryption Standards', 'Audit Logs & Traceability'],
    },
  ];

  const filteredCategories = categories.filter((cat) => {
    if (!searchQuery) return true;
    const q = searchQuery.toLowerCase();
    return cat.title.toLowerCase().includes(q) || cat.topics.some((t) => t.toLowerCase().includes(q));
  });

  return (
    <main id="main-content" className="container" style={{ paddingTop: '56px', paddingBottom: '96px', maxWidth: '1000px' }}>
      <SectionHeader
        eyebrow="HELP CENTER & DOCUMENTATION"
        title="How can we help you today?"
        subtitle="Search our comprehensive knowledge base or browse help topics below."
      />

      {/* Search Bar */}
      <div style={{ maxWidth: '640px', margin: '0 auto 48px auto', position: 'relative' }}>
        <input
          type="search"
          className="form-input"
          style={{ height: '52px', paddingLeft: '48px', fontSize: '1.05rem', borderRadius: 'var(--radius-full)' }}
          placeholder="Search for articles, guides, or troubleshooting tips..."
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
        />
        <Search
          size={20}
          style={{ position: 'absolute', left: '18px', top: '50%', transform: 'translateY(-50%)', color: 'var(--color-text-muted)' }}
        />
      </div>

      {/* Categories Grid */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))', gap: '24px', marginBottom: '56px' }}>
        {filteredCategories.map((cat, idx) => (
          <div key={idx} className="card" style={{ padding: '28px' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px', marginBottom: '16px' }}>
              {cat.icon}
              <h3 style={{ fontSize: '1.15rem', fontWeight: 700 }}>{cat.title}</h3>
            </div>
            <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'flex', flexDirection: 'column', gap: '10px' }}>
              {cat.topics.map((top, tidx) => (
                <li key={tidx}>
                  <Link to="/contact" style={{ color: 'var(--color-text-secondary)', textDecoration: 'none', fontSize: '0.9rem', display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                    <span>{top}</span>
                    <ArrowRight size={14} style={{ color: 'var(--color-text-muted)' }} />
                  </Link>
                </li>
              ))}
            </ul>
          </div>
        ))}
      </div>

      {/* Contact Banner */}
      <div className="card" style={{ padding: '32px', textAlign: 'center', background: 'var(--color-bg-alt)' }}>
        <h4 style={{ fontSize: '1.25rem', fontWeight: 800, marginBottom: '8px' }}>Still can't find what you're looking for?</h4>
        <p style={{ color: 'var(--color-text-secondary)', fontSize: '0.95rem', marginBottom: '20px' }}>
          Our engineering and product support teams are available Monday through Friday.
        </p>
        <Link to="/contact" className="btn btn-primary" style={{ display: 'inline-flex', alignItems: 'center', gap: '8px', textDecoration: 'none' }}>
          Contact Support Team <ArrowRight size={16} />
        </Link>
      </div>
    </main>
  );
};

