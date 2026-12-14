import React from 'react';
import { RefreshCw, Play, FileSpreadsheet, ShieldAlert, CheckCircle2 } from 'lucide-react';
import { Link } from 'react-router-dom';

interface Props {
  onSweep: () => void;
  isSweeping: boolean;
  actionMessage: string | null;
  onClearMessage: () => void;
}

export const BillingQuickActionsSection: React.FC<Props> = ({
  onSweep,
  isSweeping,
  actionMessage,
  onClearMessage,
}) => {
  return (
    <section className="space-y-3">
      {actionMessage && (
        <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between animate-in fade-in">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
            <span>{actionMessage}</span>
          </div>
          <button
            type="button"
            onClick={onClearMessage}
            className="text-[11px] font-bold text-emerald-700 hover:underline cursor-pointer"
          >
            Dismiss
          </button>
        </div>
      )}

      <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
          <div>
            <h3 className="text-xs font-bold font-mono uppercase tracking-wider text-slate-700">
              Autonomous Financial Operations & Triggers
            </h3>
            <p className="text-[11px] text-slate-500 mt-0.5">
              Execute cluster background sweeps, process due renewals, and inspect discrepancy ledgers.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={onSweep}
              disabled={isSweeping}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 disabled:opacity-50 transition-colors shadow-xs cursor-pointer"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isSweeping ? 'animate-spin' : ''}`} />
              {isSweeping ? 'Sweeping...' : 'Run Lifecycle Sweep'}
            </button>
            <Link
              to="/system-admin/billing/dunning"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
            >
              <Play className="w-3.5 h-3.5 text-amber-600" />
              Dunning Operations
            </Link>
            <Link
              to="/system-admin/billing/invoices"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
            >
              <FileSpreadsheet className="w-3.5 h-3.5 text-blue-600" />
              Invoices & AR Ledger
            </Link>
            <Link
              to="/system-admin/billing/revenue-analytics"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
            >
              Revenue & Retention
            </Link>
            <Link
              to="/system-admin/billing/operations"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
            >
              Billing Operations
            </Link>
            <Link
              to="/system-admin/billing/tax"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
            >
              Tax Engine
            </Link>
            <Link
              to="/system-admin/billing/ledger"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
            >
              Financial Ledger
            </Link>
            <Link
              to="/system-admin/subscriptions/contracts"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
            >
              Enterprise Contracts
            </Link>
            <Link
              to="/system-admin/subscriptions/exceptions"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
            >
              Exceptions
            </Link>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-3">
          <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100">
            <p className="text-[10px] font-mono uppercase text-slate-400 font-bold">Auto-Renew Status</p>
            <p className="text-sm font-bold text-slate-800 mt-1">94.2% Enabled</p>
            <p className="text-[11px] text-slate-500 mt-0.5">Recurring card / UPI mandates healthy</p>
          </div>
          <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100">
            <p className="text-[10px] font-mono uppercase text-slate-400 font-bold">Billing Gateway Health</p>
            <p className="text-sm font-bold text-emerald-600 mt-1">100% Operational</p>
            <p className="text-[11px] text-slate-500 mt-0.5">Razorpay & Stripe webhooks active</p>
          </div>
          <div className="p-3 rounded-xl bg-slate-50/70 border border-slate-100">
            <p className="text-[10px] font-mono uppercase text-slate-400 font-bold">Discrepancy Alerts</p>
            <p className="text-sm font-bold text-slate-800 mt-1">0 Open Anomalies</p>
            <p className="text-[11px] text-slate-500 mt-0.5">Ledger balances strictly reconciled</p>
          </div>
        </div>
      </div>
    </section>
  );
};
