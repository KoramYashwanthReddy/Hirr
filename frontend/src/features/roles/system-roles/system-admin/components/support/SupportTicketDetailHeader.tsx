import React from 'react';
import { Building2, X } from 'lucide-react';
import { SupportTicket } from '../../types/system-admin-support.types';

export const SupportTicketDetailHeader: React.FC<{
  ticket: SupportTicket;
  onClose: () => void;
}> = ({ ticket, onClose }) => (

  <div className="px-6 py-4 bg-slate-50 border-b border-slate-200 flex items-center justify-between shrink-0">
    <div className="flex items-center gap-3">
      <span
        className={`px-2.5 py-1 rounded-lg text-xs font-mono font-bold ${
          ticket.priority === 'P1_CRITICAL'
            ? 'bg-rose-600 text-white'
            : ticket.priority === 'P2_HIGH'
            ? 'bg-amber-500 text-white'
            : 'bg-blue-600 text-white'
        }`}
      >
        {ticket.priority.replace('_', ' ')}
      </span>
      <div>
        <div className="flex items-center gap-2">
          <span className="text-sm font-mono font-bold text-slate-900">
            {ticket.referenceNumber}
          </span>
          <span className="text-xs text-slate-400">â€¢</span>
          <span className="text-xs font-semibold text-slate-600">
            {ticket.category}
          </span>
        </div>
        <h2 className="text-sm font-bold text-slate-900 mt-0.5 line-clamp-1">
          {ticket.subject}
        </h2>
      </div>
    </div>

    <div className="flex items-center gap-2">
      <button
        type="button"
        onClick={onClose}
        className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-200/60 transition-colors cursor-pointer"
      >
        <X className="w-5 h-5" />
      </button>
    </div>
  </div>
);

