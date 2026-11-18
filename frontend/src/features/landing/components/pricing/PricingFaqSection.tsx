import React, { useState } from 'react';
import { ChevronDown, HelpCircle } from 'lucide-react';
import { PRICING_FAQS } from '../../data/pricing.data';

export const PricingFaqSection: React.FC = () => {
  const [openIdx, setOpenIdx] = useState<number | null>(0);

  const toggle = (idx: number) => {
    setOpenIdx(openIdx === idx ? null : idx);
  };

  return (
    <div className="max-w-4xl mx-auto mb-16">
      <div className="text-center mb-8">
        <div className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-slate-100 text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-2">
          <HelpCircle size={13} />
          <span>Billing &amp; Tax Clarity</span>
        </div>
        <h2 className="text-2xl sm:text-3xl font-bold font-display text-slate-900 tracking-tight">
          Frequently Asked Questions
        </h2>
        <p className="mt-1.5 text-xs sm:text-sm text-slate-500">
          Everything you need to know about Indian taxes, e-mandates, and enterprise subscriptions.
        </p>
      </div>

      <div className="space-y-3">
        {PRICING_FAQS.map((faq, idx) => {
          const isOpen = openIdx === idx;
          return (
            <div
              key={idx}
              className="rounded-xl border border-slate-200/90 bg-white shadow-2xs overflow-hidden transition-all duration-150"
            >
              <button
                type="button"
                onClick={() => toggle(idx)}
                className="w-full flex items-center justify-between p-4 sm:p-5 text-left text-xs sm:text-sm font-semibold text-slate-900 hover:bg-slate-50/70 transition-colors cursor-pointer"
                aria-expanded={isOpen}
              >
                <span>{faq.q}</span>
                <ChevronDown
                  size={16}
                  className={`text-slate-400 transition-transform duration-200 shrink-0 ml-3 ${
                    isOpen ? 'rotate-180 text-blue-600' : ''
                  }`}
                />
              </button>

              {isOpen && (
                <div className="px-4 pb-4 sm:px-5 sm:pb-5 pt-0 text-xs sm:text-sm text-slate-600 leading-relaxed border-t border-slate-100">
                  <p className="pt-3">{faq.a}</p>
                </div>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
};
