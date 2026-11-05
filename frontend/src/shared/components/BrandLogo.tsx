import React from 'react';

interface BrandLogoProps {
  size?: number;
  className?: string;
  showText?: boolean;
}

export const BrandLogo: React.FC<BrandLogoProps> = ({ size = 26, className = '', showText = true }) => {
  return (
    <div className={`brand-logo ${className}`} style={{ display: 'inline-flex', alignItems: 'center', gap: '8px', textDecoration: 'none' }}>
      <div
        style={{
          width: `${size}px`,
          height: `${size}px`,
          borderRadius: '6px',
          background: '#0F172A',
          color: '#FFFFFF',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          fontWeight: 900,
          fontSize: `${Math.max(12, Math.round(size * 0.55))}px`,
          fontFamily: '-apple-system, BlinkMacSystemFont, "Inter", sans-serif',
          lineHeight: 1,
          letterSpacing: '-0.02em',
          flexShrink: 0,
        }}
      >
        H
      </div>
      {showText && (
        <span
          style={{
            fontWeight: 800,
            fontSize: '1.25rem',
            letterSpacing: '-0.02em',
            color: '#0F172A',
            fontFamily: '-apple-system, BlinkMacSystemFont, "Inter", sans-serif',
          }}
        >
          Hirr
        </span>
      )}
    </div>
  );
};
