import React, { useState, useMemo } from 'react';
import { Search, RefreshCw, Kanban } from 'lucide-react';
import { useEnterprisePipeline } from './useEnterprisePipeline';
import { KanbanCard } from './KanbanCard';
import { KanbanDetailDrawer } from './KanbanDetailDrawer';
import type { PipelineCard } from './pipeline.types';

interface Props {
  initialDomain?: string;
  initialJobId?: number;
}

export const EnterpriseKanbanBoard: React.FC<Props> = ({ initialDomain, initialJobId }) => {
  const {
    board, domain, setDomain, jobId, setJobId, search, setSearch, priority, setPriority,
    loading, transitioningId, error, notice, clearNotice, refresh, moveCard,
  } = useEnterprisePipeline(initialDomain, initialJobId);

  const [dragOverStage, setDragOverStage] = useState<string | null>(null);
  const [selectedCard, setSelectedCard] = useState<PipelineCard | null>(null);

  const priorityOptions = useMemo(() => {
    const set = new Set<string>();
    board?.columns.forEach((col) => col.cards.forEach((c) => { if (c.priority) set.add(c.priority.toUpperCase()); }));
    return Array.from(set).sort();
  }, [board]);

  return (
    <div className="space-y-4">
      {board && board.availableDomains.length > 1 && (
        <div className="flex flex-wrap items-center gap-2">
          {board.availableDomains.map((d) => (
            <button
              key={d.domainKey}
              type="button"
              onClick={() => setDomain(d.domainKey)}
              className={`px-3.5 py-1.5 rounded-xl text-xs font-medium border transition-colors cursor-pointer ${
                (domain || board.domainKey) === d.domainKey
                  ? 'bg-blue-600 text-white border-blue-600 shadow-xs'
                  : 'bg-white text-slate-600 border-slate-200 hover:bg-slate-50'
              }`}
            >
              {d.label}
            </button>
          ))}
        </div>
      )}

      <div className="p-4 bg-white rounded-2xl border border-slate-200/90 shadow-xs flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap flex-1 items-center gap-2.5">
          <div className="relative flex-1 min-w-[200px] max-w-xs">
            <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search items, keys, tenants..."
              className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-none"
            />
          </div>
          {!initialJobId && board?.availableJobs && board.availableJobs.length > 0 && (
            <select
              aria-label="Filter pipeline by job"
              value={jobId ?? ''}
              onChange={(e) => setJobId(e.target.value ? Number(e.target.value) : undefined)}
              className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700 max-w-[240px]"
            >
              <option value="">All Company Jobs</option>
              {board.availableJobs.map((j) => (
                <option key={j.jobId} value={j.jobId}>{j.title}</option>
              ))}
            </select>
          )}
          {priorityOptions.length > 0 && (
            <select
              value={priority}
              onChange={(e) => setPriority(e.target.value)}
              className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700"
            >
              <option value="ALL">All Priorities</option>
              {priorityOptions.map((p) => <option key={p} value={p}>{p}</option>)}
            </select>
          )}
        </div>

        <div className="flex items-center gap-3 text-xs text-slate-500">
          {board && <span>Total: <strong className="text-slate-900 font-mono">{board.totalItems}</strong></span>}
          <button
            type="button"
            onClick={() => { void refresh(); }}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 font-medium cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
        </div>
      </div>

      {notice && (
        <div className="flex items-center justify-between rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs text-emerald-800">
          <span>{notice}</span>
          <button type="button" onClick={clearNotice} className="font-semibold underline cursor-pointer">Dismiss</button>
        </div>
      )}

      {error && (
        <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-xs text-rose-800">{error}</p>
      )}

      {loading && !board ? (
        <div className="grid grid-cols-1 md:grid-cols-3 lg:grid-cols-5 gap-4">
          {[1, 2, 3, 4, 5].map((n) => <div key={n} className="h-80 rounded-2xl bg-white border border-slate-200 animate-pulse" />)}
        </div>
      ) : !board || board.columns.length === 0 ? (
        <div className="py-16 bg-white rounded-2xl border border-slate-200 text-center text-xs text-slate-400">
          <Kanban className="w-10 h-10 text-slate-300 mx-auto mb-2" />
          <p className="font-semibold text-slate-700">No pipeline stages available for this workspace.</p>
        </div>
      ) : (
        <div className="flex gap-4 overflow-x-auto pb-4">
          {board.columns.map((col) => (
            <section
              key={col.stageKey}
              onDragOver={(e) => { e.preventDefault(); setDragOverStage(col.stageKey); }}
              onDragLeave={() => setDragOverStage(null)}
              onDrop={(e) => {
                e.preventDefault();
                setDragOverStage(null);
                const id = Number(e.dataTransfer.getData('text/plain'));
                if (id) void moveCard(id, col.stageKey);
              }}
              className={`w-76 shrink-0 rounded-2xl border p-3 flex flex-col gap-3 transition-colors ${
                dragOverStage === col.stageKey ? 'bg-blue-50/70 border-blue-300' : 'bg-slate-50/80 border-slate-200/90'
              }`}
            >
              <header className="flex items-center justify-between px-1">
                <h3 className="text-xs font-semibold text-slate-800 truncate">{col.label}</h3>
                <span className="px-2 py-0.5 rounded-full text-[11px] font-mono font-semibold bg-white border border-slate-200 text-slate-600">
                  {col.count}
                </span>
              </header>
              <div className="space-y-2.5 min-h-[140px]">
                {col.cards.length === 0 ? (
                  <div className="py-8 text-center text-[11px] text-slate-400 border border-dashed border-slate-200 rounded-xl">
                    Drop items here
                  </div>
                ) : (
                  col.cards.map((card) => (
                    <KanbanCard
                      key={card.id}
                      card={card}
                      busy={transitioningId === card.id}
                      onSelect={setSelectedCard}
                      onMove={(id, stage) => { void moveCard(id, stage); }}
                    />
                  ))
                )}
              </div>
            </section>
          ))}
        </div>
      )}

      <KanbanDetailDrawer
        card={selectedCard}
        busy={transitioningId === selectedCard?.id}
        onClose={() => setSelectedCard(null)}
        onMove={moveCard}
      />
    </div>
  );
};
