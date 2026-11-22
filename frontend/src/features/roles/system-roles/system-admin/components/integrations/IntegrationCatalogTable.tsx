import React from 'react';
import { Search, Plug, CheckCircle2, AlertTriangle } from 'lucide-react';
import { CatalogProvider } from '../../types/system-admin-integrations.types';

interface Props {
  providers: CatalogProvider[];
  categories: string[];
  selectedCategory: string;
  onSelectCategory: (c: string) => void;
  searchTerm: string;
  onSearchChange: (t: string) => void;
  loading: boolean;
}

export const IntegrationCatalogTable: React.FC<Props> = ({
  providers,
  categories,
  selectedCategory,
  onSelectCategory,
  searchTerm,
  onSearchChange,
  loading,
}) => {
  return (
    <div className="rounded-xl border border-border/40 bg-card/60 p-5 space-y-4">
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3">
        <div>
          <h3 className="text-base font-semibold text-foreground">Connector Catalog & Registry</h3>
          <p className="text-xs text-muted-foreground">Certified enterprise ecosystem connectors and lifecycle states</p>
        </div>
        <div className="flex items-center gap-2 w-full sm:w-auto">
          <div className="relative flex-1 sm:w-64">
            <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
            <input
              type="text"
              value={searchTerm}
              onChange={e => onSearchChange(e.target.value)}
              placeholder="Search connectors..."
              className="w-full pl-8 pr-3 py-1.5 text-xs rounded-lg border border-border/50 bg-background/50 text-foreground"
            />
          </div>
        </div>
      </div>

      <div className="flex items-center gap-1.5 overflow-x-auto pb-1">
        <button
          onClick={() => onSelectCategory('ALL')}
          className={`px-3 py-1 rounded-full text-xs font-medium transition ${
            selectedCategory === 'ALL' ? 'bg-primary text-primary-foreground' : 'bg-muted/40 text-muted-foreground hover:bg-muted'
          }`}
        >
          All Connectors
        </button>
        {categories.map(c => (
          <button
            key={c}
            onClick={() => onSelectCategory(c)}
            className={`px-3 py-1 rounded-full text-xs font-medium transition whitespace-nowrap ${
              selectedCategory === c ? 'bg-primary text-primary-foreground' : 'bg-muted/40 text-muted-foreground hover:bg-muted'
            }`}
          >
            {c}
          </button>
        ))}
      </div>

      <div className="overflow-x-auto rounded-lg border border-border/30">
        <table className="w-full text-left text-xs">
          <thead className="bg-muted/40 border-b border-border/30 text-muted-foreground uppercase text-[10px] tracking-wider font-semibold">
            <tr>
              <th className="py-2.5 px-3">Provider</th>
              <th className="py-2.5 px-3">Category</th>
              <th className="py-2.5 px-3">Authentication</th>
              <th className="py-2.5 px-3">Lifecycle Status</th>
              <th className="py-2.5 px-3">Capabilities</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border/20">
            {loading ? (
              <tr><td colSpan={5} className="py-8 text-center text-muted-foreground animate-pulse">Loading catalog...</td></tr>
            ) : providers.length === 0 ? (
              <tr><td colSpan={5} className="py-8 text-center text-muted-foreground">No matching connectors found.</td></tr>
            ) : (
              providers.map(p => (
                <tr key={p.providerKey} className="hover:bg-muted/20 transition">
                  <td className="py-3 px-3">
                    <div className="flex items-center gap-2">
                      <div className="p-1.5 rounded bg-primary/10 text-primary">
                        <Plug className="w-3.5 h-3.5" />
                      </div>
                      <div>
                        <div className="font-semibold text-foreground">{p.name}</div>
                        <div className="text-[11px] text-muted-foreground font-mono">{p.providerKey}</div>
                      </div>
                    </div>
                  </td>
                  <td className="py-3 px-3">
                    <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-muted text-foreground border border-border/30">
                      {p.category}
                    </span>
                  </td>
                  <td className="py-3 px-3 text-muted-foreground font-mono text-[11px]">{p.authType ?? 'OAuth 2.0 / API Key'}</td>
                  <td className="py-3 px-3">
                    <span className={`inline-flex items-center gap-1 text-[11px] font-semibold px-2 py-0.5 rounded-full ${
                      p.status === 'ACTIVE' ? 'bg-emerald-500/10 text-emerald-500' : 'bg-amber-500/10 text-amber-500'
                    }`}>
                      {p.status === 'ACTIVE' ? <CheckCircle2 className="w-3 h-3" /> : <AlertTriangle className="w-3 h-3" />}
                      {p.status}
                    </span>
                  </td>
                  <td className="py-3 px-3 text-muted-foreground truncate max-w-[200px]">
                    {p.capabilities?.join(', ') || 'Bidirectional Sync, Webhook Ingest'}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};
