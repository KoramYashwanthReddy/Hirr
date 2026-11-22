import React from 'react';
import { Search, RotateCcw } from 'lucide-react';

interface Props {
  search: string;
  onSearchChange: (v: string) => void;
  category: string;
  onCategoryChange: (v: string) => void;
  status: string;
  onStatusChange: (v: string) => void;
  env: string;
  onEnvChange: (v: string) => void;
  onReset: () => void;
}

export const PlatformIntegrationsFilters: React.FC<Props> = ({
  search,
  onSearchChange,
  category,
  onCategoryChange,
  status,
  onStatusChange,
  env,
  onEnvChange,
  onReset,
}) => {
  return (
    <div className="flex flex-wrap items-center gap-2.5">
      <div className="relative flex-1 min-w-[220px]">
        <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
        <input
          type="text"
          value={search}
          onChange={e => onSearchChange(e.target.value)}
          placeholder="Search integrations by name, provider, or category..."
          className="w-full pl-8 pr-3 py-1.5 text-xs rounded-lg border border-border/50 bg-background/50 text-foreground"
        />
      </div>
      <select
        value={category}
        onChange={e => onCategoryChange(e.target.value)}
        className="px-2.5 py-1.5 text-xs rounded-lg border border-border/50 bg-background/50 text-foreground"
      >
        <option value="ALL">All Categories</option>
        <option value="Authentication">Authentication</option>
        <option value="Database">Database</option>
        <option value="Email & Messaging">Email &amp; Messaging</option>
        <option value="Calendar">Calendar</option>
        <option value="Storage">Storage</option>
        <option value="Payments">Payments</option>
        <option value="AI Services">AI Services</option>
      </select>
      <select
        value={status}
        onChange={e => onStatusChange(e.target.value)}
        className="px-2.5 py-1.5 text-xs rounded-lg border border-border/50 bg-background/50 text-foreground"
      >
        <option value="ALL">All Statuses</option>
        <option value="Connected">Connected</option>
        <option value="Configuration Required">Configuration Required</option>
        <option value="Disconnected">Disconnected</option>
      </select>
      <select
        value={env}
        onChange={e => onEnvChange(e.target.value)}
        className="px-2.5 py-1.5 text-xs rounded-lg border border-border/50 bg-background/50 text-foreground"
      >
        <option value="ALL">All Environments</option>
        <option value="Production">Production</option>
        <option value="Staging">Staging</option>
      </select>
      <button
        onClick={onReset}
        className="px-2.5 py-1.5 text-xs font-medium rounded-lg border border-border/40 hover:bg-muted text-muted-foreground hover:text-foreground inline-flex items-center gap-1 transition"
      >
        <RotateCcw className="w-3 h-3" /> Reset
      </button>
    </div>
  );
};
