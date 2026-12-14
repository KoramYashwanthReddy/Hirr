import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Kanban } from 'lucide-react';
import { EnterpriseKanbanBoard } from '../../../../../shared/pipeline/EnterpriseKanbanBoard';

export const UserEnterprisePipelinePage: React.FC = () => (
  <div className="min-h-screen bg-slate-50 text-slate-900">
    <header className="bg-white border-b border-slate-200 px-6 py-4">
      <div className="max-w-7xl mx-auto flex items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="p-2 rounded-xl bg-blue-50 text-blue-600 border border-blue-100">
            <Kanban className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-lg font-bold font-space-grotesk text-slate-900">My Application Kanban Pipeline</h1>
            <p className="text-xs text-slate-500">Track and manage your job applications across every hiring stage</p>
          </div>
        </div>
        <Link
          to="/app/welcome"
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-medium text-slate-700"
        >
          <ArrowLeft className="w-3.5 h-3.5" /> Back to Home
        </Link>
      </div>
    </header>
    <main className="max-w-7xl mx-auto p-6">
      <EnterpriseKanbanBoard initialDomain="CANDIDATE_APPLICATIONS" />
    </main>
  </div>
);
