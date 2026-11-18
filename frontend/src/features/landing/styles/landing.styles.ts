/**
 * Reusable Tailwind CSS v4 class presets for the Landing feature (`src/features/landing/styles/`).
 * Includes smooth micro-interactions, button elevation/press states, and card transitions.
 */
export const landingStyles = {
  container: 'mx-auto max-w-6xl px-6',
  sectionBase: 'border-b border-border-default py-16 md:py-24',
  sectionCanvas: 'bg-canvas',
  sectionBand: 'bg-band',

  eyebrowMono:
    'font-mono text-xs font-bold tracking-[0.08em] text-tier-pro uppercase',
  sectionHeading:
    'font-display text-[clamp(1.75rem,3vw,2.35rem)] leading-[1.15] font-bold tracking-[-0.025em] text-ink-primary',
  sectionDescription: 'text-[0.975rem] leading-[1.65] text-ink-secondary',

  cardSurface:
    'rounded-2xl border border-border-default bg-surface p-6 transition-all duration-300 ease-out hover:border-border-hover hover:shadow-[0_12px_28px_-8px_rgba(9,9,11,0.06)]',
  cardBandSubtle:
    'rounded-xl border border-border-default bg-band px-4 py-3.5 transition-all duration-200 ease-out hover:-translate-y-0.5 hover:border-border-hover hover:bg-surface hover:shadow-sm',
  cardProHighlight:
    'rounded-2xl border-[1.5px] border-tier-pro bg-surface p-5.5 transition-all duration-300 ease-out hover:-translate-y-0.5 hover:shadow-[0_12px_30px_-8px_rgba(37,99,235,0.14)]',

  btnPrimaryObsidian:
    'group inline-flex items-center justify-center gap-2 rounded-lg border border-brand-primary bg-brand-primary px-5.5 py-2.75 font-sans text-sm font-bold whitespace-nowrap text-brand-primary-fg no-underline transition-all duration-200 ease-out hover:-translate-y-0.5 hover:bg-brand-primary-hover hover:shadow-[0_10px_22px_-6px_rgba(24,24,27,0.28)] active:translate-y-0 active:scale-[0.98]',
  btnOutlineSurface:
    'inline-flex items-center justify-center gap-2 rounded-lg border border-border-default bg-surface px-5.5 py-2.75 font-sans text-sm font-medium whitespace-nowrap text-ink-primary no-underline transition-all duration-200 ease-out hover:-translate-y-0.5 hover:border-border-hover hover:bg-subtle hover:shadow-[0_6px_16px_-6px_rgba(9,9,11,0.08)] active:translate-y-0 active:scale-[0.98]',
  btnPillObsidian:
    'group inline-flex items-center gap-1.5 rounded-full border border-brand-primary bg-brand-primary px-4.5 py-2 font-sans text-[0.8125rem] font-bold whitespace-nowrap text-brand-primary-fg no-underline transition-all duration-200 ease-out hover:-translate-y-0.5 hover:bg-brand-primary-hover hover:shadow-[0_8px_18px_-4px_rgba(24,24,27,0.26)] active:translate-y-0 active:scale-[0.98]',
} as const;
