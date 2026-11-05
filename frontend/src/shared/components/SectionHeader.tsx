import React from 'react';

interface SectionHeaderProps {
  eyebrow?: string;
  title: string;
  subtitle?: string;
  align?: 'left' | 'center';
}

export const SectionHeader: React.FC<SectionHeaderProps> = ({
  eyebrow,
  title,
  subtitle,
  align = 'center',
}) => {
  return (
    <div
      className="section-header"
      style={{
        textAlign: align,
        marginBottom: '48px',
        maxWidth: align === 'center' ? '760px' : 'none',
        margin: align === 'center' ? '0 auto 48px auto' : '0 0 48px 0',
      }}
    >
      {eyebrow && <div className="section-eyebrow">{eyebrow}</div>}
      <h2 style={{ fontSize: '2.25rem', fontWeight: 800, letterSpacing: '-0.025em', lineHeight: 1.25, marginBottom: '16px', color: 'var(--color-text-primary)' }}>
        {title}
      </h2>
      {subtitle && (
        <p style={{ fontSize: '1.125rem', color: 'var(--color-text-secondary)', lineHeight: 1.6 }}>
          {subtitle}
        </p>
      )}
    </div>
  );
};

