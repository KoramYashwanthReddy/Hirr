import React, { useState } from 'react';
import { SupplyChainSummary, VulnerabilityFinding } from '../../../types/system-admin-security.types';
import { PackageSearch, RefreshCw, AlertTriangle, CheckCircle2 } from 'lucide-react';

interface Props {
  summary: SupplyChainSummary | null;
  vulnerabilities: VulnerabilityFinding[];
  loading: boolean;
  onTriage: (cveId: string, decision: string, justification: string) => Promise<void>;
  onRunScan: () => Promise<void>;
}

export const SecuritySupplyChainPanel: React.FC<Props> = ({
  summary,
  vulnerabilities,
  loading,
  onTriage,
  onRunScan,
}) => {
  const [scanning, setScanning] = useState(false);

  const handleScan = async () => {
    setScanning(true);
    try {
      await onRunScan();
    } finally {
      setScanning(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">HEALTH SCORE</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-emerald-600">{summary?.healthScore ?? 100}%</div>
          <p className="text-xs text-slate-500 mt-1">Ecosystem hygiene &amp; freshness</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">TOTAL DEPENDENCIES</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900">{summary?.totalDependencies ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">{summary?.mavenDependencies ?? 0} Maven • {summary?.npmDependencies ?? 0} NPM</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">OPEN CVES</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-rose-600">{summary?.totalVulnerabilities ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">{summary?.criticalCount ?? 0} Critical • {summary?.highCount ?? 0} High</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">SBOM COMPONENTS</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-blue-600">{summary?.sbomComponentsCount ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">CycloneDX / SPDX standard</p>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
        <div className="p-5 border-b border-slate-100 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h3 className="text-base font-bold text-slate-900 flex items-center gap-2">
              <PackageSearch className="w-4 h-4 text-blue-600" />
              Software Bill of Materials (SBOM) &amp; CVE Vulnerability Registry
            </h3>
            <p className="text-xs text-slate-500 mt-0.5">Automated package scanning, transitive dependency risk analysis, and patch tracking</p>
          </div>
          <button
            type="button"
            onClick={handleScan}
            disabled={scanning}
            className="px-3 py-1.5 text-xs font-semibold rounded-xl bg-blue-600 text-white hover:bg-blue-700 transition-colors inline-flex items-center gap-1.5 cursor-pointer shadow-xs"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${scanning ? 'animate-spin' : ''}`} />
            Run Automated Scan
          </button>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50/75 border-b border-slate-200 text-[11px] font-bold text-slate-600 uppercase tracking-wider">
                <th className="py-3 px-4">CVE ID / Component</th>
                <th className="py-3 px-4">Current Version</th>
                <th className="py-3 px-4">Severity</th>
                <th className="py-3 px-4">CVSS</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4 text-right">Triage</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-xs">
              {loading ? (
                <tr><td colSpan={6} className="py-8 text-center text-slate-400">Scanning supply chain...</td></tr>
              ) : vulnerabilities.length === 0 ? (
                <tr><td colSpan={6} className="py-8 text-center text-slate-400">No CVE vulnerabilities detected. All dependencies healthy.</td></tr>
              ) : (
                vulnerabilities.map((v) => (
                  <tr key={v.cveId} className="hover:bg-slate-50/50 transition-colors">
                    <td className="py-3.5 px-4">
                      <div className="font-semibold text-slate-900">{v.cveId}</div>
                      <div className="text-[11px] font-mono text-slate-500">{v.componentName}</div>
                    </td>
                    <td className="py-3.5 px-4 font-mono text-slate-600">{v.currentVersion}</td>
                    <td className="py-3.5 px-4">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${v.severity === 'CRITICAL' ? 'bg-rose-50 text-rose-700 border-rose-200' : 'bg-amber-50 text-amber-700 border-amber-200'}`}>
                        {v.severity}
                      </span>
                    </td>
                    <td className="py-3.5 px-4 font-bold text-slate-700">{v.cvssScore.toFixed(1)}</td>
                    <td className="py-3.5 px-4 font-semibold text-slate-700">{v.status}</td>
                    <td className="py-3.5 px-4 text-right">
                      {v.status === 'OPEN' && (
                        <button
                          type="button"
                          onClick={() => onTriage(v.cveId, 'TRIAGED', 'Triaged by administrator')}
                          className="px-2.5 py-1 text-[11px] font-semibold rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 border border-emerald-200 cursor-pointer"
                        >
                          Triage
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
