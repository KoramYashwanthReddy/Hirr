import React from 'react';
import { CheckCircle2, Shield, Activity, Zap, Play } from 'lucide-react';
import { PaymentProviderConfig } from '../../types/system-admin-billing.types';

interface Props {
  provider: PaymentProviderConfig;
  onSetDefault: (provider: string) => void;
  onTestConnection?: (provider: PaymentProviderConfig) => void;
}

export const GatewayCard: React.FC<Props> = ({ provider, onSetDefault, onTestConnection }) => {
  return (
    <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs flex flex-col justify-between">
      <div>
        <div className="flex items-start justify-between">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-xl bg-blue-50 border border-blue-100 flex items-center justify-center text-blue-700 font-bold">
              <Zap className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-base font-bold text-slate-900">{provider.displayName}</h3>
                {provider.isDefault && (
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-100 text-blue-800 border border-blue-200">
                    DEFAULT ROUTE
                  </span>
                )}
              </div>
              <p className="text-xs text-slate-400 font-mono">
                {provider.provider} · {provider.environment}
              </p>
            </div>
          </div>
          <span
            className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${
              provider.enabled
                ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                : 'bg-slate-100 text-slate-500 border-slate-200'
            }`}
          >
            {provider.enabled ? 'ENABLED' : 'DISABLED'}
          </span>
        </div>

        <div className="mt-4 pt-3 border-t border-slate-100 grid grid-cols-2 gap-2 text-xs text-slate-600">
          <div>
            <span className="text-[10px] font-mono uppercase text-slate-400 block font-semibold">Webhooks</span>
            <span className="font-semibold text-slate-800">{provider.supportsWebhooks ? 'Active' : 'Disabled'}</span>
          </div>
          <div>
            <span className="text-[10px] font-mono uppercase text-slate-400 block font-semibold">Refund Engine</span>
            <span className="font-semibold text-slate-800">{provider.supportsRefunds ? 'Supported' : 'Manual'}</span>
          </div>
        </div>

        {provider.supportedMethods && (
          <div className="mt-3">
            <span className="text-[10px] font-mono uppercase text-slate-400 block font-semibold mb-1">Payment Rails</span>
            <div className="flex flex-wrap gap-1.5">
              {provider.supportedMethods.map((m) => (
                <span
                  key={m}
                  className="px-2 py-0.5 rounded-md bg-slate-100 font-mono text-[10px] font-medium text-slate-700"
                >
                  {m}
                </span>
              ))}
            </div>
          </div>
        )}
      </div>

      <div className="mt-5 pt-3 border-t border-slate-100 flex items-center justify-between gap-2">
        <div className="flex items-center gap-1.5 text-xs text-emerald-600 font-medium">
          <Activity className="w-3.5 h-3.5" />
          <span>Gateway Healthy</span>
        </div>
        <div className="flex items-center gap-2">
          {onTestConnection && (
            <button
              type="button"
              onClick={() => onTestConnection(provider)}
              className="px-2.5 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 cursor-pointer"
            >
              Test Ping
            </button>
          )}
          {!provider.isDefault && (
            <button
              type="button"
              onClick={() => onSetDefault(provider.provider)}
              className="px-3 py-1.5 rounded-xl text-xs font-semibold text-blue-600 hover:bg-blue-50 border border-blue-200/60 cursor-pointer"
            >
              Make Default
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
