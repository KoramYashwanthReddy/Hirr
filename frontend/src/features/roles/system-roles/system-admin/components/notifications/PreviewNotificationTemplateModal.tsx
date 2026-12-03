import React from 'react';
import { X, Mail, ShieldCheck, ExternalLink } from 'lucide-react';
import { NotificationTemplateItem } from '../../types/system-admin-notifications.types';

export interface PreviewNotificationTemplateModalProps {
  template: NotificationTemplateItem;
  isOpen: boolean;
  onClose: () => void;
  onEdit: () => void;
}

const SAMPLE_VARS: Record<string, string> = {
  user_name: 'Koram Yashwanth Reddy',
  company_name: 'Brandforce Global Corp',
  node_id: 'cluster-ap-south-1a',
  amount: '1,24,000',
  due_date: '30-Nov-2026',
  window_start: 'Sunday 02:00 UTC',
  action_url: 'https://hyrrapp.com/system-admin',
};

export const PreviewNotificationTemplateModal: React.FC<PreviewNotificationTemplateModalProps> = ({
  template, isOpen, onClose, onEdit,
}) => {
  if (!isOpen) return null;

  const interpolate = (text: string) => {
    return text.replace(/\{\{([^}]+)\}\}/g, (_, k) => SAMPLE_VARS[k] || `[${k}]`);
  };

  const renderedSubject = interpolate(template.subject);
  const renderedBody = interpolate(template.body || template.subject);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-4 overflow-y-auto animate-in fade-in duration-150">
      <div className="relative w-full max-w-2xl bg-white rounded-3xl border border-slate-200 shadow-2xl overflow-hidden my-8">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between bg-slate-50/70">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-xl bg-blue-50 text-blue-600 border border-blue-200">
              <Mail className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-sm font-bold text-slate-900 font-display">Email Client Preview</h3>
              <p className="text-[11px] font-mono text-slate-500">Interpolated with sample runtime variables</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100 transition-colors">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="p-6 space-y-4">
          <div className="rounded-2xl border border-slate-200 bg-slate-50/70 p-4 space-y-2 text-xs">
            <div className="flex items-center gap-2">
              <span className="font-semibold text-slate-500 w-16">From:</span>
              <span className="text-slate-800 font-medium">Hyrr Enterprise System &lt;no-reply@hyrrapp.com&gt;</span>
            </div>
            <div className="flex items-center gap-2">
              <span className="font-semibold text-slate-500 w-16">To:</span>
              <span className="text-slate-800 font-medium">operator@hyrrapp.com</span>
            </div>
            <div className="flex items-center gap-2">
              <span className="font-semibold text-slate-500 w-16">Subject:</span>
              <span className="text-slate-900 font-bold font-mono">{renderedSubject}</span>
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200/90 bg-white p-6 shadow-xs space-y-4">
            <div className="flex items-center justify-between pb-4 border-b border-slate-100">
              <div className="flex items-center gap-2">
                <div className="w-7 h-7 rounded-lg bg-slate-900 text-white flex items-center justify-center font-bold text-xs font-display">
                  H
                </div>
                <span className="text-sm font-bold text-slate-900 tracking-tight font-display">
                  Hyrr. <span className="text-blue-600 font-mono text-[10px] uppercase font-bold">Platform</span>
                </span>
              </div>
              <span className="text-[10px] font-mono text-slate-400">Automated Dispatch</span>
            </div>

            <div className="space-y-3 py-2">
              <h4 className="text-sm font-bold text-slate-900">{template.name}</h4>
              <p className="text-xs text-slate-600 whitespace-pre-line leading-relaxed font-sans">
                {renderedBody}
              </p>
            </div>

            <div className="pt-3">
              <div className="inline-flex items-center gap-2 px-4 py-2 bg-blue-600 text-white text-xs font-semibold rounded-xl shadow-xs">
                <span>View Details in Console</span>
                <ExternalLink className="w-3.5 h-3.5" />
              </div>
            </div>

            <div className="pt-4 border-t border-slate-100 text-[10px] text-slate-400 flex items-center justify-between">
              <span className="flex items-center gap-1">
                <ShieldCheck className="w-3.5 h-3.5 text-emerald-600" />
                Cryptographically signed by Hyrr Dispatch Engine
              </span>
              <span>Confidential • Multi-Tenant Isolated</span>
            </div>
          </div>
        </div>

        <div className="px-6 py-3 bg-slate-50 border-t border-slate-100 flex items-center justify-between text-xs">
          <span className="text-[11px] font-mono text-slate-500">
            Category: <strong className="text-slate-700">{template.category}</strong> • Status: <strong className={template.active ? 'text-emerald-700' : 'text-slate-500'}>{template.active ? 'Active' : 'Inactive'}</strong>
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button" onClick={() => { onClose(); onEdit(); }}
              className="px-4 py-1.5 rounded-xl text-xs font-semibold text-blue-600 bg-blue-50 hover:bg-blue-100 border border-blue-200 transition-colors"
            >
              Edit This Template
            </button>
            <button
              type="button" onClick={onClose}
              className="px-4 py-1.5 rounded-xl text-xs font-semibold text-slate-600 hover:bg-slate-200 transition-colors"
            >
              Close
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
