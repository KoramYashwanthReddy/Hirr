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
  const alignClasses =
    align === 'center' ? 'mx-auto max-w-3xl text-center' : 'text-left';

  return (
    <div className={`mb-12 ${alignClasses}`}>
      {eyebrow && (
        <div className="mb-3 font-mono text-xs font-bold tracking-[0.08em] text-tier-pro uppercase">
          {eyebrow}
        </div>
      )}
      <h2 className="mb-4 font-display text-4xl leading-tight font-bold tracking-[-0.025em] text-ink-primary">
        {title}
      </h2>
      {subtitle && (
        <p className="text-lg leading-relaxed text-ink-secondary">{subtitle}</p>
      )}
    </div>
  );
};
