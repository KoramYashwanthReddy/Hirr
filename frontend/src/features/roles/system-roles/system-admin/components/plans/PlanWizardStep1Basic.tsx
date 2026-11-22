import React from 'react';
import { Building2, User, Sparkles } from 'lucide-react';

interface Props {
  name: string;
  code: string;
  audience: string;
  description: string;
  durationType: string;
  onUpdate: (fields: any) => void;
}

export const PlanWizardStep1Basic: React.FC<Props> = ({
  name, code, audience, description, durationType, onUpdate,
}) => {
  return (
    <div className="space-y-4">
      <div>
        <h3 className="text-sm font-bold text-slate-800">Basic Plan Information</h3>
        <p className="text-xs text-slate-500 mt-0.5">Define core identifiers and commercial scope.</p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div>
          <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">
            Plan Name <span className="text-rose-500">*</span>
          </label>
          <input
            type="text"
            required
            value={name}
            onChange={(e) => onUpdate({ name: e.target.value })}
            placeholder="e.g. Growth Enterprise Tier"
            className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 font-medium"
          />
        </div>

        <div>
          <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">
            Plan Code <span className="text-rose-500">*</span>
          </label>
          <input
            type="text"
            required
            value={code}
            onChange={(e) => onUpdate({ code: e.target.value.toUpperCase().replace(/\s+/g, '_') })}
            placeholder="e.g. TIER_GROWTH"
            className="w-full px-3 py-2 text-xs font-mono rounded-xl border border-slate-200 focus:outline-blue-600 font-bold"
          />
        </div>
      </div>

      <div>
        <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1.5">
          Plan Target Audience <span className="text-rose-500">*</span>
        </label>
        <div className="grid grid-cols-3 gap-2.5">
          {[
            { id: 'COMPANY', label: 'Company / Employer', icon: Building2, desc: 'Corporate hiring teams' },
            { id: 'INDIVIDUAL_USER', label: 'Candidate User', icon: User, desc: 'Job seekers & applicants' },
            { id: 'ADDON', label: 'Platform Add-on', icon: Sparkles, desc: 'Meters, credits & meters' },
          ].map((type) => {
            const Icon = type.icon;
            const active = audience === type.id;
            return (
              <div
                key={type.id}
                onClick={() => onUpdate({ audience: type.id })}
                className={`p-3 rounded-xl border cursor-pointer transition-all ${
                  active ? 'bg-blue-50/60 border-blue-600 text-blue-900 shadow-xs' : 'bg-white border-slate-200/80 hover:bg-slate-50'
                }`}
              >
                <div className="flex items-center gap-2 mb-1">
                  <Icon className={`w-4 h-4 ${active ? 'text-blue-600' : 'text-slate-500'}`} />
                  <span className="text-xs font-bold">{type.label}</span>
                </div>
                <p className="text-[10px] text-slate-500">{type.desc}</p>
              </div>
            );
          })}
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div>
          <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">
            Duration Billing Model
          </label>
          <select
            value={durationType}
            onChange={(e) => onUpdate({ durationType: e.target.value })}
            className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 bg-white"
          >
            <option value="Recurring">Recurring Subscription</option>
            <option value="One-time">One-time Fixed Contract</option>
            <option value="Usage-based">Usage-based Metered Tier</option>
          </select>
        </div>

        <div>
          <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">
            Plan Description
          </label>
          <textarea
            rows={2}
            value={description}
            onChange={(e) => onUpdate({ description: e.target.value })}
            placeholder="Concise overview of features and target customer profile..."
            className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 resize-none"
          />
        </div>
      </div>
    </div>
  );
};
