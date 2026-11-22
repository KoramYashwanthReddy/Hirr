import React from 'react';
import { ReferralFinancialLedgerSummary, FinancialReconciliationSummary } from '../../types/system-admin-referrals.types';
import { DollarSign, Landmark, ArrowUpRight, ShieldCheck, RefreshCw, Scale } from 'lucide-react';

interface ReferralFinancialLedgerTableProps {
  ledger: ReferralFinancialLedgerSummary | null;
  reconciliation?: FinancialReconciliationSummary | null;
  onRunReconciliation?: () => void;
}

export const ReferralFinancialLedgerTable: React.FC<ReferralFinancialLedgerTableProps> = ({
  ledger,
  reconciliation,
  onRunReconciliation,
}) => {
  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <Landmark className="w-4 h-4 text-emerald-600" /> Escrow Reserve
          </div>
          <p className="text-xl font-bold text-slate-900">{ledger?.currency || 'INR'} {(ledger?.escrowBalance ?? 0).toLocaleString()}</p>
          <span className="text-[10px] text-emerald-600 font-bold">100% collateralized</span>
        </div>

        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <DollarSign className="w-4 h-4 text-blue-600" /> Accrued Liability
          </div>
          <p className="text-xl font-bold text-slate-900">{ledger?.currency || 'INR'} {(ledger?.totalAccruedLiability ?? 0).toLocaleString()}</p>
          <span className="text-[10px] text-slate-400">Total earned bounties</span>
        </div>

        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <ArrowUpRight className="w-4 h-4 text-indigo-600" /> Paid This Month
          </div>
          <p className="text-xl font-bold text-slate-900">{ledger?.currency || 'INR'} {(ledger?.disbursedThisMonth ?? 0).toLocaleString()}</p>
          <span className="text-[10px] text-slate-400">Direct bank payouts</span>
        </div>

        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <ShieldCheck className="w-4 h-4 text-amber-600" /> Disputed Hold
          </div>
          <p className="text-xl font-bold text-slate-900">{ledger?.currency || 'INR'} {(ledger?.disputedHoldAmount ?? 0).toLocaleString()}</p>
          <span className="text-[10px] text-amber-600 font-bold">Frozen pending review</span>
        </div>
      </div>

      {reconciliation && (
        <div className="p-4 bg-slate-50 border border-slate-200/80 rounded-xl flex flex-wrap items-center justify-between gap-3 text-xs">
          <div className="flex items-center gap-2">
            <Scale className="w-4 h-4 text-blue-600" />
            <div>
              <span className="font-semibold text-slate-800">Financial Reconciliation Audit:</span>{' '}
              <span className={`font-bold ${reconciliation.status === 'BALANCED' ? 'text-emerald-700' : 'text-amber-700'}`}>
                {reconciliation.status}
              </span>{' '}
              ({reconciliation.totalCheckedRecords} accounts verified, variance: ₹{reconciliation.varianceAmount})
            </div>
          </div>
          {onRunReconciliation && (
            <button
              onClick={onRunReconciliation}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-blue-700 bg-white border border-blue-200 hover:bg-blue-50 rounded-lg shadow-2xs transition-colors"
            >
              <RefreshCw className="w-3.5 h-3.5" /> Run Audit Reconciliation
            </button>
          )}
        </div>
      )}

      <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
        <h3 className="text-sm font-bold text-slate-800">Recent Ledger Disbursements</h3>
        {(ledger?.recentDisbursements || []).length === 0 ? (
          <p className="text-xs text-slate-400 py-6 text-center">No recent ledger disbursements recorded.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                  <th className="py-2 px-3">Transaction ID</th>
                  <th className="py-2 px-3">Recipient</th>
                  <th className="py-2 px-3">Campaign</th>
                  <th className="py-2 px-3">Amount</th>
                  <th className="py-2 px-3">Settled At</th>
                  <th className="py-2 px-3 text-right">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {ledger?.recentDisbursements.map((d) => (
                  <tr key={d.id} className="hover:bg-slate-50/60">
                    <td className="py-3 px-3 font-mono text-slate-800 font-bold">{d.id}</td>
                    <td className="py-3 px-3 font-medium text-slate-700">{d.recipient}</td>
                    <td className="py-3 px-3 text-slate-500">{d.campaign}</td>
                    <td className="py-3 px-3 font-mono font-bold text-slate-900">₹{(d.amount ?? 0).toLocaleString()}</td>
                    <td className="py-3 px-3 text-slate-400">{d.settledAt}</td>
                    <td className="py-3 px-3 text-right">
                      <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700">
                        {d.status}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};
