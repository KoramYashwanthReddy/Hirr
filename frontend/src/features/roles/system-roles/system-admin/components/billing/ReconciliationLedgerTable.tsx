import React from 'react';
import { Scale, CheckCircle2, AlertTriangle, ShieldCheck } from 'lucide-react';
import { ReconciliationItem } from '../../types/system-admin-billing.types';

interface Props {
  records: ReconciliationItem[];
}

export const ReconciliationLedgerTable: React.FC<Props> = ({ records }) => {
  if (records.length === 0) {
    return (
      <div className="p-12 text-center bg-white rounded-2xl border border-slate-200/80">
        <Scale className="w-10 h-10 text-slate-300 mx-auto mb-2" />
        <h3 className="text-sm font-bold text-slate-800">Zero Reconciliation Discrepancies</h3>
        <p className="text-xs text-slate-500 mt-1">All payment gateway settlements perfectly match ledger balance sheets.</p>
      </div>
    );
  }

  return (
    <div className="overflow-hidden bg-white rounded-2xl border border-slate-200/80 shadow-xs">
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-slate-200/70 bg-slate-50/70 text-[10px] font-mono uppercase tracking-wider text-slate-400 font-bold">
              <th className="py-3 px-4">Transaction Ref</th>
              <th className="py-3 px-4">Gateway Amount</th>
              <th className="py-3 px-4">Ledger Amount</th>
              <th className="py-3 px-4">Difference</th>
              <th className="py-3 px-4">Provider</th>
              <th className="py-3 px-4">Status</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 text-xs">
            {records.map((r) => (
              <tr key={r.id} className="hover:bg-blue-50/30 transition-colors">
                <td className="py-3 px-4 font-mono font-bold text-slate-900">{r.transactionReference}</td>
                <td className="py-3 px-4 font-bold text-slate-800">₹{r.gatewayAmount.toLocaleString()}</td>
                <td className="py-3 px-4 font-bold text-slate-800">₹{r.ledgerAmount.toLocaleString()}</td>
                <td className="py-3 px-4 font-mono">
                  {r.difference === 0 ? (
                    <span className="text-emerald-600 font-bold">₹0</span>
                  ) : (
                    <span className="text-rose-600 font-bold">₹{r.difference.toLocaleString()}</span>
                  )}
                </td>
                <td className="py-3 px-4 font-mono text-slate-600">{r.provider}</td>
                <td className="py-3 px-4">
                  <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border inline-flex items-center gap-1 ${
                    r.status === 'MATCHED'
                      ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                      : 'bg-rose-50 text-rose-700 border-rose-200'
                  }`}>
                    {r.status === 'MATCHED' ? <CheckCircle2 className="w-3 h-3" /> : <AlertTriangle className="w-3 h-3" />}
                    {r.status}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
