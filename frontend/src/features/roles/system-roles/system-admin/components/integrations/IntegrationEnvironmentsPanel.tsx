import React from 'react';
import { IntegrationEnvironment } from '../../types/system-admin-integrations.types';
import { Server, CheckCircle2, GitBranch, ArrowRight } from 'lucide-react';

interface Props {
  environments: IntegrationEnvironment[];
  loading: boolean;
}

export const IntegrationEnvironmentsPanel: React.FC<Props> = ({ environments, loading }) => {
  return (
    <div className="space-y-6">
      <div>
        <h3 className="text-base font-semibold text-foreground">Multi-Environment Lifecycle & Promotion</h3>
        <p className="text-xs text-muted-foreground">Manage configuration progression and staged approvals across Production, Staging, and Dev</p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {loading ? (
          <div className="col-span-3 py-8 text-center text-muted-foreground animate-pulse">Loading environment topology...</div>
        ) : environments.length === 0 ? (
          // Default topology mirroring backend
          [
            { name: 'Production', key: 'prod', isProduction: true, status: 'HEALTHY', versionCount: 12 },
            { name: 'Staging', key: 'staging', isProduction: false, status: 'HEALTHY', versionCount: 14 },
            { name: 'Development', key: 'dev', isProduction: false, status: 'ACTIVE', versionCount: 28 },
          ].map(env => (
            <div key={env.key} className="p-5 rounded-xl border border-border/40 bg-card/60 flex flex-col justify-between">
              <div>
                <div className="flex items-center justify-between">
                  <div className="p-2.5 rounded-lg bg-primary/10 text-primary">
                    <Server className="w-5 h-5" />
                  </div>
                  <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                    env.isProduction ? 'bg-emerald-500/10 text-emerald-500 border border-emerald-500/20' : 'bg-blue-500/10 text-blue-500 border border-blue-500/20'
                  }`}>
                    {env.status}
                  </span>
                </div>
                <h4 className="text-sm font-semibold text-foreground mt-3">{env.name}</h4>
                <p className="text-xs text-muted-foreground font-mono">{env.key.toUpperCase()} Cluster</p>

                <div className="mt-4 p-3 rounded-lg bg-muted/30 border border-border/30 text-xs font-mono space-y-1">
                  <div className="flex justify-between text-muted-foreground"><span>Active Versions:</span> <span className="text-foreground">{env.versionCount}</span></div>
                  <div className="flex justify-between text-muted-foreground"><span>Drift Status:</span> <span className="text-emerald-500">In Sync</span></div>
                </div>
              </div>
            </div>
          ))
        ) : (
          environments.map(env => (
            <div key={env.id} className="p-5 rounded-xl border border-border/40 bg-card/60 flex flex-col justify-between">
              <div>
                <div className="flex items-center justify-between">
                  <div className="p-2.5 rounded-lg bg-primary/10 text-primary">
                    <Server className="w-5 h-5" />
                  </div>
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-500/10 text-emerald-500">
                    {env.status}
                  </span>
                </div>
                <h4 className="text-sm font-semibold text-foreground mt-3">{env.name}</h4>
                <p className="text-xs text-muted-foreground font-mono">{env.key}</p>
                <div className="mt-4 p-3 rounded-lg bg-muted/30 border border-border/30 text-xs font-mono space-y-1">
                  <div className="flex justify-between text-muted-foreground"><span>Versions:</span> <span className="text-foreground">{env.versionCount}</span></div>
                  <div className="flex justify-between text-muted-foreground"><span>Last Deployed:</span> <span>{env.lastDeployedAt ? new Date(env.lastDeployedAt).toLocaleDateString() : 'Active'}</span></div>
                </div>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
};
