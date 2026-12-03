import React, { useState } from 'react';
import {
  BookOpen,
  Search,
  Copy,
  Check,
  Tag,
  Plus,
} from 'lucide-react';
import { KnowledgeMacro } from '../../types/system-admin-support.types';

export interface SupportKnowledgeTabProps {
  macros: KnowledgeMacro[];
}

export const SupportKnowledgeTab: React.FC<SupportKnowledgeTabProps> = ({ macros }) => {
  const [copiedId, setCopiedId] = useState<string | null>(null);
  const [filterCat, setFilterCat] = useState<string>('ALL');

  const handleCopy = (id: string, text: string) => {
    void navigator.clipboard.writeText(text);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 2000);
  };

  const filtered = macros.filter((m) => filterCat === 'ALL' || m.category === filterCat);

  return (
    <div className="space-y-6">
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h2 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <BookOpen className="w-4 h-4 text-blue-600" />
            <span>Knowledge Base & Response Macros</span>
          </h2>
          <p className="text-xs text-slate-500 mt-1">
            Standard Operating Procedures (SOPs), canned responses, and prompt macros used across enterprise support and the AI Copilot.
          </p>
        </div>

        <span className="px-3 py-1.5 rounded-xl bg-blue-50 text-blue-700 border border-blue-200 text-xs font-mono font-bold shrink-0">
          SOP & Macro Registry
        </span>
      </div>

      {filtered.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-12 text-center shadow-xs">
          <div className="w-12 h-12 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center mx-auto mb-3">
            <BookOpen className="w-6 h-6" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">No Canned Macro Templates Found</h3>
          <p className="text-xs text-slate-500 mt-1 max-w-md mx-auto">
            No saved reply macros found in the database. Saved responses created in the backend will appear here dynamically.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
          {filtered.map((m) => (
            <div
              key={m.id}
              className="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs flex flex-col justify-between space-y-4 hover:border-slate-300 transition-all"
            >
              <div className="space-y-2.5">
                <div className="flex items-center justify-between">
                  <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200">
                    {m.shortcut}
                  </span>
                  <span className="text-[10px] font-mono text-slate-400">
                    Used {m.usageCount} times
                  </span>
                </div>

                <h3 className="text-sm font-bold text-slate-900 line-clamp-2">
                  {m.title}
                </h3>

                <div className="p-3 bg-slate-50 rounded-xl border border-slate-100 text-xs text-slate-600 font-mono whitespace-pre-wrap line-clamp-4 leading-relaxed">
                  {m.content}
                </div>
              </div>

              <div className="pt-3 border-t border-slate-100 flex items-center justify-between">
                <span className="text-[11px] font-semibold text-slate-500">
                  Category: {m.category}
                </span>
                <button
                  type="button"
                  onClick={() => handleCopy(m.id, m.content)}
                  className="inline-flex items-center gap-1 text-xs font-semibold text-blue-600 hover:text-blue-700 transition-colors"
                >
                  {copiedId === m.id ? (
                    <>
                      <Check className="w-3.5 h-3.5 text-emerald-600" />
                      <span className="text-emerald-600">Copied</span>
                    </>
                  ) : (
                    <>
                      <Copy className="w-3.5 h-3.5" />
                      <span>Copy Snippet</span>
                    </>
                  )}
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
