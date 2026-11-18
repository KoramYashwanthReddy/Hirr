import React, { useState } from 'react';
import { Download, FileJson, FileSpreadsheet, ShieldCheck } from 'lucide-react';
import { auditAdminStyles } from '../styles/audit-admin.styles';

export const ForensicExportCard: React.FC = () => {
  const [format, setFormat] = useState<'JSON' | 'CSV'>('JSON');
  const [isExporting, setIsExporting] = useState<boolean>(false);
  const [downloadSuccess, setDownloadSuccess] = useState<boolean>(false);

  const handleExport = () => {
    setIsExporting(true);
    setTimeout(() => {
      setIsExporting(false);
      setDownloadSuccess(true);
      setTimeout(() => setDownloadSuccess(false), 4000);
    }, 800);
  };

  return (
    <div className={auditAdminStyles.card}>
      <div className={auditAdminStyles.cardHeader}>
        <div>
          <h2 className={auditAdminStyles.cardTitle}>
            <Download className="w-4 h-4 text-emerald-600" />
            <span>Forensic Evidence &amp; Attestation Export</span>
          </h2>
          <p className={auditAdminStyles.cardSubtitle}>
            Generate cryptographically signed audit dumps for regulatory auditors (SOC-2 / ISO)
          </p>
        </div>
      </div>

      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => setFormat('JSON')}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold border transition-all cursor-pointer ${
              format === 'JSON'
                ? 'bg-emerald-50 text-emerald-700 border-emerald-300'
                : 'bg-white text-slate-600 border-slate-200'
            }`}
          >
            <FileJson className="w-3.5 h-3.5" />
            <span>Signed JSON Archive</span>
          </button>

          <button
            type="button"
            onClick={() => setFormat('CSV')}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold border transition-all cursor-pointer ${
              format === 'CSV'
                ? 'bg-emerald-50 text-emerald-700 border-emerald-300'
                : 'bg-white text-slate-600 border-slate-200'
            }`}
          >
            <FileSpreadsheet className="w-3.5 h-3.5" />
            <span>Audit Journal CSV</span>
          </button>
        </div>

        <div className="flex items-center gap-3">
          {downloadSuccess && (
            <span className="text-xs text-emerald-700 font-semibold flex items-center gap-1">
              <ShieldCheck className="w-3.5 h-3.5" />
              <span>Evidence package generated!</span>
            </span>
          )}
          <button
            type="button"
            onClick={handleExport}
            disabled={isExporting}
            className={auditAdminStyles.buttonPrimary}
          >
            <Download className={`w-3.5 h-3.5 ${isExporting ? 'animate-bounce' : ''}`} />
            <span>{isExporting ? 'Generating Bundle...' : 'Export Signed Package'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};
