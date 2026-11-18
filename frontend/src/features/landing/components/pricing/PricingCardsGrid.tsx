import React from 'react';
import { Link } from 'react-router-dom';
import { Check, ArrowRight, ShieldCheck, Sparkles } from 'lucide-react';
import type { PlanDisplay } from '../../types/pricing.types';

interface PricingCardsGridProps {
  plans: PlanDisplay[];
  annualBilling: boolean;
  onOpenRegister: () => void;
}

export const PricingCardsGrid: React.FC<PricingCardsGridProps> = ({
  plans,
  annualBilling,
  onOpenRegister,
}) => {
  return (
    <div className="grid grid-cols-1 md:grid-cols-3 gap-6 lg:gap-8 max-w-6xl mx-auto mb-16 items-stretch">
      {plans.map((plan) => {
        const baseNum = plan.monthlyInr ?? parseFloat(plan.price.replace(/[^0-9.]/g, '') || '0');
        const displayPrice = baseNum <= 0
          ? '₹0'
          : annualBilling
          ? `₹${Math.round(baseNum * 0.8)}`
          : `₹${baseNum}`;

        const gstAmount = Math.round(baseNum * (annualBilling ? 0.8 : 1) * 0.18);
        const totalWithGst = Math.round(baseNum * (annualBilling ? 0.8 : 1) + gstAmount);

        return (
          <div
            key={plan.id}
            className={`flex flex-col p-6 sm:p-8 rounded-2xl bg-white transition-all duration-200 relative ${
              plan.popular
                ? 'border-2 border-blue-600 shadow-xl shadow-blue-500/5 ring-1 ring-blue-600/20'
                : 'border border-slate-200/90 shadow-sm hover:shadow-md hover:border-slate-300'
            }`}
          >
            {/* Plan Badge */}
            {plan.badge && (
              <div className="flex items-center justify-between mb-4">
                <span
                  className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[10px] sm:text-[11px] font-bold tracking-wider uppercase ${
                    plan.popular
                      ? 'bg-blue-600 text-white'
                      : plan.id === 'PRO'
                      ? 'bg-slate-900 text-white'
                      : 'bg-slate-100 text-slate-700 border border-slate-200'
                  }`}
                >
                  {plan.popular && <Sparkles size={11} />}
                  {plan.badge}
                </span>

                {plan.gstApplicable && (
                  <span className="text-[10px] font-mono font-medium text-slate-500">
                    SAC {plan.sacCode || '998314'}
                  </span>
                )}
              </div>
            )}

            <h2 className="text-xl sm:text-2xl font-bold font-display tracking-tight text-slate-900">
              {plan.name}
            </h2>

            <p className="mt-2 text-xs sm:text-sm text-slate-600 leading-relaxed min-h-[40px]">
              {plan.description}
            </p>

            {/* Price Box */}
            <div className="my-6 pt-4 border-t border-slate-100">
              <div className="flex items-baseline gap-1.5">
                <span className="text-3xl sm:text-4xl font-extrabold font-display tracking-tight text-slate-900">
                  {displayPrice}
                </span>
                <span className="text-xs sm:text-sm text-slate-500 font-medium">
                  {baseNum > 0 ? (annualBilling ? '/mo (billed annually)' : '/month') : plan.period}
                </span>
              </div>

              {/* India GST Notice */}
              {plan.gstApplicable && baseNum > 0 && (
                <div className="mt-1.5 text-[11px] text-slate-500 flex flex-col gap-0.5">
                  <span>
                    + 18% GST (₹{gstAmount}) = <strong>₹{totalWithGst} total</strong>
                  </span>
                  <span className="text-[10px] text-blue-600 font-medium">
                    Eligible for B2B Input Tax Credit (ITC)
                  </span>
                </div>
              )}
            </div>

            {/* CTA Button */}
            <div className="mb-6">
              {plan.id === 'PRO' ? (
                <Link
                  to="/company-register"
                  className="w-full flex items-center justify-center gap-2 py-3 px-4 rounded-xl text-xs sm:text-sm font-semibold bg-slate-900 hover:bg-slate-800 text-white shadow-xs hover:shadow-sm active:scale-[0.99] transition-all no-underline group"
                >
                  <span>{plan.cta}</span>
                  <ArrowRight size={15} className="transition-transform group-hover:translate-x-0.5" />
                </Link>
              ) : (
                <button
                  type="button"
                  onClick={onOpenRegister}
                  className={`w-full flex items-center justify-center gap-2 py-3 px-4 rounded-xl text-xs sm:text-sm font-semibold active:scale-[0.99] transition-all cursor-pointer shadow-xs ${
                    plan.popular
                      ? 'bg-blue-600 hover:bg-blue-700 text-white shadow-blue-600/20'
                      : 'bg-white hover:bg-slate-50 text-slate-900 border border-slate-200'
                  }`}
                >
                  <span>{plan.cta}</span>
                  <ArrowRight size={15} />
                </button>
              )}
            </div>

            {/* Features List */}
            <div className="mt-auto pt-6 border-t border-slate-100">
              <div className="text-[11px] font-bold tracking-wider uppercase text-slate-400 mb-3.5">
                Included Capabilities
              </div>
              <ul className="space-y-2.5 p-0 m-0 list-none">
                {plan.features.map((feature, fIdx) => (
                  <li key={fIdx} className="flex items-start gap-2.5 text-xs text-slate-700 leading-snug">
                    <Check size={15} className="text-emerald-600 shrink-0 mt-0.5" />
                    <span>{feature}</span>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        );
      })}
    </div>
  );
};
