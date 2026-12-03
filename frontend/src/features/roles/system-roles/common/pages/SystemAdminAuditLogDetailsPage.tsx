import React, { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { AuditLogItem } from '../../system-admin/types/system-admin.types';
import { systemAdminAuditApi } from '../../system-admin/api/system-admin-audit.api';
import { AdminConsoleLayout } from '../../system-admin/../components/AdminConsoleLayout';
import { AuditLogDetailsContentSection, SystemAdminFooterSection } from '../../system-admin/sections';
import { systemAdminStyles } from '../../system-admin/styles/system-admin.styles';

export interface SystemAdminAuditLogDetailsPageProps {
  activeRole?: string;
}

export const SystemAdminAuditLogDetailsPage: React.FC<SystemAdminAuditLogDetailsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [log, setLog] = useState<AuditLogItem | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);

  useEffect(() => {
    if (!id) return;
    setIsLoading(true);
    systemAdminAuditApi.getAuditLogs({ query: id, size: 10 }).then((res) => {
      const found = res.content.find((item) => String(item.id) === id || item.eventRef === id) || res.content[0] || null;
      setLog(found);
    }).finally(() => setIsLoading(false));
  }, [id]);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle={log ? log.action : 'Audit Record'}>
      <main className={systemAdminStyles.main}>
        <div className="flex items-center justify-between gap-3">
          <button
            type="button"
            onClick={() => navigate('/system-admin/audit-logs')}
            className="inline-flex items-center gap-2 text-xs font-bold text-slate-600 hover:text-blue-600 transition-colors cursor-pointer bg-white px-3 py-1.5 rounded-xl border border-slate-200/90 shadow-2xs"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            <span>Back to Audit Logs</span>
          </button>
          <div className="text-[11px] font-mono text-slate-400">
            Record ID: <strong className="text-slate-700">AUD-#{id}</strong>
          </div>
        </div>

        {isLoading ? (
          <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs font-semibold text-slate-400 flex flex-col items-center justify-center gap-3">
            <div className="w-7 h-7 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
            <span>Loading cryptographic audit record...</span>
          </div>
        ) : !log ? (
          <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-16 text-center text-xs text-rose-500">
            Audit log record not found.
          </div>
        ) : (
          <AuditLogDetailsContentSection log={log} />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAuditLogDetailsPage = SystemAdminAuditLogDetailsPage;
