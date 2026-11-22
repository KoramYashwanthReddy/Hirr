import React from 'react';
import { CreditCard, Smartphone, Building2, Wallet, Globe, Percent } from 'lucide-react';
import { PaymentModesConfig } from '../../types/system-admin-billing.types';

interface Props {
  modes: PaymentModesConfig | null;
  onToggleMode: (key: keyof PaymentModesConfig) => void;
}

export const PaymentModesCard: React.FC<Props> = ({ modes, onToggleMode }) => {
  const modeItems: Array<{ key: keyof PaymentModesConfig; label: string; icon: any; desc: string }> = [
    { key: 'cards', label: 'Credit / Debit Cards', icon: CreditCard, desc: 'Visa, MasterCard, RuPay 3D Secure' },
    { key: 'upi', label: 'UPI & Instant QR AutoPay', icon: Smartphone, desc: 'Google Pay, PhonePe, Paytm, BHIM' },
    { key: 'netbanking', label: 'Net Banking (58+ Banks)', icon: Building2, desc: 'HDFC, ICICI, SBI, Axis, Kotak' },
    { key: 'wallets', label: 'Corporate Digital Wallets', icon: Wallet, desc: 'Mobikwik, Amazon Pay, Freecharge' },
    { key: 'internationalCards', label: 'Cross-Border International Cards', icon: Globe, desc: 'USD / EUR multi-currency processing' },
    { key: 'emi', label: 'Corporate EMI Financing', icon: Percent, desc: 'Cardless credit & enterprise installments' },
  ];

  return (
    <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
      <div className="pb-2 border-b border-slate-100">
        <h3 className="text-xs font-bold font-mono uppercase tracking-wider text-slate-800">
          Supported Customer Payment Methods & Routing
        </h3>
        <p className="text-[11px] text-slate-500 mt-0.5">
          Toggle live payment acceptance instruments across employer checkout and candidate pass purchasing.
        </p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
        {modeItems.map((item) => {
          const Icon = item.icon;
          const active = Boolean(modes?.[item.key]);
          return (
            <div
              key={item.key}
              className={`p-3 rounded-xl border transition-all flex items-center justify-between ${
                active ? 'bg-blue-50/40 border-blue-200/80' : 'bg-slate-50 border-slate-200/60 opacity-60'
              }`}
            >
              <div className="flex items-center gap-2.5">
                <div
                  className={`w-8 h-8 rounded-lg flex items-center justify-center ${
                    active ? 'bg-blue-600 text-white' : 'bg-slate-200 text-slate-500'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                </div>
                <div>
                  <h4 className="text-xs font-bold text-slate-800">{item.label}</h4>
                  <p className="text-[10px] text-slate-500">{item.desc}</p>
                </div>
              </div>

              <button
                type="button"
                onClick={() => onToggleMode(item.key)}
                className={`relative inline-flex h-5 w-9 shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors duration-200 ease-in-out focus:outline-hidden ${
                  active ? 'bg-blue-600' : 'bg-slate-300'
                }`}
              >
                <span
                  className={`pointer-events-none inline-block h-4 w-4 transform rounded-full bg-white shadow-xs ring-0 transition duration-200 ease-in-out ${
                    active ? 'translate-x-4' : 'translate-x-0'
                  }`}
                />
              </button>
            </div>
          );
        })}
      </div>
    </div>
  );
};
