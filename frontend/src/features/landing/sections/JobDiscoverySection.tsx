import React from 'react';
import { ArrowDown, DollarSign, Layers, ShieldCheck, X } from 'lucide-react';
import {
  JOB_DISCOVERY_CONTENT,
  LEGACY_BOARD_PAIN_POINTS,
} from '../data/sections.data';
import { FeatureSplitLayout } from '../components/FeatureSplitLayout';
import { StatusBadge } from '../components/StatusBadge';
import { landingStyles } from '../styles/landing.styles';

export const JobDiscoverySection: React.FC = () => {
  return (
    <FeatureSplitLayout content={JOB_DISCOVERY_CONTENT} surfaceVariant="alt">
      <div className="flex flex-col gap-3">
        {/* Top Card: Legacy Job Boards */}
        <div className={landingStyles.cardSurface}>
          <div className="mb-3.5 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2 font-mono text-[0.6875rem] font-bold tracking-[0.05em] text-status-error-fg">
              <span
                aria-hidden="true"
                className="h-1.75 w-1.75 rounded-full bg-status-error-fg"
              />
              <span>LEGACY JOB BOARDS</span>
            </div>
            <StatusBadge tone="danger">OPAQUE &amp; UNVERIFIED</StatusBadge>
          </div>

          <ul className="m-0 flex list-none flex-col gap-2 p-0">
            {LEGACY_BOARD_PAIN_POINTS.map((point) => (
              <li
                key={point}
                className="flex items-center gap-2 text-[0.78rem] text-ink-muted line-through"
              >
                <X size={13} className="shrink-0 text-status-error-fg" />
                <span>{point}</span>
              </li>
            ))}
          </ul>
        </div>

        {/* Animated Arrow Connector */}
        <div
          className="hirr-animate-float flex justify-center text-tier-pro"
          aria-hidden="true"
        >
          <ArrowDown size={18} />
        </div>

        {/* Bottom Card: Hirr Verified Role Card */}
        <div className={landingStyles.cardProHighlight}>
          <div className="mb-4 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2 font-mono text-[0.6875rem] font-bold tracking-[0.05em] text-ink-primary">
              <span
                aria-hidden="true"
                className="h-1.75 w-1.75 animate-pulse rounded-full bg-tier-pro"
              />
              <span>HIRR VERIFIED ROLE CARD</span>
            </div>
            <StatusBadge tone="success">100% UPFRONT DATA</StatusBadge>
          </div>

          <div className="flex flex-col gap-2.5">
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-tier-pro-border bg-tier-pro-bg px-3 py-2.5 text-[0.78rem] transition-transform duration-200 hover:translate-x-0.5">
              <span className="inline-flex items-center gap-1.5 font-bold text-ink-primary">
                <DollarSign size={14} className="text-tier-pro" />
                Verified Base &amp; Equity
              </span>
              <span className="font-mono font-bold text-tier-pro">
                $165k – $195k USD • 0.15% Equity
              </span>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border-default bg-band px-3 py-2.5 text-[0.78rem] transition-transform duration-200 hover:translate-x-0.5">
              <span className="inline-flex items-center gap-1.5 font-bold text-ink-primary">
                <Layers size={14} className="text-ink-secondary" />
                Verified Core Stack
              </span>
              <span className="font-mono font-medium text-ink-secondary">
                Java 21 • Spring Boot • PostgreSQL
              </span>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border-default bg-band px-3 py-2.5 text-[0.78rem] transition-transform duration-200 hover:translate-x-0.5">
              <span className="inline-flex items-center gap-1.5 font-bold text-ink-primary">
                <ShieldCheck size={14} className="text-status-success-fg" />
                Direct Hiring SLA
              </span>
              <span className="font-medium text-ink-secondary">
                Active Requisition • ≤ 48h Review SLA
              </span>
            </div>
          </div>
        </div>
      </div>
    </FeatureSplitLayout>
  );
};
