import { supportRequest } from '../../common/api/support-http';
import { SupportKpiItem } from '../../common/types/support-common.types';
import { SupportModuleConfig, SupportModuleRow } from '../types/support-module.types';

function unwrapRows(raw: unknown): SupportModuleRow[] {
  if (Array.isArray(raw)) return raw as SupportModuleRow[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    for (const key of ['content', 'items', 'records', 'runs', 'incidents', 'policies', 'results', 'data']) {
      if (Array.isArray(obj[key])) return obj[key] as SupportModuleRow[];
    }
    return [obj];
  }
  return [];
}

function buildKpis(
  summary: Record<string, unknown> | null,
  rows: SupportModuleRow[],
  accentColor: string,
): SupportKpiItem[] {
  if (summary && typeof summary === 'object') {
    const entries = Object.entries(summary)
      .filter(([, v]) => typeof v === 'number' || typeof v === 'string' || typeof v === 'boolean')
      .slice(0, 4);
    if (entries.length > 0) {
      return entries.map(([k, v], idx) => ({
        id: k,
        label: k.replace(/([A-Z])/g, ' $1').replace(/_/g, ' ').trim(),
        value: typeof v === 'boolean' ? (v ? 'YES' : 'NO') : String(v),
        subtitle: 'Live backend metric',
        valueColor: idx === 0 ? accentColor : undefined,
      }));
    }
  }
  const active = rows.filter((r) => String(r.status || '').toUpperCase() === 'ACTIVE').length;
  const open = rows.filter((r) => ['OPEN', 'IN_PROGRESS', 'PENDING'].includes(String(r.status || '').toUpperCase())).length;
  return [
    { id: 'total', label: 'Total Records', value: rows.length, subtitle: 'Live backend dataset', valueColor: accentColor },
    { id: 'active', label: 'Active', value: active, subtitle: 'Active state items', valueColor: '#34d399' },
    { id: 'open', label: 'Open / Pending', value: open, subtitle: 'Requiring attention', valueColor: '#fbbf24' },
  ];
}

export async function fetchSupportModuleData(config: SupportModuleConfig) {
  const [listRes, sumRes] = await Promise.all([
    supportRequest<unknown>(config.listEndpoint),
    config.summaryEndpoint ? supportRequest<Record<string, unknown>>(config.summaryEndpoint) : Promise.resolve(null),
  ]);

  const rows = listRes.ok ? unwrapRows(listRes.data) : [];
  const summary = sumRes && sumRes.ok && sumRes.data ? sumRes.data : null;
  const kpis = buildKpis(summary, rows, config.accentColor);

  return {
    ok: listRes.ok || Boolean(sumRes?.ok),
    error: !listRes.ok && !sumRes?.ok ? listRes.error : null,
    correlationId: listRes.correlationId || sumRes?.correlationId || null,
    rows,
    kpis,
  };
}
