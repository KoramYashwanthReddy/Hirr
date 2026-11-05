import React from 'react';
import { Link } from 'react-router-dom';
import { Lock } from 'lucide-react';

export const Footer: React.FC = () => {
  return (
    <footer className="footer" role="contentinfo" style={{ background: '#FFFFFF', borderTop: '1px solid #E5E7EB', padding: '48px 0 24px 0' }}>
      <div className="container">
        {/* Navigation Columns */}
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '32px', marginBottom: '40px' }}>
          <div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '12px' }}>
              <div
                style={{
                  width: '24px',
                  height: '24px',
                  borderRadius: '5px',
                  background: '#0F172A',
                  color: '#FFFFFF',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  fontWeight: 900,
                  fontSize: '13px',
                }}
              >
                H
              </div>
              <span style={{ fontWeight: 800, fontSize: '1.15rem', color: '#0F172A' }}>Hirr</span>
            </div>
            <p style={{ color: '#6B7280', fontSize: '0.875rem', lineHeight: 1.5, maxWidth: '280px' }}>
              The enterprise job application network. 1-click Easy Apply, verified MNC roles, and guaranteed recruiter response SLAs.
            </p>
          </div>

          <div>
            <div style={{ fontWeight: 700, fontSize: '0.875rem', color: '#0F172A', marginBottom: '14px', letterSpacing: '-0.01em' }}>
              MNC Applications
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '8px', fontSize: '0.875rem' }}>
              <a href="#live-applications" style={{ color: '#4B5563', textDecoration: 'none' }}>Live Openings</a>
              <a href="#capabilities" style={{ color: '#4B5563', textDecoration: 'none' }}>1-Click Easy Apply</a>
              <a href="#capabilities" style={{ color: '#4B5563', textDecoration: 'none' }}>Recruiter 24h SLA</a>
              <a href="#workflow" style={{ color: '#4B5563', textDecoration: 'none' }}>Application Lifecycle</a>
            </div>
          </div>

          <div>
            <div style={{ fontWeight: 700, fontSize: '0.875rem', color: '#0F172A', marginBottom: '14px', letterSpacing: '-0.01em' }}>
              Candidate Resources
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '8px', fontSize: '0.875rem' }}>
              <Link to="/guides" style={{ color: '#4B5563', textDecoration: 'none' }}>Career Guides</Link>
              <Link to="/templates" style={{ color: '#4B5563', textDecoration: 'none' }}>Resume Templates</Link>
              <Link to="/pricing" style={{ color: '#4B5563', textDecoration: 'none' }}>Pricing</Link>
              <Link to="/help-center" style={{ color: '#4B5563', textDecoration: 'none' }}>Help & docs</Link>
            </div>
          </div>

          <div>
            <div style={{ fontWeight: 700, fontSize: '0.875rem', color: '#0F172A', marginBottom: '14px', letterSpacing: '-0.01em' }}>
              Trust & Compliance
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '8px', fontSize: '0.875rem' }}>
              <Link to="/trust-center" style={{ color: '#4B5563', textDecoration: 'none' }}>Trust Center</Link>
              <Link to="/privacy" style={{ color: '#4B5563', textDecoration: 'none' }}>Privacy Policy</Link>
              <Link to="/terms" style={{ color: '#4B5563', textDecoration: 'none' }}>Terms of Service</Link>
              <Link to="/system-status" style={{ color: '#4B5563', textDecoration: 'none' }}>System Status</Link>
            </div>
          </div>
        </div>

        {/* Security & Autosave status bar matching image */}
        <div
          style={{
            borderTop: '1px solid #E5E7EB',
            padding: '16px 0',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: '12px',
            fontSize: '0.8rem',
            color: '#6B7280',
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
            <Lock size={13} style={{ color: '#6B7280' }} />
            <span>End-to-end encrypted • Enterprise ISO 27001 & GDPR verified</span>
          </div>
          <div style={{ fontWeight: 700, color: '#0F172A', fontSize: '0.75rem', letterSpacing: '0.04em' }}>
            AUTOSAVE: ON
          </div>
        </div>

        {/* Copyright and Legal Links matching image */}
        <div
          style={{
            borderTop: '1px solid #F3F4F6',
            paddingTop: '16px',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: '12px',
            fontSize: '0.8rem',
            color: '#9CA3AF',
          }}
        >
          <div>&copy; 2025 Hirr Technologies Inc.</div>
          <div style={{ display: 'flex', gap: '18px' }}>
            <Link to="/privacy" style={{ color: '#6B7280', textDecoration: 'none' }}>Privacy</Link>
            <Link to="/terms" style={{ color: '#6B7280', textDecoration: 'none' }}>Terms</Link>
            <Link to="/data-policy" style={{ color: '#6B7280', textDecoration: 'none' }}>Cookies</Link>
            <Link to="/system-status" style={{ color: '#6B7280', textDecoration: 'none' }}>System Status</Link>
          </div>
        </div>
      </div>
    </footer>
  );
};
