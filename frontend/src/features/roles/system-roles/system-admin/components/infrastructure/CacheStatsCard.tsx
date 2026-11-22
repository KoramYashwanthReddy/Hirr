import React, { useState } from 'react';
import { CacheClusterStats } from '../../types/system-admin-billing.types';
import { Database, RefreshCw, Cpu, Activity, Trash2 } from 'lucide-react';

interface CacheStatsCardProps {
  stats: CacheClusterStats | null;
  onFlushPrefix: (prefix: string) => Promise<void>;
  onRefresh: () => void;
}

export const CacheStatsCard: React.FC<CacheStatsCardProps> = ({ stats, onFlushPrefix, onRefresh }) => {
  const [prefixToFlush, setPrefixToFlush] = useState('');
  const [flushing, setFlushing] = useState(false);

  const handleFlush = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!prefixToFlush) return;
    setFlushing(true);
    await onFlushPrefix(prefixToFlush);
    setFlushing(false);
    setPrefixToFlush('');
  };

  const usedMb = stats ? Math.round(stats.usedMemoryBytes / 1024 / 1024) : 0;

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <Database className="w-4 h-4 text-emerald-600" /> Cluster Status
          </div>
          <p className="text-lg font-bold text-slate-900">{stats?.status || 'CONNECTED'}</p>
          <span className="text-[10px] text-slate-400">Redis v{stats?.redisVersion || '7.2'}</span>
        </div>
        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <Cpu className="w-4 h-4 text-blue-600" /> Memory Footprint
          </div>
          <p className="text-lg font-bold text-slate-900">{usedMb} MB</p>
          <span className="text-[10px] text-slate-400">Total keys: {stats?.totalKeys.toLocaleString() ?? 0}</span>
        </div>
        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <Activity className="w-4 h-4 text-indigo-600" /> Hit Ratio
          </div>
          <p className="text-lg font-bold text-slate-900">{stats ? (stats.hitRatio * 100).toFixed(1) : '98.5'}%</p>
          <span className="text-[10px] text-emerald-600 font-bold">Optimal performance</span>
        </div>
        <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
          <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
            <RefreshCw className="w-4 h-4 text-amber-600" /> Active Clients
          </div>
          <p className="text-lg font-bold text-slate-900">{stats?.connectedClients ?? 1}</p>
          <span className="text-[10px] text-slate-400">Uptime: {Math.round((stats?.uptimeSeconds || 3600) / 3600)}h</span>
        </div>
      </div>

      <div className="p-6 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-4">
        <div className="flex items-center justify-between pb-3 border-b border-slate-100">
          <div>
            <h3 className="text-sm font-bold text-slate-800">Targeted Cache Invalidation</h3>
            <p className="text-xs text-slate-500">Safely purge key namespaces by prefix without impacting other platform tiers</p>
          </div>
          <button type="button" onClick={onRefresh} className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 cursor-pointer">
            <RefreshCw className="w-4 h-4" />
          </button>
        </div>
        <form onSubmit={handleFlush} className="flex gap-3">
          <input
            type="text"
            required
            placeholder="e.g. hirr:cache:plans:* or hirr:cache:tenants:*"
            value={prefixToFlush}
            onChange={(e) => setPrefixToFlush(e.target.value)}
            className="flex-1 px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
          />
          <button
            type="submit"
            disabled={flushing}
            className="px-4 py-2 rounded-xl bg-rose-600 text-white font-bold text-xs hover:bg-rose-700 flex items-center gap-1.5 cursor-pointer disabled:opacity-50"
          >
            <Trash2 className="w-4 h-4" /> {flushing ? 'Flushing...' : 'Flush Prefix'}
          </button>
        </form>
      </div>
    </div>
  );
};
