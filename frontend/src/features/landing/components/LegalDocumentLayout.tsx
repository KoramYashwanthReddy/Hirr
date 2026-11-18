import React, { useState } from 'react';
import { Printer, ShieldCheck, Mail, Building2, CheckCircle2 } from 'lucide-react';
import { LegalDocumentData } from '../types/landing.types';
import { LegalDocumentSidebar } from './LegalDocumentSidebar';

interface LegalDocumentLayoutProps {
  data: LegalDocumentData;
}

export const LegalDocumentLayout: React.FC<LegalDocumentLayoutProps> = ({ data }) => {
  const [activeId, setActiveId] = useState<string>(data.sections[0]?.id || '');

  const handleJumpToSection = (id: string) => {
    setActiveId(id);
    const element = document.getElementById(id);
    if (element) {
      element.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  };

  const handlePrint = () => {
    window.print();
  };

  return (
    <main id="main-content" className="min-h-screen bg-slate-50/50 py-12 sm:py-16">
      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        {/* Document Header */}
        <header className="mb-10 text-center max-w-3xl mx-auto">
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-blue-50 border border-blue-200/80 text-[11px] font-bold font-mono tracking-wider text-blue-700 uppercase mb-3">
            <ShieldCheck className="w-3.5 h-3.5" />
            <span>{data.eyebrow}</span>
          </div>
          <h1 className="font-display text-3xl sm:text-4xl lg:text-5xl font-extrabold tracking-tight text-slate-900 leading-tight">
            {data.title}
          </h1>
          <p className="mt-3 text-xs sm:text-sm text-slate-500 font-medium">
            Last updated: {data.lastUpdated} &bull; Effective: {data.effectiveDate}
          </p>

          <div className="mt-5 flex flex-wrap items-center justify-center gap-2">
            <button
              type="button"
              onClick={handlePrint}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-semibold text-slate-700 hover:bg-slate-50 hover:border-slate-300 transition-colors shadow-2xs cursor-pointer"
            >
              <Printer className="w-3.5 h-3.5 text-slate-500" />
              <span>Print / Save PDF</span>
            </button>
            <a
              href={`mailto:${data.contactDesk.email}`}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-semibold text-slate-700 hover:bg-slate-50 hover:border-slate-300 transition-colors shadow-2xs"
            >
              <Mail className="w-3.5 h-3.5 text-slate-500" />
              <span>Contact Legal Desk</span>
            </a>
          </div>

          {/* Regulatory Badges */}
          <div className="mt-6 flex flex-wrap items-center justify-center gap-1.5">
            {data.jurisdictionSummary.map((item) => (
              <span
                key={item}
                className="px-2.5 py-1 rounded-md bg-slate-100 text-slate-600 text-[11px] font-medium border border-slate-200/70"
              >
                {item}
              </span>
            ))}
          </div>
        </header>

        {/* Executive Highlights Grid */}
        <section aria-label="Key Governance Highlights" className="mb-12">
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            {data.governanceHighlights.map((hl) => (
              <div
                key={hl.label}
                className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-2xs"
              >
                <div className="text-xs font-bold font-display text-slate-900 mb-1">
                  {hl.label}
                </div>
                <div className="text-xs text-slate-500 leading-relaxed">
                  {hl.description}
                </div>
              </div>
            ))}
          </div>
        </section>

        {/* Corporate Entity Types & Coverage Tiers */}
        {data.corporateTiersCoverage && (
          <section aria-label="Corporate Entity Types & Coverage" className="mb-12">
            <div className="mb-4 text-center">
              <h2 className="text-lg font-bold font-display text-slate-900">
                Corporate Entity Types &amp; Workspace Coverage
              </h2>
              <p className="text-xs text-slate-500 mt-1">
                Enforceable statutory rights across candidate profiles and multi-tenant commercial organizations
              </p>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              {data.corporateTiersCoverage.map((tier) => (
                <div
                  key={tier.tier}
                  className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-2xs flex flex-col justify-between"
                >
                  <div>
                    <div className="flex items-center justify-between gap-2 mb-2">
                      <span className="font-bold text-sm text-slate-900">{tier.tier}</span>
                      <span className="px-2 py-0.5 rounded-full bg-slate-100 text-slate-600 text-[10px] font-semibold">
                        {tier.badge}
                      </span>
                    </div>
                    <p className="text-xs text-slate-500 leading-relaxed mb-4">
                      {tier.description}
                    </p>
                  </div>
                  <ul className="space-y-1.5 text-xs text-slate-600 border-t border-slate-100 pt-3">
                    {tier.keyCommitments.map((c) => (
                      <li key={c} className="flex items-start gap-1.5">
                        <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 shrink-0 mt-0.5" />
                        <span>{c}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </div>
          </section>
        )}

        {/* 2-Column Content Layout: Sidebar + Sections */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
          <div className="lg:col-span-4">
            <LegalDocumentSidebar
              sections={data.sections}
              activeSectionId={activeId}
              onSelectSection={handleJumpToSection}
            />
          </div>

          <div className="lg:col-span-8 space-y-6">
            {data.sections.map((section) => (
              <article
                key={section.id}
                id={section.id}
                className="scroll-mt-24 rounded-2xl border border-slate-200/90 bg-white p-6 sm:p-8 shadow-2xs space-y-4"
              >
                <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
                  <h2 className="text-lg sm:text-xl font-bold font-display text-slate-900">
                    {section.title}
                  </h2>
                  {section.badge && (
                    <span className="px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 text-[11px] font-semibold border border-blue-200/60 font-mono">
                      {section.badge}
                    </span>
                  )}
                </div>

                {section.content.map((p, idx) => (
                  <p key={idx} className="text-xs sm:text-sm text-slate-600 leading-relaxed">
                    {p}
                  </p>
                ))}

                {section.subsections?.map((sub, sIdx) => (
                  <div key={sIdx} className="space-y-2 pt-2">
                    <h3 className="text-sm font-bold text-slate-800">
                      {sub.title}
                    </h3>
                    {sub.paragraphs.map((sp, spIdx) => (
                      <p key={spIdx} className="text-xs sm:text-sm text-slate-600 leading-relaxed">
                        {sp}
                      </p>
                    ))}
                    {sub.listItems && (
                      <ul className="list-disc pl-5 space-y-1 text-xs sm:text-sm text-slate-600">
                        {sub.listItems.map((li, lIdx) => (
                          <li key={lIdx}>{li}</li>
                        ))}
                      </ul>
                    )}
                  </div>
                ))}

                {section.regulatoryReferences && (
                  <div className="pt-2 flex flex-wrap items-center gap-1.5 text-[11px] text-slate-400">
                    <span className="font-semibold text-slate-500">Statutory References:</span>
                    {section.regulatoryReferences.map((ref) => (
                      <span key={ref} className="px-2 py-0.5 rounded bg-slate-50 border border-slate-200 text-slate-600">
                        {ref}
                      </span>
                    ))}
                  </div>
                )}
              </article>
            ))}

            {/* Contact & Governance Desk */}
            <div className="rounded-2xl border border-blue-200/80 bg-blue-50/40 p-6 sm:p-7 space-y-3">
              <div className="flex items-center gap-2 text-blue-900 font-bold text-sm">
                <Building2 className="w-4 h-4 text-blue-700" />
                <span>{data.contactDesk.title}</span>
              </div>
              <p className="text-xs text-blue-950 font-medium">
                {data.contactDesk.role} &bull;{' '}
                <a
                  href={`mailto:${data.contactDesk.email}`}
                  className="underline font-semibold hover:text-blue-700"
                >
                  {data.contactDesk.email}
                </a>
              </p>
              <p className="text-xs text-slate-600 leading-relaxed">
                {data.contactDesk.address}
              </p>
              {data.contactDesk.dpoNotice && (
                <p className="text-[11px] text-slate-500 border-t border-blue-100 pt-2 leading-relaxed">
                  {data.contactDesk.dpoNotice}
                </p>
              )}
            </div>
          </div>
        </div>
      </div>
    </main>
  );
};
