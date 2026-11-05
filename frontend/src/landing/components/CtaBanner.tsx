import React from 'react';
import { ArrowRight, Zap, Lock } from 'lucide-react';

interface CtaBannerProps {
  onOpenRegister?: () => void;
}

export const CtaBanner: React.FC<CtaBannerProps> = ({ onOpenRegister }) => {
  return (
    <section className="cta-banner-section container" style={{ padding: '0 0 80px 0' }}>
      <div
        className="card"
        style={{
          background: '#0F172A',
          borderRadius: '16px',
          padding: '52px 40px',
          textAlign: 'center',
          color: '#FFFFFF',
          border: '1px solid #1E293B',
          boxShadow: '0 10px 25px -3px rgba(15, 23, 42, 0.2)',
        }}
      >
        <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', padding: '4px 12px', borderRadius: '16px', background: 'rgba(255, 255, 255, 0.1)', color: '#E2E8F0', fontSize: '0.8rem', fontWeight: 600, marginBottom: '20px' }}>
          <Lock size={12} /> 100% FREE FOR CANDIDATES • NO CREDIT CARD REQUIRED
        </div>

        <h2 style={{ fontSize: '2.25rem', fontWeight: 800, marginBottom: '14px', letterSpacing: '-0.02em', color: '#FFFFFF' }}>
          Ready to submit your next MNC application in 60 seconds?
        </h2>

        <p style={{ fontSize: '1.05rem', color: '#94A3B8', maxWidth: '640px', margin: '0 auto 32px auto', lineHeight: '1.6' }}>
          Stop applying into black holes. Search verified tech roles, apply in one click with your verified profile, and track recruiter responses with complete transparency.
        </p>

        <div style={{ display: 'flex', gap: '14px', justifyContent: 'center', flexWrap: 'wrap' }}>
          <a
            href="/auth/register/"
            style={{
              background: '#FFFFFF',
              color: '#0F172A',
              border: 'none',
              padding: '12px 24px',
              borderRadius: '8px',
              fontWeight: 700,
              fontSize: '0.95rem',
              display: 'inline-flex',
              alignItems: 'center',
              gap: '8px',
              cursor: 'pointer',
              textDecoration: 'none',
              transition: 'all 0.15s ease',
            }}
          >
            <Zap size={16} /> Start Applying Free <ArrowRight size={16} />
          </a>
          <a
            href="#live-applications"
            style={{
              background: 'transparent',
              color: '#FFFFFF',
              border: '1px solid rgba(255, 255, 255, 0.3)',
              padding: '12px 22px',
              borderRadius: '8px',
              fontWeight: 600,
              fontSize: '0.95rem',
              textDecoration: 'none',
              display: 'inline-flex',
              alignItems: 'center',
              gap: '8px',
            }}
          >
            Explore Verified MNC Roles
          </a>
        </div>
      </div>
    </section>
  );
};
