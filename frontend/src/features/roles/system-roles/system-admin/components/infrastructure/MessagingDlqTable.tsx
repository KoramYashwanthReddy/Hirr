import React from 'react';
import { MessagingDlqItem } from '../../types/system-admin-billing.types';
import { Mail, RefreshCw, AlertTriangle, ShieldCheck } from 'lucide-react';

interface MessagingDlqTableProps {
  messages: MessagingDlqItem[];
  onRetry: (id: string) => Promise<void>;
  onRefresh: () => void;
}

export const MessagingDlqTable: React.FC<MessagingDlqTableProps> = ({ messages, onRetry, onRefresh }) => {
  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2">
          <Mail className="w-5 h-5 text-blue-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">Dead-Letter Queue (DLQ) &amp; Messaging Reliability</h3>
            <p className="text-xs text-slate-500">Unprocessed event payloads, poisonous messages, and manual re-queue controls</p>
          </div>
        </div>
        <button type="button" onClick={onRefresh} className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
          <RefreshCw className="w-4 h-4" />
        </button>
      </div>

      {messages.length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          <ShieldCheck className="w-8 h-8 text-emerald-400 mx-auto mb-2" />
          Zero dead-letter queue messages. All message queues operating at 100% throughput.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2.5 px-3">Queue</th>
                <th className="py-2.5 px-3">Type</th>
                <th className="py-2.5 px-3">Failure Reason</th>
                <th className="py-2.5 px-3">Attempts</th>
                <th className="py-2.5 px-3">Failed At</th>
                <th className="py-2.5 px-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {messages.map((m) => (
                <tr key={m.id} className="hover:bg-slate-50/60">
                  <td className="py-3 px-3 font-mono font-bold text-slate-800">{m.queueName}</td>
                  <td className="py-3 px-3 text-slate-600">{m.messageType}</td>
                  <td className="py-3 px-3 text-rose-600 max-w-xs truncate" title={m.failureReason}>
                    <span className="flex items-center gap-1"><AlertTriangle className="w-3.5 h-3.5 shrink-0" /> {m.failureReason}</span>
                  </td>
                  <td className="py-3 px-3 font-mono">{m.retryAttempts}</td>
                  <td className="py-3 px-3 text-slate-400">{m.failedAt}</td>
                  <td className="py-3 px-3 text-right">
                    <button
                      type="button"
                      onClick={() => onRetry(m.id)}
                      className="px-2.5 py-1 rounded-lg bg-blue-50 text-blue-700 font-bold hover:bg-blue-100 cursor-pointer transition-colors"
                    >
                      Redeliver
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
