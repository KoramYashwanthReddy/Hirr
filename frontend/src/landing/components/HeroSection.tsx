import React, { useState } from 'react';
import { Search, ArrowRight, ShieldCheck, CheckCircle2, Clock, Zap, Lock, Sparkles } from 'lucide-react';

interface HeroSectionProps {
  onOpenRegister?: () => void;
  onOpenLogin?: () => void;
}

export const HeroSection: React.FC<HeroSectionProps> = ({ onOpenRegister, onOpenLogin }) => {
  const [roleQuery, setRoleQuery] = useState('');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const query = roleQuery.trim();
    if (query) {
      window.location.href = `/auth/register/?role=${encodeURIComponent(query)}`;
    } else {
      window.location.href = '/auth/register/';
    }
  };

  return (
    <section className="hero container" id="hero" style={{ padding: '64px 0 64px 0' }}>
      {/* Top Header Copy */}
      <div style={{ textAlign: 'center', maxWidth: '780px', margin: '0 auto 40px auto' }}>
        <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', padding: '4px 12px', borderRadius: '16px', background: '#F1F5F9', border: '1px solid #E2E8F0', marginBottom: '16px' }}>
          <Sparkles size={14} style={{ color: '#0F172A' }} />
          <span style={{ fontSize: '0.8rem', fontWeight: 700, color: '#0F172A', letterSpacing: '0.02em' }}>
            ENTERPRISE APPLICATION MANAGEMENT SYSTEM
          </span>
        </div>

        <h1
          style={{
            fontSize: 'clamp(2.2rem, 4vw, 3.2rem)',
            fontWeight: 900,
            lineHeight: 1.15,
            letterSpacing: '-0.03em',
            color: '#0F172A',
            marginBottom: '16px',
          }}
        >
          Take control of your <br />
          job applications and get hired.
        </h1>

        <p style={{ fontSize: '1.15rem', color: '#4B5563', lineHeight: 1.55, maxWidth: '640px', margin: '0 auto' }}>
          Built for software engineers and professionals. 1-click Easy Apply, live recruiter read receipts, guaranteed 24-hour response SLAs, and zero ghosting.
        </p>
      </div>

      {/* Floating Application Search Card (Exact design matching user specification) */}
      <div style={{ maxWidth: '520px', margin: '0 auto 56px auto' }}>
        <div
          className="card"
          style={{
            background: '#FFFFFF',
            border: '1px solid #E5E7EB',
            borderRadius: '16px',
            boxShadow: '0 4px 20px -2px rgba(0, 0, 0, 0.05), 0 2px 6px -1px rgba(0, 0, 0, 0.02)',
            padding: '36px 32px',
          }}
        >
          <div style={{ marginBottom: '24px', textAlign: 'center' }}>
            <h2 style={{ fontSize: '1.4rem', fontWeight: 800, color: '#0F172A', marginBottom: '6px', letterSpacing: '-0.02em' }}>
              Find & track your applications
            </h2>
            <p style={{ color: '#6B7280', fontSize: '0.9rem', lineHeight: 1.45 }}>
              Apply to verified MNC tech roles with 1-click Easy Apply.
            </p>
          </div>

          <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '18px' }}>
            <div>
              <label style={{ display: 'block', fontSize: '0.875rem', fontWeight: 600, color: '#374151', marginBottom: '6px' }}>
                Role, tech stack, or MNC company <span style={{ color: '#2563EB' }}>*</span>
              </label>
              <div style={{ position: 'relative' }}>
                <input
                  type="text"
                  placeholder="e.g. Staff Engineer, Java 21, Distributed Systems"
                  value={roleQuery}
                  onChange={(e) => setRoleQuery(e.target.value)}
                  style={{
                    width: '100%',
                    padding: '12px 14px 12px 38px',
                    fontSize: '0.925rem',
                    borderRadius: '8px',
                    border: '1px solid #D1D5DB',
                    outline: 'none',
                    background: '#FFFFFF',
                    color: '#0F172A',
                    boxSizing: 'border-box',
                  }}
                />
                <Search size={16} style={{ position: 'absolute', left: '12px', top: '15px', color: '#9CA3AF' }} />
              </div>
            </div>

            {/* Signature Dark Action Button */}
            <button
              type="submit"
              className="btn btn-primary"
              style={{
                width: '100%',
                padding: '13px 20px',
                fontSize: '0.95rem',
                fontWeight: 600,
                borderRadius: '8px',
                background: '#0F172A',
                color: '#FFFFFF',
                border: 'none',
                cursor: 'pointer',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                gap: '8px',
                transition: 'background-color 0.15s ease',
              }}
            >
              Start 1-Click Application <ArrowRight size={16} />
            </button>

            {/* Bottom Link matching "Already have an account? Sign in" */}
            <div style={{ textAlign: 'center', fontSize: '0.875rem', color: '#6B7280' }}>
              Already have an account?{' '}
              <a
                href="/auth/login/"
                style={{
                  background: 'none',
                  border: 'none',
                  color: '#0F172A',
                  fontWeight: 600,
                  cursor: 'pointer',
                  textDecoration: 'underline',
                  padding: 0,
                  fontFamily: 'inherit',
                  fontSize: 'inherit',
                }}
              >
                Sign in
              </a>
            </div>
          </form>
        </div>
      </div>

      {/* Verified MNC Trust Strip */}
      <div style={{ textAlign: 'center', borderTop: '1px solid #E5E7EB', paddingTop: '28px' }}>
        <p style={{ fontSize: '0.8rem', fontWeight: 700, color: '#9CA3AF', textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: '16px' }}>
          Actively hiring candidate applications
        </p>
        <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: '32px', flexWrap: 'wrap', opacity: 0.85 }}>
          <span style={{ fontSize: '1.15rem', fontWeight: 800, color: '#0F172A', letterSpacing: '-0.02em' }}>Google</span>
          <span style={{ fontSize: '1.15rem', fontWeight: 800, color: '#0F172A', letterSpacing: '-0.02em' }}>Microsoft</span>
          <span style={{ fontSize: '1.15rem', fontWeight: 800, color: '#0F172A', letterSpacing: '-0.02em' }}>Stripe</span>
          <span style={{ fontSize: '1.15rem', fontWeight: 800, color: '#0F172A', letterSpacing: '-0.02em' }}>Amazon</span>
          <span style={{ fontSize: '1.15rem', fontWeight: 800, color: '#0F172A', letterSpacing: '-0.02em' }}>Netflix</span>
          <span style={{ fontSize: '1.15rem', fontWeight: 800, color: '#0F172A', letterSpacing: '-0.02em' }}>Meta</span>
        </div>
      </div>
    </section>
  );
};
