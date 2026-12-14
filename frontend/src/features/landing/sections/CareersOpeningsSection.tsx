import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Briefcase, Building2, Clock, MapPin } from 'lucide-react';
import {
  CAREERS_DEPARTMENTS,
  CAREERS_OPENINGS,
  type CareerDepartment,
} from '../data/careers.data';
import { landingStyles } from '../styles/landing.styles';

export const CareersOpeningsSection: React.FC = () => {
  const [selectedDept, setSelectedDept] = useState<CareerDepartment>('All');

  const filteredOpenings =
    selectedDept === 'All'
      ? CAREERS_OPENINGS
      : CAREERS_OPENINGS.filter((job) => job.department === selectedDept);

  return (
    <section
      id="open-positions"
      aria-labelledby="careers-openings-heading"
      className="bg-band py-16 md:py-24"
    >
      <div className={landingStyles.container}>
        <div className="mb-8 flex flex-col gap-6 border-b border-border-default pb-8 lg:flex-row lg:items-end lg:justify-between">
          <div>
            <p className={landingStyles.eyebrowMono}>OPPORTUNITIES</p>
            <div className="mt-2 flex flex-wrap items-center gap-3">
              <h2
                id="careers-openings-heading"
                className="font-display text-2xl font-bold tracking-tight text-ink-primary sm:text-3xl"
              >
                Open Positions
              </h2>
              <span
                aria-live="polite"
                className="inline-flex items-center rounded-full border border-tier-pro-border bg-tier-pro-bg px-3 py-1 font-mono text-xs font-semibold text-tier-pro-fg"
              >
                {filteredOpenings.length}{' '}
                {filteredOpenings.length === 1 ? 'Role' : 'Roles'}
              </span>
            </div>
            <p className="mt-2 max-w-xl text-sm leading-relaxed text-ink-secondary">
              Every role includes direct product impact, flexible remote
              collaboration, and transparent career progression.
            </p>
          </div>

          <div
            role="group"
            aria-label="Filter open positions by department"
            className="flex flex-wrap items-center gap-2"
          >
            {CAREERS_DEPARTMENTS.map((dept) => {
              const isActive = selectedDept === dept;
              return (
                <button
                  key={dept}
                  type="button"
                  aria-pressed={isActive}
                  onClick={() => setSelectedDept(dept)}
                  className={`min-h-[44px] cursor-pointer rounded-lg border px-4 py-2 font-sans text-xs font-semibold transition-all duration-150 focus-visible:ring-2 focus-visible:ring-tier-pro focus-visible:ring-offset-2 focus-visible:outline-none ${
                    isActive
                      ? 'border-brand-primary bg-brand-primary text-brand-primary-fg shadow-xs'
                      : 'border-border-default bg-surface text-ink-secondary hover:border-border-hover hover:bg-subtle hover:text-ink-primary'
                  }`}
                >
                  {dept}
                </button>
              );
            })}
          </div>
        </div>

        {filteredOpenings.length === 0 ? (
          <div className="rounded-2xl border border-border-default bg-surface p-10 text-center">
            <p className="font-display text-lg font-bold text-ink-primary">
              No openings in {selectedDept} right now
            </p>
            <p className="mt-2 text-sm text-ink-secondary">
              Reset the filter to view all active roles across HirrApp.
            </p>
            <button
              type="button"
              onClick={() => setSelectedDept('All')}
              className={`${landingStyles.btnOutlineSurface} mt-5 min-h-[44px] cursor-pointer`}
            >
              Show All Positions
            </button>
          </div>
        ) : (
          <div className="space-y-4">
            {filteredOpenings.map((job) => (
              <article
                key={job.id}
                className="group flex flex-col justify-between gap-5 rounded-2xl border border-border-default bg-surface p-6 transition-all duration-200 ease-out hover:border-border-hover hover:shadow-[0_12px_28px_-8px_rgba(9,9,11,0.07)] md:flex-row md:items-center"
              >
                <div className="min-w-0 space-y-2.5">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="inline-flex items-center rounded-md border border-tier-pro-border bg-tier-pro-bg px-2.5 py-0.5 font-mono text-[11px] font-semibold tracking-wide text-tier-pro-fg uppercase">
                      {job.department}
                    </span>
                    <span className="inline-flex items-center gap-1.5 text-xs font-medium text-ink-muted">
                      <Building2 size={13} aria-hidden="true" />
                      {job.team}
                    </span>
                  </div>

                  <h3 className="font-display text-lg font-bold tracking-tight text-ink-primary transition-colors group-hover:text-tier-pro sm:text-xl">
                    {job.title}
                  </h3>

                  <div className="flex flex-wrap items-center gap-x-5 gap-y-2 text-xs font-medium text-ink-secondary">
                    <span className="inline-flex items-center gap-1.5">
                      <MapPin
                        size={14}
                        className="text-ink-muted"
                        aria-hidden="true"
                      />
                      {job.location}
                    </span>
                    <span className="inline-flex items-center gap-1.5">
                      <Briefcase
                        size={14}
                        className="text-ink-muted"
                        aria-hidden="true"
                      />
                      {job.type}
                    </span>
                    <span className="inline-flex items-center gap-1.5">
                      <Clock
                        size={14}
                        className="text-ink-muted"
                        aria-hidden="true"
                      />
                      {job.experience}
                    </span>
                  </div>
                </div>

                <div className="shrink-0">
                  <Link
                    to="/contact"
                    className={`${landingStyles.btnOutlineSurface} min-h-[44px] w-full justify-center group-hover:border-brand-primary group-hover:bg-brand-primary group-hover:text-brand-primary-fg focus-visible:ring-2 focus-visible:ring-tier-pro focus-visible:ring-offset-2 focus-visible:outline-none md:w-auto`}
                  >
                    <span>Apply Now</span>
                    <ArrowRight
                      size={15}
                      className="transition-transform duration-200 group-hover:translate-x-0.5"
                    />
                  </Link>
                </div>
              </article>
            ))}
          </div>
        )}

        <div className="mt-10 flex flex-col items-start justify-between gap-4 rounded-2xl border border-border-default bg-surface p-6 sm:flex-row sm:items-center sm:p-8">
          <div>
            <h3 className="font-display text-lg font-bold text-ink-primary">
              Don&apos;t see the exact role you&apos;re looking for?
            </h3>
            <p className="mt-1 text-sm text-ink-secondary">
              We&apos;re always excited to meet exceptional engineers,
              designers, and product builders.
            </p>
          </div>
          <Link
            to="/contact"
            className={`${landingStyles.btnPrimaryObsidian} min-h-[44px] shrink-0 focus-visible:ring-2 focus-visible:ring-tier-pro focus-visible:ring-offset-2 focus-visible:outline-none`}
          >
            <span>Send General Application</span>
            <ArrowRight size={15} />
          </Link>
        </div>
      </div>
    </section>
  );
};
