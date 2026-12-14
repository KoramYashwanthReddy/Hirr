import React, { useCallback, useEffect, useState } from 'react';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { systemAdminTaxApi, TaxJurisdictionItem, TaxRuleItem } from '../../../../system-admin/api/system-admin-tax.api';
import { TaxEnginePanel } from '../../../../system-admin/components/billing/TaxEnginePanel';
import { Receipt } from 'lucide-react';

export interface SystemAdminTaxEnginePageProps {
  activeRole?: string;
}

export const SystemAdminTaxEnginePage: React.FC<SystemAdminTaxEnginePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const [data, setData] = useState<{ jurisdictions: TaxJurisdictionItem[]; rules: TaxRuleItem[] }>({ jurisdictions: [], rules: [] });
  const [loading, setLoading] = useState(true);
  const [feedback, setFeedback] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setData(await systemAdminTaxApi.fetchTaxData());
    setLoading(false);
  }, []);

  useEffect(() => { load(); }, [load]);

  const handleRuleAction = async (ruleId: number | string, action: 'publish' | 'retire') => {
    const ok = await systemAdminTaxApi.runRuleAction(ruleId, action);
    setFeedback(ok ? `Tax rule ${action}ed.` : `Failed to ${action} tax rule.`);
    if (ok) await load();
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Tax Engine & Statutory Rules">
      <main className={systemAdminStyles.main}>
        <div className="flex items-center gap-2.5">
          <Receipt className="w-5 h-5 text-blue-600" />
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Tax Engine, Jurisdictions &amp; Statutory Rules</h1>
            <p className="text-xs text-slate-500 mt-0.5">Configure GST/VAT tax jurisdictions, publish statutory rules, and simulate tax calculations.</p>
          </div>
        </div>
        {feedback && <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 text-xs">{feedback}</div>}
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200 text-xs">Loading tax engine…</div>
        ) : (
          <TaxEnginePanel jurisdictions={data.jurisdictions} rules={data.rules} onRuleAction={handleRuleAction} onSimulate={systemAdminTaxApi.simulateTax} />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
